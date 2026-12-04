package com.agendamento.smart.dtos.user;

import java.util.List;

public record ManagedUsersResponse(
        List<ManagedUserResponse> users,
        long activeCount,
        int maxActiveUsers
) {
}
