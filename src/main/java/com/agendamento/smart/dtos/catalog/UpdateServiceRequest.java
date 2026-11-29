package com.agendamento.smart.dtos.catalog;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

public record UpdateServiceRequest(
        @Min(1) @Max(480) Integer durationMinutes,
        @Pattern(regexp = "^(?:0|[1-9]\\d{0,7})(?:\\.\\d{2})$", message = "O preço deve ser informado com duas casas decimais.") String price
) {
}
