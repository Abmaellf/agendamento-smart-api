package com.agendamento.smart.service.dataimport;

import com.agendamento.smart.PostgresIntegrationTestSupport;
import com.agendamento.smart.controller.exception.DomainException;
import com.agendamento.smart.dtos.clinic.ClinicRegistrationRequest;
import com.agendamento.smart.dtos.clinic.ClinicRegistrationResponse;
import com.agendamento.smart.dtos.dataimport.PatientAppointmentImportRequest;
import com.agendamento.smart.dtos.dataimport.PatientAppointmentImportResponse;
import com.agendamento.smart.model.appointment.AppointmentStatus;
import com.agendamento.smart.model.clinic.Clinic;
import com.agendamento.smart.model.patient.Patient;
import com.agendamento.smart.model.professional.Professional;
import com.agendamento.smart.model.serviceoffering.ServiceOffering;
import com.agendamento.smart.model.unit.ClinicUnit;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.repository.AppointmentImportReferenceRepository;
import com.agendamento.smart.repository.AppointmentRepository;
import com.agendamento.smart.repository.ClinicRepository;
import com.agendamento.smart.repository.PatientImportReferenceRepository;
import com.agendamento.smart.repository.PatientRepository;
import com.agendamento.smart.repository.ProfessionalRepository;
import com.agendamento.smart.repository.ServiceOfferingRepository;
import com.agendamento.smart.repository.UnitRepository;
import com.agendamento.smart.repository.UserRepository;
import com.agendamento.smart.service.ClinicOnboardingService;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PatientAppointmentImportServiceIntegrationTest extends PostgresIntegrationTestSupport {

    @Autowired
    private PatientAppointmentImportService importService;

    @Autowired
    private ClinicOnboardingService onboardingService;

    @Autowired
    private ClinicRepository clinicRepository;

    @Autowired
    private UnitRepository unitRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private ServiceOfferingRepository serviceRepository;

    @Autowired
    private ProfessionalRepository professionalRepository;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private PatientImportReferenceRepository patientReferenceRepository;

    @Autowired
    private AppointmentImportReferenceRepository appointmentReferenceRepository;

    @Test
    void createsDefaultsWhenUnitAndServiceAreOmitted() throws IOException {
        Context context = context("defaults");
        MockMultipartFile file = workbook(row(
                "Atendido", "20/11/2025", "08:00", "08:55", "P-001", "Paciente Teste", ""));

        PatientAppointmentImportResponse response = importService.importData(
                new PatientAppointmentImportRequest(file, null, null, null),
                context.admin());

        assertThat(response.defaults().unitId()).isEqualTo(context.unit().getId());
        assertThat(response.defaults().serviceCreated()).isTrue();
        assertThat(response.defaults().durationMinutes()).isEqualTo(55);
        assertThat(response.defaults().price()).isEqualByComparingTo("0.00");
        assertThat(response.defaults().capacity()).isEqualTo(10);
        assertThat(serviceRepository.findById(response.defaults().serviceId()))
                .get()
                .extracting(ServiceOffering::getName)
                .isEqualTo("Atendimento importado");
        assertThat(appointmentRepository.findAll()).singleElement()
                .extracting(appointment -> appointment.getStatus())
                .isEqualTo(AppointmentStatus.FINALIZADO);
    }

    @Test
    void keepsHomonymsWithDistinctSourceIdsAndReusesPatientsAndRows() throws IOException {
        Context context = context("references");
        ServiceOffering service = service(context, "Fisioterapia", 10);
        Professional professional = professional(context, service, "Profissional Importado");
        MockMultipartFile file = workbook(
                row("Atendido", "18/11/2025", "08:00", "08:55", "P-001", "Mesmo Nome", professional.getName()),
                row("Faltou", "19/11/2025", "09:00", "09:55", "P-001", "Mesmo Nome", professional.getName()),
                row("Cancelado", "20/11/2025", "10:00", "10:55", "P-002", "Mesmo Nome", professional.getName()));
        PatientAppointmentImportRequest request = new PatientAppointmentImportRequest(
                file, context.unit().getId(), service.getId(), "ZENFISIO");

        PatientAppointmentImportResponse first = importService.importData(request, context.admin());
        PatientAppointmentImportResponse second = importService.importData(request, context.admin());

        assertThat(first.patients().created()).isEqualTo(2);
        assertThat(first.appointments().created()).isEqualTo(3);
        assertThat(first.errors()).isEmpty();
        assertThat(second.patients().created()).isZero();
        assertThat(second.patients().reused()).isEqualTo(2);
        assertThat(second.appointments().created()).isZero();
        assertThat(second.appointments().reused()).isEqualTo(3);
        assertThat(patientRepository.findAll()).hasSize(2)
                .extracting(Patient::getName)
                .containsOnly("MESMO NOME");
        assertThat(patientReferenceRepository.count()).isEqualTo(2);
        assertThat(appointmentRepository.findAll()).hasSize(3)
                .extracting(appointment -> appointment.getStatus())
                .containsExactlyInAnyOrder(
                        AppointmentStatus.FINALIZADO,
                        AppointmentStatus.FALTA,
                        AppointmentStatus.CANCELADO);
        assertThat(appointmentReferenceRepository.count()).isEqualTo(3);

        MockMultipartFile changedStatus = workbook(row(
                "Agendado", "18/11/2025", "08:00", "08:55", "P-001", "Mesmo Nome", professional.getName()));
        PatientAppointmentImportResponse changed = importService.importData(
                new PatientAppointmentImportRequest(
                        changedStatus, context.unit().getId(), service.getId(), "ZENFISIO"),
                context.admin());
        assertThat(changed.appointments().reused()).isEqualTo(1);
        assertThat(appointmentRepository.count()).isEqualTo(3);
    }

    @Test
    void rejectsAmbiguousNameWithoutSourceIdAndRollsBackOnlyThatRow() throws IOException {
        Context context = context("ambiguous");
        ServiceOffering service = service(context, "Serviço ambíguo", 10);
        patient(context, "NOME AMBÍGUO");
        patient(context, "NOME AMBÍGUO");
        MockMultipartFile file = workbook(
                row("Atendido", "18/11/2025", "08:00", "08:55", "", "Nome Ambíguo", ""),
                row("Atendido", "18/11/2025", "10:00", "10:55", "P-OK", "Paciente Válido", ""));

        PatientAppointmentImportResponse response = importService.importData(
                new PatientAppointmentImportRequest(
                        file, context.unit().getId(), service.getId(), "ZENFISIO"),
                context.admin());

        assertThat(response.skipped()).isEqualTo(1);
        assertThat(response.errors()).singleElement()
                .extracting("row", "code")
                .containsExactly(2, "PATIENT_AMBIGUOUS");
        assertThat(appointmentRepository.count()).isEqualTo(1);
        assertThat(patientReferenceRepository.count()).isEqualTo(1);
    }

    @Test
    void rejectsAnExistingSourceIdWhenTheImportedNameChanges() throws IOException {
        Context context = context("name-mismatch");
        ServiceOffering service = service(context, "Serviço de migração", 10);
        PatientAppointmentImportResponse first = importService.importData(
                new PatientAppointmentImportRequest(
                        workbook(row(
                                "Atendido", "18/11/2025", "08:00", "08:55", "P-001", "Nome Original", "")),
                        context.unit().getId(), service.getId(), "ZENFISIO"),
                context.admin());

        PatientAppointmentImportResponse second = importService.importData(
                new PatientAppointmentImportRequest(
                        workbook(row(
                                "Atendido", "19/11/2025", "08:00", "08:55", "P-001", "Nome Divergente", "")),
                        context.unit().getId(), service.getId(), "ZENFISIO"),
                context.admin());

        assertThat(first.errors()).isEmpty();
        assertThat(second.skipped()).isEqualTo(1);
        assertThat(second.errors()).singleElement()
                .extracting("code")
                .isEqualTo("PATIENT_REFERENCE_NAME_MISMATCH");
        assertThat(patientRepository.findAll()).singleElement()
                .extracting(Patient::getName)
                .isEqualTo("NOME ORIGINAL");
        assertThat(appointmentRepository.count()).isEqualTo(1);
    }

    @Test
    void preservesPreviousRowsAndRollsBackPatientWhenCapacityFails() throws IOException {
        Context context = context("partial");
        ServiceOffering service = service(context, "Coletivo lotado", 1);
        MockMultipartFile file = workbook(
                row("Agendado", "20/11/2030", "08:00", "08:55", "P-001", "Primeiro Paciente", ""),
                row("Agendado", "20/11/2030", "08:00", "08:55", "P-002", "Segundo Paciente", ""));

        PatientAppointmentImportResponse response = importService.importData(
                new PatientAppointmentImportRequest(
                        file, context.unit().getId(), service.getId(), "ZENFISIO"),
                context.admin());

        assertThat(response.appointments().created()).isEqualTo(1);
        assertThat(response.skipped()).isEqualTo(1);
        assertThat(response.errors()).singleElement()
                .extracting("code")
                .isEqualTo("SERVICE_CAPACITY_EXCEEDED");
        assertThat(appointmentRepository.count()).isEqualTo(1);
        assertThat(patientRepository.count()).isEqualTo(1);
        assertThat(patientReferenceRepository.count()).isEqualTo(1);
    }

    @Test
    void reportsPatientAndProfessionalConflictsUsingSharedCodes() throws IOException {
        Context patientContext = context("patient-conflict");
        ServiceOffering patientService = service(patientContext, "Coletivo", 10);
        PatientAppointmentImportResponse patientConflict = importService.importData(
                new PatientAppointmentImportRequest(
                        workbook(
                                row("Agendado", "21/11/2030", "08:00", "09:00", "P-001", "Mesmo Paciente", ""),
                                row("Agendado", "21/11/2030", "08:30", "09:30", "P-001", "Mesmo Paciente", "")),
                        patientContext.unit().getId(), patientService.getId(), "ZENFISIO"),
                patientContext.admin());
        assertThat(patientConflict.errors()).singleElement()
                .extracting("code")
                .isEqualTo("PATIENT_APPOINTMENT_CONFLICT");

        cleanDatabase();
        Context professionalContext = context("professional-conflict");
        ServiceOffering individual = service(professionalContext, "Atendimento individual", 10);
        Professional professional = professional(professionalContext, individual, "Profissional Único");
        PatientAppointmentImportResponse professionalConflict = importService.importData(
                new PatientAppointmentImportRequest(
                        workbook(
                                row("Agendado", "22/11/2030", "08:00", "09:00", "P-001", "Paciente Um", professional.getName()),
                                row("Agendado", "22/11/2030", "08:00", "09:00", "P-002", "Paciente Dois", professional.getName())),
                        professionalContext.unit().getId(), individual.getId(), "ZENFISIO"),
                professionalContext.admin());
        assertThat(professionalConflict.errors()).singleElement()
                .extracting("code")
                .isEqualTo("PROFESSIONAL_APPOINTMENT_CONFLICT");
    }

    @Test
    void rejectsUnitAndServiceFromAnotherClinicBeforeImportingRows() throws IOException {
        Context owner = context("owner");
        Context foreign = context("foreign");
        ServiceOffering foreignService = service(foreign, "Serviço estrangeiro", 10);
        MockMultipartFile file = workbook(row(
                "Atendido", "18/11/2025", "08:00", "08:55", "P-001", "Paciente", ""));

        assertThatThrownBy(() -> importService.importData(
                new PatientAppointmentImportRequest(file, foreign.unit().getId(), null, "ZENFISIO"),
                owner.admin()))
                .isInstanceOf(DomainException.class)
                .extracting("code")
                .isEqualTo("TENANT_RESOURCE_NOT_FOUND");
        assertThatThrownBy(() -> importService.importData(
                new PatientAppointmentImportRequest(file, owner.unit().getId(), foreignService.getId(), "ZENFISIO"),
                owner.admin()))
                .isInstanceOf(DomainException.class)
                .extracting("code")
                .isEqualTo("TENANT_RESOURCE_NOT_FOUND");
        assertThat(appointmentRepository.count()).isZero();
        assertThat(patientRepository.count()).isZero();
    }

    @Test
    void serializesConcurrentImportsAndReusesTheWinningReferences() throws Exception {
        Context context = context("concurrent");
        ServiceOffering service = service(context, "Concorrente", 10);
        byte[] workbook = workbook(row(
                "Atendido", "18/11/2025", "08:00", "08:55", "P-001", "Paciente Concorrente", ""))
                .getBytes();
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(2)) {
            List<java.util.concurrent.Future<PatientAppointmentImportResponse>> futures = new ArrayList<>();
            for (int index = 0; index < 2; index++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return importService.importData(
                            new PatientAppointmentImportRequest(
                                    new MockMultipartFile("file", "agenda.xlsx", "application/octet-stream", workbook),
                                    context.unit().getId(), service.getId(), "ZENFISIO"),
                            context.admin());
                }));
            }
            ready.await();
            start.countDown();
            List<PatientAppointmentImportResponse> responses = futures.stream()
                    .map(future -> {
                        try {
                            return future.get();
                        } catch (Exception exception) {
                            throw new AssertionError(exception);
                        }
                    })
                    .toList();
            assertThat(responses).extracting(response -> response.appointments().created())
                    .containsExactlyInAnyOrder(0, 1);
        }

        assertThat(patientRepository.count()).isEqualTo(1);
        assertThat(patientReferenceRepository.count()).isEqualTo(1);
        assertThat(appointmentRepository.count()).isEqualTo(1);
        assertThat(appointmentReferenceRepository.count()).isEqualTo(1);
    }

    private Context context(String suffix) {
        ClinicRegistrationResponse registration = onboardingService.register(
                new ClinicRegistrationRequest(
                        new ClinicRegistrationRequest.ClinicData("Clínica " + suffix),
                        new ClinicRegistrationRequest.MatrixUnitData("Matriz " + suffix, "America/Cuiaba"),
                        new ClinicRegistrationRequest.InitialProfessionalData(
                                "Atendente " + suffix,
                                "attendant-" + suffix + "@example.test",
                                "Attendant@123"),
                        new ClinicRegistrationRequest.InitialProfessionalData(
                                "Administrativo " + suffix,
                                "admin-" + suffix + "@example.test",
                                "Administrative@123")));
        return new Context(
                clinicRepository.findById(registration.clinicId()).orElseThrow(),
                unitRepository.findById(registration.unitId()).orElseThrow(),
                userRepository.findById(registration.administrative().userId()).orElseThrow());
    }

    private ServiceOffering service(Context context, String name, int capacity) {
        ServiceOffering service = new ServiceOffering();
        service.setId(UUID.randomUUID());
        service.setClinic(context.clinic());
        service.setName(name);
        service.setDurationMinutes(55);
        service.setPrice(new BigDecimal("100.00"));
        service.setCapacity(capacity);
        return serviceRepository.saveAndFlush(service);
    }

    private Professional professional(Context context, ServiceOffering service, String name) {
        Professional professional = new Professional();
        professional.setId(UUID.randomUUID());
        professional.setClinic(context.clinic());
        professional.setName(name);
        professional.setAvailableWeekDaysValue("1,2,3,4,5,6,7");
        professional.setUnit(context.unit());
        professional.setServices(new LinkedHashSet<>(Set.of(service)));
        return professionalRepository.saveAndFlush(professional);
    }

    private Patient patient(Context context, String name) {
        Patient patient = new Patient();
        patient.setName(name);
        patient.setClinic(context.clinic());
        patient.setUnits(new LinkedHashSet<>(Set.of(context.unit())));
        return patientRepository.saveAndFlush(patient);
    }

    private MockMultipartFile workbook(String[]... values) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Agenda");
            Row header = sheet.createRow(0);
            String[] headers = {"Status", "Data", "Hora Início", "Hora Fim", "ID paciente", "Paciente", "Profissional"};
            for (int index = 0; index < headers.length; index++) {
                header.createCell(index).setCellValue(headers[index]);
            }
            for (int rowIndex = 0; rowIndex < values.length; rowIndex++) {
                Row row = sheet.createRow(rowIndex + 1);
                for (int column = 0; column < values[rowIndex].length; column++) {
                    row.createCell(column).setCellValue(values[rowIndex][column]);
                }
            }
            workbook.write(output);
            return new MockMultipartFile(
                    "file",
                    "agenda.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    output.toByteArray());
        }
    }

    private String[] row(
            String status,
            String date,
            String start,
            String end,
            String externalId,
            String patient,
            String professional) {
        return new String[]{status, date, start, end, externalId, patient, professional};
    }

    private record Context(Clinic clinic, ClinicUnit unit, User admin) {
    }
}
