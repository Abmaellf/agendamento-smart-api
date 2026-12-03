package com.agendamento.smart.service.dataimport;

import com.agendamento.smart.controller.exception.DomainException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Component
public class PatientCsvParser {
    public record CsvRow(int line, String code, String name, String registeredAt) {}

    public List<CsvRow> parse(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > 10 * 1024 * 1024
                || file.getOriginalFilename() == null
                || !file.getOriginalFilename().toLowerCase(java.util.Locale.ROOT).endsWith(".csv")) {
            throw invalid();
        }
        String content;
        try {
            content = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(file.getBytes())).toString();
        } catch (CharacterCodingException exception) {
            throw invalid();
        } catch (IOException exception) {
            throw invalid();
        }
        if (content.startsWith("\uFEFF")) content = content.substring(1);
        List<Integer> lineNumbers = new ArrayList<>();
        List<List<String>> records = readRecords(content, lineNumbers);
        if (records.isEmpty()) throw invalid();
        List<String> header = records.getFirst();
        int code = header.indexOf("Código");
        int name = header.indexOf("Nome");
        int registeredAt = header.indexOf("Data de cadastro");
        if (code < 0 || name < 0 || registeredAt < 0) throw invalid();
        List<CsvRow> rows = new ArrayList<>();
        for (int i = 1; i < records.size(); i++) {
            List<String> cells = records.get(i);
            if (cells.size() != header.size()) throw invalid();
            rows.add(new CsvRow(lineNumbers.get(i), cells.get(code), cells.get(name), cells.get(registeredAt)));
        }
        return rows;
    }

    private List<List<String>> readRecords(String input, List<Integer> lineNumbers) {
        List<List<String>> records = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        boolean afterQuote = false;
        int line = 1;
        int recordLine = 1;
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            if (quoted) {
                if (ch == '"') {
                    if (i + 1 < input.length() && input.charAt(i + 1) == '"') {
                        cell.append('"'); i++;
                    } else { quoted = false; afterQuote = true; }
                } else { cell.append(ch); if (ch == '\n') line++; }
                continue;
            }
            if (ch == '"' && cell.isEmpty() && !afterQuote) { quoted = true; continue; }
            if (ch == ';' || ch == '\n' || ch == '\r') {
                row.add(cell.toString()); cell.setLength(0); afterQuote = false;
                if (ch != ';') {
                    if (ch == '\r' && i + 1 < input.length() && input.charAt(i + 1) == '\n') i++;
                    records.add(row); lineNumbers.add(recordLine); row = new ArrayList<>();
                    line++; recordLine = line;
                }
            } else if (afterQuote || ch == '"') { throw invalid(); }
            else { cell.append(ch); }
        }
        if (quoted) throw invalid();
        if (!row.isEmpty() || !cell.isEmpty() || afterQuote) {
            row.add(cell.toString()); records.add(row); lineNumbers.add(recordLine);
        }
        return records;
    }

    private DomainException invalid() {
        return new DomainException("IMPORT_FILE_INVALID", "Arquivo CSV de pacientes inválido.", HttpStatus.BAD_REQUEST);
    }
}
