package com.agendamento.smart.dtos.packageappointment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PackageContractSummaryResponse(
        UUID id,
        UUID patientId,
        UUID packageId,
        Instant createdAt,
        String description,
        UUID serviceId,
        UUID unitId,
        String unitName,
        int totalSessions,
        BigDecimal totalPrice) {}
