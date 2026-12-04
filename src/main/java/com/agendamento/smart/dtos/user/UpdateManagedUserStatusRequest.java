package com.agendamento.smart.dtos.user;

import jakarta.validation.constraints.NotNull;

public record UpdateManagedUserStatusRequest(@NotNull Boolean active) {
}
