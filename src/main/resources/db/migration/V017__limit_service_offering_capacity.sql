DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM SERVICE_OFFERING
        WHERE capacity < 1 OR capacity > 10
    ) THEN
        RAISE EXCEPTION
            'SERVICE_OFFERING contains capacity outside the supported range 1..10';
    END IF;
END
$$;

ALTER TABLE SERVICE_OFFERING
    DROP CONSTRAINT chk_service_offering_capacity;

ALTER TABLE SERVICE_OFFERING
    ADD CONSTRAINT chk_service_offering_capacity
        CHECK (capacity BETWEEN 1 AND 10);
