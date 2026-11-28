package com.agendamento.smart.controller.patient;

import com.agendamento.smart.PostgresIntegrationTestSupport;
import com.agendamento.smart.dtos.clinic.ClinicRegistrationRequest;
import com.agendamento.smart.dtos.clinic.ClinicRegistrationResponse;
import com.agendamento.smart.dtos.patient.PatientStatusRequestDTO;
import com.agendamento.smart.dtos.patient.PatientUpdateDTO;
import com.agendamento.smart.infra.security.TokenService;
import com.agendamento.smart.model.clinic.Clinic;
import com.agendamento.smart.model.patient.Patient;
import com.agendamento.smart.model.unit.ClinicUnit;
import com.agendamento.smart.model.unit.StatusUnit;
import com.agendamento.smart.model.unit.TypeUnit;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.model.user.UserRole;
import com.agendamento.smart.repository.PatientRepository;
import com.agendamento.smart.repository.UnitRepository;
import com.agendamento.smart.repository.UserRepository;
import com.agendamento.smart.service.ClinicOnboardingService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PatientCrudControllerIntegrationTest extends PostgresIntegrationTestSupport {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ClinicOnboardingService onboardingService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UnitRepository unitRepository;

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private TokenService tokenService;

    @Test
    void readsPatientDetailWithinClinicAndAssociatedUnit() throws Exception {
        Context context = clinic("detail-scope");
        ClinicUnit matrix = matrix(context);
        ClinicUnit branch = branch(context, "Filial detalhe");
        Patient matrixPatient = patient(context, matrix, "PACIENTE MATRIZ DETALHE");
        Patient branchPatient = patient(context, branch, "PACIENTE FILIAL DETALHE");
        User basic = basic(context, branch, "detail");

        mockMvc.perform(get("/patient/{id}", matrixPatient.getId())
                        .header("Authorization", bearer(context.admin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(matrixPatient.getId().toString()))
                .andExpect(jsonPath("$.status").value("ATIVO"))
                .andExpect(jsonPath("$.unitIds", hasSize(1)));

        mockMvc.perform(get("/patient/{id}", branchPatient.getId())
                        .header("Authorization", bearer(basic)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(branchPatient.getId().toString()));

        mockMvc.perform(get("/patient/{id}", matrixPatient.getId())
                        .header("Authorization", bearer(basic)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TENANT_RESOURCE_NOT_FOUND"));

        Context foreign = clinic("detail-foreign");
        mockMvc.perform(get("/patient/{id}", matrixPatient.getId())
                        .header("Authorization", bearer(foreign.admin())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TENANT_RESOURCE_NOT_FOUND"));

        mockMvc.perform(get("/patient/{id}", matrixPatient.getId()))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminEditsPatientAndPreservesIdentityFields() throws Exception {
        Context context = clinic("edit");
        ClinicUnit matrix = matrix(context);
        ClinicUnit branch = branch(context, "Filial edição");
        Patient patient = patient(context, matrix, "PACIENTE ORIGINAL");
        UUID patientId = patient.getId();
        Long code = patient.getCode();
        var createdAt = patient.getCreatedAt();

        mockMvc.perform(patch("/patient/{id}", patientId)
                        .header("Authorization", bearer(context.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(
                                new PatientUpdateDTO(
                                        "Paciente Editado",
                                        List.of(branch.getId())))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(patientId.toString()))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.name").value("PACIENTE EDITADO"))
                .andExpect(jsonPath("$.unitIds[0]").value(branch.getId().toString()))
                .andExpect(jsonPath("$.status").value("ATIVO"));

        Patient persisted = patientRepository.findByIdWithUnits(patientId).orElseThrow();
        assertThat(persisted.getCode()).isEqualTo(code);
        assertThat(persisted.getCreatedAt()).isEqualTo(createdAt);
        assertThat(persisted.getUnits()).extracting(ClinicUnit::getId)
                .containsExactly(branch.getId());
    }

    @Test
    void rejectsInvalidDuplicateForeignAndBasicPatientEdits() throws Exception {
        Context context = clinic("edit-validation");
        ClinicUnit matrix = matrix(context);
        ClinicUnit branch = branch(context, "Filial validação");
        Patient target = patient(context, matrix, "PACIENTE ALVO");
        Patient duplicate = patient(context, matrix, "PACIENTE EXISTENTE");
        User basic = basic(context, matrix, "edit");
        Context foreign = clinic("edit-validation-foreign");

        mockMvc.perform(patch("/patient/{id}", target.getId())
                        .header("Authorization", bearer(context.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(
                                new PatientUpdateDTO(
                                        "Paciente Existente",
                                        List.of(matrix.getId())))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PATIENT_ALREADY_EXISTS"));

        mockMvc.perform(patch("/patient/{id}", target.getId())
                        .header("Authorization", bearer(context.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(
                                new PatientUpdateDTO(
                                        "Tentativa Estrangeira",
                                        List.of(foreign.registration().unitId())))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TENANT_RESOURCE_NOT_FOUND"));

        mockMvc.perform(patch("/patient/{id}", target.getId())
                        .header("Authorization", bearer(basic))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(
                                new PatientUpdateDTO(
                                        "Tentativa Basic",
                                        List.of(matrix.getId())))))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/patient/{id}", target.getId())
                        .header("Authorization", bearer(context.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(
                                new PatientUpdateDTO("", List.of(branch.getId())))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        Patient unchanged = patientRepository.findByIdWithUnits(target.getId()).orElseThrow();
        assertThat(unchanged.getName()).isEqualTo("PACIENTE ALVO");
        assertThat(unchanged.getUnits()).extracting(ClinicUnit::getId)
                .containsExactly(matrix.getId());
        assertThat(duplicate.getId()).isNotEqualTo(target.getId());
    }

    @Test
    void activatesAndInactivatesWithoutPhysicalDelete() throws Exception {
        Context context = clinic("status");
        ClinicUnit matrix = matrix(context);
        Patient patient = patient(context, matrix, "PACIENTE STATUS");
        User basic = basic(context, matrix, "status");
        Context foreign = clinic("status-foreign");

        mockMvc.perform(patch("/patient/{id}/status", patient.getId())
                        .header("Authorization", bearer(context.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(
                                new PatientStatusRequestDTO(false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INATIVO"));

        mockMvc.perform(get("/patient/{id}", patient.getId())
                        .header("Authorization", bearer(context.admin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INATIVO"));

        mockMvc.perform(get("/patient/list")
                        .header("Authorization", bearer(context.admin()))
                        .param("status", "INATIVO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(patient.getId().toString()));

        mockMvc.perform(patch("/patient/{id}/status", patient.getId())
                        .header("Authorization", bearer(basic))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(
                                new PatientStatusRequestDTO(true))))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/patient/{id}/status", patient.getId())
                        .header("Authorization", bearer(foreign.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(
                                new PatientStatusRequestDTO(true))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TENANT_RESOURCE_NOT_FOUND"));

        mockMvc.perform(patch("/patient/{id}/status", patient.getId())
                        .header("Authorization", bearer(context.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsBytes(
                                new PatientStatusRequestDTO(true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ATIVO"));

        mockMvc.perform(delete("/patient/{id}", patient.getId())
                        .header("Authorization", bearer(context.admin())))
                .andExpect(status().isMethodNotAllowed());

        assertThat(patientRepository.findById(patient.getId())).isPresent();
    }

    private Context clinic(String suffix) {
        ClinicRegistrationResponse registration = onboardingService.register(
                new ClinicRegistrationRequest(
                        new ClinicRegistrationRequest.ClinicData(
                                "Clínica " + suffix),
                        new ClinicRegistrationRequest.MatrixUnitData(
                                "Matriz " + suffix,
                                "America/Cuiaba"),
                        new ClinicRegistrationRequest.InitialProfessionalData(
                                "Atendente " + suffix,
                                "attendant-crud-" + suffix + "@example.test",
                                "Attendant@123"),
                        new ClinicRegistrationRequest.InitialProfessionalData(
                                "Administrativo " + suffix,
                                "admin-crud-" + suffix + "@example.test",
                                "Administrative@123")));
        User admin = userRepository
                .findById(registration.administrative().userId())
                .orElseThrow();
        return new Context(registration, admin);
    }

    private ClinicUnit matrix(Context context) {
        return unitRepository.findById(context.registration().unitId()).orElseThrow();
    }

    private ClinicUnit branch(Context context, String name) {
        ClinicUnit unit = new ClinicUnit();
        unit.setId(UUID.randomUUID());
        unit.setClinic(context.admin().getClinic());
        unit.setTenantId(context.registration().clinicId());
        unit.setName(name);
        unit.setTimeZone("America/Cuiaba");
        unit.setStatus(StatusUnit.ATIVO);
        unit.setType(TypeUnit.FILIAL);
        return unitRepository.saveAndFlush(unit);
    }

    private User basic(Context context, ClinicUnit unit, String suffix) {
        User user = User.builder()
                .login("basic-crud-" + suffix + "@example.test")
                .password("not-used-by-token-test")
                .role(UserRole.USER)
                .clinic(context.admin().getClinic())
                .clinicUnit(unit)
                .build();
        return userRepository.saveAndFlush(user);
    }

    private Patient patient(Context context, ClinicUnit unit, String name) {
        Patient patient = new Patient();
        patient.setName(name);
        patient.setClinic(context.admin().getClinic());
        patient.setUnits(new LinkedHashSet<>(List.of(unit)));
        return patientRepository.saveAndFlush(patient);
    }

    private String bearer(User user) {
        return "Bearer " + tokenService.generateToken(user);
    }

    private record Context(
            ClinicRegistrationResponse registration,
            User admin) {
    }
}
