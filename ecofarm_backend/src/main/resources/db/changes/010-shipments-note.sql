--liquibase formatted sql

--changeset ecofarm:010-shipments-note splitStatements:false
--validCheckSum: ANY
--comment: Them cot note cho phieu xuat kho (module shipment) va chuan hoa status.
--         Idempotent: chay lai nhieu lan khong doi.
DO $$
BEGIN
    IF to_regclass('public.shipments') IS NOT NULL THEN
        ALTER TABLE shipments ADD COLUMN IF NOT EXISTS note TEXT;
        UPDATE shipments SET status = 'PENDING' WHERE status IS NULL OR btrim(status) = '';
    END IF;
END $$;
