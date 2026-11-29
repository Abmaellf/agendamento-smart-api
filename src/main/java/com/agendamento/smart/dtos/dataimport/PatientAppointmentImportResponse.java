package com.agendamento.smart.dtos.dataimport;

import java.util.List;

public record PatientAppointmentImportResponse(
        String fileName,
        String sourceSystem,
        int rowsSeen,
        ImportCountResponse patients,
        ImportCountResponse appointments,
        int skipped,
        ImportDefaultsResponse defaults,
        List<ImportIssueResponse> warnings,
        List<ImportIssueResponse> errors
) {
    public PatientAppointmentImportResponse {
        warnings = List.copyOf(warnings);
        errors = List.copyOf(errors);
    }
}
