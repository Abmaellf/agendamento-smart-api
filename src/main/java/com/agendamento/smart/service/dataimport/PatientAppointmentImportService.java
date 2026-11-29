package com.agendamento.smart.service.dataimport;

import com.agendamento.smart.controller.exception.DomainException;
import com.agendamento.smart.dtos.dataimport.ImportCountResponse;
import com.agendamento.smart.dtos.dataimport.ImportDefaultsResponse;
import com.agendamento.smart.dtos.dataimport.ImportIssueCodes;
import com.agendamento.smart.dtos.dataimport.ImportIssueResponse;
import com.agendamento.smart.dtos.dataimport.PatientAppointmentImportRequest;
import com.agendamento.smart.dtos.dataimport.PatientAppointmentImportResponse;
import com.agendamento.smart.model.appointment.Appointment;
import com.agendamento.smart.model.appointment.AppointmentStatus;
import com.agendamento.smart.model.clinic.Clinic;
import com.agendamento.smart.model.clinic.StatusClinic;
import com.agendamento.smart.model.dataimport.AppointmentImportReference;
import com.agendamento.smart.model.dataimport.PatientImportReference;
import com.agendamento.smart.model.patient.Patient;
import com.agendamento.smart.model.professional.Professional;
import com.agendamento.smart.model.serviceoffering.ServiceOffering;
import com.agendamento.smart.model.unit.ClinicUnit;
import com.agendamento.smart.model.unit.StatusUnit;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.model.user.UserRole;
import com.agendamento.smart.repository.AppointmentImportReferenceRepository;
import com.agendamento.smart.repository.AppointmentRepository;
import com.agendamento.smart.repository.ClinicRepository;
import com.agendamento.smart.repository.PatientImportReferenceRepository;
import com.agendamento.smart.repository.PatientRepository;
import com.agendamento.smart.repository.ProfessionalRepository;
import com.agendamento.smart.repository.ServiceOfferingRepository;
import com.agendamento.smart.repository.UnitRepository;
import com.agendamento.smart.repository.UserRepository;
import com.agendamento.smart.service.appointment.AppointmentConflictService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class PatientAppointmentImportService {

    private final XlsxPatientAppointmentParser parser;
    private final ClinicRepository clinicRepository;
    private final UnitRepository unitRepository;
    private final ServiceOfferingRepository serviceRepository;
    private final ProfessionalRepository professionalRepository;
    private final PatientRepository patientRepository;
    private final PatientImportReferenceRepository patientReferenceRepository;
    private final AppointmentRepository appointmentRepository;
    private final AppointmentImportReferenceRepository appointmentReferenceRepository;
    private final UserRepository userRepository;
    private final AppointmentConflictService conflictService;
    private final TransactionTemplate transaction;

    public PatientAppointmentImportService(
            XlsxPatientAppointmentParser parser,
            ClinicRepository clinicRepository,
            UnitRepository unitRepository,
            ServiceOfferingRepository serviceRepository,
            ProfessionalRepository professionalRepository,
            PatientRepository patientRepository,
            PatientImportReferenceRepository patientReferenceRepository,
            AppointmentRepository appointmentRepository,
            AppointmentImportReferenceRepository appointmentReferenceRepository,
            UserRepository userRepository,
            AppointmentConflictService conflictService,
            PlatformTransactionManager transactionManager) {
        this.parser = parser;
        this.clinicRepository = clinicRepository;
        this.unitRepository = unitRepository;
        this.serviceRepository = serviceRepository;
        this.professionalRepository = professionalRepository;
        this.patientRepository = patientRepository;
        this.patientReferenceRepository = patientReferenceRepository;
        this.appointmentRepository = appointmentRepository;
        this.appointmentReferenceRepository = appointmentReferenceRepository;
        this.userRepository = userRepository;
        this.conflictService = conflictService;
        this.transaction = new TransactionTemplate(transactionManager);
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public PatientAppointmentImportResponse importData(
            PatientAppointmentImportRequest request,
            User principal) {
        requireAdmin(principal);
        String sourceSystem = normalizeSourceSystem(request.sourceSystem());
        PatientAppointmentSpreadsheet spreadsheet = parser.parse(request.file());
        BatchContext context = transaction.execute(status -> prepareBatch(
                principal,
                request.unitId(),
                request.serviceId()));
        if (context == null) throw new IllegalStateException("Import batch context was not created");

        List<ImportIssueResponse> warnings = new ArrayList<>(spreadsheet.warnings());
        List<ImportIssueResponse> errors = new ArrayList<>(spreadsheet.errors());
        Set<Integer> skippedRows = new LinkedHashSet<>();
        spreadsheet.errors().forEach(issue -> skippedRows.add(issue.row()));
        Set<UUID> createdPatients = new LinkedHashSet<>();
        Set<UUID> reusedPatients = new LinkedHashSet<>();
        Set<UUID> createdAppointments = new LinkedHashSet<>();
        Set<UUID> reusedAppointments = new LinkedHashSet<>();

        for (ParsedPatientAppointmentRow row : spreadsheet.rows()) {
            try {
                RowImportResult result = transaction.execute(status ->
                        importRow(context, sourceSystem, row));
                if (result == null) throw new IllegalStateException("Import row result was not created");
                warnings.addAll(result.warnings());
                if (result.patientCreated()) {
                    createdPatients.add(result.patientId());
                    reusedPatients.remove(result.patientId());
                } else if (!createdPatients.contains(result.patientId())) {
                    reusedPatients.add(result.patientId());
                }
                if (result.appointmentCreated()) {
                    createdAppointments.add(result.appointmentId());
                } else {
                    reusedAppointments.add(result.appointmentId());
                }
            } catch (DomainException exception) {
                errors.add(new ImportIssueResponse(row.rowNumber(), exception.getCode(), exception.getMessage()));
                skippedRows.add(row.rowNumber());
            } catch (DataIntegrityViolationException exception) {
                errors.add(rowFailure(row.rowNumber()));
                skippedRows.add(row.rowNumber());
            } catch (RuntimeException exception) {
                errors.add(rowFailure(row.rowNumber()));
                skippedRows.add(row.rowNumber());
            }
        }

        return new PatientAppointmentImportResponse(
                safeFilename(request.file().getOriginalFilename()),
                sourceSystem,
                spreadsheet.rowsSeen(),
                new ImportCountResponse(createdPatients.size(), reusedPatients.size()),
                new ImportCountResponse(createdAppointments.size(), reusedAppointments.size()),
                skippedRows.size(),
                new ImportDefaultsResponse(
                        context.unitId(),
                        context.serviceId(),
                        context.serviceCreated(),
                        context.serviceDurationMinutes(),
                        context.servicePrice(),
                        context.serviceCapacity()),
                warnings,
                errors);
    }

    private BatchContext prepareBatch(User principal, UUID requestedUnitId, UUID requestedServiceId) {
        UUID clinicId = principal.getClinic().getId();
        Clinic clinic = clinicRepository.findByIdForUpdate(clinicId)
                .orElseThrow(DomainException::tenantResourceNotFound);
        requireClinicActive(clinic);

        ClinicUnit unit = resolveUnit(principal, clinicId, requestedUnitId);
        requireUnitActive(unit);
        requireValidTimeZone(unit);

        ServiceOffering service;
        boolean serviceCreated = false;
        if (requestedServiceId != null) {
            service = serviceRepository.findByIdAndClinicId(requestedServiceId, clinicId)
                    .orElseThrow(DomainException::tenantResourceNotFound);
        } else {
            service = serviceRepository
                    .findFirstByClinicIdAndNameIgnoreCaseOrderByIdAsc(
                            clinicId, PatientAppointmentImportDefaults.SERVICE_NAME)
                    .orElse(null);
            if (service == null) {
                service = new ServiceOffering();
                service.setId(UUID.randomUUID());
                service.setClinic(clinic);
                service.setName(PatientAppointmentImportDefaults.SERVICE_NAME);
                service.setDurationMinutes(PatientAppointmentImportDefaults.DURATION_MINUTES);
                service.setPrice(PatientAppointmentImportDefaults.PRICE);
                service.setCapacity(PatientAppointmentImportDefaults.CAPACITY);
                service = serviceRepository.saveAndFlush(service);
                serviceCreated = true;
            }
        }

        return new BatchContext(
                clinicId,
                unit.getId(),
                service.getId(),
                principal.getId(),
                serviceCreated,
                service.getDurationMinutes(),
                service.getPrice().setScale(2, RoundingMode.UNNECESSARY),
                service.getCapacity());
    }

    private RowImportResult importRow(
            BatchContext context,
            String sourceSystem,
            ParsedPatientAppointmentRow row) {
        Clinic clinic = clinicRepository.findByIdForUpdate(context.clinicId())
                .orElseThrow(DomainException::tenantResourceNotFound);
        requireClinicActive(clinic);
        ClinicUnit unit = unitRepository.findByIdAndClinicId(context.unitId(), context.clinicId())
                .orElseThrow(DomainException::tenantResourceNotFound);
        requireUnitActive(unit);
        ServiceOffering service = serviceRepository
                .findByIdAndClinicId(context.serviceId(), context.clinicId())
                .orElseThrow(DomainException::tenantResourceNotFound);
        User author = userRepository.findById(context.userId())
                .filter(user -> user.getClinic().getId().equals(context.clinicId()))
                .orElseThrow(DomainException::tenantResourceNotFound);

        String rowKey = rowKey(sourceSystem, unit.getId(), row);
        AppointmentImportReference existingReference = appointmentReferenceRepository
                .findByClinicIdAndSourceSystemAndRowKey(context.clinicId(), sourceSystem, rowKey)
                .orElse(null);
        if (existingReference != null) {
            Appointment existing = existingReference.getAppointment();
            return new RowImportResult(
                    existing.getPatient().getId(),
                    false,
                    existing.getId(),
                    false,
                    List.of());
        }

        PatientResolution patientResolution = resolvePatient(
                clinic,
                unit,
                sourceSystem,
                row.externalPatientId(),
                row.patientName());
        ProfessionalResolution professionalResolution = resolveProfessional(
                context.clinicId(),
                unit.getId(),
                service.getId(),
                row.professionalName(),
                row.rowNumber());

        ZoneId zoneId = zoneId(unit);
        LocalDateTime localStart = LocalDateTime.of(row.date(), row.startTime());
        Instant startsAt = ZonedDateTime.of(localStart, zoneId).toInstant();
        if (isActive(row.status())) {
            conflictService.validateNewAppointment(
                    context.clinicId(),
                    patientResolution.patient(),
                    professionalResolution.professional(),
                    service,
                    startsAt,
                    row.durationMinutes());
        }

        Appointment appointment = new Appointment();
        appointment.setClinic(clinic);
        appointment.setUnit(unit);
        appointment.setPatient(patientResolution.patient());
        appointment.setService(service);
        appointment.setProfessional(professionalResolution.professional());
        appointment.setCreatedBy(author);
        appointment.setStartsAt(startsAt);
        appointment.setTimeZone(unit.getTimeZone());
        appointment.setDurationMinutes(row.durationMinutes());
        appointment.setPrice(service.getPrice().setScale(2, RoundingMode.UNNECESSARY));
        appointment.setStatus(row.status());
        appointment.setPathology(List.of());
        appointment.setAppointmentDate(localStart);
        appointment.setHours(row.startTime());
        appointment.setVariant("imported");
        appointment = appointmentRepository.saveAndFlush(appointment);

        AppointmentImportReference reference = new AppointmentImportReference();
        reference.setClinic(clinic);
        reference.setSourceSystem(sourceSystem);
        reference.setRowKey(rowKey);
        reference.setAppointment(appointment);
        appointmentReferenceRepository.saveAndFlush(reference);

        return new RowImportResult(
                patientResolution.patient().getId(),
                patientResolution.created(),
                appointment.getId(),
                true,
                professionalResolution.warnings());
    }

    private PatientResolution resolvePatient(
            Clinic clinic,
            ClinicUnit unit,
            String sourceSystem,
            String rawExternalPatientId,
            String rawPatientName) {
        String patientName = normalizePatientName(rawPatientName);
        String externalPatientId = normalizeExternalPatientId(rawExternalPatientId);

        if (externalPatientId != null) {
            PatientImportReference existing = patientReferenceRepository
                    .findByClinicIdAndSourceSystemAndExternalPatientId(
                            clinic.getId(), sourceSystem, externalPatientId)
                    .orElse(null);
            if (existing != null) {
                Patient patient = existing.getPatient();
                if (!patient.getName().equalsIgnoreCase(patientName)) {
                    throw new DomainException(
                            ImportIssueCodes.PATIENT_REFERENCE_NAME_MISMATCH,
                            "O ID de origem já está associado a outro nome de paciente.",
                            HttpStatus.UNPROCESSABLE_ENTITY);
                }
                linkUnit(patient, unit);
                return new PatientResolution(patient, false);
            }

            Patient created = createPatient(clinic, unit, patientName);
            PatientImportReference reference = new PatientImportReference();
            reference.setClinic(clinic);
            reference.setSourceSystem(sourceSystem);
            reference.setExternalPatientId(externalPatientId);
            reference.setPatient(created);
            patientReferenceRepository.saveAndFlush(reference);
            return new PatientResolution(created, true);
        }

        List<Patient> matching = patientRepository.findAllByClinicIdAndUnitIdAndNameIgnoreCase(
                clinic.getId(), unit.getId(), patientName);
        if (matching.size() > 1) {
            throw new DomainException(
                    ImportIssueCodes.PATIENT_AMBIGUOUS,
                    "A linha sem ID de origem corresponde a mais de um paciente.",
                    HttpStatus.UNPROCESSABLE_ENTITY);
        }
        if (matching.size() == 1) return new PatientResolution(matching.getFirst(), false);
        return new PatientResolution(createPatient(clinic, unit, patientName), true);
    }

    private Patient createPatient(Clinic clinic, ClinicUnit unit, String patientName) {
        Patient patient = new Patient();
        patient.setName(patientName);
        patient.setActive(true);
        patient.setClinic(clinic);
        patient.setUnits(new LinkedHashSet<>(Set.of(unit)));
        return patientRepository.saveAndFlush(patient);
    }

    private void linkUnit(Patient patient, ClinicUnit unit) {
        boolean alreadyLinked = patient.getUnits().stream()
                .anyMatch(existing -> existing.getId().equals(unit.getId()));
        if (!alreadyLinked) {
            patient.getUnits().add(unit);
            patientRepository.saveAndFlush(patient);
        }
    }

    private ProfessionalResolution resolveProfessional(
            UUID clinicId,
            UUID unitId,
            UUID serviceId,
            String rawProfessionalName,
            int rowNumber) {
        String professionalName = normalizeText(rawProfessionalName);
        if (professionalName == null) return new ProfessionalResolution(null, List.of());
        List<Professional> matching = professionalRepository
                .findDistinctByClinicIdAndUnitIdAndServicesIdAndNameIgnoreCase(
                        clinicId, unitId, serviceId, professionalName);
        if (matching.size() == 1) return new ProfessionalResolution(matching.getFirst(), List.of());
        return new ProfessionalResolution(
                null,
                List.of(new ImportIssueResponse(
                        rowNumber,
                        ImportIssueCodes.PROFESSIONAL_UNRESOLVED,
                        "Profissional não associado por ausência de correspondência única.")));
    }

    private ClinicUnit resolveUnit(User principal, UUID clinicId, UUID requestedUnitId) {
        if (requestedUnitId != null) {
            return unitRepository.findByIdAndClinicId(requestedUnitId, clinicId)
                    .orElseThrow(DomainException::tenantResourceNotFound);
        }
        if (principal.getClinicUnit() != null) {
            ClinicUnit principalUnit = unitRepository
                    .findByIdAndClinicId(principal.getClinicUnit().getId(), clinicId)
                    .orElse(null);
            if (principalUnit != null && principalUnit.getStatus() == StatusUnit.ATIVO) {
                return principalUnit;
            }
        }
        return unitRepository.findFirstByClinicIdAndStatusOrderByNameAsc(clinicId, StatusUnit.ATIVO)
                .orElseThrow(DomainException::tenantResourceNotFound);
    }

    private void requireAdmin(User user) {
        if (user == null || user.getClinic() == null || user.getClinic().getId() == null) {
            throw new DomainException(
                    "AUTHENTICATION_REQUIRED",
                    "Usuário não autenticado.",
                    HttpStatus.FORBIDDEN);
        }
        if (user.getRole() != UserRole.ADMIN) {
            throw new DomainException(
                    "IMPORT_FORBIDDEN",
                    "A importação exige perfil administrador.",
                    HttpStatus.FORBIDDEN);
        }
    }

    private void requireClinicActive(Clinic clinic) {
        if (clinic.getStatus() != StatusClinic.ATIVO) {
            throw new DomainException(
                    "CLINIC_APPOINTMENTS_DISABLED",
                    "A clínica não permite novos agendamentos no status atual.",
                    HttpStatus.FORBIDDEN);
        }
    }

    private void requireUnitActive(ClinicUnit unit) {
        if (unit.getStatus() != StatusUnit.ATIVO) {
            throw new DomainException(
                    "UNIT_APPOINTMENTS_DISABLED",
                    "A unidade não permite novos agendamentos no status atual.",
                    HttpStatus.FORBIDDEN);
        }
    }

    private void requireValidTimeZone(ClinicUnit unit) {
        zoneId(unit);
    }

    private ZoneId zoneId(ClinicUnit unit) {
        try {
            return ZoneId.of(unit.getTimeZone());
        } catch (DateTimeException exception) {
            throw new DomainException(
                    "UNIT_TIME_ZONE_INVALID",
                    "O fuso horário da unidade é inválido.",
                    HttpStatus.UNPROCESSABLE_ENTITY);
        }
    }

    private boolean isActive(AppointmentStatus status) {
        return status == AppointmentStatus.AGENDADO || status == AppointmentStatus.ATENDENDO;
    }

    private String normalizeSourceSystem(String value) {
        String normalized = normalizeText(value);
        if (normalized == null) return PatientAppointmentImportDefaults.SOURCE_SYSTEM;
        normalized = normalized.toUpperCase(Locale.ROOT);
        if (normalized.length() > 80) {
            throw new DomainException(
                    "IMPORT_SOURCE_INVALID",
                    "A identificação da fonte excede o limite permitido.",
                    HttpStatus.BAD_REQUEST);
        }
        return normalized;
    }

    private String normalizeExternalPatientId(String value) {
        String normalized = normalizeText(value);
        if (normalized != null && normalized.length() > 255) {
            throw new DomainException(
                    "IMPORT_EXTERNAL_PATIENT_ID_INVALID",
                    "O ID de origem excede o limite permitido.",
                    HttpStatus.UNPROCESSABLE_ENTITY);
        }
        return normalized;
    }

    private String normalizePatientName(String value) {
        String normalized = normalizeText(value);
        if (normalized == null || normalized.length() > 255) {
            throw new DomainException(
                    ImportIssueCodes.PATIENT_REQUIRED,
                    "A linha não possui paciente identificável.",
                    HttpStatus.UNPROCESSABLE_ENTITY);
        }
        return normalized.toUpperCase(Locale.forLanguageTag("pt-BR"));
    }

    private String normalizeText(String value) {
        if (value == null) return null;
        String normalized = value.trim().replaceAll("\\s+", " ");
        return normalized.isBlank() ? null : normalized;
    }

    private String rowKey(String sourceSystem, UUID unitId, ParsedPatientAppointmentRow row) {
        String externalId = normalizeExternalPatientId(row.externalPatientId());
        String identity = externalId == null
                ? "NAME:" + normalizePatientName(row.patientName())
                : "ID:" + externalId;
        String logicalRow = String.join(
                "|",
                sourceSystem,
                unitId.toString(),
                identity,
                row.date().toString(),
                row.startTime().withNano(0).toString());
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(logicalRow.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private ImportIssueResponse rowFailure(int rowNumber) {
        return new ImportIssueResponse(
                rowNumber,
                ImportIssueCodes.ROW_INVALID,
                "A linha não pôde ser importada.");
    }

    private String safeFilename(String filename) {
        if (filename == null || filename.isBlank()) return "importacao.xlsx";
        String normalized = filename.replace('\\', '/');
        normalized = normalized.substring(normalized.lastIndexOf('/') + 1).trim();
        if (normalized.isBlank()) return "importacao.xlsx";
        return normalized.length() <= 255 ? normalized : normalized.substring(normalized.length() - 255);
    }

    private record BatchContext(
            UUID clinicId,
            UUID unitId,
            UUID serviceId,
            UUID userId,
            boolean serviceCreated,
            int serviceDurationMinutes,
            BigDecimal servicePrice,
            int serviceCapacity) {
    }

    private record PatientResolution(Patient patient, boolean created) {
    }

    private record ProfessionalResolution(
            Professional professional,
            List<ImportIssueResponse> warnings) {
    }

    private record RowImportResult(
            UUID patientId,
            boolean patientCreated,
            UUID appointmentId,
            boolean appointmentCreated,
            List<ImportIssueResponse> warnings) {
    }
}
