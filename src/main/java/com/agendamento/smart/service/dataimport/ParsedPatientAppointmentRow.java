package com.agendamento.smart.service.dataimport;

import com.agendamento.smart.model.appointment.AppointmentStatus;

import java.time.LocalDate;
import java.time.LocalTime;

public record ParsedPatientAppointmentRow(
        int rowNumber,
        String externalPatientId,
        String patientName,
        String professionalName,
        LocalDate date,
        LocalTime startTime,
        int durationMinutes,
        AppointmentStatus status
) {
}
