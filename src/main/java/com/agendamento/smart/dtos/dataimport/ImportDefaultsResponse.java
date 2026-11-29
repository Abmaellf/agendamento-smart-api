package com.agendamento.smart.dtos.dataimport;

import java.math.BigDecimal;
import java.util.UUID;

public record ImportDefaultsResponse(
        UUID unitId,
        UUID serviceId,
        boolean serviceCreated,
        int durationMinutes,
        BigDecimal price,
        int capacity
) {
}
