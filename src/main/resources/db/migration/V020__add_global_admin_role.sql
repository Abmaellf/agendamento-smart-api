ALTER TABLE USERS
    DROP CONSTRAINT chk_users_role,
    ALTER COLUMN clinic_id DROP NOT NULL,
    ALTER COLUMN clinic_unit_id DROP NOT NULL;

ALTER TABLE USERS
    ADD CONSTRAINT chk_users_role CHECK (role IN ('ADMIN', 'USER', 'SUPER_ADMIN_GLOBAL')),
    ADD CONSTRAINT chk_global_user_tenant CHECK (
        (role = 'SUPER_ADMIN_GLOBAL' AND clinic_id IS NULL AND clinic_unit_id IS NULL)
        OR (role IN ('ADMIN', 'USER') AND clinic_id IS NOT NULL AND clinic_unit_id IS NOT NULL)
    );
