package com.agendamento.smart.service.dataimport;

import com.agendamento.smart.controller.exception.DomainException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PatientCsvParserTest {
    private final PatientCsvParser parser = new PatientCsvParser();

    @Test
    void readsBomSemicolonAndQuotedValues() {
        var rows = parser.parse(file("\uFEFF\"Código\";\"Nome\";\"Data de cadastro\";\"Extra\"\n"
                + "\"123\";\"Mesmo; Nome\";\"20/04/2026 20:31:16\";\"\"\n"
                + "\"124\";\"Mesmo; Nome\";\"21/04/2026 20:31:16\";\"\"\n"));
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).code()).isEqualTo("123");
        assertThat(rows.get(0).name()).isEqualTo("Mesmo; Nome");
        assertThat(rows.get(1).code()).isEqualTo("124");
    }

    @Test
    void rejectsMissingHeaderAndMalformedRows() {
        assertThatThrownBy(() -> parser.parse(file("Nome;Código\nA;1\n")))
                .isInstanceOf(DomainException.class).extracting("code").isEqualTo("IMPORT_FILE_INVALID");
        assertThatThrownBy(() -> parser.parse(file("Código;Nome;Data de cadastro\n1;A\n")))
                .isInstanceOf(DomainException.class).extracting("code").isEqualTo("IMPORT_FILE_INVALID");
    }

    private MockMultipartFile file(String content) {
        return new MockMultipartFile("file", "patients.csv", "text/csv", content.getBytes(StandardCharsets.UTF_8));
    }
}
