package com.agendamento.smart.model.dataimport;

import com.agendamento.smart.model.appointment.Appointment;
import com.agendamento.smart.model.clinic.Clinic;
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
        name = "APPOINTMENT_IMPORT_REFERENCE",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_appointment_import_reference_source",
                columnNames = {"clinic_id", "source_system", "row_key"}))
@Getter
@Setter
@NoArgsConstructor
public class AppointmentImportReference {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "clinic_id", nullable = false, updatable = false)
    private Clinic clinic;

    @Column(name = "source_system", nullable = false, length = 80, updatable = false)
    private String sourceSystem;

    @Column(name = "row_key", nullable = false, length = 64, updatable = false)
    private String rowKey;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "appointment_id", nullable = false, updatable = false)
    private Appointment appointment;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    private void assignId() {
        if (id == null) id = UUID.randomUUID();
    }
}
