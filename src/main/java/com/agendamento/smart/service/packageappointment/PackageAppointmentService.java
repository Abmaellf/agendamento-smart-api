package com.agendamento.smart.service.packageappointment;

import com.agendamento.smart.controller.exception.DomainException;
import com.agendamento.smart.dtos.appointment.AppointmentRequest;
import com.agendamento.smart.dtos.appointment.AppointmentResponse;
import com.agendamento.smart.dtos.packageappointment.*;
import com.agendamento.smart.model.packageappointment.PackageAppointmentContract;
import com.agendamento.smart.model.servicepackage.PackageWeekDay;
import com.agendamento.smart.model.servicepackage.ServicePackageDefinition;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.repository.PackageAppointmentContractRepository;
import com.agendamento.smart.repository.AppointmentRepository;
import com.agendamento.smart.repository.ClinicRepository;
import com.agendamento.smart.repository.ServicePackageRepository;
import com.agendamento.smart.repository.PatientRepository;
import com.agendamento.smart.service.appointment.AppointmentService;
import com.agendamento.smart.service.UnitScopeService;
import lombok.RequiredArgsConstructor;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

@Service @RequiredArgsConstructor
public class PackageAppointmentService {
    private final ServicePackageRepository packageRepository;
    private final PackageAppointmentContractRepository contractRepository;
    private final AppointmentService appointmentService;
    private final PatientRepository patientRepository;
    private final UnitScopeService unitScopeService;
    private final AppointmentRepository appointmentRepository;
    private final ClinicRepository clinicRepository;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public PackageAppointmentPreviewResponse preview(PackageAppointmentRequest request, User user) {
        requireUnitScope(user, request.unitId());
        ServicePackageDefinition definition = findPackage(request.packageId(), request.unitId(), user);
        validatePatient(request.patientId(), definition, request.unitId());
        validateEffectiveDays(definition, request);
        List<PackageAppointmentSession> sessions = sessions(definition, request);
        return response(definition, request, sessions);
    }

    @Transactional
    public PackageAppointmentConfirmationResponse confirm(PackageAppointmentRequest request, User user, String key, String fingerprint) {
        if (key == null || key.isBlank()) throw new DomainException("IDEMPOTENCY_KEY_REQUIRED", "Idempotency-Key é obrigatório.", HttpStatus.BAD_REQUEST);
        UUID clinicId = user.getClinic().getId();
        var existing = contractRepository.findByClinicIdAndIdempotencyKey(clinicId, key);
        if (existing.isPresent()) return replay(existing.get(), request, user);
        if (fingerprint == null || fingerprint.isBlank()) {
            throw new DomainException("PREVIEW_FINGERPRINT_REQUIRED", "A prévia é obrigatória para confirmar o pacote.", HttpStatus.BAD_REQUEST);
        }
        clinicRepository.findByIdForUpdate(clinicId).orElseThrow(DomainException::tenantResourceNotFound);
        existing = contractRepository.findByClinicIdAndIdempotencyKey(clinicId, key);
        if (existing.isPresent()) return replay(existing.get(), request, user);
        packageRepository.findByIdAndClinicIdForUpdate(request.packageId(), clinicId)
                .orElseThrow(DomainException::tenantResourceNotFound);
        PackageAppointmentPreviewResponse preview = preview(request, user);
        if (!fingerprint.equals(preview.fingerprint())) throw new DomainException("STALE_PACKAGE_PREVIEW", "A prévia do pacote está desatualizada.", HttpStatus.CONFLICT);
        ServicePackageDefinition definition = findPackage(request.packageId(), request.unitId(), user);
        PackageAppointmentContract contract = new PackageAppointmentContract();
        contract.setClinic(user.getClinic()); contract.setPackageDefinition(definition); contract.setPatient(patientRepository.findByIdAndClinicIdWithUnits(request.patientId(), user.getClinic().getId()).orElseThrow(DomainException::tenantResourceNotFound));
        contract.setUnit(definition.getUnit()); contract.setService(definition.getService()); contract.setCreatedBy(user); contract.setTotalSessions(definition.getTotalSessions()); contract.setTotalPrice(definition.getTotalPrice()); contract.setRequestedStartDate(request.startDate()); contract.setAppointmentTime(request.time()); contract.setEffectiveFirstDate(preview.firstDate()); contract.setEffectiveLastDate(preview.lastDate()); contract.setEffectiveWeekDays(new LinkedHashSet<>(request.effectiveWeekDays())); contract.setIdempotencyKey(key);
        contract.setSourceDescription(definition.getDescription());
        contract.setSourceAllowWeekDayEdit(definition.isAllowWeekDayEdit());
        contract.setConfiguredWeekDays(new LinkedHashSet<>(definition.getWeekDays()));
        contract.setPreviewFingerprint(preview.fingerprint());
        contract.setRequestHash(requestHash(request));
        contract.setPreviewJson(writePreview(preview));
        contractRepository.saveAndFlush(contract);
        BigDecimal price = definition.getTotalPrice().divide(BigDecimal.valueOf(definition.getTotalSessions()), 2, RoundingMode.HALF_UP);
        List<UUID> ids = new ArrayList<>(); int i = 0;
        for (PackageAppointmentSession session : preview.sessions()) {
            AppointmentResponse created = appointmentService.create(new AppointmentRequest(request.patientId(), definition.getUnit().getId(), definition.getService().getId(), request.professionalId(), session.startsAt(), definition.getService().getDurationMinutes(), price), user, "pkg:" + contract.getId() + ":" + (++i));
            var appointment = appointmentRepository.findById(created.id()).orElseThrow(DomainException::tenantResourceNotFound);
            appointment.setPackageContract(contract);
            appointmentRepository.save(appointment);
            ids.add(created.id());
        }
        return new PackageAppointmentConfirmationResponse(contract.getId(), ids, preview);
    }

    @Transactional(readOnly = true)
    public PackageAppointmentConfirmationResponse findById(UUID id, User user) {
        var c = contractRepository.findByIdAndClinicId(id, user.getClinic().getId()).orElseThrow(DomainException::tenantResourceNotFound);
        requireUnitScope(user, c.getUnit().getId());
        return fromContract(c);
    }

    private ServicePackageDefinition findPackage(UUID id, UUID unitId, User user) {
        return packageRepository.findByIdAndClinicId(id, user.getClinic().getId())
                .filter(definition -> definition.getUnit().getId().equals(unitId))
                .filter(ServicePackageDefinition::isActive)
                .map(definition -> {
                    if (definition.getWeekDays().isEmpty()
                            || definition.getWeekDays().contains(PackageWeekDay.SATURDAY)
                            || definition.getWeekDays().contains(PackageWeekDay.SUNDAY)
                            || definition.getTotalSessions() < definition.getWeekDays().size()) {
                        throw new DomainException("PACKAGE_VALIDATION_ERROR", "Pacote histórico não permite novas contratações.", HttpStatus.BAD_REQUEST);
                    }
                    return definition;
                })
                .orElseThrow(DomainException::tenantResourceNotFound);
    }

    private void validatePatient(UUID patientId, ServicePackageDefinition definition, UUID unitId) {
        patientRepository.findByIdAndClinicIdWithUnits(patientId, definition.getClinic().getId())
                .filter(patient -> patient.getUnits().stream().anyMatch(unit -> unit.getId().equals(unitId)))
                .orElseThrow(DomainException::tenantResourceNotFound);
    }

    private void requireUnitScope(User user, UUID unitId) {
        if (unitId == null || unitScopeService.allowedUnits(user).stream()
                .noneMatch(unit -> unit.getId().equals(unitId))) {
            throw DomainException.tenantResourceNotFound();
        }
    }
    private void validateEffectiveDays(ServicePackageDefinition definition, PackageAppointmentRequest request) {
        List<PackageWeekDay> supplied = request.effectiveWeekDays();
        if (supplied == null || supplied.isEmpty() || supplied.stream().anyMatch(day -> day == null)
                || new HashSet<>(supplied).size() != supplied.size()
                || supplied.contains(PackageWeekDay.SATURDAY) || supplied.contains(PackageWeekDay.SUNDAY)
                || supplied.size() > definition.getTotalSessions()) {
            throw new DomainException("PACKAGE_VALIDATION_ERROR", "Dias efetivos inválidos.", HttpStatus.BAD_REQUEST);
        }
        if (!definition.isAllowWeekDayEdit() && !new HashSet<>(supplied).equals(definition.getWeekDays())) {
            throw new DomainException("PACKAGE_WEEK_DAYS_LOCKED", "Os dias deste pacote não podem ser alterados.", HttpStatus.BAD_REQUEST);
        }
    }

    private List<PackageAppointmentSession> sessions(ServicePackageDefinition definition, PackageAppointmentRequest request) {
        ZoneId zone = ZoneId.of(definition.getUnit().getTimeZone());
        Set<DayOfWeek> days = request.effectiveWeekDays().stream().map(this::day).collect(java.util.stream.Collectors.toSet());
        List<PackageAppointmentSession> result = new ArrayList<>();
        LocalDate date = request.startDate();
        while (result.size() < definition.getTotalSessions()) {
            if (days.contains(date.getDayOfWeek())) {
                ZonedDateTime z = ZonedDateTime.of(date, request.time(), zone);
                result.add(new PackageAppointmentSession(result.size() + 1, date, request.time(), z.toInstant()));
            }
            date = date.plusDays(1);
        }
        return result;
    }

    private PackageAppointmentPreviewResponse response(ServicePackageDefinition d, PackageAppointmentRequest r, List<PackageAppointmentSession> s) {
        return new PackageAppointmentPreviewResponse(d.getId(), r.patientId(), d.getUnit().getId(), d.getTotalPrice(),
                s.getFirst().date(), s.getLast().date(), s, fingerprint(d, r, s));
    }

    private String fingerprint(ServicePackageDefinition d, PackageAppointmentRequest r, List<PackageAppointmentSession> s) {
        String source = d.getId() + "|" + d.getVersion() + "|" + d.getUpdatedAt() + "|"
                + d.getDescription() + "|" + d.getTotalSessions() + "|" + d.getTotalPrice() + "|"
                + d.isAllowWeekDayEdit() + "|" + d.getWeekDays().stream().sorted().toList() + "|"
                + requestHash(r) + "|" + s.stream().map(PackageAppointmentSession::startsAt).toList();
        return sha256(source);
    }

    private String requestHash(PackageAppointmentRequest r) {
        return sha256(r.packageId() + "|" + r.patientId() + "|" + r.unitId() + "|"
                + r.startDate() + "|" + r.time() + "|" + r.professionalId() + "|"
                + (r.effectiveWeekDays() == null ? null : r.effectiveWeekDays().stream().sorted().toList()));
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    private String writePreview(PackageAppointmentPreviewResponse preview) {
        try { return objectMapper.writeValueAsString(preview); }
        catch (JsonProcessingException exception) { throw new IllegalStateException(exception); }
    }

    private PackageAppointmentPreviewResponse readPreview(String json) {
        if (json == null) return null;
        try { return objectMapper.readValue(json, PackageAppointmentPreviewResponse.class); }
        catch (JsonProcessingException exception) { throw new IllegalStateException(exception); }
    }

    private PackageAppointmentConfirmationResponse fromContract(PackageAppointmentContract contract) {
        List<UUID> ids = appointmentRepository.findAllByPackageContractIdOrderByStartsAtAsc(contract.getId())
                .stream().map(com.agendamento.smart.model.appointment.Appointment::getId).toList();
        return new PackageAppointmentConfirmationResponse(contract.getId(), ids, readPreview(contract.getPreviewJson()));
    }

    private PackageAppointmentConfirmationResponse replay(PackageAppointmentContract contract,
            PackageAppointmentRequest request, User user) {
        requireUnitScope(user, contract.getUnit().getId());
        if (!user.getId().equals(contract.getCreatedBy().getId())
                || !requestHash(request).equals(contract.getRequestHash())) {
            throw new DomainException("PACKAGE_IDEMPOTENCY_CONFLICT", "A chave já foi usada com outra solicitação.", HttpStatus.CONFLICT);
        }
        return fromContract(contract);
    }
    private DayOfWeek day(PackageWeekDay d) { return DayOfWeek.valueOf(d.name()); }
}
