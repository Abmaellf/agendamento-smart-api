package com.agendamento.smart.repository;

import com.agendamento.smart.model.serviceoffering.ServiceOffering;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ServiceOfferingRepository extends JpaRepository<ServiceOffering, UUID> {

    List<ServiceOffering> findAllByClinicId(UUID clinicId);

    Optional<ServiceOffering> findByIdAndClinicId(UUID id, UUID clinicId);

    Optional<ServiceOffering> findFirstByClinicIdAndNameIgnoreCaseOrderByIdAsc(UUID clinicId, String name);

    boolean existsByClinicIdAndNameIgnoreCase(UUID clinicId, String name);

    boolean existsByClinicIdAndNameIgnoreCaseAndIdNot(UUID clinicId, String name, UUID id);

    @Query("""
            select service from ServiceOffering service
            where service.clinic.id = :clinicId
              and (:durationMinutes is null or service.durationMinutes = :durationMinutes)
              and (:capacity is null or service.capacity = :capacity)
              and (coalesce(:name, '') = '' or lower(service.name) like lower(concat('%', :name, '%')))
            """)
    Page<ServiceOffering> findPageByClinicIdAndFilters(
            @Param("clinicId") UUID clinicId,
            @Param("name") String name,
            @Param("durationMinutes") Integer durationMinutes,
            @Param("capacity") Integer capacity,
            Pageable pageable);
}
