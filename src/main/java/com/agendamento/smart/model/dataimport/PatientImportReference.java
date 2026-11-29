package com.agendamento.smart.model.dataimport;

import com.agendamento.smart.model.clinic.Clinic;
import com.agendamento.smart.model.patient.Patient;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "PATIENT_IMPORT_REFERENCE",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_patient_import_reference_source",
                columnNames = {"clinic_id", "source_system", "external_patient_id"}))
@Getter
@Setter
@NoArgsConstructor
public class PatientImportReference {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "clinic_id", nullable = false, updatable = false)
    private Clinic clinic;

    @Column(name = "source_system", nullable = false, length = 80, updatable = false)
    private String sourceSystem;

    @Column(name = "external_patient_id", nullable = false, length = 255, updatable = false)
    private String externalPatientId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false, updatable = false)
    private Patient patient;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    private void assignId() {
        if (id == null) id = UUID.randomUUID();
    }
}
