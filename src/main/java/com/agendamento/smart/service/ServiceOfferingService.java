package com.agendamento.smart.service;

import com.agendamento.smart.controller.exception.DomainException;
import com.agendamento.smart.dtos.PageResponseDTO;
import com.agendamento.smart.dtos.catalog.UpdateServiceRequest;
import com.agendamento.smart.dtos.serviceoffering.ServiceOfferingRequest;
import com.agendamento.smart.dtos.serviceoffering.ServiceOfferingResponse;
import com.agendamento.smart.model.serviceoffering.ServiceOffering;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.model.user.UserRole;
import com.agendamento.smart.repository.AppointmentRepository;
import com.agendamento.smart.repository.PackageAppointmentContractRepository;
import com.agendamento.smart.repository.ProfessionalRepository;
import com.agendamento.smart.repository.ServiceOfferingRepository;
import com.agendamento.smart.repository.ServicePackageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ServiceOfferingService {

    private final ServiceOfferingRepository serviceRepository;
    private final ProfessionalRepository professionalRepository;
    private final AppointmentRepository appointmentRepository;
    private final ServicePackageRepository packageRepository;
    private final PackageAppointmentContractRepository contractRepository;

    @Transactional(readOnly = true)
    public PageResponseDTO<ServiceOfferingResponse> findAll(
            User user,
            String name,
            Integer durationMinutes,
            Integer capacity,
            int page,
            int size) {
        requireAdmin(user);
        validatePagination(page, size);
        validateFilters(durationMinutes, capacity);

        String normalizedName = normalizeFilter(name);
        Page<ServiceOffering> services = serviceRepository.findPageByClinicIdAndFilters(
                clinicId(user),
                normalizedName,
                durationMinutes,
                capacity,
                PageRequest.of(
                        page,
                        size,
                        Sort.by(Sort.Direction.ASC, "name")
                                .and(Sort.by(Sort.Direction.ASC, "id"))));

        return PageResponseDTO.from(services.map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public ServiceOfferingResponse findById(User user, UUID id) {
        requireAdmin(user);
        return toResponse(findService(user, id));
    }

    @Transactional
    public ServiceOfferingResponse create(User user, ServiceOfferingRequest request) {
        requireAdmin(user);
        ServiceOffering service = new ServiceOffering();
        service.setId(UUID.randomUUID());
        service.setClinic(user.getClinic());
        apply(service, request, user, null);
        return toResponse(save(service));
    }

    @Transactional
    public ServiceOfferingResponse update(User user, UUID id, ServiceOfferingRequest request) {
        requireAdmin(user);
        ServiceOffering service = findService(user, id);
        apply(service, request, user, id);
        return toResponse(save(service));
    }

    @Transactional
    public void delete(User user, UUID id) {
        requireAdmin(user);
        ServiceOffering service = findService(user, id);
        UUID clinicId = clinicId(user);

        if (professionalRepository.countByClinicIdAndServicesId(clinicId, id) > 0
                || appointmentRepository.countByClinicIdAndServiceId(clinicId, id) > 0
                || packageRepository.countByClinicIdAndServiceId(clinicId, id) > 0
                || contractRepository.countByClinicIdAndServiceId(clinicId, id) > 0) {
            throw serviceInUse();
        }

        try {
            serviceRepository.delete(service);
            serviceRepository.flush();
        } catch (DataIntegrityViolationException exception) {
            throw serviceInUse();
        }
    }

    /**
     * Mantém o contrato legado PUT /api/services/{id} e concentra as mesmas
     * validações de duração e preço usadas pelo CRUD administrativo.
     */
    @Transactional
    public ServiceOffering updateLegacy(User user, UUID id, UpdateServiceRequest request) {
        requireAdmin(user);
        ServiceOffering service = findService(user, id);
        if (request.durationMinutes() != null) {
            validateDuration(request.durationMinutes());
            service.setDurationMinutes(request.durationMinutes());
        }
        if (request.price() != null) {
            service.setPrice(parsePrice(request.price()));
        }
        return save(service);
    }

    private void apply(
            ServiceOffering service,
            ServiceOfferingRequest request,
            User user,
            UUID currentId) {
        String normalizedName = normalizeName(request.name());
        validateDuration(request.durationMinutes());
        BigDecimal normalizedPrice = parsePrice(request.price());
        validateCapacity(request.capacity());

        UUID clinicId = clinicId(user);
        boolean duplicate = currentId == null
                ? serviceRepository.existsByClinicIdAndNameIgnoreCase(clinicId, normalizedName)
                : serviceRepository.existsByClinicIdAndNameIgnoreCaseAndIdNot(
                        clinicId, normalizedName, currentId);
        if (duplicate) {
            throw duplicateName();
        }

        service.setName(normalizedName);
        service.setDurationMinutes(request.durationMinutes());
        service.setPrice(normalizedPrice);
        service.setCapacity(request.capacity());
    }

    private ServiceOffering save(ServiceOffering service) {
        try {
            return serviceRepository.saveAndFlush(service);
        } catch (DataIntegrityViolationException exception) {
            throw duplicateName();
        }
    }

    private ServiceOffering findService(User user, UUID id) {
        return serviceRepository.findByIdAndClinicId(id, clinicId(user))
                .orElseThrow(() -> new DomainException(
                        "SERVICE_OFFERING_NOT_FOUND",
                        "Serviço não encontrado no escopo autorizado.",
                        HttpStatus.NOT_FOUND));
    }

    private ServiceOfferingResponse toResponse(ServiceOffering service) {
        return new ServiceOfferingResponse(
                service.getId(),
                service.getName(),
                service.getDurationMinutes(),
                service.getPrice().setScale(2, RoundingMode.UNNECESSARY).toPlainString(),
                service.getCapacity());
    }

    private void requireAdmin(User user) {
        if (user == null || user.getRole() != UserRole.ADMIN) {
            throw new DomainException(
                    "SERVICE_OFFERING_FORBIDDEN",
                    "Somente administradores podem gerenciar serviços oferecidos.",
                    HttpStatus.FORBIDDEN);
        }
    }

    private UUID clinicId(User user) {
        if (user.getClinic() == null || user.getClinic().getId() == null) {
            throw DomainException.tenantResourceNotFound();
        }
        return user.getClinic().getId();
    }

    private String normalizeName(String name) {
        if (name == null || name.isBlank()) {
            throw new DomainException(
                    "SERVICE_OFFERING_VALIDATION_ERROR",
                    "Informe o nome do serviço.",
                    HttpStatus.BAD_REQUEST);
        }
        return name.trim();
    }

    private String normalizeFilter(String name) {
        return name == null || name.isBlank() ? null : name.trim();
    }

    private void validateDuration(Integer durationMinutes) {
        if (durationMinutes == null || durationMinutes < 1 || durationMinutes > 480) {
            throw new DomainException(
                    "SERVICE_OFFERING_VALIDATION_ERROR",
                    "A duração deve estar entre 1 e 480 minutos.",
                    HttpStatus.BAD_REQUEST);
        }
    }

    private void validateCapacity(Integer capacity) {
        if (capacity == null || capacity < 1 || capacity > 10) {
            throw new DomainException(
                    "SERVICE_OFFERING_VALIDATION_ERROR",
                    "A capacidade deve estar entre 1 e 10 pessoas.",
                    HttpStatus.BAD_REQUEST);
        }
    }

    private BigDecimal parsePrice(String price) {
        if (price == null || !price.matches("^(?:0|[1-9]\\d{0,7})(?:\\.\\d{2})$")) {
            throw new DomainException(
                    "SERVICE_OFFERING_VALIDATION_ERROR",
                    "O preço deve ser informado com duas casas decimais.",
                    HttpStatus.BAD_REQUEST);
        }
        return new BigDecimal(price).setScale(2, RoundingMode.UNNECESSARY);
    }

    private void validateFilters(Integer durationMinutes, Integer capacity) {
        if (durationMinutes != null && (durationMinutes < 1 || durationMinutes > 480)) {
            throw new DomainException(
                    "SERVICE_OFFERING_FILTER_ERROR",
                    "O filtro de duração deve estar entre 1 e 480 minutos.",
                    HttpStatus.BAD_REQUEST);
        }
        if (capacity != null && (capacity < 1 || capacity > 10)) {
            throw new DomainException(
                    "SERVICE_OFFERING_FILTER_ERROR",
                    "O filtro de capacidade deve estar entre 1 e 10 pessoas.",
                    HttpStatus.BAD_REQUEST);
        }
    }

    private void validatePagination(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new DomainException(
                    "SERVICE_OFFERING_PAGINATION_ERROR",
                    "Os parâmetros page e size são inválidos.",
                    HttpStatus.BAD_REQUEST);
        }
    }

    private DomainException duplicateName() {
        return new DomainException(
                "SERVICE_OFFERING_NAME_CONFLICT",
                "Já existe um serviço com esse nome na clínica.",
                HttpStatus.CONFLICT);
    }

    private DomainException serviceInUse() {
        return new DomainException(
                "SERVICE_IN_USE",
                "O serviço possui relações existentes e não pode ser excluído.",
                HttpStatus.CONFLICT);
    }
}
