package com.agendamento.smart.dtos.serviceoffering;

import java.util.UUID;

public record ServiceOfferingResponse(
        UUID id,
        String name,
        Integer durationMinutes,
        String price,
        Integer capacity
) {
}
