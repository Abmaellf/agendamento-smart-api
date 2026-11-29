package com.agendamento.smart.controller.dataimport;

import com.agendamento.smart.PostgresIntegrationTestSupport;
import com.agendamento.smart.dtos.clinic.ClinicRegistrationRequest;
import com.agendamento.smart.dtos.clinic.ClinicRegistrationResponse;
import com.agendamento.smart.infra.security.TokenService;
import com.agendamento.smart.model.clinic.Clinic;
import com.agendamento.smart.model.serviceoffering.ServiceOffering;
import com.agendamento.smart.model.unit.ClinicUnit;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.repository.AppointmentRepository;
import com.agendamento.smart.repository.ClinicRepository;
import com.agendamento.smart.repository.PatientRepository;
import com.agendamento.smart.repository.ServiceOfferingRepository;
import com.agendamento.smart.repository.UnitRepository;
import com.agendamento.smart.repository.UserRepository;
import com.agendamento.smart.service.ClinicOnboardingService;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PatientAppointmentImportControllerIntegrationTest extends PostgresIntegrationTestSupport {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ClinicOnboardingService onboardingService;

    @Autowired
    private ClinicRepository clinicRepository;

    @Autowired
    private UnitRepository unitRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ServiceOfferingRepository serviceRepository;

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private TokenService tokenService;

    @Test
    void adminImportsValidWorkbookAndReceivesReviewableSummary() throws Exception {
        Context context = context("success");

        mockMvc.perform(multipart("/api/imports/patients-appointments")
                        .file(workbook())
                        .param("sourceSystem", "zenfisio")
                        .header("Authorization", bearer(context.admin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fileName").value("agenda.xlsx"))
                .andExpect(jsonPath("$.sourceSystem").value("ZENFISIO"))
                .andExpect(jsonPath("$.rowsSeen").value(1))
                .andExpect(jsonPath("$.patients.created").value(1))
                .andExpect(jsonPath("$.appointments.created").value(1))
                .andExpect(jsonPath("$.defaults.serviceCreated").value(true))
                .andExpect(jsonPath("$.defaults.durationMinutes").value(55))
                .andExpect(jsonPath("$.defaults.price").value(0.00))
                .andExpect(jsonPath("$.defaults.capacity").value(10))
                .andExpect(jsonPath("$.errors").isEmpty());

        assertThat(patientRepository.count()).isEqualTo(1);
        assertThat(appointmentRepository.count()).isEqualTo(1);
    }

    @Test
    void rejectsCorruptedWorkbookBeforePersistingAnything() throws Exception {
        Context context = context("invalid");
        MockMultipartFile invalid = new MockMultipartFile(
                "file",
                "agenda.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "not-an-xlsx".getBytes());

        mockMvc.perform(multipart("/api/imports/patients-appointments")
                        .file(invalid)
                        .header("Authorization", bearer(context.admin())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("IMPORT_FILE_INVALID"));

        assertThat(serviceRepository.count()).isZero();
        assertThat(patientRepository.count()).isZero();
        assertThat(appointmentRepository.count()).isZero();
    }

    @Test
    void rejectsMissingFileWithStableImportCode() throws Exception {
        Context context = context("missing-file");

        mockMvc.perform(multipart("/api/imports/patients-appointments")
                        .header("Authorization", bearer(context.admin())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("IMPORT_FILE_INVALID"));
    }

    @Test
    void rejectsAnonymousAndUserRoleWithoutWritingData() throws Exception {
        Context context = context("authorization");

        mockMvc.perform(multipart("/api/imports/patients-appointments").file(workbook()))
                .andExpect(status().isForbidden());
        mockMvc.perform(multipart("/api/imports/patients-appointments")
                        .file(workbook())
                        .header("Authorization", bearer(context.user())))
                .andExpect(status().isForbidden());

        assertThat(serviceRepository.count()).isZero();
        assertThat(patientRepository.count()).isZero();
        assertThat(appointmentRepository.count()).isZero();
    }

    @Test
    void rejectsForeignUnitAndServiceAsTenantResources() throws Exception {
        Context owner = context("owner-http");
        Context foreign = context("foreign-http");
        ServiceOffering foreignService = service(foreign);

        mockMvc.perform(multipart("/api/imports/patients-appointments")
                        .file(workbook())
                        .param("unitId", foreign.unit().getId().toString())
                        .header("Authorization", bearer(owner.admin())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TENANT_RESOURCE_NOT_FOUND"));
        mockMvc.perform(multipart("/api/imports/patients-appointments")
                        .file(workbook())
                        .param("unitId", owner.unit().getId().toString())
                        .param("serviceId", foreignService.getId().toString())
                        .header("Authorization", bearer(owner.admin())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TENANT_RESOURCE_NOT_FOUND"));

        assertThat(patientRepository.count()).isZero();
        assertThat(appointmentRepository.count()).isZero();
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
                userRepository.findById(registration.administrative().userId()).orElseThrow(),
                userRepository.findById(registration.attendant().userId()).orElseThrow());
    }

    private ServiceOffering service(Context context) {
        ServiceOffering service = new ServiceOffering();
        service.setId(UUID.randomUUID());
        service.setClinic(context.clinic());
        service.setName("Serviço estrangeiro");
        service.setDurationMinutes(55);
        service.setPrice(new BigDecimal("100.00"));
        service.setCapacity(10);
        return serviceRepository.saveAndFlush(service);
    }

    private MockMultipartFile workbook() throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Agenda");
            Row header = sheet.createRow(0);
            String[] headers = {"Status", "Data", "Hora Início", "Hora Fim", "ID paciente", "Paciente"};
            for (int index = 0; index < headers.length; index++) {
                header.createCell(index).setCellValue(headers[index]);
            }
            Row row = sheet.createRow(1);
            String[] values = {"Atendido", "18/11/2025", "08:00", "08:55", "P-001", "Paciente Teste"};
            for (int index = 0; index < values.length; index++) {
                row.createCell(index).setCellValue(values[index]);
            }
            workbook.write(output);
            return new MockMultipartFile(
                    "file",
                    "agenda.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    output.toByteArray());
        }
    }

    private String bearer(User user) {
        return "Bearer " + tokenService.generateToken(user);
    }

    private record Context(Clinic clinic, ClinicUnit unit, User admin, User user) {
    }
}
