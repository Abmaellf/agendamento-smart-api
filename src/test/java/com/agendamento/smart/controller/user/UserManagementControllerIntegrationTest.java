package com.agendamento.smart.controller.user;

import com.agendamento.smart.PostgresIntegrationTestSupport;
import com.agendamento.smart.controller.exception.DomainException;
import com.agendamento.smart.dtos.clinic.ClinicRegistrationRequest;
import com.agendamento.smart.dtos.clinic.ClinicRegistrationResponse;
import com.agendamento.smart.dtos.user.CreateManagedUserRequest;
import com.agendamento.smart.infra.security.TokenService;
import com.agendamento.smart.model.clinic.Clinic;
import com.agendamento.smart.model.unit.ClinicUnit;
import com.agendamento.smart.model.unit.StatusUnit;
import com.agendamento.smart.model.unit.TypeUnit;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.model.user.UserRole;
import com.agendamento.smart.repository.UnitRepository;
import com.agendamento.smart.repository.UserRepository;
import com.agendamento.smart.service.ClinicOnboardingService;
import com.agendamento.smart.service.UserManagementService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserManagementControllerIntegrationTest extends PostgresIntegrationTestSupport {
    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired ClinicOnboardingService onboardingService;
    @Autowired UserManagementService managementService;
    @Autowired UserRepository userRepository;
    @Autowired UnitRepository unitRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired TokenService tokenService;

    @Test
    void listsOnlyOwnBasicUsersAndEnforcesQuotaInBothCreationRoutes() throws Exception {
        Context first = clinic("first");
        Context second = clinic("second");
        mockMvc.perform(get("/api/users").header("Authorization", bearer(first.admin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeCount").value(1))
                .andExpect(jsonPath("$.maxActiveUsers").value(2))
                .andExpect(jsonPath("$.users.length()").value(1))
                .andExpect(jsonPath("$.users[0].role").value("USER"))
                .andExpect(jsonPath("$.users[0].active").value(true))
                .andExpect(jsonPath("$.users[0].password").doesNotExist());

        mockMvc.perform(get("/api/users").header("Authorization", bearer(first.attendant())))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/users")
                        .header("Authorization", bearer(first.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody("extra@example.test", first.registration().unitId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.login").value("extra@example.test"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.password").doesNotExist());

        mockMvc.perform(post("/api/users")
                        .header("Authorization", bearer(first.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody("third@example.test", first.registration().unitId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USER_LIMIT_REACHED"));

        mockMvc.perform(post("/user/register/{clinicId}", first.registration().clinicId())
                        .header("Authorization", bearer(first.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"login":"legacy-third@example.test","password":"Password@123",
                                 "role":"USER","isProfessional":false,"unitId":"%s"}
                                """.formatted(first.registration().unitId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USER_LIMIT_REACHED"));

        mockMvc.perform(get("/api/users").header("Authorization", bearer(first.admin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeCount").value(2))
                .andExpect(jsonPath("$.users.length()").value(2));
        mockMvc.perform(get("/api/users").header("Authorization", bearer(second.admin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeCount").value(1))
                .andExpect(jsonPath("$.users.length()").value(1));

        mockMvc.perform(post("/api/users")
                        .header("Authorization", bearer(first.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody("foreign-unit@example.test", second.registration().unitId())))
                .andExpect(status().isNotFound());
    }

    @Test
    void editsStatusAndRejectsCrossClinicAndProfessionalUnitMove() throws Exception {
        Context first = clinic("edit-first");
        Context second = clinic("edit-second");
        ClinicUnit branch = branch(first, "Filial");
        UUID id = create(first, "editable@example.test");
        User before = userRepository.findById(id).orElseThrow();
        String oldPasswordHash = before.getPassword();

        mockMvc.perform(patch("/api/users/{id}", id)
                        .header("Authorization", bearer(first.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"login":"Edited@Example.Test","unitId":"%s"}
                                """.formatted(branch.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value("edited@example.test"))
                .andExpect(jsonPath("$.unitId").value(branch.getId().toString()));
        assertThat(userRepository.findById(id).orElseThrow().getPassword()).isEqualTo(oldPasswordHash);

        mockMvc.perform(patch("/api/users/{id}", id)
                        .header("Authorization", bearer(first.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"login":"edited@example.test","unitId":"%s","password":"Changed@123"}
                                """.formatted(branch.getId())))
                .andExpect(status().isOk());
        assertThat(passwordEncoder.matches("Changed@123", userRepository.findById(id).orElseThrow().getPassword())).isTrue();

        mockMvc.perform(patch("/api/users/{id}", first.attendant().getId())
                        .header("Authorization", bearer(first.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"login":"attendant-edit-first@example.test","unitId":"%s"}
                                """.formatted(branch.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USER_UNIT_CHANGE_CONFLICT"));
        assertThat(userRepository.findById(first.attendant().getId()).orElseThrow()
                .getClinicUnit().getId()).isEqualTo(first.registration().unitId());

        mockMvc.perform(patch("/api/users/{id}/status", id)
                        .header("Authorization", bearer(second.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{" + "\"active\":false}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/users/{id}/status", first.admin().getId())
                        .header("Authorization", bearer(first.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{" + "\"active\":false}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/users/{id}/status", id)
                        .header("Authorization", bearer(first.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{" + "\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(get("/api/users").header("Authorization", bearer(first.admin())))
                .andExpect(jsonPath("$.activeCount").value(1));
        mockMvc.perform(patch("/api/users/{id}/status", id)
                        .header("Authorization", bearer(first.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{" + "\"active\":false}"))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/users/{id}/status", id)
                        .header("Authorization", bearer(first.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{" + "\"active\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
        mockMvc.perform(get("/api/users").header("Authorization", bearer(first.admin())))
                .andExpect(jsonPath("$.activeCount").value(2));
    }

    @Test
    void disablingUserRejectsOldTokenRefreshAndLogin() throws Exception {
        Context context = clinic("sessions");
        UUID id = create(context, "session-user@example.test");
        var login = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"login":"session-user@example.test","password":"Password@123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        Cookie jwt = login.getResponse().getCookie("jwt");
        Cookie refresh = login.getResponse().getCookie("refresh_token");
        assertThat(jwt).isNotNull();
        assertThat(refresh).isNotNull();

        mockMvc.perform(patch("/api/users/{id}/status", id)
                        .header("Authorization", bearer(context.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{" + "\"active\":false}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/auth/me").cookie(jwt)).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/auth/refresh").cookie(refresh)).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"login":"session-user@example.test","password":"Password@123"}
                                """))
                .andExpect(status().is4xxClientError());

        mockMvc.perform(patch("/api/users/{id}/status", id)
                        .header("Authorization", bearer(context.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{" + "\"active\":true}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"login":"session-user@example.test","password":"Password@123"}
                                """))
                .andExpect(status().isOk());
        mockMvc.perform(post("/auth/refresh").cookie(refresh)).andExpect(status().isUnauthorized());
    }

    @Test
    void concurrentCreationsCannotConsumeTheSameLastSlot() throws Exception {
        Context context = clinic("concurrent");
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            List<Callable<String>> attempts = List.of(
                    () -> concurrentCreate(context, "concurrent-a@example.test", start),
                    () -> concurrentCreate(context, "concurrent-b@example.test", start));
            List<Future<String>> results = attempts.stream().map(executor::submit).toList();
            start.countDown();
            List<String> outcomes = results.stream().map(future -> {
                try {
                    return future.get();
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
            }).toList();
            assertThat(outcomes).containsExactlyInAnyOrder("CREATED", "USER_LIMIT_REACHED");
        }
        assertThat(userRepository.countByClinicIdAndRoleAndActiveTrue(
                context.registration().clinicId(), UserRole.USER)).isEqualTo(2);
    }

    private String concurrentCreate(Context context, String login, CountDownLatch start) throws InterruptedException {
        start.await();
        try {
            managementService.create(context.admin(),
                    new CreateManagedUserRequest(login, "Password@123", context.registration().unitId()));
            return "CREATED";
        } catch (DomainException exception) {
            return exception.getCode();
        }
    }

    private UUID create(Context context, String login) throws Exception {
        var result = mockMvc.perform(post("/api/users")
                        .header("Authorization", bearer(context.admin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody(login, context.registration().unitId())))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsByteArray())
                .get("id").asText());
    }

    private byte[] createBody(String login, UUID unitId) throws Exception {
        return objectMapper.writeValueAsBytes(new CreateManagedUserRequest(login, "Password@123", unitId));
    }

    private ClinicUnit branch(Context context, String name) {
        Clinic clinic = context.admin().getClinic();
        ClinicUnit branch = new ClinicUnit();
        branch.setId(UUID.randomUUID());
        branch.setClinic(clinic);
        branch.setTenantId(clinic.getId());
        branch.setName(name);
        branch.setTimeZone("America/Cuiaba");
        branch.setType(TypeUnit.FILIAL);
        branch.setStatus(StatusUnit.ATIVO);
        return unitRepository.saveAndFlush(branch);
    }

    private Context clinic(String suffix) {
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
        User admin = userRepository.findById(registration.administrative().userId()).orElseThrow();
        User attendant = userRepository.findById(registration.attendant().userId()).orElseThrow();
        return new Context(registration, admin, attendant);
    }

    private String bearer(User user) {
        return "Bearer " + tokenService.generateToken(user);
    }

    private record Context(ClinicRegistrationResponse registration, User admin, User attendant) {
    }
}
