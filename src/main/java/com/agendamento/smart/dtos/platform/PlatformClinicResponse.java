package com.agendamento.smart.dtos.platform;

import java.util.UUID;

public record PlatformClinicResponse(UUID id, String name, long activeCount, int maxActiveUsers) {}
