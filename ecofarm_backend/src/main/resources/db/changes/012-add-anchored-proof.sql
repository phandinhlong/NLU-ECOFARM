--liquibase formatted sql

--changeset ecofarm:012-add-anchored-proof splitStatements:false
--validCheckSum: ANY
--comment: Add anchored flag and merkle_proof for batch anchoring

DO $$
BEGIN
    IF to_regclass('public.cultivation_events') IS NOT NULL THEN
        -- anchored flag: whether this event has been included in a Polygon Merkle batch
        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'cultivation_events' AND column_name = 'anchored'
        ) THEN
            ALTER TABLE cultivation_events ADD COLUMN anchored BOOLEAN DEFAULT FALSE;
        END IF;

        -- merkle_proof: JSON array of sibling hashes for this leaf (bottom-up to root)
        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'cultivation_events' AND column_name = 'merkle_proof'
        ) THEN
            ALTER TABLE cultivation_events ADD COLUMN merkle_proof JSONB;
        END IF;

        -- Index for finding unanchored events
        IF NOT EXISTS (
            SELECT 1 FROM pg_indexes
            WHERE schemaname = 'public' AND tablename = 'cultivation_events' AND indexname = 'idx_cultivation_events_anchored'
        ) THEN
            CREATE INDEX idx_cultivation_events_anchored ON cultivation_events (anchored) WHERE anchored = FALSE;
        END IF;
    END IF;
END $$;

--rollback ALTER TABLE cultivation_events DROP COLUMN IF EXISTS anchored;
--rollback ALTER TABLE cultivation_events DROP COLUMN IF EXISTS merkle_proof;
--rollback DROP INDEX IF EXISTS idx_cultivation_events_anchored;