package com.agendamento.smart.dtos.dataimport;

import java.util.List;

public record PatientCsvImportResponse(
        String fileName,
        int rowsSeen,
        ImportCountResponse patients,
        int skipped,
        List<ImportIssueResponse> errors) {
}
