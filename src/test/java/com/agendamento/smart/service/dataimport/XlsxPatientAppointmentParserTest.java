package com.agendamento.smart.service.dataimport;

import com.agendamento.smart.controller.exception.DomainException;
import com.agendamento.smart.dtos.dataimport.ImportIssueCodes;
import com.agendamento.smart.model.appointment.AppointmentStatus;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class XlsxPatientAppointmentParserTest {

    private final XlsxPatientAppointmentParser parser =
            new XlsxPatientAppointmentParser(1024 * 1024, 20);

    @Test
    void parsesAccentedHeadersSupportedTimesStatusesAndDuration() throws IOException {
        MockMultipartFile file = workbook(row -> {
            cell(row, 0, "Atendido");
            cell(row, 1, "28/11/2025");
            cell(row, 2, "08:00:00");
            cell(row, 3, "08:55");
            cell(row, 4, "PAC-001");
            cell(row, 5, "Paciente de Teste");
            cell(row, 6, "Profissional de Teste");
        });

        PatientAppointmentSpreadsheet result = parser.parse(file);

        assertThat(result.rowsSeen()).isEqualTo(1);
        assertThat(result.errors()).isEmpty();
        assertThat(result.warnings()).isEmpty();
        assertThat(result.rows()).singleElement().satisfies(parsed -> {
            assertThat(parsed.externalPatientId()).isEqualTo("PAC-001");
            assertThat(parsed.date()).hasToString("2025-11-28");
            assertThat(parsed.startTime()).hasToString("08:00");
            assertThat(parsed.durationMinutes()).isEqualTo(55);
            assertThat(parsed.status()).isEqualTo(AppointmentStatus.FINALIZADO);
        });
    }

    @Test
    void appliesFallbacksForUnknownStatusAndMissingEndTime() throws IOException {
        MockMultipartFile file = workbook(row -> {
            cell(row, 0, "Outro status");
            cell(row, 1, "2025-11-28");
            cell(row, 2, "9:15");
            cell(row, 5, "Paciente de Teste");
        });

        PatientAppointmentSpreadsheet result = parser.parse(file);

        assertThat(result.rows()).singleElement().satisfies(parsed -> {
            assertThat(parsed.durationMinutes()).isEqualTo(PatientAppointmentImportDefaults.DURATION_MINUTES);
            assertThat(parsed.status()).isEqualTo(AppointmentStatus.AGENDADO);
        });
        assertThat(result.warnings()).extracting("code").containsExactly(
                ImportIssueCodes.DURATION_DEFAULTED,
                ImportIssueCodes.STATUS_DEFAULTED);
        assertThat(PatientAppointmentImportDefaults.PRICE).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(PatientAppointmentImportDefaults.CAPACITY).isEqualTo(10);
    }

    @Test
    void returnsLineErrorsForEmptyEssentialCellsWithoutReturningCellContent() throws IOException {
        MockMultipartFile file = workbook(row -> {
            cell(row, 0, "Agendado");
            cell(row, 1, "data secreta inválida");
            cell(row, 2, "");
            cell(row, 5, "");
        });

        PatientAppointmentSpreadsheet result = parser.parse(file);

        assertThat(result.rowsSeen()).isEqualTo(1);
        assertThat(result.rows()).isEmpty();
        assertThat(result.errors()).extracting("code").containsExactly(
                ImportIssueCodes.PATIENT_REQUIRED,
                ImportIssueCodes.DATE_INVALID,
                ImportIssueCodes.START_TIME_INVALID);
        assertThat(result.errors().toString()).doesNotContain("data secreta inválida");
    }

    @Test
    void mapsAllKnownStatusValues() throws IOException {
        String[] raw = {"Agendado", "Atendido", "Cancelado", "Faltou", "Não atendido"};
        AppointmentStatus[] expected = {
                AppointmentStatus.AGENDADO,
                AppointmentStatus.FINALIZADO,
                AppointmentStatus.CANCELADO,
                AppointmentStatus.FALTA,
                AppointmentStatus.FALTA
        };
        MockMultipartFile file = workbook(raw.length, (row, index) -> {
            cell(row, 0, raw[index]);
            cell(row, 1, "28/11/2025");
            cell(row, 2, "08:00");
            cell(row, 3, "09:00");
            cell(row, 5, "Paciente " + index);
        });

        PatientAppointmentSpreadsheet result = parser.parse(file);

        assertThat(result.rows()).extracting(ParsedPatientAppointmentRow::status)
                .containsExactly(expected);
    }

    @Test
    void rejectsCorruptedWorkbookAndMissingRequiredHeaders() throws IOException {
        MockMultipartFile corrupted = new MockMultipartFile(
                "file", "agenda.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "not-a-workbook".getBytes());

        assertThatThrownBy(() -> parser.parse(corrupted))
                .isInstanceOf(DomainException.class)
                .extracting("code")
                .isEqualTo("IMPORT_FILE_INVALID");

        MockMultipartFile missingHeader = workbookWithHeaders(new String[]{"Status", "Paciente"});
        assertThatThrownBy(() -> parser.parse(missingHeader))
                .isInstanceOf(DomainException.class)
                .extracting("code")
                .isEqualTo("IMPORT_FILE_INVALID");
    }

    @Test
    void rejectsFilesAboveTheConfiguredRowLimit() throws IOException {
        XlsxPatientAppointmentParser limited = new XlsxPatientAppointmentParser(1024 * 1024, 1);
        MockMultipartFile file = workbook(2, (row, index) -> {
            cell(row, 0, "Agendado");
            cell(row, 1, "28/11/2025");
            cell(row, 2, "08:00");
            cell(row, 3, "09:00");
            cell(row, 5, "Paciente " + index);
        });

        assertThatThrownBy(() -> limited.parse(file))
                .isInstanceOf(DomainException.class)
                .extracting("code")
                .isEqualTo("IMPORT_FILE_INVALID");
    }

    private MockMultipartFile workbook(RowWriter writer) throws IOException {
        return workbook(1, (row, ignored) -> writer.write(row));
    }

    private MockMultipartFile workbook(int count, IndexedRowWriter writer) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Agenda");
            Row header = sheet.createRow(0);
            String[] headers = {"Status", "Data", "Hora Início", "Hora Fim", "ID paciente", "Paciente", "Profissional"};
            for (int index = 0; index < headers.length; index++) cell(header, index, headers[index]);
            for (int index = 0; index < count; index++) writer.write(sheet.createRow(index + 1), index);
            workbook.write(output);
            return new MockMultipartFile(
                    "file", "agenda.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    output.toByteArray());
        }
    }

    private MockMultipartFile workbookWithHeaders(String[] headers) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Row header = workbook.createSheet("Agenda").createRow(0);
            for (int index = 0; index < headers.length; index++) cell(header, index, headers[index]);
            workbook.write(output);
            return new MockMultipartFile("file", "agenda.xlsx", "application/octet-stream", output.toByteArray());
        }
    }

    private static void cell(Row row, int column, String value) {
        row.createCell(column).setCellValue(value);
    }

    @FunctionalInterface
    private interface RowWriter {
        void write(Row row);
    }

    @FunctionalInterface
    private interface IndexedRowWriter {
        void write(Row row, int index);
    }
}
