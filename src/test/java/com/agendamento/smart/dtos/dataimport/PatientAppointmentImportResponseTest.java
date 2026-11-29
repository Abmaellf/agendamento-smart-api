package com.agendamento.smart.dtos.dataimport;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PatientAppointmentImportResponseTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void serializesOnlyBatchMetadataCountersDefaultsAndIssues() {
        UUID unitId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        PatientAppointmentImportResponse response = new PatientAppointmentImportResponse(
                "agenda.xlsx",
                "ZENFISIO",
                3,
                new ImportCountResponse(1, 1),
                new ImportCountResponse(2, 0),
                1,
                new ImportDefaultsResponse(unitId, serviceId, true, 55, new BigDecimal("0.00"), 10),
                List.of(new ImportIssueResponse(2, ImportIssueCodes.DURATION_DEFAULTED, "Duração padrão aplicada.")),
                List.of(new ImportIssueResponse(4, ImportIssueCodes.ROW_INVALID, "Linha sem data válida."))
        );

        JsonNode json = objectMapper.valueToTree(response);

        assertThat(json.path("sourceSystem").asText()).isEqualTo("ZENFISIO");
        assertThat(json.path("defaults").path("unitId").asText()).isEqualTo(unitId.toString());
        assertThat(json.path("defaults").path("price").decimalValue()).isEqualByComparingTo("0.00");
        assertThat(json.path("warnings").get(0).path("code").asText())
                .isEqualTo("IMPORT_DURATION_DEFAULTED");
        assertThat(json.toString()).doesNotContain("patientName", "cpf", "email", "phone", "cellValue");
    }
}
