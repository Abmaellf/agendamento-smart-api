package com.agendamento.smart.service;

import com.agendamento.smart.controller.exception.DomainException;
import com.agendamento.smart.dtos.PageResponseDTO;
import com.agendamento.smart.dtos.servicepackage.ServicePackageRequest;
import com.agendamento.smart.dtos.servicepackage.ServicePackageResponse;
import com.agendamento.smart.dtos.servicepackage.ServicePackageResponse.ReplicatedPackageResponse;
import com.agendamento.smart.model.serviceoffering.ServiceOffering;
import com.agendamento.smart.model.servicepackage.PackageWeekDay;
import com.agendamento.smart.model.servicepackage.ServicePackageDefinition;
import com.agendamento.smart.model.unit.ClinicUnit;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.model.user.UserRole;
import com.agendamento.smart.repository.ServiceOfferingRepository;
import com.agendamento.smart.repository.ClinicRepository;
import com.agendamento.smart.repository.ServicePackageRepository;
import com.agendamento.smart.repository.UnitRepository;
import lombok.RequiredArgsConstructor;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ServicePackageService {
    private final ServicePackageRepository packageRepository;
    private final UnitRepository unitRepository;
    private final ServiceOfferingRepository serviceRepository;
    private final ServicePackageUsageService usageService;
    private final UnitScopeService unitScopeService;
    private final ClinicRepository clinicRepository;
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    @Transactional
    public ServicePackageResponse create(User user, ServicePackageRequest request) {
        requireAdmin(user);
        return create(user, request, null, destinations(user, request));
    }

    @Transactional
    public ServicePackageResponse create(User user, ServicePackageRequest request, String key) {
        requireAdmin(user);
        return create(user, request, key, destinations(user, request));
    }

    private ServicePackageResponse create(User user, ServicePackageRequest request, String key, List<ClinicUnit> targets) {
        validateDays(request);
        String hash = null;
        if (!targets.isEmpty()) {
            if (key == null || key.isBlank() || key.length() > 120) {
                throw new DomainException("IDEMPOTENCY_KEY_REQUIRED", "Idempotency-Key válido é obrigatório para replicação.", HttpStatus.BAD_REQUEST);
            }
            clinicRepository.findByIdForUpdate(user.getClinic().getId()).orElseThrow(this::packageNotFound);
            hash = payloadHash(request);
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "SELECT created_by, payload_hash, result_json FROM SERVICE_PACKAGE_CREATE_REQUEST WHERE clinic_id=? AND idempotency_key=?",
                    user.getClinic().getId(), key);
            if (!rows.isEmpty()) {
                Map<String, Object> previous = rows.getFirst();
                if (!previous.get("created_by").equals(user.getId()) || !previous.get("payload_hash").equals(hash)) {
                    throw new DomainException("PACKAGE_IDEMPOTENCY_CONFLICT", "A chave já foi utilizada com outra criação.", HttpStatus.CONFLICT);
                }
                return readResult((String) previous.get("result_json"));
            }
        }
        ServicePackageDefinition definition = new ServicePackageDefinition();
        definition.setClinic(user.getClinic());
        definition.setCreatedBy(user);
        apply(definition, user, request, null, true);
        ServicePackageResponse source = toResponse(packageRepository.saveAndFlush(definition));
        List<ReplicatedPackageResponse> copies = new ArrayList<>();
        for (ClinicUnit target : targets) {
            ServicePackageDefinition copy = new ServicePackageDefinition();
            copy.setClinic(user.getClinic());
            copy.setCreatedBy(user);
            apply(copy, user, request, target, true);
            copy = packageRepository.saveAndFlush(copy);
            copies.add(new ReplicatedPackageResponse(copy.getId(), target.getId(), target.getCode(), copy.getDescription()));
        }
        ServicePackageResponse result = withCopies(source, copies);
        if (hash != null) {
            jdbc.update("INSERT INTO SERVICE_PACKAGE_CREATE_REQUEST (clinic_id,idempotency_key,created_by,payload_hash,result_json) VALUES (?,?,?,?,?)",
                    user.getClinic().getId(), key, user.getId(), hash, writeResult(result));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public PageResponseDTO<ServicePackageResponse> findAll(User user, UUID unitId, UUID serviceId, Boolean active,
            Integer totalSessions, String name, int page, int size) {
        validatePagination(page, size);
        if (user.getRole() != UserRole.ADMIN) {
            UUID allowedUnitId = unitScopeService.requireSingleAllowedUnitId(user);
            if (unitId != null && !unitId.equals(allowedUnitId)) {
                throw DomainException.tenantResourceNotFound();
            }
            unitId = allowedUnitId;
            active = true;
        } else if (unitId != null) {
            unitRepository.findByIdAndClinicId(unitId, user.getClinic().getId())
                    .orElseThrow(this::packageNotFound);
        }
        String normalizedName = name == null || name.isBlank() ? null : name.trim();
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "name"));
        Page<ServicePackageDefinition> packages = user.getRole() == UserRole.ADMIN
                ? packageRepository.findPageByClinicIdAndFilters(user.getClinic().getId(), unitId,
                    serviceId, active, totalSessions, normalizedName, pageable)
                : packageRepository.findEligiblePageForUnit(user.getClinic().getId(), unitId,
                    serviceId, totalSessions, normalizedName, PackageWeekDay.SATURDAY,
                    PackageWeekDay.SUNDAY, pageable);
        return PageResponseDTO.from(packages.map(this::toResponse));
    }

    private void validatePagination(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new DomainException(
                    "PACKAGE_PAGINATION_ERROR",
                    "Os parâmetros page e size são inválidos.",
                    HttpStatus.BAD_REQUEST);
        }
    }

    @Transactional(readOnly = true)
    public ServicePackageResponse findById(User user, UUID id) {
        requireAdmin(user);
        return toResponse(findDefinition(user, id));
    }

    @Transactional
    public ServicePackageResponse update(User user, UUID id, ServicePackageRequest request) {
        requireAdmin(user);
        if (request.replicateToUnitIds() != null && !request.replicateToUnitIds().isEmpty()) {
            throw validation("Replicação é permitida somente na criação.");
        }
        ServicePackageDefinition definition = findDefinition(user, id);
        requireMutable(definition);
        if (!definition.getUnit().getId().equals(request.unitId())) {
            throw validation("A unidade de um pacote existente não pode ser alterada.");
        }
        apply(definition, user, request, null, false);
        return toResponse(packageRepository.saveAndFlush(definition));
    }

    @Transactional
    public ServicePackageResponse updateStatus(User user, UUID id, boolean active) {
        requireAdmin(user);
        ServicePackageDefinition definition = findDefinition(user, id);
        requireMutable(definition);
        definition.setActive(active);
        return toResponse(packageRepository.saveAndFlush(definition));
    }

    private void apply(ServicePackageDefinition definition, User user, ServicePackageRequest request,
            ClinicUnit target, boolean creating) {
        List<PackageWeekDay> days = validateDays(request);
        UUID clinicId = user.getClinic().getId();
        ClinicUnit unit = target == null ? unitRepository.findByIdAndClinicId(request.unitId(), clinicId)
                .orElseThrow(this::packageNotFound) : target;
        ServiceOffering service = serviceRepository.findByIdAndClinicId(request.serviceId(), clinicId)
                .orElseThrow(this::packageNotFound);
        String identity = canonicalDescription(request.totalSessions(), service.getName(), days, unit.getCode());
        definition.setTenantId(unit.getTenantId());
        definition.setUnit(unit);
        definition.setService(service);
        definition.setName(identity);
        definition.setDescription(identity);
        definition.setTotalSessions(request.totalSessions());
        definition.setTotalPrice(request.totalPrice().setScale(2, RoundingMode.HALF_UP));
        definition.setWeekDays(new LinkedHashSet<>(days));
        definition.setActive(request.active());
        if (creating || request.allowWeekDayEdit() != null) {
            definition.setAllowWeekDayEdit(Boolean.TRUE.equals(request.allowWeekDayEdit()));
        }
    }

    private ServicePackageDefinition findDefinition(User user, UUID id) {
        return packageRepository.findByIdAndClinicId(id, user.getClinic().getId())
                .orElseThrow(this::packageNotFound);
    }

    private void requireMutable(ServicePackageDefinition definition) {
        if (usageService.hasPackageAppointments(definition.getId())) {
            throw new DomainException("PACKAGE_IMMUTABLE", "O pacote possui agendamentos vinculados e não pode ser alterado.", HttpStatus.CONFLICT);
        }
    }

    private void requireAdmin(User user) {
        if (user == null || user.getRole() != UserRole.ADMIN) {
            throw new DomainException("PACKAGE_FORBIDDEN", "Somente administradores podem gerenciar pacotes.", HttpStatus.FORBIDDEN);
        }
    }

    private DomainException packageNotFound() {
        return new DomainException("PACKAGE_NOT_FOUND", "Pacote, unidade ou serviço não encontrado no escopo autorizado.", HttpStatus.NOT_FOUND);
    }

    private List<PackageWeekDay> validateDays(ServicePackageRequest request) {
        if (request.weekDays() == null || request.weekDays().isEmpty()
                || request.weekDays().stream().anyMatch(day -> day == null)) {
            throw validation("Selecione ao menos um dia útil.");
        }
        Set<PackageWeekDay> unique = new HashSet<>(request.weekDays());
        if (unique.size() != request.weekDays().size()) {
            throw validation("Os dias da semana não podem se repetir.");
        }
        if (unique.contains(PackageWeekDay.SATURDAY) || unique.contains(PackageWeekDay.SUNDAY)) {
            throw validation("Pacotes não podem incluir sábado ou domingo.");
        }
        if (request.totalSessions() == null || request.totalSessions() < unique.size()) {
            throw validation("Total de sessões não pode ser menor que a frequência.");
        }
        return unique.stream().sorted().toList();
    }

    private String canonicalDescription(int sessions, String serviceName, List<PackageWeekDay> days, String code) {
        if (code == null || !code.matches("[0-9]{3,}") || serviceName == null || serviceName.isBlank()) {
            throw validation("Serviço ou código da unidade inválido.");
        }
        String[] abbreviations = {"SEG", "TER", "QUA", "QUI", "SEX"};
        List<String> labels = days.stream().map(day -> abbreviations[day.ordinal()]).toList();
        String summary;
        if (labels.size() == 5) {
            summary = "SEG A SEX";
        } else if (labels.size() == 1) {
            summary = labels.getFirst();
        } else {
            summary = String.join(", ", labels.subList(0, labels.size() - 1)) + " E " + labels.getLast();
        }
        String result = sessions + "-" + serviceName.trim().toUpperCase(Locale.forLanguageTag("pt-BR"))
                + "-" + days.size() + "-" + summary + "-" + code;
        if (result.length() > 255) throw validation("A descrição gerada excede 255 caracteres.");
        return result;
    }

    private List<ClinicUnit> destinations(User user, ServicePackageRequest request) {
        List<UUID> ids = request.replicateToUnitIds();
        if (ids == null || ids.isEmpty()) return List.of();
        if (ids.stream().anyMatch(id -> id == null) || ids.contains(request.unitId()) || new HashSet<>(ids).size() != ids.size()) {
            throw validation("Unidades de destino devem ser únicas e diferentes da origem.");
        }
        List<ClinicUnit> units = unitRepository.findAllByClinicIdAndIdIn(user.getClinic().getId(), ids);
        if (units.size() != ids.size()) throw DomainException.tenantResourceNotFound();
        return units.stream().sorted(Comparator.comparing(ClinicUnit::getCode)).toList();
    }

    private String payloadHash(ServicePackageRequest request) {
        String canonical = request.unitId() + "|" + request.serviceId() + "|" + request.totalSessions()
                + "|" + request.totalPrice().setScale(2, RoundingMode.HALF_UP).toPlainString()
                + "|" + validateDays(request) + "|" + request.active() + "|"
                + Boolean.TRUE.equals(request.allowWeekDayEdit()) + "|"
                + request.replicateToUnitIds().stream().sorted().toList();
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private String writeResult(ServicePackageResponse result) {
        try { return objectMapper.writeValueAsString(result); }
        catch (JsonProcessingException exception) { throw new IllegalStateException(exception); }
    }

    private ServicePackageResponse readResult(String json) {
        try { return objectMapper.readValue(json, ServicePackageResponse.class); }
        catch (JsonProcessingException exception) { throw new IllegalStateException(exception); }
    }

    private ServicePackageResponse withCopies(ServicePackageResponse source, List<ReplicatedPackageResponse> copies) {
        return new ServicePackageResponse(source.id(), source.unitId(), source.unitName(), source.serviceId(),
                source.serviceName(), source.name(), source.description(), source.totalSessions(),
                source.totalPrice(), source.weekDays(), source.weeklyFrequency(), source.active(),
                source.createdBy(), source.createdAt(), source.updatedAt(), source.unitCode(),
                source.allowWeekDayEdit(), copies);
    }

    private DomainException validation(String message) {
        return new DomainException("PACKAGE_VALIDATION_ERROR", message, HttpStatus.BAD_REQUEST);
    }

    private ServicePackageResponse toResponse(ServicePackageDefinition definition) {
        List<PackageWeekDay> days = definition.getWeekDays().stream().sorted().toList();
        return new ServicePackageResponse(definition.getId(), definition.getUnit().getId(), definition.getUnit().getName(),
                definition.getService().getId(), definition.getService().getName(), definition.getName(), definition.getDescription(),
                definition.getTotalSessions(), definition.getTotalPrice().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                days, days.size(), definition.isActive(), definition.getCreatedBy().getId(), definition.getCreatedAt(),
                definition.getUpdatedAt(), definition.getUnit().getCode(), definition.isAllowWeekDayEdit(), List.of());
    }

}
