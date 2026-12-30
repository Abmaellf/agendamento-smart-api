package com.agendamento.smart.repository;

import com.agendamento.smart.model.packageappointment.PackageAppointmentContract;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface PackageAppointmentContractRepository extends JpaRepository<PackageAppointmentContract, UUID> {
    Optional<PackageAppointmentContract> findByClinicIdAndIdempotencyKey(UUID clinicId, String idempotencyKey);
    Optional<PackageAppointmentContract> findByIdAndClinicId(UUID id, UUID clinicId);
    Page<PackageAppointmentContract> findByClinicIdAndPatientIdAndUnitIdIn(
            UUID clinicId, UUID patientId, Collection<UUID> unitIds, Pageable pageable);
    long countByClinicIdAndServiceId(UUID clinicId, UUID serviceId);
    boolean existsByPackageDefinitionId(UUID packageDefinitionId);
}
