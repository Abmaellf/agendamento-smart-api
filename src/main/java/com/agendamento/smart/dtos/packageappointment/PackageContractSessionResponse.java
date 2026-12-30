package com.agendamento.smart.dtos.packageappointment;

import com.agendamento.smart.model.appointment.AppointmentStatus;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record PackageContractSessionResponse(
        UUID id,
        int sequence,
        LocalDate date,
        LocalTime time,
        AppointmentStatus status) {}
