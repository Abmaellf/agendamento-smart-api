package com.agendamento.smart.controller.platform;

import com.agendamento.smart.PostgresIntegrationTestSupport;
import com.agendamento.smart.dtos.clinic.ClinicRegistrationRequest;
import com.agendamento.smart.dtos.clinic.ClinicRegistrationResponse;
import com.agendamento.smart.infra.security.TokenService;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.model.user.UserRole;
import com.agendamento.smart.repository.UserRepository;
import com.agendamento.smart.service.ClinicOnboardingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PlatformClinicSettingsControllerIntegrationTest extends PostgresIntegrationTestSupport {
    @Autowired MockMvc mockMvc;
    @Autowired ClinicOnboardingService onboardingService;
    @Autowired UserRepository userRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired TokenService tokenService;

    @Test
    void globalAdminCanLoginListUpdateAndReadEffectiveQuotaWhileTenantIsDenied() throws Exception {
        ClinicRegistrationResponse registration = onboardingService.register(
                new ClinicRegistrationRequest(
                        new ClinicRegistrationRequest.ClinicData("Clínica global"),
                        new ClinicRegistrationRequest.MatrixUnitData("Matriz global", "America/Cuiaba"),
                        new ClinicRegistrationRequest.InitialProfessionalData("Atendente", "attendant-global@example.test", "Attendant@123"),
                        new ClinicRegistrationRequest.InitialProfessionalData("Administrativo", "admin-global@example.test", "Administrative@123")));
        User tenantAdmin = userRepository.findById(registration.administrative().userId()).orElseThrow();
        User global = userRepository.saveAndFlush(User.builder()
                .login("platform-admin@example.test")
                .password(passwordEncoder.encode("Platform@123"))
                .role(UserRole.SUPER_ADMIN_GLOBAL)
                .active(true)
                .build());

        mockMvc.perform(post("/auth/platform/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"platform-admin@example.test\",\"password\":\"Platform@123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("SUPER_ADMIN_GLOBAL"))
                .andExpect(jsonPath("$.user.clinicId").doesNotExist());

        mockMvc.perform(get("/api/platform/clinics")
                        .header("Authorization", bearer(global)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Clínica global"))
                .andExpect(jsonPath("$[0].activeCount").value(1))
                .andExpect(jsonPath("$[0].maxActiveUsers").value(2));

        mockMvc.perform(patch("/api/platform/clinics/{id}/settings", registration.clinicId())
                        .header("Authorization", bearer(global))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxActiveUsers\":5}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/platform/clinics/{id}/settings", registration.clinicId())
                        .header("Authorization", bearer(global))
                        .header("Origin", "http://localhost:3000")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxActiveUsers\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxActiveUsers").value(5));

        mockMvc.perform(get("/api/users")
                        .header("Authorization", bearer(tenantAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxActiveUsers").value(5));

        mockMvc.perform(get("/api/platform/clinics")
                        .header("Authorization", bearer(tenantAdmin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/appointments")
                        .header("Authorization", bearer(global)))
                .andExpect(status().isForbidden());
    }

    private String bearer(User user) {
        return "Bearer " + tokenService.generateToken(user);
    }
}
