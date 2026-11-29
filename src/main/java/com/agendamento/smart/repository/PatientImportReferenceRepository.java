package com.agendamento.smart.repository;

import com.agendamento.smart.model.dataimport.PatientImportReference;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PatientImportReferenceRepository extends JpaRepository<PatientImportReference, UUID> {

    @EntityGraph(attributePaths = {"patient", "patient.units"})
    Optional<PatientImportReference> findByClinicIdAndSourceSystemAndExternalPatientId(
            UUID clinicId,
            String sourceSystem,
            String externalPatientId);
}
