package com.agendamento.smart.service.dataimport;

import com.agendamento.smart.controller.exception.DomainException;
import com.agendamento.smart.dtos.dataimport.ImportIssueCodes;
import com.agendamento.smart.dtos.dataimport.ImportIssueResponse;
import com.agendamento.smart.model.appointment.AppointmentStatus;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.text.Normalizer;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
public class XlsxPatientAppointmentParser {

    private static final Set<String> REQUIRED_HEADERS = Set.of(
            "status", "data", "hora inicio", "paciente");
    private static final DateTimeFormatter DATE_BR = new DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("dd/MM/uuuu")
            .toFormatter(Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter DATE_ISO = DateTimeFormatter.ISO_LOCAL_DATE
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter TIME_FORMAT = new DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("H:mm")
            .optionalStart()
            .appendPattern(":ss")
            .optionalEnd()
            .toFormatter(Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);

    private final long maxFileBytes;
    private final int maxRows;
    private final DataFormatter dataFormatter = new DataFormatter(Locale.forLanguageTag("pt-BR"));

    public XlsxPatientAppointmentParser(
            @Value("${imports.patients-appointments.max-file-bytes:10485760}") long maxFileBytes,
            @Value("${imports.patients-appointments.max-rows:10000}") int maxRows) {
        this.maxFileBytes = maxFileBytes;
        this.maxRows = maxRows;
    }

    public PatientAppointmentSpreadsheet parse(MultipartFile file) {
        validateFile(file);
        try (InputStream input = file.getInputStream(); Workbook workbook = WorkbookFactory.create(input)) {
            if (!(workbook instanceof XSSFWorkbook) || workbook.getNumberOfSheets() == 0) {
                throw invalidFile("O arquivo deve ser uma planilha XLSX com ao menos uma aba.");
            }
            return parseSheet(workbook.getSheetAt(0));
        } catch (DomainException exception) {
            throw exception;
        } catch (IOException | RuntimeException exception) {
            throw invalidFile("Não foi possível ler a planilha XLSX informada.");
        }
    }

    private PatientAppointmentSpreadsheet parseSheet(Sheet sheet) {
        Row headerRow = findHeaderRow(sheet);
        Map<String, Integer> columns = headerColumns(headerRow);
        if (!columns.keySet().containsAll(REQUIRED_HEADERS)) {
            throw invalidFile("A planilha não possui todos os cabeçalhos obrigatórios.");
        }

        List<ParsedPatientAppointmentRow> rows = new ArrayList<>();
        List<ImportIssueResponse> warnings = new ArrayList<>();
        List<ImportIssueResponse> errors = new ArrayList<>();
        int rowsSeen = 0;

        for (int rowIndex = headerRow.getRowNum() + 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
            Row row = sheet.getRow(rowIndex);
            if (isBlank(row)) continue;
            rowsSeen++;
            if (rowsSeen > maxRows) {
                throw invalidFile("A planilha excede o limite de linhas permitido.");
            }

            int responseRow = rowIndex + 1;
            String patientName = text(row, columns.get("paciente"));
            LocalDate date = date(row, columns.get("data"));
            LocalTime start = time(row, columns.get("hora inicio"));
            boolean valid = true;

            if (patientName == null) {
                errors.add(new ImportIssueResponse(responseRow, ImportIssueCodes.PATIENT_REQUIRED,
                        "A linha não possui paciente identificável."));
                valid = false;
            }
            if (date == null) {
                errors.add(new ImportIssueResponse(responseRow, ImportIssueCodes.DATE_INVALID,
                        "A linha não possui data válida."));
                valid = false;
            }
            if (start == null) {
                errors.add(new ImportIssueResponse(responseRow, ImportIssueCodes.START_TIME_INVALID,
                        "A linha não possui hora inicial válida."));
                valid = false;
            }
            if (!valid) continue;

            int duration = duration(row, columns.get("hora fim"), start, responseRow, warnings);
            AppointmentStatus status = status(text(row, columns.get("status")), responseRow, warnings);
            rows.add(new ParsedPatientAppointmentRow(
                    responseRow,
                    text(row, columns.get("id paciente")),
                    patientName,
                    text(row, columns.get("profissional")),
                    date,
                    start,
                    duration,
                    status));
        }

        return new PatientAppointmentSpreadsheet(rowsSeen, rows, warnings, errors);
    }

    private void validateFile(MultipartFile file) {
        String filename = file == null ? null : file.getOriginalFilename();
        if (file == null || file.isEmpty() || filename == null
                || !filename.toLowerCase(Locale.ROOT).endsWith(".xlsx")
                || file.getSize() > maxFileBytes) {
            throw invalidFile("Informe um arquivo XLSX válido dentro do limite permitido.");
        }
    }

    private Row findHeaderRow(Sheet sheet) {
        int scanLimit = Math.min(sheet.getLastRowNum(), 20);
        for (int index = sheet.getFirstRowNum(); index <= scanLimit; index++) {
            Row candidate = sheet.getRow(index);
            if (!isBlank(candidate)) return candidate;
        }
        throw invalidFile("A planilha não possui cabeçalho.");
    }

    private Map<String, Integer> headerColumns(Row headerRow) {
        Map<String, Integer> columns = new HashMap<>();
        for (Cell cell : headerRow) {
            String header = normalize(text(cell));
            if (!header.isBlank()) columns.putIfAbsent(header, cell.getColumnIndex());
        }
        return columns;
    }

    private boolean isBlank(Row row) {
        if (row == null) return true;
        for (Cell cell : row) {
            if (!text(cell).isBlank()) return false;
        }
        return true;
    }

    private String text(Row row, Integer column) {
        if (row == null || column == null) return null;
        String value = text(row.getCell(column, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL)).trim();
        return value.isBlank() ? null : value;
    }

    private String text(Cell cell) {
        if (cell == null) return "";
        return dataFormatter.formatCellValue(cell);
    }

    private LocalDate date(Row row, Integer column) {
        if (row == null || column == null) return null;
        Cell cell = row.getCell(column, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
        if (cell == null) return null;
        try {
            if (cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
                return cell.getLocalDateTimeCellValue().toLocalDate();
            }
            String value = text(cell).trim();
            if (value.isBlank()) return null;
            try {
                return LocalDate.parse(value, DATE_BR);
            } catch (DateTimeParseException ignored) {
                return LocalDate.parse(value, DATE_ISO);
            }
        } catch (DateTimeException | IllegalStateException exception) {
            return null;
        }
    }

    private LocalTime time(Row row, Integer column) {
        if (row == null || column == null) return null;
        Cell cell = row.getCell(column, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
        if (cell == null) return null;
        try {
            if (cell.getCellType() == CellType.NUMERIC) {
                return DateUtil.getLocalDateTime(cell.getNumericCellValue()).toLocalTime().withNano(0);
            }
            String value = text(cell).trim();
            if (value.isBlank()) return null;
            return LocalTime.parse(value, TIME_FORMAT).withNano(0);
        } catch (DateTimeException | IllegalStateException exception) {
            return null;
        }
    }

    private int duration(
            Row row,
            Integer endColumn,
            LocalTime start,
            int responseRow,
            List<ImportIssueResponse> warnings) {
        LocalTime end = time(row, endColumn);
        if (end != null) {
            long minutes = Duration.between(start, end).toMinutes();
            if (minutes >= 1 && minutes <= 480) return Math.toIntExact(minutes);
        }
        warnings.add(new ImportIssueResponse(responseRow, ImportIssueCodes.DURATION_DEFAULTED,
                "A duração padrão de 55 minutos foi aplicada."));
        return PatientAppointmentImportDefaults.DURATION_MINUTES;
    }

    private AppointmentStatus status(
            String rawStatus,
            int responseRow,
            List<ImportIssueResponse> warnings) {
        String normalized = normalize(rawStatus == null ? "" : rawStatus);
        return switch (normalized) {
            case "agendado" -> AppointmentStatus.AGENDADO;
            case "atendido" -> AppointmentStatus.FINALIZADO;
            case "cancelado" -> AppointmentStatus.CANCELADO;
            case "faltou", "nao atendido" -> AppointmentStatus.FALTA;
            default -> {
                warnings.add(new ImportIssueResponse(responseRow, ImportIssueCodes.STATUS_DEFAULTED,
                        "Status não reconhecido; AGENDADO foi aplicado."));
                yield AppointmentStatus.AGENDADO;
            }
        };
    }

    static String normalize(String value) {
        String decomposed = Normalizer.normalize(value, Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}+", "")
                .trim()
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ");
    }

    private DomainException invalidFile(String message) {
        return new DomainException("IMPORT_FILE_INVALID", message, HttpStatus.BAD_REQUEST);
    }
}
