-- Baseline do schema PostgreSQL atual.
--
-- Este arquivo substitui V001..V020 para uma instalação nova da simulação
-- não oficial. Não é uma migração de dados nem um caminho de upgrade para
-- bancos que já tenham o histórico anterior.

CREATE TABLE CLINIC (
    id UUID NOT NULL,
    code BIGINT NOT NULL,
    name VARCHAR(255) NOT NULL,
    created_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL
        DEFAULT (CURRENT_TIMESTAMP AT TIME ZONE 'UTC'),
    status VARCHAR(20) NOT NULL DEFAULT 'ATIVO',
    max_active_users INTEGER NOT NULL DEFAULT 2,

    CONSTRAINT pk_clinic PRIMARY KEY (id),
    CONSTRAINT uk_clinic_code UNIQUE (code),
    CONSTRAINT chk_clinic_status CHECK (status IN ('ATIVO', 'INATIVO', 'BLOQUEADA')),
    CONSTRAINT chk_clinic_max_active_users CHECK (max_active_users > 0)
);

CREATE TABLE CLINIC_UNIT (
    id UUID NOT NULL,
    clinic_id UUID NOT NULL,
    tenant_id UUID NOT NULL,
    name VARCHAR(255) NOT NULL,
    time_zone VARCHAR(80) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ATIVO',
    type VARCHAR(20) NOT NULL,

    CONSTRAINT pk_clinic_unit PRIMARY KEY (id),
    CONSTRAINT uk_clinic_unit_clinic_id UNIQUE (clinic_id, id),
    CONSTRAINT uk_clinic_unit_clinic_name UNIQUE (clinic_id, name),
    CONSTRAINT fk_clinic_unit_clinic
        FOREIGN KEY (clinic_id)
        REFERENCES CLINIC (id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT,
    CONSTRAINT chk_clinic_unit_status
        CHECK (status IN ('ATIVO', 'INATIVO', 'BLOQUEADA')),
    CONSTRAINT chk_clinic_unit_type
        CHECK (type IN ('MATRIZ', 'FILIAL'))
);

CREATE INDEX idx_clinic_unit_tenant ON CLINIC_UNIT (tenant_id);
CREATE UNIQUE INDEX uk_clinic_unit_single_matriz_per_clinic
    ON CLINIC_UNIT (clinic_id)
    WHERE type = 'MATRIZ';

CREATE TABLE USERS (
    id UUID NOT NULL,
    login VARCHAR(255) NOT NULL,
    password VARCHAR(255) NOT NULL,
    role VARCHAR(50) NOT NULL,
    clinic_id UUID NULL,
    clinic_unit_id UUID NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,

    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uk_users_clinic_id UNIQUE (clinic_id, id),
    CONSTRAINT chk_users_role
        CHECK (role IN ('ADMIN', 'USER', 'SUPER_ADMIN_GLOBAL')),
    CONSTRAINT chk_global_user_tenant CHECK (
        (role = 'SUPER_ADMIN_GLOBAL' AND clinic_id IS NULL AND clinic_unit_id IS NULL)
        OR (role IN ('ADMIN', 'USER') AND clinic_id IS NOT NULL AND clinic_unit_id IS NOT NULL)
    ),
    CONSTRAINT fk_users_clinic
        FOREIGN KEY (clinic_id)
        REFERENCES CLINIC (id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT,
    CONSTRAINT fk_users_clinic_unit_tenant
        FOREIGN KEY (clinic_id, clinic_unit_id)
        REFERENCES CLINIC_UNIT (clinic_id, id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT
);

CREATE UNIQUE INDEX uk_users_login ON USERS (LOWER(login));
CREATE UNIQUE INDEX uk_users_single_admin_per_clinic
    ON USERS (clinic_id)
    WHERE role = 'ADMIN';
CREATE INDEX idx_users_clinic ON USERS (clinic_id);
CREATE INDEX idx_users_clinic_unit ON USERS (clinic_id, clinic_unit_id);
CREATE INDEX idx_users_clinic_role_active ON USERS (clinic_id, role, active);

CREATE TABLE PATIENT (
    id UUID NOT NULL,
    code BIGINT NOT NULL,
    name VARCHAR(255) NOT NULL,
    created_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL
        DEFAULT (CURRENT_TIMESTAMP AT TIME ZONE 'UTC'),
    clinic_id UUID NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,

    CONSTRAINT pk_patient PRIMARY KEY (id),
    CONSTRAINT uk_patient_code UNIQUE (code),
    CONSTRAINT uk_patient_clinic_id UNIQUE (clinic_id, id),
    CONSTRAINT fk_patient_clinic
        FOREIGN KEY (clinic_id)
        REFERENCES CLINIC (id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT
);

CREATE INDEX idx_patient_clinic_name ON PATIENT (clinic_id, name);
CREATE INDEX idx_patient_clinic_active ON PATIENT (clinic_id, active);

CREATE TABLE SERVICE_OFFERING (
    id UUID NOT NULL,
    clinic_id UUID NOT NULL,
    name VARCHAR(255) NOT NULL,
    duration_minutes INT NOT NULL,
    price DECIMAL(10, 2) NOT NULL,
    capacity INT NOT NULL,

    CONSTRAINT pk_service_offering PRIMARY KEY (id),
    CONSTRAINT uk_service_offering_clinic_id UNIQUE (clinic_id, id),
    CONSTRAINT uk_service_offering_clinic_name UNIQUE (clinic_id, name),
    CONSTRAINT fk_service_offering_clinic
        FOREIGN KEY (clinic_id)
        REFERENCES CLINIC (id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT,
    CONSTRAINT chk_service_offering_duration
        CHECK (duration_minutes BETWEEN 1 AND 480),
    CONSTRAINT chk_service_offering_price
        CHECK (price >= 0),
    CONSTRAINT chk_service_offering_capacity
        CHECK (capacity BETWEEN 1 AND 10)
);

CREATE TABLE PROFESSIONAL (
    id UUID NOT NULL,
    clinic_id UUID NOT NULL,
    name VARCHAR(255) NOT NULL,
    available_week_days VARCHAR(30) NOT NULL,
    unit_id UUID NOT NULL,
    user_id UUID NULL,
    type VARCHAR(30) NULL,

    CONSTRAINT pk_professional PRIMARY KEY (id),
    CONSTRAINT uk_professional_clinic_id UNIQUE (clinic_id, id),
    CONSTRAINT fk_professional_clinic
        FOREIGN KEY (clinic_id)
        REFERENCES CLINIC (id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT,
    CONSTRAINT fk_professional_unit_tenant
        FOREIGN KEY (clinic_id, unit_id)
        REFERENCES CLINIC_UNIT (clinic_id, id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT,
    CONSTRAINT fk_professional_user_tenant
        FOREIGN KEY (clinic_id, user_id)
        REFERENCES USERS (clinic_id, id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT,
    CONSTRAINT uk_professional_user UNIQUE (user_id),
    CONSTRAINT chk_professional_type
        CHECK (type IS NULL OR type IN ('ATENDENTE', 'ADMINISTRATIVO')),
    CONSTRAINT chk_professional_available_week_days
        CHECK (
            available_week_days = ''
            OR available_week_days ~
                '^[[:space:]]*[1-7]([[:space:]]*,[[:space:]]*[1-7])*[[:space:]]*$'
        )
);

CREATE INDEX idx_professional_clinic_name ON PROFESSIONAL (clinic_id, name);
CREATE INDEX idx_professional_unit ON PROFESSIONAL (clinic_id, unit_id);

CREATE TABLE PROFESSIONAL_SERVICE (
    professional_id UUID NOT NULL,
    service_id UUID NOT NULL,

    CONSTRAINT pk_professional_service
        PRIMARY KEY (professional_id, service_id),
    CONSTRAINT fk_professional_service_professional
        FOREIGN KEY (professional_id)
        REFERENCES PROFESSIONAL (id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT,
    CONSTRAINT fk_professional_service_service
        FOREIGN KEY (service_id)
        REFERENCES SERVICE_OFFERING (id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT
);

CREATE INDEX idx_professional_service_service
    ON PROFESSIONAL_SERVICE (service_id);

CREATE TABLE PATIENT_UNIT (
    patient_id UUID NOT NULL,
    unit_id UUID NOT NULL,

    CONSTRAINT pk_patient_unit PRIMARY KEY (patient_id, unit_id),
    CONSTRAINT fk_patient_unit_patient
        FOREIGN KEY (patient_id)
        REFERENCES PATIENT (id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT,
    CONSTRAINT fk_patient_unit_unit
        FOREIGN KEY (unit_id)
        REFERENCES CLINIC_UNIT (id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT
);

CREATE INDEX idx_patient_unit_unit ON PATIENT_UNIT (unit_id, patient_id);

CREATE FUNCTION enforce_patient_unit_same_clinic()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    patient_clinic_id UUID;
    unit_clinic_id UUID;
BEGIN
    SELECT clinic_id INTO patient_clinic_id
    FROM PATIENT
    WHERE id = NEW.patient_id;

    SELECT clinic_id INTO unit_clinic_id
    FROM CLINIC_UNIT
    WHERE id = NEW.unit_id;

    IF patient_clinic_id IS DISTINCT FROM unit_clinic_id THEN
        RAISE EXCEPTION 'Paciente e unidade devem pertencer à mesma clínica'
            USING ERRCODE = '23514';
    END IF;

    RETURN NEW;
END
$$;

CREATE TRIGGER trg_patient_unit_same_clinic
BEFORE INSERT OR UPDATE ON PATIENT_UNIT
FOR EACH ROW
EXECUTE FUNCTION enforce_patient_unit_same_clinic();

CREATE TABLE SERVICE_PACKAGE (
    id UUID NOT NULL,
    clinic_id UUID NOT NULL,
    tenant_id UUID NOT NULL,
    unit_id UUID NOT NULL,
    service_id UUID NOT NULL,
    created_by UUID NOT NULL,
    name VARCHAR(255) NOT NULL,
    description VARCHAR(2000) NULL,
    total_sessions INT NOT NULL,
    total_price DECIMAL(10, 2) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(6) WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_service_package PRIMARY KEY (id),
    CONSTRAINT uk_service_package_clinic_id UNIQUE (clinic_id, id),
    CONSTRAINT fk_service_package_clinic
        FOREIGN KEY (clinic_id)
        REFERENCES CLINIC (id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_service_package_unit_tenant
        FOREIGN KEY (clinic_id, unit_id)
        REFERENCES CLINIC_UNIT (clinic_id, id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_service_package_service_tenant
        FOREIGN KEY (clinic_id, service_id)
        REFERENCES SERVICE_OFFERING (clinic_id, id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT fk_service_package_created_by_tenant
        FOREIGN KEY (clinic_id, created_by)
        REFERENCES USERS (clinic_id, id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT chk_service_package_sessions CHECK (total_sessions > 0),
    CONSTRAINT chk_service_package_price CHECK (total_price >= 0)
);

CREATE INDEX idx_service_package_clinic_unit
    ON SERVICE_PACKAGE (clinic_id, unit_id);
CREATE INDEX idx_service_package_clinic_service
    ON SERVICE_PACKAGE (clinic_id, service_id);
CREATE INDEX idx_service_package_clinic_active
    ON SERVICE_PACKAGE (clinic_id, active);

CREATE TABLE SERVICE_PACKAGE_WEEK_DAY (
    service_package_id UUID NOT NULL,
    week_day VARCHAR(16) NOT NULL,
    CONSTRAINT pk_service_package_week_day
        PRIMARY KEY (service_package_id, week_day),
    CONSTRAINT fk_service_package_week_day_package
        FOREIGN KEY (service_package_id)
        REFERENCES SERVICE_PACKAGE (id)
        ON UPDATE RESTRICT ON DELETE RESTRICT,
    CONSTRAINT chk_service_package_week_day
        CHECK (week_day IN ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY',
                            'FRIDAY', 'SATURDAY', 'SUNDAY'))
);

CREATE TABLE PACKAGE_CONTRACT (
    id UUID NOT NULL,
    clinic_id UUID NOT NULL,
    package_id UUID NOT NULL,
    patient_id UUID NOT NULL,
    unit_id UUID NOT NULL,
    service_id UUID NOT NULL,
    total_sessions INT NOT NULL,
    total_price DECIMAL(10,2) NOT NULL,
    requested_start_date DATE NOT NULL,
    appointment_time TIME NOT NULL,
    effective_first_date DATE NOT NULL,
    effective_last_date DATE NOT NULL,
    idempotency_key VARCHAR(120) NOT NULL,
    created_by UUID NOT NULL,
    created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_package_contract PRIMARY KEY (id),
    CONSTRAINT uk_package_contract_idempotency UNIQUE (clinic_id, idempotency_key),
    CONSTRAINT fk_package_contract_clinic
        FOREIGN KEY (clinic_id) REFERENCES CLINIC (id),
    CONSTRAINT fk_package_contract_package
        FOREIGN KEY (package_id) REFERENCES SERVICE_PACKAGE (id),
    CONSTRAINT fk_package_contract_patient
        FOREIGN KEY (patient_id) REFERENCES PATIENT (id),
    CONSTRAINT fk_package_contract_unit
        FOREIGN KEY (unit_id) REFERENCES CLINIC_UNIT (id),
    CONSTRAINT fk_package_contract_service
        FOREIGN KEY (service_id) REFERENCES SERVICE_OFFERING (id),
    CONSTRAINT fk_package_contract_created_by
        FOREIGN KEY (created_by) REFERENCES USERS (id)
);

CREATE TABLE PACKAGE_CONTRACT_WEEK_DAY (
    contract_id UUID NOT NULL,
    week_day VARCHAR(16) NOT NULL,
    CONSTRAINT pk_package_contract_week_day PRIMARY KEY (contract_id, week_day),
    CONSTRAINT fk_package_contract_week_day
        FOREIGN KEY (contract_id)
        REFERENCES PACKAGE_CONTRACT (id)
        ON DELETE CASCADE
);

CREATE TABLE AUTH_SESSION (
    id UUID NOT NULL,
    user_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,

    CONSTRAINT pk_auth_session PRIMARY KEY (id),
    CONSTRAINT fk_auth_session_user
        FOREIGN KEY (user_id)
        REFERENCES USERS (id)
        ON UPDATE RESTRICT
        ON DELETE CASCADE
);

CREATE INDEX idx_auth_session_user ON AUTH_SESSION (user_id);
CREATE INDEX idx_auth_session_active ON AUTH_SESSION (id, revoked_at, expires_at);

CREATE TABLE AUTH_REFRESH_TOKEN (
    id UUID NOT NULL,
    session_id UUID NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,

    CONSTRAINT pk_auth_refresh_token PRIMARY KEY (id),
    CONSTRAINT uk_auth_refresh_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_auth_refresh_token_session
        FOREIGN KEY (session_id)
        REFERENCES AUTH_SESSION (id)
        ON UPDATE RESTRICT
        ON DELETE CASCADE
);

CREATE INDEX idx_auth_refresh_token_session ON AUTH_REFRESH_TOKEN (session_id);
CREATE INDEX idx_auth_refresh_token_lookup
    ON AUTH_REFRESH_TOKEN (token_hash, expires_at);

CREATE TABLE APPOINTMENT (
    id UUID NOT NULL,
    patient_id UUID NOT NULL,
    clinic_id UUID NOT NULL,
    unit_id UUID NOT NULL,
    service_id UUID NOT NULL,
    professional_id UUID NULL,
    created_by UUID NOT NULL,
    package_contract_id UUID NULL,

    starts_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    time_zone VARCHAR(80) NOT NULL,
    duration_minutes INT NOT NULL,
    price DECIMAL(10, 2) NOT NULL,
    idempotency_key VARCHAR(120) NULL,

    pathology JSONB NOT NULL,
    appointment_date TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    hours TIME(6) WITHOUT TIME ZONE NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'AGENDADO',
    variant VARCHAR(50) NULL,

    created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP(6) WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT pk_appointment PRIMARY KEY (id),
    CONSTRAINT uk_appointment_clinic_idempotency
        UNIQUE (clinic_id, idempotency_key),
    CONSTRAINT uk_appointment_clinic_id UNIQUE (clinic_id, id),
    CONSTRAINT fk_appointment_clinic
        FOREIGN KEY (clinic_id)
        REFERENCES CLINIC (id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT,
    CONSTRAINT fk_appointment_patient_tenant
        FOREIGN KEY (clinic_id, patient_id)
        REFERENCES PATIENT (clinic_id, id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT,
    CONSTRAINT fk_appointment_unit_tenant
        FOREIGN KEY (clinic_id, unit_id)
        REFERENCES CLINIC_UNIT (clinic_id, id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT,
    CONSTRAINT fk_appointment_service_tenant
        FOREIGN KEY (clinic_id, service_id)
        REFERENCES SERVICE_OFFERING (clinic_id, id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT,
    CONSTRAINT fk_appointment_professional_tenant
        FOREIGN KEY (clinic_id, professional_id)
        REFERENCES PROFESSIONAL (clinic_id, id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT,
    CONSTRAINT fk_appointment_created_by_tenant
        FOREIGN KEY (clinic_id, created_by)
        REFERENCES USERS (clinic_id, id)
        ON UPDATE RESTRICT
        ON DELETE RESTRICT,
    CONSTRAINT fk_appointment_package_contract
        FOREIGN KEY (package_contract_id)
        REFERENCES PACKAGE_CONTRACT (id),
    CONSTRAINT chk_appointment_duration
        CHECK (duration_minutes BETWEEN 1 AND 480),
    CONSTRAINT chk_appointment_price
        CHECK (price >= 0),
    CONSTRAINT chk_appointment_status
        CHECK (status IN ('AGENDADO', 'ATENDENDO', 'CANCELADO', 'FALTA', 'FINALIZADO')
    )
);

CREATE INDEX idx_appointment_clinic_start
    ON APPOINTMENT (clinic_id, starts_at);
CREATE INDEX idx_appointment_unit_start
    ON APPOINTMENT (clinic_id, unit_id, starts_at);
CREATE INDEX idx_appointment_professional_start
    ON APPOINTMENT (clinic_id, professional_id, starts_at);
CREATE INDEX idx_appointment_patient_start
    ON APPOINTMENT (clinic_id, patient_id, starts_at);
CREATE INDEX idx_appointment_service ON APPOINTMENT (service_id);
CREATE INDEX idx_appointment_created_by ON APPOINTMENT (created_by);
CREATE INDEX idx_appointment_package_contract
    ON APPOINTMENT (clinic_id, package_contract_id);
CREATE INDEX idx_appointment_status_start
    ON APPOINTMENT (status, starts_at);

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
