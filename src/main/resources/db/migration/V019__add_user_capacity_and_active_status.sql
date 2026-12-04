ALTER TABLE CLINIC
    ADD COLUMN max_active_users INTEGER NOT NULL DEFAULT 2,
    ADD CONSTRAINT chk_clinic_max_active_users CHECK (max_active_users > 0);

ALTER TABLE USERS
    ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;

CREATE INDEX idx_users_clinic_role_active ON USERS (clinic_id, role, active);
