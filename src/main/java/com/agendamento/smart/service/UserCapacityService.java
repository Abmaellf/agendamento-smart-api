package com.agendamento.smart.service;

import com.agendamento.smart.controller.exception.DomainException;
import com.agendamento.smart.model.clinic.Clinic;
import com.agendamento.smart.model.user.UserRole;
import com.agendamento.smart.repository.ClinicRepository;
import com.agendamento.smart.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserCapacityService {
    private final ClinicRepository clinicRepository;
    private final UserRepository userRepository;

    @Transactional(propagation = Propagation.MANDATORY)
    public Clinic lockClinic(UUID clinicId) {
        return clinicRepository.findByIdForUpdate(clinicId)
                .orElseThrow(DomainException::tenantResourceNotFound);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Clinic requireAvailableSlot(UUID clinicId) {
        Clinic clinic = lockClinic(clinicId);
        if (activeCount(clinicId) >= clinic.getMaxActiveUsers()) {
            throw new DomainException(
                    "USER_LIMIT_REACHED",
                    "A clínica atingiu o limite de usuários básicos ativos.",
                    HttpStatus.CONFLICT);
        }
        return clinic;
    }

    @Transactional(readOnly = true)
    public long activeCount(UUID clinicId) {
        return userRepository.countByClinicIdAndRoleAndActiveTrue(clinicId, UserRole.USER);
    }
}
