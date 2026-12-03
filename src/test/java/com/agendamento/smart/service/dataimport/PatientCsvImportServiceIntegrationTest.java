package com.agendamento.smart.service.dataimport;

import com.agendamento.smart.PostgresIntegrationTestSupport;
import com.agendamento.smart.controller.exception.DomainException;
import com.agendamento.smart.dtos.clinic.ClinicRegistrationRequest;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.repository.PatientImportReferenceRepository;
import com.agendamento.smart.repository.PatientRepository;
import com.agendamento.smart.repository.UserRepository;
import com.agendamento.smart.service.ClinicOnboardingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PatientCsvImportServiceIntegrationTest extends PostgresIntegrationTestSupport {
    @Autowired PatientCsvImportService service;
    @Autowired ClinicOnboardingService onboarding;
    @Autowired UserRepository users;
    @Autowired PatientRepository patients;
    @Autowired PatientImportReferenceRepository references;

    @Test
    void keepsHomonymsAndReusesCodesOnSecondUpload() {
        var registration = onboarding.register(new ClinicRegistrationRequest(
                new ClinicRegistrationRequest.ClinicData("Clínica CSV"),
                new ClinicRegistrationRequest.MatrixUnitData("Matriz CSV", "America/Cuiaba"),
                new ClinicRegistrationRequest.InitialProfessionalData("Atendente CSV", "csv-attendant@example.test", "Attendant@123"),
                new ClinicRegistrationRequest.InitialProfessionalData("Admin CSV", "csv-admin@example.test", "Administrative@123")));
        User admin = users.findById(registration.administrative().userId()).orElseThrow();
        UUID unitId = registration.unitId();
        var file = file("Código;Nome;Data de cadastro\n"
                + "1;Mesmo Nome;20/04/2026 20:31:16\n"
                + "2;Mesmo Nome;21/04/2026 20:31:16\n"
                + "3;Sem Data;inválida\n");

        var first = service.importData(file, unitId, admin);
        var second = service.importData(file, unitId, admin);

        assertThat(first.patients().created()).isEqualTo(2);
        assertThat(first.skipped()).isEqualTo(1);
        assertThat(first.errors()).singleElement().extracting("row", "code")
                .containsExactly(4, "IMPORT_DATE_INVALID");
        assertThat(second.patients().reused()).isEqualTo(2);
        assertThat(patients.count()).isEqualTo(2);
        assertThat(references.count()).isEqualTo(2);
        assertThatThrownBy(() -> service.importData(file, UUID.randomUUID(), admin))
                .isInstanceOf(DomainException.class).extracting("code")
                .isEqualTo("TENANT_RESOURCE_NOT_FOUND");
    }

    private MockMultipartFile file(String csv) {
        return new MockMultipartFile("file", "patients.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
    }
}
