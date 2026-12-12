-- liquibase formatted sql

-- changeset thaniel:002-batch-task-cancel
-- comment: Track who cancelled a batch task and why

BEGIN;

ALTER TABLE "batch_tasks" ADD COLUMN "cancel_reason" TEXT;
ALTER TABLE "batch_tasks" ADD COLUMN "cancelled_by_user_id" BIGINT;
ALTER TABLE "batch_tasks" ADD COLUMN "cancelled_at" BIGINT;

COMMIT;
