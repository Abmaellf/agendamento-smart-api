package com.agendamento.smart.dtos.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateManagedUserRequest(
        @NotBlank @Size(max = 255) String login,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotNull UUID unitId
) {
}
