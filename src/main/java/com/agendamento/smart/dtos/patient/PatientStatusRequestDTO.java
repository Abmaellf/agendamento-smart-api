package com.agendamento.smart.dtos.patient;

import jakarta.validation.constraints.NotNull;

public record PatientStatusRequestDTO(@NotNull Boolean active) {
}
