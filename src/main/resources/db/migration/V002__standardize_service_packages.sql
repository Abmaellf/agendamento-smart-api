-- CLINIC_UNIT has no creation timestamp: assign existing units by UUID order.
ALTER TABLE CLINIC_UNIT ADD COLUMN code VARCHAR(32);
WITH numbered AS (
    SELECT id, row_number() OVER (PARTITION BY clinic_id ORDER BY id) AS ordinal
    FROM CLINIC_UNIT
)
UPDATE CLINIC_UNIT AS unit
   SET code = lpad(numbered.ordinal::text, greatest(3, length(numbered.ordinal::text)), '0')
  FROM numbered WHERE unit.id = numbered.id;
ALTER TABLE CLINIC_UNIT ALTER COLUMN code SET NOT NULL;
ALTER TABLE CLINIC_UNIT ADD CONSTRAINT chk_clinic_unit_code_format CHECK (code ~ '^[0-9]{3,}$');
ALTER TABLE CLINIC_UNIT ADD CONSTRAINT uk_clinic_unit_clinic_code UNIQUE (clinic_id, code);

-- Serialize each clinic's inserts before reading its current maximum.
CREATE OR REPLACE FUNCTION assign_clinic_unit_code()
RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE next_code bigint;
BEGIN
    PERFORM pg_advisory_xact_lock(hashtextextended(NEW.clinic_id::text, 0));
    SELECT coalesce(max(code::bigint), 0) + 1 INTO next_code
      FROM CLINIC_UNIT WHERE clinic_id = NEW.clinic_id;
    NEW.code := lpad(next_code::text, greatest(3, length(next_code::text)), '0');
    RETURN NEW;
END;
$$;
CREATE TRIGGER trg_assign_clinic_unit_code
BEFORE INSERT ON CLINIC_UNIT FOR EACH ROW EXECUTE FUNCTION assign_clinic_unit_code();

ALTER TABLE SERVICE_PACKAGE ADD COLUMN allow_week_day_edit BOOLEAN;
UPDATE SERVICE_PACKAGE SET allow_week_day_edit = TRUE;
ALTER TABLE SERVICE_PACKAGE ALTER COLUMN allow_week_day_edit SET DEFAULT FALSE;
ALTER TABLE SERVICE_PACKAGE ALTER COLUMN allow_week_day_edit SET NOT NULL;

ALTER TABLE PACKAGE_CONTRACT ADD COLUMN source_description VARCHAR(2000);
ALTER TABLE PACKAGE_CONTRACT ADD COLUMN source_allow_week_day_edit BOOLEAN;
ALTER TABLE PACKAGE_CONTRACT ADD COLUMN preview_fingerprint VARCHAR(64);
ALTER TABLE PACKAGE_CONTRACT ADD COLUMN request_hash VARCHAR(64);
ALTER TABLE PACKAGE_CONTRACT ADD COLUMN preview_json TEXT;
CREATE TABLE PACKAGE_CONTRACT_CONFIGURED_WEEK_DAY (
    contract_id UUID NOT NULL REFERENCES PACKAGE_CONTRACT(id) ON DELETE CASCADE,
    week_day VARCHAR(16) NOT NULL,
    CONSTRAINT pk_package_contract_configured_week_day PRIMARY KEY (contract_id, week_day)
);

CREATE TABLE SERVICE_PACKAGE_CREATE_REQUEST (
    clinic_id UUID NOT NULL REFERENCES CLINIC(id),
    idempotency_key VARCHAR(120) NOT NULL,
    created_by UUID NOT NULL REFERENCES USERS(id),
    payload_hash VARCHAR(64) NOT NULL,
    result_json TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_service_package_create_request PRIMARY KEY (clinic_id, idempotency_key)
);
