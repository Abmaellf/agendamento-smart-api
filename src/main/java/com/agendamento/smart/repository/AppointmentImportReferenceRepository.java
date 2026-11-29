package com.agendamento.smart.repository;

import com.agendamento.smart.model.dataimport.AppointmentImportReference;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AppointmentImportReferenceRepository extends JpaRepository<AppointmentImportReference, UUID> {

    @EntityGraph(attributePaths = {"appointment", "appointment.patient"})
    Optional<AppointmentImportReference> findByClinicIdAndSourceSystemAndRowKey(
            UUID clinicId,
            String sourceSystem,
            String rowKey);
}
