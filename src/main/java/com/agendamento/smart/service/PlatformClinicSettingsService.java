package com.agendamento.smart.service;

import com.agendamento.smart.controller.exception.DomainException;
import com.agendamento.smart.dtos.platform.PlatformClinicResponse;
import com.agendamento.smart.model.clinic.Clinic;
import com.agendamento.smart.model.user.UserRole;
import com.agendamento.smart.repository.ClinicRepository;
import com.agendamento.smart.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PlatformClinicSettingsService {
    private final ClinicRepository clinicRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<PlatformClinicResponse> list(String search) {
        List<Clinic> clinics = search == null || search.isBlank()
                ? clinicRepository.findAll(Sort.by("name").ascending())
                : clinicRepository.findAllByNameContainingIgnoreCaseOrderByNameAsc(search.trim());
        return clinics.stream().map(this::toResponse).toList();
    }

    @Transactional
    public PlatformClinicResponse update(UUID clinicId, int maxActiveUsers) {
        if (maxActiveUsers <= 0) {
            throw new DomainException("INVALID_USER_LIMIT", "O limite deve ser maior que zero.", HttpStatus.BAD_REQUEST);
        }
        Clinic clinic = clinicRepository.findByIdForUpdate(clinicId)
                .orElseThrow(DomainException::tenantResourceNotFound);
        clinic.setMaxActiveUsers(maxActiveUsers);
        return toResponse(clinicRepository.saveAndFlush(clinic));
    }

    private PlatformClinicResponse toResponse(Clinic clinic) {
        return new PlatformClinicResponse(
                clinic.getId(), clinic.getName(),
                userRepository.countByClinicIdAndRoleAndActiveTrue(clinic.getId(), UserRole.USER),
                clinic.getMaxActiveUsers());
    }
}
