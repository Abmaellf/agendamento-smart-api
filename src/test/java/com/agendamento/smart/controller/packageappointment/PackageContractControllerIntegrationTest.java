package com.agendamento.smart.controller.packageappointment;

import com.agendamento.smart.PostgresIntegrationTestSupport;
import com.agendamento.smart.dtos.clinic.ClinicRegistrationRequest;
import com.agendamento.smart.infra.security.TokenService;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.repository.UserRepository;
import com.agendamento.smart.service.ClinicOnboardingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PackageContractControllerIntegrationTest extends PostgresIntegrationTestSupport {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate sql;
    @Autowired ClinicOnboardingService onboarding;
    @Autowired UserRepository users;
    @Autowired TokenService tokens;

    @Test
    void listAndDetailUseSnapshotCurrentStatusAndClinicScope() throws Exception {
        var owner = context();
        var outsider = context();
        UUID anotherPatientId = UUID.randomUUID();
        long anotherCode = Math.abs(anotherPatientId.getMostSignificantBits() % 1_000_000_000L) + 1;
        sql.update("INSERT INTO PATIENT (id, code, name, clinic_id) VALUES (?, ?, ?, ?)",
                anotherPatientId, anotherCode, "Outro paciente", owner.clinicId);
        sql.update("INSERT INTO PATIENT_UNIT (patient_id, unit_id) VALUES (?, ?)", anotherPatientId, owner.unitId);
        var anotherPatient = new Context(owner.clinicId, owner.unitId, anotherPatientId, owner.serviceId,
                owner.packageId, owner.admin, owner.attendant);
        UUID anotherContract = contract(anotherPatient, "Pacote de outro paciente", Instant.parse("2026-12-27T12:00:00Z"));
        UUID old = contract(owner, "Pacote antigo", Instant.parse("2026-12-20T12:00:00Z"));
        UUID recent = contract(owner, "Pacote contratado", Instant.parse("2026-12-27T12:00:00Z"));
        UUID tied = contract(owner, "Pacote no mesmo instante", Instant.parse("2026-12-27T12:00:00Z"));
        UUID expectedFirst = sql.queryForObject("SELECT id FROM PACKAGE_CONTRACT WHERE patient_id = ? ORDER BY created_at DESC, id DESC LIMIT 1", UUID.class, owner.patientId);
        UUID expectedSecond = sql.queryForObject("SELECT id FROM PACKAGE_CONTRACT WHERE patient_id = ? ORDER BY created_at DESC, id DESC LIMIT 1 OFFSET 1", UUID.class, owner.patientId);
        if (!expectedFirst.equals(recent) && !expectedFirst.equals(tied)) throw new AssertionError("Desempate inválido");
        appointment(owner, recent, 1, "2026-12-28T12:00:00Z", "AGENDADO");
        appointment(owner, recent, 2, "2026-12-29T12:00:00Z", "CANCELADO");
        sql.update("UPDATE APPOINTMENT SET starts_at = ?, status = ? WHERE package_contract_id = ? AND idempotency_key = ?",
                Timestamp.from(Instant.parse("2026-12-30T12:00:00Z")), "FINALIZADO", recent, "pkg:" + recent + ":1");
        sql.update("UPDATE SERVICE_PACKAGE SET name = ?, description = ?, active = false WHERE id = ?",
                "Pacote renomeado", "Descrição nova", owner.packageId);

        mvc.perform(get("/api/package-contracts").header("Authorization", bearer(owner.admin))
                        .param("patientId", owner.patientId.toString()).param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(expectedFirst.toString()))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.last").value(false));
        mvc.perform(get("/api/package-contracts").header("Authorization", bearer(owner.admin))
                        .param("patientId", owner.patientId.toString()).param("page", "1").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(expectedSecond.toString()))
                .andExpect(jsonPath("$.content[0].description").value(
                        expectedSecond.equals(recent) ? "Pacote contratado" : "Pacote no mesmo instante"));
        mvc.perform(get("/api/package-contracts").header("Authorization", bearer(owner.admin))
                        .param("patientId", anotherPatientId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(anotherContract.toString()))
                .andExpect(jsonPath("$.content[0].patientId").value(anotherPatientId.toString()));
        mvc.perform(get("/api/package-contracts").header("Authorization", bearer(owner.attendant))
                        .param("patientId", owner.patientId.toString()).param("page", "2").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(old.toString()));
        mvc.perform(get("/api/package-contracts").header("Authorization", bearer(outsider.admin))
                        .param("patientId", outsider.patientId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/package-contracts/{id}", recent).header("Authorization", bearer(owner.attendant)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contract.description").value("Pacote contratado"))
                .andExpect(jsonPath("$.appointments", hasSize(2)))
                .andExpect(jsonPath("$.appointments[0].sequence").value(1))
                .andExpect(jsonPath("$.appointments[0].date").value("2026-12-30"))
                .andExpect(jsonPath("$.appointments[0].status").value("FINALIZADO"))
                .andExpect(jsonPath("$.appointments[1].sequence").value(2))
                .andExpect(jsonPath("$.appointments[1].status").value("CANCELADO"));
        mvc.perform(get("/api/package-contracts").header("Authorization", bearer(outsider.admin))
                        .param("patientId", owner.patientId.toString()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/package-contracts/{id}", recent).header("Authorization", bearer(outsider.admin)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/package-contracts").header("Authorization", bearer(owner.admin))
                        .param("patientId", owner.patientId.toString()).param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PACKAGE_PAGINATION_ERROR"));
        mvc.perform(get("/api/package-appointments/{id}", recent).header("Authorization", bearer(owner.admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contractId").value(recent.toString()));
    }

    private Context context() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        var registration = onboarding.register(new ClinicRegistrationRequest(
                new ClinicRegistrationRequest.ClinicData("Clínica histórico " + suffix),
                new ClinicRegistrationRequest.MatrixUnitData("Matriz " + suffix, "America/Cuiaba"),
                new ClinicRegistrationRequest.InitialProfessionalData("Atendente " + suffix, "attendant-history-" + suffix + "@example.test", "Attendant@123"),
                new ClinicRegistrationRequest.InitialProfessionalData("Administrativo " + suffix, "admin-history-" + suffix + "@example.test", "Administrative@123")));
        UUID patient = UUID.randomUUID(), service = UUID.randomUUID(), pack = UUID.randomUUID();
        long code = Math.abs(patient.getMostSignificantBits() % 1_000_000_000L) + 1;
        sql.update("INSERT INTO PATIENT (id, code, name, clinic_id) VALUES (?, ?, ?, ?)", patient, code, "Paciente " + suffix, registration.clinicId());
        sql.update("INSERT INTO PATIENT_UNIT (patient_id, unit_id) VALUES (?, ?)", patient, registration.unitId());
        sql.update("INSERT INTO SERVICE_OFFERING (id, clinic_id, name, duration_minutes, price, capacity) VALUES (?, ?, ?, ?, ?, ?)",
                service, registration.clinicId(), "Pilates " + suffix, 60, 100, 2);
        sql.update("INSERT INTO SERVICE_PACKAGE (id, clinic_id, tenant_id, unit_id, service_id, created_by, name, total_sessions, total_price) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                pack, registration.clinicId(), registration.clinicId(), registration.unitId(), service,
                registration.administrative().userId(), "Pacote " + suffix, 10, 500);
        return new Context(registration.clinicId(), registration.unitId(), patient, service, pack,
                users.findById(registration.administrative().userId()).orElseThrow(),
                users.findById(registration.attendant().userId()).orElseThrow());
    }

    private UUID contract(Context c, String description, Instant createdAt) {
        UUID id = UUID.randomUUID();
        sql.update("""
                INSERT INTO PACKAGE_CONTRACT (id, clinic_id, package_id, patient_id, unit_id, service_id,
                total_sessions, total_price, requested_start_date, appointment_time, effective_first_date,
                effective_last_date, idempotency_key, created_by, created_at, source_description)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, id, c.clinicId, c.packageId, c.patientId, c.unitId, c.serviceId,
                10, 500, LocalDate.of(2026, 12, 28), LocalTime.of(8, 0), LocalDate.of(2026, 12, 28),
                LocalDate.of(2027, 1, 28), "history:" + id, c.admin.getId(), Timestamp.from(createdAt), description);
        return id;
    }

    private void appointment(Context c, UUID contract, int sequence, String start, String status) {
        Instant instant = Instant.parse(start);
        sql.update("""
                INSERT INTO APPOINTMENT (id, patient_id, clinic_id, unit_id, service_id, created_by,
                package_contract_id, starts_at, time_zone, duration_minutes, price, idempotency_key,
                pathology, appointment_date, hours, status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, '[]'::jsonb, ?, ?, ?)
                """, UUID.randomUUID(), c.patientId, c.clinicId, c.unitId, c.serviceId, c.admin.getId(),
                contract, Timestamp.from(instant), "America/Cuiaba", 60, 50, "pkg:" + contract + ":" + sequence,
                java.time.LocalDateTime.ofInstant(instant, java.time.ZoneId.of("America/Cuiaba")), LocalTime.of(8, 0), status);
    }

    private String bearer(User user) { return "Bearer " + tokens.generateToken(user); }
    private record Context(UUID clinicId, UUID unitId, UUID patientId, UUID serviceId, UUID packageId,
                           User admin, User attendant) {}
}
