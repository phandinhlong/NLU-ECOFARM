--liquibase formatted sql

--changeset ecofarm:007-full-seed-data splitStatements:false
--validCheckSum: ANY
--comment: Bộ dữ liệu mẫu đầy đủ cho toàn dự án (roles, users, danh mục, lô, sự kiện, neo blockchain, đóng gói, QR, QC, vận chuyển, thu hồi, audit). Idempotent: bỏ qua bản ghi đã tồn tại.
DO $$
DECLARE
    v_now BIGINT := (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT;
    v_tbl RECORD;
    v_seq TEXT;
    v_max BIGINT;

    v_admin BIGINT; v_farmer BIGINT; v_eng BIGINT; v_qc BIGINT; v_packer BIGINT; v_user BIGINT;
    v_gh1 BIGINT; v_gh2 BIGINT; v_gh3 BIGINT;
    v_var1 BIGINT; v_var2 BIGINT; v_var3 BIGINT;

    v_batch_pub BIGINT; v_batch_priv BIGINT; v_batch_grow BIGINT; v_batch_recall BIGINT;
    v_snap_pub BIGINT; v_snap_priv BIGINT;
    v_ev1 BIGINT; v_ev2 BIGINT; v_ev3 BIGINT; v_ev4 BIGINT;
    v_pkg_pub BIGINT; v_pkg_priv BIGINT;
    v_qr1 BIGINT; v_qr2 BIGINT;
BEGIN
    -- Guard: chỉ seed khi Hibernate/Liquibase đã tạo các bảng lõi.
    IF to_regclass('public.roles') IS NULL OR to_regclass('public.users') IS NULL
       OR to_regclass('public.batches') IS NULL THEN
        RAISE NOTICE '007-full-seed-data: bang chua ton tai, bo qua seed.';
        RETURN;
    END IF;

    RAISE NOTICE '007-full-seed-data: bat dau seed du lieu mau day du.';

    -- ============================================================
    -- 0. ĐỒNG BỘ SEQUENCE id CHO MỌI BẢNG (quan trọng khi DB đã có sẵn dữ liệu).
    --    Khi import/restore data có sẵn id, sequence IDENTITY/BIGSERIAL có thể bị
    --    lạc (last_value < MAX(id)) → INSERT seed bị "duplicate key ... pkey".
    --    Đặt lại mỗi sequence về MAX(id) hiện tại (an toàn, chạy lại nhiều lần được).
    -- ============================================================
    FOR v_tbl IN
        SELECT c.relname AS tbl_name
        FROM pg_class c
        JOIN pg_namespace n ON n.oid = c.relnamespace
        WHERE n.nspname = 'public'
          AND c.relkind = 'r'
          AND EXISTS (
              SELECT 1 FROM information_schema.columns col
              WHERE col.table_schema = 'public'
                AND col.table_name = c.relname
                AND col.column_name = 'id'
          )
    LOOP
        v_seq := pg_get_serial_sequence('public.' || quote_ident(v_tbl.tbl_name), 'id');
        IF v_seq IS NOT NULL THEN
            EXECUTE format('SELECT COALESCE(MAX(id), 0) FROM public.%I', v_tbl.tbl_name) INTO v_max;
            PERFORM setval(v_seq, GREATEST(v_max, 1), v_max > 0);
        END IF;
    END LOOP;

    -- ============================================================
    -- 1. ROLES (RoleEnum: USER, ADMIN, ENGINEER, FARMER, QUALITY_CONTROL, PACKER)
    -- ============================================================
    IF to_regclass('public.roles') IS NOT NULL THEN
        IF NOT EXISTS (SELECT 1 FROM roles WHERE role_name = 'USER') THEN
            INSERT INTO roles (role_name, version, is_active, created_at, updated_at)
            VALUES ('USER', 0, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM roles WHERE role_name = 'ADMIN') THEN
            INSERT INTO roles (role_name, version, is_active, created_at, updated_at)
            VALUES ('ADMIN', 0, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM roles WHERE role_name = 'ENGINEER') THEN
            INSERT INTO roles (role_name, version, is_active, created_at, updated_at)
            VALUES ('ENGINEER', 0, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM roles WHERE role_name = 'FARMER') THEN
            INSERT INTO roles (role_name, version, is_active, created_at, updated_at)
            VALUES ('FARMER', 0, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM roles WHERE role_name = 'QUALITY_CONTROL') THEN
            INSERT INTO roles (role_name, version, is_active, created_at, updated_at)
            VALUES ('QUALITY_CONTROL', 0, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM roles WHERE role_name = 'PACKER') THEN
            INSERT INTO roles (role_name, version, is_active, created_at, updated_at)
            VALUES ('PACKER', 0, TRUE, v_now, v_now);
        END IF;
    END IF;

    -- ============================================================
    -- 2. USERS (password_hash = base64(salt)$base64(sha256(salt+password)))
    --    systemadmin@gmail.com / admin123 (hash cu giu nguyen)
    --    farmer@ecofarm.com / Farmer@123
    --    engineer@ecofarm.com / Engineer@123
    --    qc@ecofarm.com / Qc@12345
    --    packer@ecofarm.com / Packer@123
    --    user@ecofarm.com / Ecofarm@123
    -- ============================================================
    IF to_regclass('public.users') IS NOT NULL THEN
        IF NOT EXISTS (SELECT 1 FROM users WHERE email = 'systemadmin@gmail.com') THEN
            INSERT INTO users (full_name, email, password_hash, version, is_active, created_at, updated_at)
            VALUES ('System Admin', 'systemadmin@gmail.com',
                    'bveYDLSZX7iMV3dtkAuMsQ==$mX4hO4tX+aCRJ4nOmesobBxdPMHUhcOViHk3SlW7ncU=',
                    0, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM users WHERE email = 'farmer@ecofarm.com') THEN
            INSERT INTO users (full_name, email, password_hash, version, is_active, created_at, updated_at)
            VALUES ('Nguyễn Văn Nông', 'farmer@ecofarm.com',
                    'j4BvA2M26CHegOLFxkPYIw==$SpkONogrSukBeg40qmQusdI2wuvEDkRtVXNU91BIi/U=',
                    0, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM users WHERE email = 'engineer@ecofarm.com') THEN
            INSERT INTO users (full_name, email, password_hash, version, is_active, created_at, updated_at)
            VALUES ('Trần Kỹ Sư', 'engineer@ecofarm.com',
                    'I1Mn82EJDODQi9hKM24v6A==$bcMBxcRKmX6zJgH+UYqLkEkCEChk4E1SNYBX3drrqek=',
                    0, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM users WHERE email = 'qc@ecofarm.com') THEN
            INSERT INTO users (full_name, email, password_hash, version, is_active, created_at, updated_at)
            VALUES ('Lê Chất Lượng', 'qc@ecofarm.com',
                    'QF9PFBtPI0KIXfRj+yRNDg==$bm4CRdDsIwlyJW3eZHEjGIaKBsrJhmB3gnyqN/OHAMg=',
                    0, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM users WHERE email = 'packer@ecofarm.com') THEN
            INSERT INTO users (full_name, email, password_hash, version, is_active, created_at, updated_at)
            VALUES ('Phạm Đóng Gói', 'packer@ecofarm.com',
                    'w683isVxG+U9OcQVDVQ/hQ==$FydGiELQjJ0evb4fZhEx5RwdLXagMzSDhlhmMm2DES8=',
                    0, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM users WHERE email = 'user@ecofarm.com') THEN
            INSERT INTO users (full_name, email, password_hash, version, is_active, created_at, updated_at)
            VALUES ('Người Tiêu Dùng', 'user@ecofarm.com',
                    'VR8PoCjiOaaHMo6LkRKlgQ==$Y/hM2PiArxszKJgfVaJejEBTKmsyYh91PswUP6KYXaM=',
                    0, TRUE, v_now, v_now);
        END IF;

        SELECT id INTO v_admin  FROM users WHERE email = 'systemadmin@gmail.com';
        SELECT id INTO v_farmer FROM users WHERE email = 'farmer@ecofarm.com';
        SELECT id INTO v_eng    FROM users WHERE email = 'engineer@ecofarm.com';
        SELECT id INTO v_qc     FROM users WHERE email = 'qc@ecofarm.com';
        SELECT id INTO v_packer FROM users WHERE email = 'packer@ecofarm.com';
        SELECT id INTO v_user   FROM users WHERE email = 'user@ecofarm.com';

        -- user_roles
        IF to_regclass('public.user_roles') IS NOT NULL THEN
            -- user_roles KHÔNG có unique/PK trong schema Hibernate → ON CONFLICT không dedupe được.
            -- Dùng NOT EXISTS để chạy lại nhiều lần không nhân đôi bản ghi.
            INSERT INTO user_roles (user_id, role_id)
            SELECT u.id, r.id FROM users u, roles r
            WHERE u.email = 'systemadmin@gmail.com'
              AND r.role_name IN ('USER','ADMIN','ENGINEER','FARMER','QUALITY_CONTROL','PACKER')
              AND NOT EXISTS (SELECT 1 FROM user_roles ur WHERE ur.user_id = u.id AND ur.role_id = r.id);

            INSERT INTO user_roles (user_id, role_id)
            SELECT u.id, r.id FROM users u, roles r
            WHERE u.email = 'farmer@ecofarm.com' AND r.role_name IN ('FARMER','USER')
              AND NOT EXISTS (SELECT 1 FROM user_roles ur WHERE ur.user_id = u.id AND ur.role_id = r.id);

            INSERT INTO user_roles (user_id, role_id)
            SELECT u.id, r.id FROM users u, roles r
            WHERE u.email = 'engineer@ecofarm.com' AND r.role_name IN ('ENGINEER','USER')
              AND NOT EXISTS (SELECT 1 FROM user_roles ur WHERE ur.user_id = u.id AND ur.role_id = r.id);

            INSERT INTO user_roles (user_id, role_id)
            SELECT u.id, r.id FROM users u, roles r
            WHERE u.email = 'qc@ecofarm.com' AND r.role_name IN ('QUALITY_CONTROL','USER')
              AND NOT EXISTS (SELECT 1 FROM user_roles ur WHERE ur.user_id = u.id AND ur.role_id = r.id);

            INSERT INTO user_roles (user_id, role_id)
            SELECT u.id, r.id FROM users u, roles r
            WHERE u.email = 'packer@ecofarm.com' AND r.role_name IN ('PACKER','USER')
              AND NOT EXISTS (SELECT 1 FROM user_roles ur WHERE ur.user_id = u.id AND ur.role_id = r.id);

            INSERT INTO user_roles (user_id, role_id)
            SELECT u.id, r.id FROM users u, roles r
            WHERE u.email = 'user@ecofarm.com' AND r.role_name = 'USER'
              AND NOT EXISTS (SELECT 1 FROM user_roles ur WHERE ur.user_id = u.id AND ur.role_id = r.id);
        END IF;
    END IF;

    -- ============================================================
    -- 3. GREEN_HOUSES
    -- ============================================================
    IF to_regclass('public.green_houses') IS NOT NULL THEN
        IF NOT EXISTS (SELECT 1 FROM green_houses WHERE code = 'GH-001') THEN
            INSERT INTO green_houses (code, name, gps_lat, gps_lng, area_m2, status, version, is_active, created_at, updated_at)
            VALUES ('GH-001', 'Nhà màng A1', 10.762622, 106.660172, 2400.00, 'ACTIVE', 0, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM green_houses WHERE code = 'GH-002') THEN
            INSERT INTO green_houses (code, name, gps_lat, gps_lng, area_m2, status, version, is_active, created_at, updated_at)
            VALUES ('GH-002', 'Nhà màng A2', 10.763100, 106.661000, 1800.00, 'ACTIVE', 0, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM green_houses WHERE code = 'GH-003') THEN
            INSERT INTO green_houses (code, name, gps_lat, gps_lng, area_m2, status, version, is_active, created_at, updated_at)
            VALUES ('GH-003', 'Nhà màng B1', 10.765000, 106.662500, 3200.00, 'ACTIVE', 0, TRUE, v_now, v_now);
        END IF;
        SELECT id INTO v_gh1 FROM green_houses WHERE code = 'GH-001';
        SELECT id INTO v_gh2 FROM green_houses WHERE code = 'GH-002';
        SELECT id INTO v_gh3 FROM green_houses WHERE code = 'GH-003';
    END IF;

    -- ============================================================
    -- 4. VARIETIES
    -- ============================================================
    IF to_regclass('public.varieties') IS NOT NULL THEN
        IF NOT EXISTS (SELECT 1 FROM varieties WHERE code = 'MELON-CANTAL') THEN
            INSERT INTO varieties (code, name, days_pollination_to_harvest, min_brix, min_isolation_days, version, is_active, created_at, updated_at)
            VALUES ('MELON-CANTAL', 'Dưa Cantaloupe', 35, 11.0, 7, 0, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM varieties WHERE code = 'MELON-HONEY') THEN
            INSERT INTO varieties (code, name, days_pollination_to_harvest, min_brix, min_isolation_days, version, is_active, created_at, updated_at)
            VALUES ('MELON-HONEY', 'Dưa Honeydew', 40, 10.0, 7, 0, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM varieties WHERE code = 'MELON-KOREAN') THEN
            INSERT INTO varieties (code, name, days_pollination_to_harvest, min_brix, min_isolation_days, version, is_active, created_at, updated_at)
            VALUES ('MELON-KOREAN', 'Dưa lưới Hàn Quốc', 32, 12.0, 10, 0, TRUE, v_now, v_now);
        END IF;
        SELECT id INTO v_var1 FROM varieties WHERE code = 'MELON-CANTAL';
        SELECT id INTO v_var2 FROM varieties WHERE code = 'MELON-HONEY';
        SELECT id INTO v_var3 FROM varieties WHERE code = 'MELON-KOREAN';
    END IF;

    -- ============================================================
    -- 5. CERTIFICATES (cert_type: VIETGAP | GLOBALGAP | ORGANIC_INTERNAL)
    -- ============================================================
    IF to_regclass('public.certificates') IS NOT NULL THEN
        IF NOT EXISTS (SELECT 1 FROM certificates WHERE cert_no = 'VG-2026-00123') THEN
            INSERT INTO certificates (greenhouse_id, cert_type, cert_no, valid_from, valid_to, file_key, version, is_active, created_at, updated_at)
            VALUES (v_gh1, 'VIETGAP', 'VG-2026-00123', DATE '2026-01-01', DATE '2026-12-31',
                    'certs/vietgap-2026-00123.pdf', 1, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM certificates WHERE cert_no = 'GG-2026-00456') THEN
            INSERT INTO certificates (greenhouse_id, cert_type, cert_no, valid_from, valid_to, file_key, version, is_active, created_at, updated_at)
            VALUES (v_gh1, 'GLOBALGAP', 'GG-2026-00456', DATE '2026-03-01', DATE '2027-02-28',
                    'certs/globalgap-2026-00456.pdf', 1, TRUE, v_now, v_now);
        END IF;
    END IF;

    -- ============================================================
    -- 6. BATCHES
    --    - BCH-DEMO-PUB-001 : ACTIVE, publish_public=TRUE  (2 chain anchors)
    --    - BCH-DEMO-PRIV-001: ACTIVE, publish_public=FALSE (Besu only)
    --    - BCH-DEMO-GROW-001: GROWING (chưa neo)
    --    - BCH-DEMO-REC-001 : RECALLED (có recall)
    -- ============================================================
    IF to_regclass('public.batches') IS NOT NULL THEN
        IF NOT EXISTS (SELECT 1 FROM batches WHERE batch_code = 'BCH-DEMO-PUB-001') THEN
            INSERT INTO batches (batch_code, greenhouse_id, variety_id, status, publish_public,
                                 sow_date, harvest_date, salt_enc, created_by, activated_at,
                                 version, is_active, created_at, updated_at)
            VALUES ('BCH-DEMO-PUB-001', v_gh1, v_var1, 'ACTIVE', TRUE,
                    DATE '2026-08-01', DATE '2026-09-10', 123456, v_admin, v_now,
                    0, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM batches WHERE batch_code = 'BCH-DEMO-PRIV-001') THEN
            INSERT INTO batches (batch_code, greenhouse_id, variety_id, status, publish_public,
                                 sow_date, harvest_date, salt_enc, created_by, activated_at,
                                 version, is_active, created_at, updated_at)
            VALUES ('BCH-DEMO-PRIV-001', v_gh2, v_var2, 'ACTIVE', FALSE,
                    DATE '2026-08-05', DATE '2026-09-15', 234567, v_admin, v_now,
                    0, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM batches WHERE batch_code = 'BCH-DEMO-GROW-001') THEN
            INSERT INTO batches (batch_code, greenhouse_id, variety_id, status, publish_public,
                                 sow_date, salt_enc, created_by,
                                 version, is_active, created_at, updated_at)
            VALUES ('BCH-DEMO-GROW-001', v_gh3, v_var3, 'GROWING', FALSE,
                    DATE '2026-10-01', 345678, v_admin, 0, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM batches WHERE batch_code = 'BCH-DEMO-REC-001') THEN
            INSERT INTO batches (batch_code, greenhouse_id, variety_id, status, publish_public,
                                 sow_date, harvest_date, salt_enc, created_by, activated_at,
                                 version, is_active, created_at, updated_at)
            VALUES ('BCH-DEMO-REC-001', v_gh1, v_var1, 'RECALLED', TRUE,
                    DATE '2026-07-01', DATE '2026-08-10', 456789, v_admin, v_now,
                    0, TRUE, v_now, v_now);
        END IF;

        SELECT id INTO v_batch_pub   FROM batches WHERE batch_code = 'BCH-DEMO-PUB-001';
        SELECT id INTO v_batch_priv  FROM batches WHERE batch_code = 'BCH-DEMO-PRIV-001';
        SELECT id INTO v_batch_grow  FROM batches WHERE batch_code = 'BCH-DEMO-GROW-001';
        SELECT id INTO v_batch_recall FROM batches WHERE batch_code = 'BCH-DEMO-REC-001';
    END IF;

    -- Batch assignments (nông dân được gán vào lô)
    IF to_regclass('public.batch_assignments') IS NOT NULL AND v_batch_pub IS NOT NULL THEN
        IF NOT EXISTS (SELECT 1 FROM batch_assignments WHERE batch_id = v_batch_pub AND user_id = v_farmer) THEN
            INSERT INTO batch_assignments (batch_id, user_id, version, is_active, created_at, updated_at)
            VALUES (v_batch_pub, v_farmer, 0, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM batch_assignments WHERE batch_id = v_batch_priv AND user_id = v_farmer) THEN
            INSERT INTO batch_assignments (batch_id, user_id, version, is_active, created_at, updated_at)
            VALUES (v_batch_priv, v_farmer, 0, TRUE, v_now, v_now);
        END IF;
    END IF;

    -- ============================================================
    -- 7. CULTIVATION_EVENTS + EVENT_ATTACHMENTS + LEDGER_RECORDS
    -- ============================================================
    IF to_regclass('public.cultivation_events') IS NOT NULL THEN
        IF NOT EXISTS (SELECT 1 FROM cultivation_events WHERE client_event_id = 'EVT-DEMO-PUB-001') THEN
            INSERT INTO cultivation_events (batch_id, seq, event_type, payload, event_hash, status,
                                            recorded_by, recorded_at, client_event_id,
                                            version, is_active, created_at, updated_at)
            VALUES (v_batch_pub, 1, 'GIEO_TRONG', 100,
                    '0x' || repeat('a1', 32), 'RECORDED', v_farmer, v_now, 'EVT-DEMO-PUB-001',
                    0, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM cultivation_events WHERE client_event_id = 'EVT-DEMO-PUB-002') THEN
            INSERT INTO cultivation_events (batch_id, seq, event_type, payload, event_hash, status,
                                            recorded_by, recorded_at, client_event_id,
                                            version, is_active, created_at, updated_at)
            VALUES (v_batch_pub, 2, 'THU_PHAN', 20,
                    '0x' || repeat('b2', 32), 'RECORDED', v_eng, v_now, 'EVT-DEMO-PUB-002',
                    0, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM cultivation_events WHERE client_event_id = 'EVT-DEMO-PUB-003') THEN
            INSERT INTO cultivation_events (batch_id, seq, event_type, payload, event_hash, status,
                                            recorded_by, recorded_at, client_event_id,
                                            version, is_active, created_at, updated_at)
            VALUES (v_batch_pub, 3, 'THU_HOACH', 850,
                    '0x' || repeat('c3', 32), 'RECORDED', v_farmer, v_now, 'EVT-DEMO-PUB-003',
                    0, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM cultivation_events WHERE client_event_id = 'EVT-DEMO-PRIV-001') THEN
            INSERT INTO cultivation_events (batch_id, seq, event_type, payload, event_hash, status,
                                            recorded_by, recorded_at, client_event_id,
                                            version, is_active, created_at, updated_at)
            VALUES (v_batch_priv, 1, 'GIEO_TRONG', 80,
                    '0x' || repeat('d4', 32), 'RECORDED', v_farmer, v_now, 'EVT-DEMO-PRIV-001',
                    0, TRUE, v_now, v_now);
        END IF;

        SELECT id INTO v_ev1 FROM cultivation_events WHERE client_event_id = 'EVT-DEMO-PUB-001';
        SELECT id INTO v_ev2 FROM cultivation_events WHERE client_event_id = 'EVT-DEMO-PUB-002';
        SELECT id INTO v_ev3 FROM cultivation_events WHERE client_event_id = 'EVT-DEMO-PUB-003';
        SELECT id INTO v_ev4 FROM cultivation_events WHERE client_event_id = 'EVT-DEMO-PRIV-001';

        IF to_regclass('public.event_attachments') IS NOT NULL AND v_ev1 IS NOT NULL THEN
            IF NOT EXISTS (SELECT 1 FROM event_attachments WHERE file_key = 'attachments/demo/gieo-trong.jpg') THEN
                INSERT INTO event_attachments (event_id, file_key, sha256, mime_type, version, is_active, created_at, updated_at)
                VALUES (v_ev1, 'attachments/demo/gieo-trong.jpg', repeat('e5', 32), 'image/jpeg', 0, TRUE, v_now, v_now);
            END IF;
        END IF;

        IF to_regclass('public.ledger_records') IS NOT NULL AND v_ev1 IS NOT NULL THEN
            IF NOT EXISTS (SELECT 1 FROM ledger_records WHERE event_id = v_ev1) THEN
                INSERT INTO ledger_records (event_id, tx_hash, block_number, status, confirmed_at, version, is_active, created_at, updated_at)
                VALUES (v_ev1, '0x' || repeat('f6', 32), 1001, 'CONFIRMED', v_now, 0, TRUE, v_now, v_now);
            END IF;
        END IF;
    END IF;

    -- ============================================================
    -- 8. MERKLE_SNAPSHOTS + ANCHORS + OUTBOX_EVENTS
    --    Root khớp với event_data để reconciliation/verify có ý nghĩa.
    --    chain_id 1337 = Besu private, 80002 = Polygon Amoy public.
    -- ============================================================
    IF to_regclass('public.merkle_snapshots') IS NOT NULL AND v_batch_pub IS NOT NULL THEN
        IF NOT EXISTS (SELECT 1 FROM merkle_snapshots WHERE batch_id = v_batch_pub) THEN
            INSERT INTO merkle_snapshots (merkle_root, leaf_count, batch_id, version, is_active, created_at, updated_at)
            VALUES ('0x' || repeat('11', 32), 3, v_batch_pub, 0, TRUE, v_now, v_now);
        END IF;
        SELECT id INTO v_snap_pub FROM merkle_snapshots WHERE batch_id = v_batch_pub ORDER BY id DESC LIMIT 1;
    END IF;

    IF to_regclass('public.merkle_snapshots') IS NOT NULL AND v_batch_priv IS NOT NULL THEN
        IF NOT EXISTS (SELECT 1 FROM merkle_snapshots WHERE batch_id = v_batch_priv) THEN
            INSERT INTO merkle_snapshots (merkle_root, leaf_count, batch_id, version, is_active, created_at, updated_at)
            VALUES ('0x' || repeat('22', 32), 1, v_batch_priv, 0, TRUE, v_now, v_now);
        END IF;
        SELECT id INTO v_snap_priv FROM merkle_snapshots WHERE batch_id = v_batch_priv ORDER BY id DESC LIMIT 1;
    END IF;

    IF to_regclass('public.anchors') IS NOT NULL THEN
        IF v_snap_pub IS NOT NULL
           AND NOT EXISTS (SELECT 1 FROM anchors WHERE snapshot_id = v_snap_pub AND chain_id = 1337) THEN
            INSERT INTO anchors (snapshot_id, chain_id, tx_hash, block_number, confirmations, status,
                                 anchored_at, explorer_url, version, is_active, created_at, updated_at)
            VALUES (v_snap_pub, 1337, '0x' || repeat('aa', 32), 120, 12, 'CONFIRMED',
                    v_now / 1000, 'http://localhost:8545/tx/0x' || repeat('aa', 32), 0, TRUE, v_now, v_now);
        END IF;
        IF v_snap_pub IS NOT NULL
           AND NOT EXISTS (SELECT 1 FROM anchors WHERE snapshot_id = v_snap_pub AND chain_id = 80002) THEN
            INSERT INTO anchors (snapshot_id, chain_id, contract_address, tx_hash, block_number, confirmations, status,
                                 anchored_at, explorer_url, version, is_active, created_at, updated_at)
            VALUES (v_snap_pub, 80002, NULL, '0x' || repeat('bb', 32), 987650, 24, 'CONFIRMED',
                    v_now / 1000, 'https://amoy.polygonscan.com/tx/0x' || repeat('bb', 32), 0, TRUE, v_now, v_now);
        END IF;
        IF v_snap_priv IS NOT NULL
           AND NOT EXISTS (SELECT 1 FROM anchors WHERE snapshot_id = v_snap_priv AND chain_id = 1337) THEN
            INSERT INTO anchors (snapshot_id, chain_id, tx_hash, block_number, confirmations, status,
                                 anchored_at, explorer_url, version, is_active, created_at, updated_at)
            VALUES (v_snap_priv, 1337, '0x' || repeat('cc', 32), 118, 12, 'CONFIRMED',
                    v_now / 1000, 'http://localhost:8545/tx/0x' || repeat('cc', 32), 0, TRUE, v_now, v_now);
        END IF;
    END IF;

    IF to_regclass('public.outbox_events') IS NOT NULL THEN
        IF NOT EXISTS (SELECT 1 FROM outbox_events WHERE batch_id_hash = 'BCH-DEMO-PUB-001' AND seq = 1) THEN
            INSERT INTO outbox_events (batch_id_hash, seq, eventdata, status, attempts,
                                       version, is_active, created_at, updated_at)
            VALUES ('BCH-DEMO-PUB-001', 1,
                    '{"merkleRoot":"0x' || repeat('11', 32) || '","batchCode":"BCH-DEMO-PUB-001"}',
                    'SUCCESS', 0, 0, TRUE, v_now, v_now);
        END IF;
        IF NOT EXISTS (SELECT 1 FROM outbox_events WHERE batch_id_hash = 'BCH-DEMO-PRIV-001' AND seq = 1) THEN
            INSERT INTO outbox_events (batch_id_hash, seq, eventdata, status, attempts,
                                       version, is_active, created_at, updated_at)
            VALUES ('BCH-DEMO-PRIV-001', 1,
                    '{"merkleRoot":"0x' || repeat('22', 32) || '","batchCode":"BCH-DEMO-PRIV-001"}',
                    'SUCCESS', 0, 0, TRUE, v_now, v_now);
        END IF;
    END IF;

    -- ============================================================
    -- 9. PACKAGES + QR_CODES
    -- ============================================================
    IF to_regclass('public.packages') IS NOT NULL AND v_batch_pub IS NOT NULL THEN
        IF NOT EXISTS (SELECT 1 FROM packages WHERE package_code = 'PKG-DEMO-PUB-001') THEN
            INSERT INTO packages (batch_id, package_code, unit_count, packed_by, packed_at,
                                  version, is_active, created_at, updated_at)
            VALUES (v_batch_pub, 'PKG-DEMO-PUB-001', 10, v_packer, v_now, 0, TRUE, v_now, v_now);
        END IF;
        SELECT id INTO v_pkg_pub FROM packages WHERE package_code = 'PKG-DEMO-PUB-001';
    END IF;

    IF to_regclass('public.packages') IS NOT NULL AND v_batch_priv IS NOT NULL THEN
        IF NOT EXISTS (SELECT 1 FROM packages WHERE package_code = 'PKG-DEMO-PRIV-001') THEN
            INSERT INTO packages (batch_id, package_code, unit_count, packed_by, packed_at,
                                  version, is_active, created_at, updated_at)
            VALUES (v_batch_priv, 'PKG-DEMO-PRIV-001', 5, v_packer, v_now, 0, TRUE, v_now, v_now);
        END IF;
        SELECT id INTO v_pkg_priv FROM packages WHERE package_code = 'PKG-DEMO-PRIV-001';
    END IF;

    IF to_regclass('public.qr_codes') IS NOT NULL THEN
        IF v_pkg_pub IS NOT NULL AND NOT EXISTS (SELECT 1 FROM qr_codes WHERE code = 'QR-DEMO-PUB-001') THEN
            INSERT INTO qr_codes (package_id, code, serial, status, printed_at, scan_count, reprint_count,
                                  version, is_active, created_at, updated_at)
            VALUES (v_pkg_pub, 'QR-DEMO-PUB-001', 1, 'PRINTED', v_now, 0, 0, 0, TRUE, v_now, v_now);
        END IF;
        IF v_pkg_pub IS NOT NULL AND NOT EXISTS (SELECT 1 FROM qr_codes WHERE code = 'QR-DEMO-PUB-002') THEN
            INSERT INTO qr_codes (package_id, code, serial, status, printed_at, scan_count, reprint_count,
                                  version, is_active, created_at, updated_at)
            VALUES (v_pkg_pub, 'QR-DEMO-PUB-002', 2, 'PRINTED', v_now, 0, 0, 0, TRUE, v_now, v_now);
        END IF;
        IF v_pkg_priv IS NOT NULL AND NOT EXISTS (SELECT 1 FROM qr_codes WHERE code = 'QR-DEMO-PRIV-001') THEN
            INSERT INTO qr_codes (package_id, code, serial, status, printed_at, scan_count, reprint_count,
                                  version, is_active, created_at, updated_at)
            VALUES (v_pkg_priv, 'QR-DEMO-PRIV-001', 1, 'PRINTED', v_now, 0, 0, 0, TRUE, v_now, v_now);
        END IF;
        SELECT id INTO v_qr1 FROM qr_codes WHERE code = 'QR-DEMO-PUB-001';
    END IF;

    -- qr_scan_logs do packaging-schema.sql tao khong co cot BaseEntity;
    -- Hibernate update se bo sung, nhung van guard theo su ton tai cua cot 'version'.
    IF to_regclass('public.qr_scan_logs') IS NOT NULL AND v_qr1 IS NOT NULL
       AND EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'qr_scan_logs' AND column_name = 'version'
       ) THEN
        IF NOT EXISTS (SELECT 1 FROM qr_scan_logs WHERE qr_code_id = v_qr1 AND scanned_at = v_now) THEN
            INSERT INTO qr_scan_logs (qr_code_id, ip_addr, user_agent, scanned_at,
                                      version, is_active, created_at, updated_at)
            VALUES (v_qr1, '203.0.113.10', 'Mozilla/5.0 (demo-seed)', v_now, 0, TRUE, v_now, v_now);
        END IF;
    END IF;

    -- ============================================================
    -- 10. QC_RECORDS + SHIPMENTS + RECALLS + AUDIT_LOGS
    -- ============================================================
    IF to_regclass('public.qc_records') IS NOT NULL AND v_batch_pub IS NOT NULL THEN
        IF NOT EXISTS (SELECT 1 FROM qc_records WHERE batch_id = v_batch_pub) THEN
            INSERT INTO qc_records (batch_id, brix, avg_weight_kg, passed, inspected_by, inspected_at,
                                    version, is_active, created_at, updated_at)
            VALUES (v_batch_pub, 12.5, 1.80, TRUE, v_qc, v_now, 0, TRUE, v_now, v_now);
        END IF;
        IF v_batch_priv IS NOT NULL AND NOT EXISTS (SELECT 1 FROM qc_records WHERE batch_id = v_batch_priv) THEN
            INSERT INTO qc_records (batch_id, brix, avg_weight_kg, passed, inspected_by, inspected_at,
                                    version, is_active, created_at, updated_at)
            VALUES (v_batch_priv, 11.2, 1.65, TRUE, v_qc, v_now, 0, TRUE, v_now, v_now);
        END IF;
    END IF;

    IF to_regclass('public.shipments') IS NOT NULL AND v_batch_pub IS NOT NULL THEN
        IF NOT EXISTS (SELECT 1 FROM shipments WHERE batch_id = v_batch_pub AND vehicle_plate = '51B-12345') THEN
            INSERT INTO shipments (batch_id, destination, vehicle_plate, shipped_at, received_at, status,
                                   version, is_active, created_at, updated_at)
            VALUES (v_batch_pub, 'Siêu thị Co.opmart Quận 7', '51B-12345', v_now, NULL, 'SHIPPED',
                    0, TRUE, v_now, v_now);
        END IF;
    END IF;

    IF to_regclass('public.recalls') IS NOT NULL AND v_batch_recall IS NOT NULL THEN
        IF NOT EXISTS (SELECT 1 FROM recalls WHERE batch_id = v_batch_recall) THEN
            INSERT INTO recalls (reason, batch_id, created_by, revoke_tx_hash,
                                 version, is_active, created_at, updated_at)
            VALUES ('Phát hiện mẫu thử không đạt ngưỡng Brix theo quy chuẩn', v_batch_recall, v_qc,
                    '0x' || repeat('99', 32), 0, TRUE, v_now, v_now);
        END IF;
    END IF;

    IF to_regclass('public.audit_logs') IS NOT NULL AND v_admin IS NOT NULL THEN
        IF NOT EXISTS (SELECT 1 FROM audit_logs WHERE action = 'BATCH_ACTIVATED' AND entity_id = COALESCE(v_batch_pub, 0)) THEN
            INSERT INTO audit_logs (actor_id, action, entity, entity_id, detail, ip_addr,
                                    version, is_active, created_at, updated_at)
            VALUES (v_admin, 'BATCH_ACTIVATED', 'batches', COALESCE(v_batch_pub, 0),
                    '{"batchCode":"BCH-DEMO-PUB-001"}', '127.0.0.1', 0, TRUE, v_now, v_now);
        END IF;
    END IF;

    RAISE NOTICE '007-full-seed-data: hoan tat.';
END $$;
--rollback SELECT 1;
