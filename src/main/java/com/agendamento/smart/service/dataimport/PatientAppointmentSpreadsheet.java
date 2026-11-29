package com.agendamento.smart.service.dataimport;

import com.agendamento.smart.dtos.dataimport.ImportIssueResponse;

import java.util.List;

public record PatientAppointmentSpreadsheet(
        int rowsSeen,
        List<ParsedPatientAppointmentRow> rows,
        List<ImportIssueResponse> warnings,
        List<ImportIssueResponse> errors
) {
    public PatientAppointmentSpreadsheet {
        rows = List.copyOf(rows);
        warnings = List.copyOf(warnings);
        errors = List.copyOf(errors);
    }
}
