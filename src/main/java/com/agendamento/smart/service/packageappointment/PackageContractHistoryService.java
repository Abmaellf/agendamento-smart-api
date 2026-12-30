package com.agendamento.smart.service.packageappointment;

import com.agendamento.smart.controller.exception.DomainException;
import com.agendamento.smart.dtos.PageResponseDTO;
import com.agendamento.smart.dtos.packageappointment.PackageContractDetailResponse;
import com.agendamento.smart.dtos.packageappointment.PackageContractSessionResponse;
import com.agendamento.smart.dtos.packageappointment.PackageContractSummaryResponse;
import com.agendamento.smart.model.appointment.Appointment;
import com.agendamento.smart.model.packageappointment.PackageAppointmentContract;
import com.agendamento.smart.model.patient.Patient;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.repository.AppointmentRepository;
import com.agendamento.smart.repository.PackageAppointmentContractRepository;
import com.agendamento.smart.repository.PatientRepository;
import com.agendamento.smart.service.UnitScopeService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.util.Comparator;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PackageContractHistoryService {
    private final PackageAppointmentContractRepository contractRepository;
    private final AppointmentRepository appointmentRepository;
    private final PatientRepository patientRepository;
    private final UnitScopeService unitScopeService;

    @Transactional(readOnly = true)
    public PageResponseDTO<PackageContractSummaryResponse> findAll(User user, UUID patientId, int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new DomainException("PACKAGE_PAGINATION_ERROR", "Os parâmetros page e size são inválidos.", HttpStatus.BAD_REQUEST);
        }
        Set<UUID> allowedUnitIds = allowedUnitIds(user);
        requirePatient(user, patientId, allowedUnitIds);
        var sort = Sort.by(Sort.Direction.DESC, "createdAt", "id");
        var contracts = contractRepository.findByClinicIdAndPatientIdAndUnitIdIn(
                user.getClinic().getId(), patientId, allowedUnitIds, PageRequest.of(page, size, sort));
        return PageResponseDTO.from(contracts.map(this::summary));
    }

    @Transactional(readOnly = true)
    public PackageContractDetailResponse findById(User user, UUID id) {
        var contract = contractRepository.findByIdAndClinicId(id, user.getClinic().getId())
                .orElseThrow(DomainException::tenantResourceNotFound);
        Set<UUID> allowedUnitIds = allowedUnitIds(user);
        requirePatient(user, contract.getPatient().getId(), allowedUnitIds);
        UUID unitId = contract.getUnit().getId();
        if (!allowedUnitIds.contains(unitId)) {
            throw DomainException.tenantResourceNotFound();
        }
        var appointments = appointmentRepository.findAllByPackageContractIdOrderByStartsAtAsc(id).stream()
                .sorted(Comparator.comparingInt(appointment -> sequence(appointment, id)))
                .map(appointment -> session(appointment, contract))
                .toList();
        return new PackageContractDetailResponse(summary(contract), appointments);
    }

    private Set<UUID> allowedUnitIds(User user) {
        return unitScopeService.allowedUnits(user).stream().map(unit -> unit.getId()).collect(Collectors.toSet());
    }

    private Patient requirePatient(User user, UUID patientId, Set<UUID> allowedUnitIds) {
        var patient = patientRepository.findByIdAndClinicIdWithUnits(patientId, user.getClinic().getId())
                .orElseThrow(DomainException::tenantResourceNotFound);
        if (patient.getUnits().stream().noneMatch(unit -> allowedUnitIds.contains(unit.getId()))) {
            throw DomainException.tenantResourceNotFound();
        }
        return patient;
    }

    private PackageContractSummaryResponse summary(PackageAppointmentContract contract) {
        return new PackageContractSummaryResponse(
                contract.getId(), contract.getPatient().getId(), contract.getPackageDefinition().getId(),
                contract.getCreatedAt(), contract.getSourceDescription(), contract.getService().getId(),
                contract.getUnit().getId(), contract.getUnit().getName(),
                contract.getTotalSessions(), contract.getTotalPrice());
    }

    private PackageContractSessionResponse session(Appointment appointment, PackageAppointmentContract contract) {
        var local = appointment.getStartsAt().atZone(ZoneId.of(contract.getUnit().getTimeZone()));
        return new PackageContractSessionResponse(
                appointment.getId(), sequence(appointment, contract.getId()),
                local.toLocalDate(), local.toLocalTime(), appointment.getStatus());
    }

    private int sequence(Appointment appointment, UUID contractId) {
        String prefix = "pkg:" + contractId + ":";
        String key = appointment.getIdempotencyKey();
        if (key == null || !key.startsWith(prefix)) {
            throw new IllegalStateException("Atendimento de pacote sem sequência persistida.");
        }
        try {
            int sequence = Integer.parseInt(key.substring(prefix.length()));
            if (sequence < 1) throw new NumberFormatException();
            return sequence;
        } catch (NumberFormatException exception) {
            throw new IllegalStateException("Sequência de atendimento de pacote inválida.", exception);
        }
    }
}
