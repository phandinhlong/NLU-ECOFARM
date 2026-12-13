-- liquibase formatted sql

-- changeset thaniel:001-init-schema
-- comment: Initial schema - generated from JPA entities (BaseEntity + 21 @Entity). user_roles is the plain join table.

CREATE TABLE "users" (
    "id"         BIGSERIAL PRIMARY KEY,
    "version"    BIGINT  NOT NULL DEFAULT 0,
    "is_active"  BOOLEAN NOT NULL DEFAULT TRUE,
    "created_at" BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,
    "updated_at" BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,

    "full_name"  VARCHAR(255),
    "email"      VARCHAR(255) NOT NULL,
    "password"   VARCHAR(255) NOT NULL,
    CONSTRAINT "uk_users_email" UNIQUE ("email")
);

CREATE TABLE "roles" (
    "id"         BIGSERIAL PRIMARY KEY,
    "version"    BIGINT  NOT NULL DEFAULT 0,
    "is_active"  BOOLEAN NOT NULL DEFAULT TRUE,
    "created_at" BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,
    "updated_at" BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,

    "role_name"  VARCHAR(50) NOT NULL,
    CONSTRAINT "uk_roles_role_name" UNIQUE ("role_name")
);

-- Join table của User.roles (@ManyToMany @JoinTable) - không phải entity, không có cột BaseEntity.
CREATE TABLE "user_roles" (
    "user_id" BIGINT NOT NULL,
    "role_id" BIGINT NOT NULL,
    PRIMARY KEY ("user_id", "role_id")
);

CREATE TABLE "varieties" (
    "id"                         BIGSERIAL PRIMARY KEY,
    "version"                    BIGINT  NOT NULL DEFAULT 0,
    "is_active"                  BOOLEAN NOT NULL DEFAULT TRUE,
    "created_at"                 BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,
    "updated_at"                 BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,

    "code"                       VARCHAR(32) NOT NULL,
    "name"                       VARCHAR(128) NOT NULL,
    "days_pollination_to_harvest" INTEGER,
    "min_brix"                   DOUBLE PRECISION,
    "min_isolation_days"         INTEGER
);

CREATE TABLE "green_houses" (
    "id"         BIGSERIAL PRIMARY KEY,
    "version"    BIGINT  NOT NULL DEFAULT 0,
    "is_active"  BOOLEAN NOT NULL DEFAULT TRUE,
    "created_at" BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,
    "updated_at" BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,

    "code"       VARCHAR(32) NOT NULL,
    "name"       VARCHAR(128) NOT NULL,
    "gps_lat"    DOUBLE PRECISION,
    "gps_lng"    DOUBLE PRECISION,
    "area_m2"    DOUBLE PRECISION,
    "status"     VARCHAR(255)
);

CREATE TABLE "certificates" (
    "id"            BIGSERIAL PRIMARY KEY,
    "version"       BIGINT  NOT NULL DEFAULT 0,
    "is_active"     BOOLEAN NOT NULL DEFAULT TRUE,
    "created_at"    BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,
    "updated_at"    BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,

    "greenhouse_id" BIGINT,
    "cert_type"     VARCHAR(255) NOT NULL,
    "cert_no"       VARCHAR(255) NOT NULL,
    "valid_from"    DATE,
    "valid_to"      DATE,
    "file_key"      VARCHAR(255)
);

CREATE TABLE "batches" (
    "id"             BIGSERIAL PRIMARY KEY,
    "version"        BIGINT  NOT NULL DEFAULT 0,
    "is_active"      BOOLEAN NOT NULL DEFAULT TRUE,
    "created_at"     BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,
    "updated_at"     BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,

    "batch_code"     VARCHAR(255),
    "greenhouse_id"  BIGINT,
    "variety_id"     BIGINT,
    "status"         VARCHAR(255),
    "publish_public" BOOLEAN NOT NULL,
    "sow_date"       DATE,
    "harvest_date"   DATE,
    "salt_enc"       BIGINT,
    "created_by"     BIGINT,
    "activated_at"   BIGINT,
    CONSTRAINT "uk_batches_batch_code" UNIQUE ("batch_code")
);

CREATE TABLE "batch_assignments" (
    "id"          BIGSERIAL PRIMARY KEY,
    "version"     BIGINT  NOT NULL DEFAULT 0,
    "is_active"   BOOLEAN NOT NULL DEFAULT TRUE,
    "created_at"  BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,
    "updated_at"  BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,

    "batch_id"    BIGINT,
    "user_id"     BIGINT,
    "assigned_by" BIGINT
);

CREATE TABLE "cultivation_events" (
    "id"                  BIGSERIAL PRIMARY KEY,
    "version"             BIGINT  NOT NULL DEFAULT 0,
    "is_active"           BOOLEAN NOT NULL DEFAULT TRUE,
    "created_at"          BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,
    "updated_at"          BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,

    "batch_id"            BIGINT,
    "seq"                 INTEGER,
    "event_type"          VARCHAR(50),
    "payload"             TEXT,
    "event_hash"          VARCHAR(255),
    "status"              VARCHAR(50),
    "occurred_at"         BIGINT,
    "review_status"       VARCHAR(50),
    "reviewed_by"         BIGINT,
    "reviewed_at"         BIGINT,
    "reject_reason"       TEXT,
    "pending_approver_id" BIGINT,
    "amend_reason"        VARCHAR(50),
    "amend_note"          TEXT,
    "recorded_by"         BIGINT,
    "recorded_at"         BIGINT,
    "client_event_id"     VARCHAR(255),
    "amends_event_id"     BIGINT,
    CONSTRAINT "uk_cultivation_events_client_event_id" UNIQUE ("client_event_id")
);

CREATE TABLE "event_attachments" (
    "id"             BIGSERIAL PRIMARY KEY,
    "version"        BIGINT  NOT NULL DEFAULT 0,
    "is_active"      BOOLEAN NOT NULL DEFAULT TRUE,
    "created_at"     BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,
    "updated_at"     BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,

    "event_id"       BIGINT,
    "file_key"       VARCHAR(255) NOT NULL,
    "sha256"         VARCHAR(64) NOT NULL,
    "mime_type"      VARCHAR(255) NOT NULL,
    "captured_at"    BIGINT,
    "gps_lat"        NUMERIC(10,7),
    "gps_lng"        NUMERIC(10,7),
    "gps_accuracy_m" DOUBLE PRECISION
);

CREATE TABLE "batch_tasks" (
    "id"                  BIGSERIAL PRIMARY KEY,
    "version"             BIGINT  NOT NULL DEFAULT 0,
    "is_active"           BOOLEAN NOT NULL DEFAULT TRUE,
    "created_at"          BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,
    "updated_at"          BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,

    "batch_id"            BIGINT,
    "worker_id"           BIGINT,
    "task_type"           VARCHAR(50) NOT NULL,
    "note"                TEXT,
    "assigned_by"         BIGINT,
    "assigned_at"         BIGINT,
    "completed_at"        BIGINT,
    "status"              VARCHAR(50) NOT NULL,
    "event_id"            BIGINT,
    "completion_event_id" BIGINT
);

CREATE TABLE "ledger_records" (
    "id"           BIGSERIAL PRIMARY KEY,
    "version"      BIGINT  NOT NULL DEFAULT 0,
    "is_active"    BOOLEAN NOT NULL DEFAULT TRUE,
    "created_at"   BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,
    "updated_at"   BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,

    "event_id"     BIGINT,
    "tx_hash"      VARCHAR(255),
    "block_number" BIGINT,
    "status"       VARCHAR(255),
    "confirmed_at" BIGINT
);

CREATE TABLE "qc_records" (
    "id"                      BIGSERIAL PRIMARY KEY,
    "version"                 BIGINT  NOT NULL DEFAULT 0,
    "is_active"               BOOLEAN NOT NULL DEFAULT TRUE,
    "created_at"              BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,
    "updated_at"              BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,

    "batch_id"                BIGINT,
    "brix"                    DOUBLE PRECISION,
    "avg_weight_kg"           DOUBLE PRECISION,
    "passed"                  BOOLEAN,
    "inspected_by"            BIGINT,
    "inspected_at"            BIGINT,
    "attempt_number"          INTEGER,
    "failure_reason"          VARCHAR(255),
    "deficit_days"            INTEGER,
    "sample_brix"             TEXT,
    "sample_weights"          TEXT,
    "status"                  VARCHAR(255),
    "admin_decision"          VARCHAR(255),
    "admin_note"              TEXT,
    "reviewed_by"             BIGINT,
    "reviewed_at"             BIGINT,
    "client_event_id"         VARCHAR(255),
    "photo_hashes"            TEXT,
    "system_suggested_passed" BOOLEAN,
    "criteria_evaluation"     TEXT
);

CREATE TABLE "packages" (
    "id"           BIGSERIAL PRIMARY KEY,
    "version"      BIGINT  NOT NULL DEFAULT 0,
    "is_active"    BOOLEAN NOT NULL DEFAULT TRUE,
    "created_at"   BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,
    "updated_at"   BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,

    "batch_id"     BIGINT,
    "package_code" VARCHAR(255),
    "unit_count"   INTEGER,
    "packed_by"    BIGINT,
    "packed_at"    BIGINT,
    CONSTRAINT "uk_packages_package_code" UNIQUE ("package_code")
);

CREATE TABLE "qr_codes" (
    "id"             BIGSERIAL PRIMARY KEY,
    "version"        BIGINT  NOT NULL DEFAULT 0,
    "is_active"      BOOLEAN NOT NULL DEFAULT TRUE,
    "created_at"     BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,
    "updated_at"     BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,

    "package_id"     BIGINT,
    "code"           VARCHAR(255),
    "serial"         INTEGER,
    "status"         VARCHAR(255),
    "printed_at"     BIGINT,
    "scan_count"     INTEGER NOT NULL,
    "last_scanned_at" BIGINT,
    "reprint_count"  INTEGER NOT NULL,
    "signing_kid"    VARCHAR(32),
    "signed_payload" TEXT,
    "signature"      VARCHAR(128),
    "signed_at"      BIGINT,
    "signature_alg"  VARCHAR(32),
    CONSTRAINT "uk_qr_codes_code" UNIQUE ("code")
);

CREATE TABLE "qr_scan_logs" (
    "id"         BIGSERIAL PRIMARY KEY,
    "version"    BIGINT  NOT NULL DEFAULT 0,
    "is_active"  BOOLEAN NOT NULL DEFAULT TRUE,
    "created_at" BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,
    "updated_at" BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,

    "qr_code_id" BIGINT,
    "ip_addr"    VARCHAR(255),
    "user_agent" VARCHAR(255),
    "scanned_at" BIGINT NOT NULL
);

CREATE TABLE "recalls" (
    "id"             BIGSERIAL PRIMARY KEY,
    "version"        BIGINT  NOT NULL DEFAULT 0,
    "is_active"      BOOLEAN NOT NULL DEFAULT TRUE,
    "created_at"     BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,
    "updated_at"     BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,

    "reason"         TEXT NOT NULL,
    "batch_id"       BIGINT,
    "created_by"     BIGINT,
    "revoke_tx_hash" VARCHAR(255)
);

CREATE TABLE "shipments" (
    "id"            BIGSERIAL PRIMARY KEY,
    "version"       BIGINT  NOT NULL DEFAULT 0,
    "is_active"     BOOLEAN NOT NULL DEFAULT TRUE,
    "created_at"    BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,
    "updated_at"    BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,

    "batch_id"      BIGINT,
    "destination"   VARCHAR(255) NOT NULL,
    "vehicle_plate" VARCHAR(20) NOT NULL,
    "shipped_at"    BIGINT,
    "received_at"   BIGINT,
    "status"        VARCHAR(255),
    "note"          TEXT
);

CREATE TABLE "merkle_snapshots" (
    "id"          BIGSERIAL PRIMARY KEY,
    "version"     BIGINT  NOT NULL DEFAULT 0,
    "is_active"   BOOLEAN NOT NULL DEFAULT TRUE,
    "created_at"  BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,
    "updated_at"  BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,

    "merkle_root" VARCHAR(255) NOT NULL,
    "leaf_count"  INTEGER NOT NULL,
    "batch_id"    BIGINT
);

CREATE TABLE "anchors" (
    "id"                BIGSERIAL PRIMARY KEY,
    "version"           BIGINT  NOT NULL DEFAULT 0,
    "is_active"         BOOLEAN NOT NULL DEFAULT TRUE,
    "created_at"        BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,
    "updated_at"        BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,

    "snapshot_id"       BIGINT,
    "chain_id"          INTEGER,
    "contract_address"  VARCHAR(255),
    "tx_hash"           VARCHAR(255),
    "block_number"      BIGINT,
    "confirmations"     INTEGER NOT NULL,
    "status"            VARCHAR(255),
    "anchored_at"       BIGINT,
    "explorer_url"      VARCHAR(255)
);

CREATE TABLE "outbox_events" (
    "id"              BIGSERIAL PRIMARY KEY,
    "version"         BIGINT  NOT NULL DEFAULT 0,
    "is_active"       BOOLEAN NOT NULL DEFAULT TRUE,
    "created_at"      BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,
    "updated_at"      BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,

    "batch_id_hash"   VARCHAR(255) NOT NULL,
    "seq"             INTEGER NOT NULL,
    "event_data"      TEXT,
    "status"          VARCHAR(50) NOT NULL,
    "attempts"        INTEGER NOT NULL,
    "next_attempt_at" BIGINT,
    "event_id"        BIGINT,
    "target_chain"    VARCHAR(50) NOT NULL,
    CONSTRAINT "uk_outbox_events_batch_seq" UNIQUE ("batch_id_hash", "seq")
);

CREATE TABLE "audit_logs" (
    "id"         BIGSERIAL PRIMARY KEY,
    "version"    BIGINT  NOT NULL DEFAULT 0,
    "is_active"  BOOLEAN NOT NULL DEFAULT TRUE,
    "created_at" BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,
    "updated_at" BIGINT  NOT NULL DEFAULT (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT,

    "actor_id"   BIGINT,
    "action"     VARCHAR(255) NOT NULL,
    "entity"     VARCHAR(255) NOT NULL,
    "entity_id"  BIGINT NOT NULL,
    "detail"     TEXT,
    "ip_addr"    VARCHAR(255)
);

-- rollback: DROP TABLE IF EXISTS "audit_logs", "outbox_events", "anchors", "merkle_snapshots", "shipments", "recalls", "qr_scan_logs", "qr_codes", "packages", "qc_records", "ledger_records", "batch_tasks", "event_attachments", "cultivation_events", "batch_assignments", "batches", "certificates", "green_houses", "varieties", "user_roles", "roles", "users" CASCADE;
