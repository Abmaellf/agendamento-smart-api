ALTER TABLE PATIENT
    ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;

CREATE INDEX idx_patient_clinic_active ON PATIENT (clinic_id, active);
