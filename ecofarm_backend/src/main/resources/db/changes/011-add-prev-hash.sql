--liquibase formatted sql

--changeset thaniel:011-add-prev-hash splitStatements:false
--validCheckSum: ANY
--comment: add prev_hash column and index for event chain verification

ALTER TABLE cultivation_events ADD COLUMN IF NOT EXISTS prev_hash VARCHAR(66);

CREATE INDEX IF NOT EXISTS idx_cultivation_events_prev_hash ON cultivation_events (prev_hash);

--rollback DROP INDEX IF EXISTS idx_cultivation_events_prev_hash;
--rollback ALTER TABLE cultivation_events DROP COLUMN IF EXISTS prev_hash;