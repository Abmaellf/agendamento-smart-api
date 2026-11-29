ALTER TABLE APPOINTMENT
    ADD CONSTRAINT uk_appointment_clinic_id UNIQUE (clinic_id, id);

CREATE TABLE PATIENT_IMPORT_REFERENCE (
    id UUID NOT NULL,
    clinic_id UUID NOT NULL,
    source_system VARCHAR(80) NOT NULL,
    external_patient_id VARCHAR(255) NOT NULL,
    patient_id UUID NOT NULL,
    created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_patient_import_reference PRIMARY KEY (id),
    CONSTRAINT uk_patient_import_reference_source
        UNIQUE (clinic_id, source_system, external_patient_id),
    CONSTRAINT fk_patient_import_reference_clinic
        FOREIGN KEY (clinic_id)
        REFERENCES CLINIC (id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT,
    CONSTRAINT fk_patient_import_reference_patient_tenant
        FOREIGN KEY (clinic_id, patient_id)
        REFERENCES PATIENT (clinic_id, id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT
);

CREATE INDEX idx_patient_import_reference_patient
    ON PATIENT_IMPORT_REFERENCE (clinic_id, patient_id);

CREATE TABLE APPOINTMENT_IMPORT_REFERENCE (
    id UUID NOT NULL,
    clinic_id UUID NOT NULL,
    source_system VARCHAR(80) NOT NULL,
    row_key VARCHAR(64) NOT NULL,
    appointment_id UUID NOT NULL,
    created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_appointment_import_reference PRIMARY KEY (id),
    CONSTRAINT uk_appointment_import_reference_source
        UNIQUE (clinic_id, source_system, row_key),
    CONSTRAINT fk_appointment_import_reference_clinic
        FOREIGN KEY (clinic_id)
        REFERENCES CLINIC (id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT,
    CONSTRAINT fk_appointment_import_reference_appointment_tenant
        FOREIGN KEY (clinic_id, appointment_id)
        REFERENCES APPOINTMENT (clinic_id, id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT
);

CREATE INDEX idx_appointment_import_reference_appointment
    ON APPOINTMENT_IMPORT_REFERENCE (clinic_id, appointment_id);
