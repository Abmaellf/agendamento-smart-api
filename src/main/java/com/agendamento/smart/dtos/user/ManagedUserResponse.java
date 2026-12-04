package com.agendamento.smart.dtos.user;

import com.agendamento.smart.model.user.UserRole;

import java.util.UUID;

public record ManagedUserResponse(
        UUID id,
        String login,
        UserRole role,
        UUID unitId,
        String unitName,
        boolean active
) {
}
