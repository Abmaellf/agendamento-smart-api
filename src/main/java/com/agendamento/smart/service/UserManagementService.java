package com.agendamento.smart.service;

import com.agendamento.smart.controller.exception.DomainException;
import com.agendamento.smart.dtos.user.CreateManagedUserRequest;
import com.agendamento.smart.dtos.user.ManagedUserResponse;
import com.agendamento.smart.dtos.user.ManagedUsersResponse;
import com.agendamento.smart.dtos.user.UpdateManagedUserRequest;
import com.agendamento.smart.model.clinic.Clinic;
import com.agendamento.smart.model.unit.ClinicUnit;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.model.user.UserRole;
import com.agendamento.smart.repository.ClinicRepository;
import com.agendamento.smart.repository.ProfessionalRepository;
import com.agendamento.smart.repository.UnitRepository;
import com.agendamento.smart.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserManagementService {
    private final UserRepository userRepository;
    private final ClinicRepository clinicRepository;
    private final UnitRepository unitRepository;
    private final ProfessionalRepository professionalRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserCapacityService capacityService;

    @Transactional(readOnly = true)
    public ManagedUsersResponse list(User principal) {
        UUID clinicId = clinicId(principal);
        Clinic clinic = clinicRepository.findById(clinicId)
                .orElseThrow(DomainException::tenantResourceNotFound);
        return new ManagedUsersResponse(
                userRepository.findAllByClinicIdAndRoleOrderByLoginAsc(clinicId, UserRole.USER)
                        .stream().map(this::toResponse).toList(),
                capacityService.activeCount(clinicId),
                clinic.getMaxActiveUsers());
    }

    @Transactional
    public ManagedUserResponse create(User principal, CreateManagedUserRequest request) {
        UUID clinicId = clinicId(principal);
        String login = normalizeLogin(request.login());
        assertLoginAvailable(login, null);
        ClinicUnit unit = unit(clinicId, request.unitId());
        Clinic clinic = capacityService.requireAvailableSlot(clinicId);
        User user = User.builder()
                .login(login)
                .password(passwordEncoder.encode(request.password()))
                .role(UserRole.USER)
                .clinic(clinic)
                .clinicUnit(unit)
                .active(true)
                .build();
        return toResponse(userRepository.saveAndFlush(user));
    }

    @Transactional
    public ManagedUserResponse update(User principal, UUID id, UpdateManagedUserRequest request) {
        UUID clinicId = clinicId(principal);
        User user = managedUser(id, clinicId);
        String login = normalizeLogin(request.login());
        assertLoginAvailable(login, id);
        ClinicUnit targetUnit = unit(clinicId, request.unitId());
        if (!user.getClinicUnit().getId().equals(targetUnit.getId())
                && professionalRepository.findByUserId(id).isPresent()) {
            throw new DomainException(
                    "USER_UNIT_CHANGE_CONFLICT",
                    "A unidade de um usuário vinculado a profissional não pode ser alterada.",
                    HttpStatus.CONFLICT);
        }
        user.setLogin(login);
        user.setClinicUnit(targetUnit);
        if (request.password() != null) {
            user.setPassword(passwordEncoder.encode(request.password()));
        }
        return toResponse(userRepository.saveAndFlush(user));
    }

    @Transactional
    public ManagedUserResponse setStatus(User principal, UUID id, boolean active) {
        UUID clinicId = clinicId(principal);
        capacityService.lockClinic(clinicId);
        User user = managedUser(id, clinicId);
        if (user.isActive() == active) {
            return toResponse(user);
        }
        if (active) {
            capacityService.requireAvailableSlot(clinicId);
        }
        user.setActive(active);
        return toResponse(userRepository.saveAndFlush(user));
    }

    private UUID clinicId(User principal) {
        if (principal == null || principal.getRole() != UserRole.ADMIN) {
            throw new DomainException(
                    "USER_MANAGEMENT_FORBIDDEN",
                    "Somente o administrador da clínica pode gerenciar usuários.",
                    HttpStatus.FORBIDDEN);
        }
        return principal.getClinic().getId();
    }

    private User managedUser(UUID id, UUID clinicId) {
        return userRepository.findByIdAndClinicIdAndRole(id, clinicId, UserRole.USER)
                .orElseThrow(DomainException::tenantResourceNotFound);
    }

    private ClinicUnit unit(UUID clinicId, UUID unitId) {
        return unitRepository.findByIdAndClinicId(unitId, clinicId)
                .orElseThrow(DomainException::tenantResourceNotFound);
    }

    private void assertLoginAvailable(String login, UUID currentId) {
        boolean exists = currentId == null
                ? userRepository.existsByLoginIgnoreCase(login)
                : userRepository.existsByLoginIgnoreCaseAndIdNot(login, currentId);
        if (exists) {
            throw new DomainException(
                    "LOGIN_ALREADY_EXISTS",
                    "O login informado já está em uso.",
                    HttpStatus.CONFLICT);
        }
    }

    private static String normalizeLogin(String login) {
        return login.trim().toLowerCase(Locale.ROOT);
    }

    private ManagedUserResponse toResponse(User user) {
        return new ManagedUserResponse(
                user.getId(),
                user.getLogin(),
                user.getRole(),
                user.getClinicUnit().getId(),
                user.getClinicUnit().getName(),
                user.isActive());
    }
}
