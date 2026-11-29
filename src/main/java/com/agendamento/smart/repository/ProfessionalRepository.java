package com.agendamento.smart.repository;

import com.agendamento.smart.model.professional.Professional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProfessionalRepository extends JpaRepository<Professional, UUID> {
    @EntityGraph(attributePaths = "services")
    List<Professional> findDistinctByClinicIdAndServicesId(UUID clinicId, UUID serviceId);

    @EntityGraph(attributePaths = "services")
    List<Professional> findDistinctByClinicIdAndUnitIdAndServicesId(
            UUID clinicId,
            UUID unitId,
            UUID serviceId);

    @EntityGraph(attributePaths = "services")
    List<Professional> findDistinctByClinicIdAndUnitIdAndServicesIdAndNameIgnoreCase(
            UUID clinicId,
            UUID unitId,
            UUID serviceId,
            String name);

    @EntityGraph(attributePaths = "services")
    Optional<Professional> findByIdAndClinicId(UUID id, UUID clinicId);

    List<Professional> findAllByClinicId(UUID clinicId);

    long countByClinicIdAndServicesId(UUID clinicId, UUID serviceId);

    long countByClinicId(UUID clinicId);

    Optional<Professional> findByUserId(UUID userId);
}
