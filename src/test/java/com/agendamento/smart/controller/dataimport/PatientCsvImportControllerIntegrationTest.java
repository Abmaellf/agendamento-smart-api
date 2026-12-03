package com.agendamento.smart.controller.dataimport;

import com.agendamento.smart.PostgresIntegrationTestSupport;
import com.agendamento.smart.dtos.clinic.ClinicRegistrationRequest;
import com.agendamento.smart.infra.security.TokenService;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.repository.PatientRepository;
import com.agendamento.smart.repository.UserRepository;
import com.agendamento.smart.service.ClinicOnboardingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PatientCsvImportControllerIntegrationTest extends PostgresIntegrationTestSupport {
    @Autowired MockMvc mvc;
    @Autowired ClinicOnboardingService onboarding;
    @Autowired UserRepository users;
    @Autowired PatientRepository patients;
    @Autowired TokenService tokens;

    @Test
    void acceptsAdminAndRejectsBasicAndInvalidFiles() throws Exception {
        var registration = onboarding.register(new ClinicRegistrationRequest(
                new ClinicRegistrationRequest.ClinicData("Clínica CSV HTTP"),
                new ClinicRegistrationRequest.MatrixUnitData("Matriz CSV HTTP", "America/Cuiaba"),
                new ClinicRegistrationRequest.InitialProfessionalData("Atendente CSV HTTP", "csv-http-attendant@example.test", "Attendant@123"),
                new ClinicRegistrationRequest.InitialProfessionalData("Admin CSV HTTP", "csv-http-admin@example.test", "Administrative@123")));
        User admin = users.findById(registration.administrative().userId()).orElseThrow();
        User basic = users.findById(registration.attendant().userId()).orElseThrow();
        String unit = registration.unitId().toString();
        mvc.perform(multipart("/api/imports/patients").file(file()).param("unitId", unit)
                .header("Authorization", bearer(basic))).andExpect(status().isForbidden());
        mvc.perform(multipart("/api/imports/patients").file(new MockMultipartFile("file", "bad.csv", "text/csv", "bad".getBytes()))
                .param("unitId", unit).header("Authorization", bearer(admin)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("IMPORT_FILE_INVALID"));
        assertThat(patients.count()).isZero();
        mvc.perform(multipart("/api/imports/patients").file(file()).param("unitId", unit)
                .header("Authorization", bearer(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.patients.created").value(1));
        assertThat(patients.count()).isEqualTo(1);
    }

    private MockMultipartFile file() {
        return new MockMultipartFile("file", "patients.csv", "text/csv",
                "Código;Nome;Data de cadastro\n1;Paciente Sintético;20/04/2026 20:31:16\n".getBytes(StandardCharsets.UTF_8));
    }

    private String bearer(User user) { return "Bearer " + tokens.generateToken(user); }
}
