package com.agendamento.smart.dtos.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record UpdateManagedUserRequest(
        @NotBlank @Size(max = 255) String login,
        @NotNull UUID unitId,
        @Size(min = 8, max = 72) String password
) {
}
