package com.agendamento.smart.controller.serviceoffering;

import com.agendamento.smart.PostgresIntegrationTestSupport;
import com.agendamento.smart.dtos.clinic.ClinicRegistrationRequest;
import com.agendamento.smart.dtos.clinic.ClinicRegistrationResponse;
import com.agendamento.smart.infra.security.TokenService;
import com.agendamento.smart.model.appointment.Appointment;
import com.agendamento.smart.model.appointment.AppointmentStatus;
import com.agendamento.smart.model.clinic.Clinic;
import com.agendamento.smart.model.packageappointment.PackageAppointmentContract;
import com.agendamento.smart.model.patient.Patient;
import com.agendamento.smart.model.professional.Professional;
import com.agendamento.smart.model.serviceoffering.ServiceOffering;
import com.agendamento.smart.model.servicepackage.PackageWeekDay;
import com.agendamento.smart.model.servicepackage.ServicePackageDefinition;
import com.agendamento.smart.model.unit.ClinicUnit;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.model.user.UserRole;
import com.agendamento.smart.repository.AppointmentRepository;
import com.agendamento.smart.repository.ClinicRepository;
import com.agendamento.smart.repository.PackageAppointmentContractRepository;
import com.agendamento.smart.repository.PatientRepository;
import com.agendamento.smart.repository.ProfessionalRepository;
import com.agendamento.smart.repository.ServiceOfferingRepository;
import com.agendamento.smart.repository.ServicePackageRepository;
import com.agendamento.smart.repository.UnitRepository;
import com.agendamento.smart.repository.UserRepository;
import com.agendamento.smart.service.ClinicOnboardingService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ServiceOfferingControllerIntegrationTest extends PostgresIntegrationTestSupport {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private ClinicOnboardingService onboardingService;
    @Autowired private ClinicRepository clinicRepository;
    @Autowired private UnitRepository unitRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private ServiceOfferingRepository serviceRepository;
    @Autowired private ProfessionalRepository professionalRepository;
    @Autowired private PatientRepository patientRepository;
    @Autowired private AppointmentRepository appointmentRepository;
    @Autowired private ServicePackageRepository packageRepository;
    @Autowired private PackageAppointmentContractRepository contractRepository;
    @Autowired private TokenService tokenService;

    @Test
    void createsFiltersDetailsUpdatesAndDeletesServiceWithinAdminScope() throws Exception {
        Context context = context("crud");

        String createdBody = mockMvc.perform(post("/api/service-offerings")
                        .header("Authorization", bearer(context.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request("Consulta inicial", 30, "125.00", 2))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Consulta inicial"))
                .andExpect(jsonPath("$.durationMinutes").value(30))
                .andExpect(jsonPath("$.price").value("125.00"))
                .andExpect(jsonPath("$.capacity").value(2))
                .andReturn()
                .getResponse()
                .getContentAsString();
        UUID serviceId = UUID.fromString(objectMapper.readTree(createdBody).get("id").asText());

        mockMvc.perform(get("/api/service-offerings")
                        .header("Authorization", bearer(context.admin()))
                        .param("name", "consulta")
                        .param("durationMinutes", "30")
                        .param("capacity", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(serviceId.toString()))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.last").value(true));

        mockMvc.perform(get("/api/service-offerings/{id}", serviceId)
                        .header("Authorization", bearer(context.admin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(serviceId.toString()))
                .andExpect(jsonPath("$.price").value("125.00"));

        mockMvc.perform(patch("/api/service-offerings/{id}", serviceId)
                        .header("Authorization", bearer(context.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request("Consulta revisada", 45, "150.50", 4))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(serviceId.toString()))
                .andExpect(jsonPath("$.name").value("Consulta revisada"))
                .andExpect(jsonPath("$.durationMinutes").value(45))
                .andExpect(jsonPath("$.price").value("150.50"))
                .andExpect(jsonPath("$.capacity").value(4));

        mockMvc.perform(put("/api/services/{id}", serviceId)
                        .header("Authorization", bearer(context.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"durationMinutes\":60,\"price\":\"175.00\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(serviceId.toString()))
                .andExpect(jsonPath("$.durationMinutes").value(60))
                .andExpect(jsonPath("$.price").value("175.00"))
                .andExpect(jsonPath("$.capacity").value(4));

        mockMvc.perform(delete("/api/service-offerings/{id}", serviceId)
                        .header("Authorization", bearer(context.admin())))
                .andExpect(status().isNoContent());

        assertThat(serviceRepository.findById(serviceId)).isEmpty();
    }

    @Test
    void enforcesValidationUniquenessPaginationAndTenantAuthorization() throws Exception {
        Context owner = context("validation-owner");
        Context foreign = context("validation-foreign");
        UUID serviceId = create(owner, "Serviço único", 30, "99.90", 1);

        mockMvc.perform(post("/api/service-offerings")
                        .header("Authorization", bearer(owner.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request("SERVIÇO ÚNICO", 60, "100.00", 2))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SERVICE_OFFERING_NAME_CONFLICT"));

        mockMvc.perform(post("/api/service-offerings")
                        .header("Authorization", bearer(owner.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request("Capacidade inválida", 30, "10.00", 11))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(patch("/api/service-offerings/{id}", serviceId)
                        .header("Authorization", bearer(owner.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request("Preço inválido", 30, "10", 1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        assertThat(serviceRepository.findById(serviceId).orElseThrow().getName())
                .isEqualTo("Serviço único");

        mockMvc.perform(get("/api/service-offerings")
                        .header("Authorization", bearer(owner.admin()))
                        .param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SERVICE_OFFERING_PAGINATION_ERROR"));

        mockMvc.perform(get("/api/service-offerings/{id}", serviceId)
                        .header("Authorization", bearer(foreign.admin())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SERVICE_OFFERING_NOT_FOUND"));

        mockMvc.perform(get("/api/service-offerings")
                        .header("Authorization", bearer(owner.basic())))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/service-offerings/{id}", serviceId)
                        .header("Authorization", bearer(owner.basic())))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsDeletionForProfessionalAppointmentPackageAndContractReferences() throws Exception {
        Context context = context("relations");

        ServiceOffering professionalService = service(context, "Serviço profissional");
        professional(context, professionalService);
        assertInUse(context, professionalService);

        ServiceOffering appointmentService = service(context, "Serviço agendamento");
        Appointment appointment = appointment(context, appointmentService);
        assertThat(appointment.getDurationMinutes()).isEqualTo(30);
        assertInUse(context, appointmentService);

        ServiceOffering packageService = service(context, "Serviço pacote");
        ServicePackageDefinition definition = servicePackage(context, packageService);
        assertThat(definition.getService().getId()).isEqualTo(packageService.getId());
        assertInUse(context, packageService);

        ServiceOffering contractService = service(context, "Serviço contrato");
        ServicePackageDefinition contractPackage = servicePackage(context, contractService);
        PackageAppointmentContract contract = contract(context, contractService, contractPackage);
        assertThat(contract.getService().getId()).isEqualTo(contractService.getId());
        assertInUse(context, contractService);
    }

    @Test
    void updatingServiceDoesNotRewriteHistoricalAppointmentSnapshot() throws Exception {
        Context context = context("snapshot");
        ServiceOffering service = service(context, "Serviço histórico");
        Appointment appointment = appointment(context, service);
        UUID appointmentId = appointment.getId();

        mockMvc.perform(patch("/api/service-offerings/{id}", service.getId())
                        .header("Authorization", bearer(context.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request("Serviço histórico atualizado", 60, "200.00", 8))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durationMinutes").value(60))
                .andExpect(jsonPath("$.price").value("200.00"));

        Appointment persisted = appointmentRepository.findById(appointmentId).orElseThrow();
        assertThat(persisted.getDurationMinutes()).isEqualTo(30);
        assertThat(persisted.getPrice()).isEqualByComparingTo("125.00");
    }

    private UUID create(Context context, String name, int duration, String price, int capacity) throws Exception {
        String response = mockMvc.perform(post("/api/service-offerings")
                        .header("Authorization", bearer(context.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(request(name, duration, price, capacity))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(objectMapper.readTree(response).get("id").asText());
    }

    private void assertInUse(Context context, ServiceOffering service) throws Exception {
        mockMvc.perform(delete("/api/service-offerings/{id}", service.getId())
                        .header("Authorization", bearer(context.admin())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SERVICE_IN_USE"));
        assertThat(serviceRepository.findById(service.getId())).isPresent();
    }

    private Map<String, Object> request(String name, int duration, String price, int capacity) {
        return Map.of(
                "name", name,
                "durationMinutes", duration,
                "price", price,
                "capacity", capacity);
    }

    private ServiceOffering service(Context context, String name) {
        ServiceOffering service = new ServiceOffering();
        service.setId(UUID.randomUUID());
        service.setClinic(context.clinic());
        service.setName(name);
        service.setDurationMinutes(30);
        service.setPrice(new BigDecimal("125.00"));
        service.setCapacity(5);
        return serviceRepository.saveAndFlush(service);
    }

    private Professional professional(Context context, ServiceOffering service) {
        Professional professional = new Professional();
        professional.setId(UUID.randomUUID());
        professional.setClinic(context.clinic());
        professional.setName("Profissional " + service.getName());
        professional.setAvailableWeekDaysValue("1,2,3,4,5,6,7");
        professional.setUnit(context.unit());
        professional.setServices(new LinkedHashSet<>(Set.of(service)));
        return professionalRepository.saveAndFlush(professional);
    }

    private Patient patient(Context context) {
        Patient patient = new Patient();
        patient.setName("Paciente " + UUID.randomUUID());
        patient.setClinic(context.clinic());
        patient.setUnits(new LinkedHashSet<>(Set.of(context.unit())));
        return patientRepository.saveAndFlush(patient);
    }

    private Appointment appointment(Context context, ServiceOffering service) {
        Appointment appointment = new Appointment();
        appointment.setClinic(context.clinic());
        appointment.setUnit(context.unit());
        appointment.setPatient(patient(context));
        appointment.setService(service);
        appointment.setCreatedBy(context.admin());
        appointment.setStartsAt(Instant.now().plusSeconds(86_400));
        appointment.setTimeZone("America/Cuiaba");
        appointment.setDurationMinutes(service.getDurationMinutes());
        appointment.setPrice(service.getPrice());
        appointment.setPathology(List.of());
        appointment.setAppointmentDate(LocalDateTime.now());
        appointment.setHours(LocalTime.now());
        appointment.setStatus(AppointmentStatus.AGENDADO);
        appointment.setCreatedAt(Instant.now());
        appointment.setUpdatedAt(Instant.now());
        return appointmentRepository.saveAndFlush(appointment);
    }

    private ServicePackageDefinition servicePackage(Context context, ServiceOffering service) {
        ServicePackageDefinition definition = new ServicePackageDefinition();
        definition.setClinic(context.clinic());
        definition.setTenantId(context.clinic().getId());
        definition.setUnit(context.unit());
        definition.setService(service);
        definition.setCreatedBy(context.admin());
        definition.setName("Pacote " + service.getName());
        definition.setTotalSessions(4);
        definition.setTotalPrice(new BigDecimal("400.00"));
        definition.setActive(true);
        definition.setWeekDays(new LinkedHashSet<>(Set.of(PackageWeekDay.MONDAY)));
        return packageRepository.saveAndFlush(definition);
    }

    private PackageAppointmentContract contract(
            Context context,
            ServiceOffering service,
            ServicePackageDefinition definition) {
        PackageAppointmentContract contract = new PackageAppointmentContract();
        contract.setClinic(context.clinic());
        contract.setPackageDefinition(definition);
        contract.setPatient(patient(context));
        contract.setUnit(context.unit());
        contract.setService(service);
        contract.setCreatedBy(context.admin());
        contract.setTotalSessions(4);
        contract.setTotalPrice(new BigDecimal("400.00"));
        contract.setRequestedStartDate(LocalDate.now());
        contract.setAppointmentTime(LocalTime.of(10, 0));
        contract.setEffectiveFirstDate(LocalDate.now());
        contract.setEffectiveLastDate(LocalDate.now().plusDays(30));
        contract.setIdempotencyKey("contract-" + UUID.randomUUID());
        contract.setEffectiveWeekDays(new LinkedHashSet<>(Set.of(PackageWeekDay.MONDAY)));
        contract.setCreatedAt(Instant.now());
        return contractRepository.saveAndFlush(contract);
    }

    private Context context(String suffix) {
        ClinicRegistrationResponse registration = onboardingService.register(new ClinicRegistrationRequest(
                new ClinicRegistrationRequest.ClinicData("Clínica serviços " + suffix),
                new ClinicRegistrationRequest.MatrixUnitData("Matriz serviços " + suffix, "America/Cuiaba"),
                new ClinicRegistrationRequest.InitialProfessionalData(
                        "Atendente serviços " + suffix,
                        "attendant-service-offering-" + suffix + "@example.test",
                        "Attendant@123"),
                new ClinicRegistrationRequest.InitialProfessionalData(
                        "Administrativo serviços " + suffix,
                        "admin-service-offering-" + suffix + "@example.test",
                        "Administrative@123")));
        Clinic clinic = clinicRepository.findById(registration.clinicId()).orElseThrow();
        ClinicUnit unit = unitRepository.findById(registration.unitId()).orElseThrow();
        User admin = userRepository.findById(registration.administrative().userId()).orElseThrow();
        User basic = User.builder()
                .login("basic-service-offering-" + suffix + "@example.test")
                .password("not-used-by-token-test")
                .role(UserRole.USER)
                .clinic(clinic)
                .clinicUnit(unit)
                .build();
        basic = userRepository.saveAndFlush(basic);
        return new Context(clinic, unit, admin, basic);
    }

    private String bearer(User user) {
        return "Bearer " + tokenService.generateToken(user);
    }

    private record Context(Clinic clinic, ClinicUnit unit, User admin, User basic) {
    }
}
