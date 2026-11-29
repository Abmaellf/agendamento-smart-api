package com.agendamento.smart.service.appointment;

import com.agendamento.smart.controller.exception.DomainException;
import com.agendamento.smart.model.appointment.Appointment;
import com.agendamento.smart.model.appointment.AppointmentStatus;
import com.agendamento.smart.model.patient.Patient;
import com.agendamento.smart.model.professional.Professional;
import com.agendamento.smart.model.serviceoffering.ServiceOffering;
import com.agendamento.smart.repository.AppointmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class AppointmentConflictService {

    private final AppointmentRepository appointmentRepository;

    public void validateNewAppointment(
            UUID clinicId,
            Patient patient,
            Professional professional,
            ServiceOffering service,
            Instant startsAt,
            int durationMinutes) {
        Instant requestedEnd = startsAt.plusSeconds(durationMinutes * 60L);
        List<Appointment> active = appointmentRepository
                .findAllByClinicIdAndStartsAtIsNotNull(clinicId)
                .stream()
                .filter(this::isActive)
                .toList();

        boolean patientConflict = active.stream().anyMatch(existing ->
                existing.getPatient().getId().equals(patient.getId())
                        && overlaps(existing, startsAt, requestedEnd));
        if (patientConflict) {
            throw new DomainException(
                    "PATIENT_APPOINTMENT_CONFLICT",
                    "O paciente já possui outro agendamento no intervalo.",
                    HttpStatus.CONFLICT);
        }

        boolean individualService = "Atendimento individual".equalsIgnoreCase(service.getName());
        if (professional != null && individualService) {
            boolean professionalConflict = active.stream().anyMatch(existing ->
                    existing.getProfessional() != null
                            && existing.getProfessional().getId().equals(professional.getId())
                            && overlaps(existing, startsAt, requestedEnd));
            if (professionalConflict) {
                throw new DomainException(
                        "PROFESSIONAL_APPOINTMENT_CONFLICT",
                        "O profissional já possui outro agendamento no intervalo.",
                        HttpStatus.CONFLICT);
            }
        }

        long occupancy = active.stream()
                .filter(existing -> existing.getService() != null)
                .filter(existing -> existing.getService().getId().equals(service.getId()))
                .filter(existing -> overlaps(existing, startsAt, requestedEnd))
                .count();
        if (occupancy >= service.getCapacity()) {
            throw new DomainException(
                    "SERVICE_CAPACITY_EXCEEDED",
                    "A capacidade do serviço está esgotada.",
                    HttpStatus.CONFLICT);
        }
    }

    private boolean isActive(Appointment appointment) {
        return appointment.getStatus() == AppointmentStatus.AGENDADO
                || appointment.getStatus() == AppointmentStatus.ATENDENDO;
    }

    private boolean overlaps(Appointment existing, Instant requestedStart, Instant requestedEnd) {
        Instant existingEnd = existing.getStartsAt().plusSeconds(existing.getDurationMinutes() * 60L);
        return existing.getStartsAt().isBefore(requestedEnd) && existingEnd.isAfter(requestedStart);
    }
}
