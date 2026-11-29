package com.agendamento.smart.dtos.serviceoffering;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ServiceOfferingRequest(
        @NotBlank(message = "Informe o nome do serviço.")
        @Size(max = 255, message = "O nome do serviço deve ter no máximo 255 caracteres.")
        String name,

        @NotNull(message = "Informe a duração do serviço.")
        @Min(value = 1, message = "A duração mínima é de 1 minuto.")
        @Max(value = 480, message = "A duração máxima é de 480 minutos.")
        Integer durationMinutes,

        @NotBlank(message = "Informe o preço do serviço.")
        @Pattern(
                regexp = "^(?:0|[1-9]\\d{0,7})(?:\\.\\d{2})$",
                message = "O preço deve ser informado com duas casas decimais.")
        String price,

        @NotNull(message = "Informe a capacidade do serviço.")
        @Min(value = 1, message = "A capacidade mínima é de 1 pessoa.")
        @Max(value = 10, message = "A capacidade máxima é de 10 pessoas.")
        Integer capacity
) {
}
