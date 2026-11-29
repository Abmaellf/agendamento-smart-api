package com.agendamento.smart.dtos.dataimport;

import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

public record PatientAppointmentImportRequest(
        MultipartFile file,
        UUID unitId,
        UUID serviceId,
        String sourceSystem
) {
}
