package com.agendamento.smart.dtos.platform;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record UpdatePlatformClinicSettingsRequest(@NotNull @Positive Integer maxActiveUsers) {}
