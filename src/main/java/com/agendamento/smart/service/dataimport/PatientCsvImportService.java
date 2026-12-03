package com.agendamento.smart.service.dataimport;

import com.agendamento.smart.controller.exception.DomainException;
import com.agendamento.smart.dtos.dataimport.ImportCountResponse;
import com.agendamento.smart.dtos.dataimport.ImportIssueResponse;
import com.agendamento.smart.dtos.dataimport.PatientCsvImportResponse;
import com.agendamento.smart.model.clinic.Clinic;
import com.agendamento.smart.model.dataimport.PatientImportReference;
import com.agendamento.smart.model.patient.Patient;
import com.agendamento.smart.model.unit.ClinicUnit;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.model.user.UserRole;
import com.agendamento.smart.repository.ClinicRepository;
import com.agendamento.smart.repository.PatientImportReferenceRepository;
import com.agendamento.smart.repository.PatientRepository;
import com.agendamento.smart.repository.UnitRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class PatientCsvImportService {
    private static final String SOURCE = "ZENFISIO";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm:ss")
            .withResolverStyle(ResolverStyle.STRICT);
    private final PatientCsvParser parser;
    private final ClinicRepository clinics;
    private final UnitRepository units;
    private final PatientRepository patients;
    private final PatientImportReferenceRepository references;
    private final TransactionTemplate transaction;

    public PatientCsvImportService(PatientCsvParser parser, ClinicRepository clinics,
            UnitRepository units, PatientRepository patients,
            PatientImportReferenceRepository references, PlatformTransactionManager manager) {
        this.parser = parser;
        this.clinics = clinics;
        this.units = units;
        this.patients = patients;
        this.references = references;
        this.transaction = new TransactionTemplate(manager);
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public PatientCsvImportResponse importData(MultipartFile file, UUID unitId, User user) {
        if (user == null || user.getClinic() == null || user.getRole() != UserRole.ADMIN) {
            throw new DomainException("IMPORT_FORBIDDEN", "A importação exige administrador.", HttpStatus.FORBIDDEN);
        }
        if (unitId == null) throw DomainException.tenantResourceNotFound();
        UUID clinicId = user.getClinic().getId();
        if (clinicId == null || units.findByIdAndClinicId(unitId, clinicId).isEmpty()) {
            throw DomainException.tenantResourceNotFound();
        }
        List<PatientCsvParser.CsvRow> rows = parser.parse(file);
        int created = 0, reused = 0;
        List<ImportIssueResponse> errors = new ArrayList<>();
        Set<String> seenCodes = new LinkedHashSet<>();
        for (PatientCsvParser.CsvRow row : rows) {
            try {
                String code = row.code().trim();
                String name = row.name().trim().replaceAll("\\s+", " ").toUpperCase(Locale.forLanguageTag("pt-BR"));
                if (code.isBlank() || code.length() > 255 || name.isBlank() || name.length() > 255) {
                    throw new DomainException("IMPORT_PATIENT_REQUIRED", "Código ou nome inválido.", HttpStatus.UNPROCESSABLE_ENTITY);
                }
                if (!seenCodes.add(code)) {
                    throw new DomainException("IMPORT_CODE_DUPLICATED", "Código repetido no arquivo.", HttpStatus.UNPROCESSABLE_ENTITY);
                }
                try { LocalDateTime.parse(row.registeredAt().trim(), DATE); }
                catch (DateTimeParseException exception) {
                    throw new DomainException("IMPORT_DATE_INVALID", "Data de cadastro inválida.", HttpStatus.UNPROCESSABLE_ENTITY);
                }
                boolean wasCreated = Boolean.TRUE.equals(transaction.execute(status -> saveRow(clinicId, unitId, code, name)));
                if (wasCreated) created++; else reused++;
            } catch (DomainException exception) {
                errors.add(new ImportIssueResponse(row.line(), exception.getCode(), exception.getMessage()));
            } catch (RuntimeException exception) {
                errors.add(new ImportIssueResponse(row.line(), "IMPORT_ROW_INVALID", "A linha não pôde ser importada."));
            }
        }
        String filename = file.getOriginalFilename().replace('\\', '/');
        filename = filename.substring(filename.lastIndexOf('/') + 1);
        return new PatientCsvImportResponse(filename, rows.size(),
                new ImportCountResponse(created, reused), errors.size(), errors);
    }

    private boolean saveRow(UUID clinicId, UUID unitId, String code, String name) {
        Clinic clinic = clinics.findByIdForUpdate(clinicId).orElseThrow(DomainException::tenantResourceNotFound);
        ClinicUnit unit = units.findByIdAndClinicId(unitId, clinicId).orElseThrow(DomainException::tenantResourceNotFound);
        PatientImportReference reference = references.findByClinicIdAndSourceSystemAndExternalPatientId(clinicId, SOURCE, code).orElse(null);
        if (reference != null) {
            Patient patient = reference.getPatient();
            if (!patient.getName().equals(name)) {
                throw new DomainException("PATIENT_REFERENCE_NAME_MISMATCH",
                        "O código já está associado a outro nome.", HttpStatus.UNPROCESSABLE_ENTITY);
            }
            if (patient.getUnits().stream().noneMatch(existing -> existing.getId().equals(unitId))) {
                patient.getUnits().add(unit);
                patients.saveAndFlush(patient);
            }
            return false;
        }
        Patient patient = new Patient();
        patient.setName(name);
        patient.setActive(true);
        patient.setClinic(clinic);
        patient.setUnits(new LinkedHashSet<>(Set.of(unit)));
        patient = patients.saveAndFlush(patient);
        PatientImportReference created = new PatientImportReference();
        created.setClinic(clinic);
        created.setSourceSystem(SOURCE);
        created.setExternalPatientId(code);
        created.setPatient(patient);
        references.saveAndFlush(created);
        return true;
    }
}
