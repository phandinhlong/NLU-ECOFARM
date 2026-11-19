-- =============================================================================
-- SCRIPT KIỂM THỬ DỮ LIỆU MẪU ĐẦY ĐỦ (CHỈ ĐỌC - READ ONLY)
-- =============================================================================
-- Kiểm tra dữ liệu tạo bởi 000-full-seed-data.sql (và 006-blockchain-seed-data.sql).
-- Cách chạy: psql -U <user> -d <db> -f db/changes/007-full-seed-verify.sql
-- LƯU Ý: không phải Liquibase changeset, KHÔNG include vào master changelog.
-- =============================================================================

-- 1. Tổng quan số bản ghi theo bảng.
SELECT 'roles' AS bang, count(*) AS so_luong FROM roles
UNION ALL SELECT 'users', count(*) FROM users
UNION ALL SELECT 'user_roles', count(*) FROM user_roles
UNION ALL SELECT 'green_houses', count(*) FROM green_houses
UNION ALL SELECT 'varieties', count(*) FROM varieties
UNION ALL SELECT 'certificates', count(*) FROM certificates
UNION ALL SELECT 'batches', count(*) FROM batches
UNION ALL SELECT 'cultivation_events', count(*) FROM cultivation_events
UNION ALL SELECT 'merkle_snapshots', count(*) FROM merkle_snapshots
UNION ALL SELECT 'anchors', count(*) FROM anchors
UNION ALL SELECT 'outbox_events', count(*) FROM outbox_events
UNION ALL SELECT 'packages', count(*) FROM packages
UNION ALL SELECT 'qr_codes', count(*) FROM qr_codes
UNION ALL SELECT 'qc_records', count(*) FROM qc_records
UNION ALL SELECT 'shipments', count(*) FROM shipments
UNION ALL SELECT 'recalls', count(*) FROM recalls
UNION ALL SELECT 'audit_logs', count(*) FROM audit_logs
ORDER BY bang;

-- 2. Tài khoản demo (kiểm tra role gán đúng).
SELECT u.email, u.full_name, u.is_active,
       string_agg(r.role_name, ',' ORDER BY r.role_name) AS roles
FROM users u
LEFT JOIN user_roles ur ON ur.user_id = u.id
LEFT JOIN roles r ON r.id = ur.role_id
GROUP BY u.email, u.full_name, u.is_active
ORDER BY u.email;

-- 3. Lô demo + trạng thái neo public/private.
SELECT b.batch_code, b.status, b.publish_public, gh.code AS greenhouse, v.code AS variety,
       (SELECT count(*) FROM merkle_snapshots m WHERE m.batch_id = b.id) AS snapshots,
       (SELECT count(*) FROM anchors a JOIN merkle_snapshots m ON m.id = a.snapshot_id WHERE m.batch_id = b.id) AS anchors,
       (SELECT string_agg(a.chain_id::text, ',' ORDER BY a.chain_id)
        FROM anchors a JOIN merkle_snapshots m ON m.id = a.snapshot_id WHERE m.batch_id = b.id) AS chain_ids
FROM batches b
LEFT JOIN green_houses gh ON gh.id = b.greenhouse_id
LEFT JOIN varieties v ON v.id = b.variety_id
WHERE b.batch_code LIKE 'BCH-DEMO-%' OR b.batch_code LIKE 'DL-BCH-SEED-%'
ORDER BY b.batch_code;

-- 4. Anchor tách chain rõ ràng.
SELECT b.batch_code, a.chain_id,
       CASE WHEN a.chain_id = 80002 THEN 'PUBLIC (Polygon Amoy)'
            WHEN a.chain_id = 1337 OR a.chain_id IS NULL THEN 'PRIVATE (Besu)'
            ELSE 'UNKNOWN' END AS chain,
       a.status, a.confirmations, a.tx_hash
FROM anchors a
JOIN merkle_snapshots m ON m.id = a.snapshot_id
JOIN batches b ON b.id = m.batch_id
ORDER BY b.batch_code, a.chain_id;

-- 5. QR codes demo.
SELECT q.code, q.serial, q.status, p.package_code, b.batch_code
FROM qr_codes q
JOIN packages p ON p.id = q.package_id
JOIN batches b ON b.id = p.batch_id
WHERE q.code LIKE 'QR-DEMO-%' OR q.code LIKE 'QR-BCH-SEED-%'
ORDER BY q.code;

-- 6. Tổng hợp PASS/FAIL — tất cả phải TRUE.
SELECT 'du 6 role' AS check_name,
       (SELECT count(*) FROM roles WHERE role_name IN ('USER','ADMIN','ENGINEER','FARMER','QUALITY_CONTROL','PACKER')) = 6 AS pass
UNION ALL
SELECT 'du 6 user', (SELECT count(*) FROM users) = 6
UNION ALL
SELECT 'admin co đủ 6 role',
       (SELECT count(*) FROM user_roles ur JOIN users u ON u.id=ur.user_id WHERE u.email='systemadmin@gmail.com') = 6
UNION ALL
SELECT 'du 3 nha mang / 3 giong / 2 chung nhan',
       (SELECT count(*) FROM green_houses)=3 AND (SELECT count(*) FROM varieties)=3 AND (SELECT count(*) FROM certificates)=2
UNION ALL
SELECT 'lo public co anchor 2 chain (1337+80002)',
       (SELECT count(DISTINCT a.chain_id) FROM anchors a JOIN merkle_snapshots m ON m.id=a.snapshot_id JOIN batches b ON b.id=m.batch_id WHERE b.batch_code='BCH-DEMO-PUB-001') = 2
UNION ALL
SELECT 'lo private KHONG co anchor public',
       NOT EXISTS (SELECT 1 FROM anchors a JOIN merkle_snapshots m ON m.id=a.snapshot_id JOIN batches b ON b.id=m.batch_id WHERE b.batch_code='BCH-DEMO-PRIV-001' AND a.chain_id=80002)
UNION ALL
SELECT 'outbox deu SUCCESS (scheduler khong nhặt lai)',
       NOT EXISTS (SELECT 1 FROM outbox_events WHERE status <> 'SUCCESS')
UNION ALL
SELECT 'co QR demo + scan log',
       (SELECT count(*) FROM qr_codes WHERE code LIKE 'QR-DEMO-%') >= 3
       AND (SELECT count(*) FROM qr_scan_logs) >= 1
UNION ALL
SELECT 'co QC / shipment / recall / audit',
       (SELECT count(*) FROM qc_records)>=2 AND (SELECT count(*) FROM shipments)>=1
       AND (SELECT count(*) FROM recalls)>=1 AND (SELECT count(*) FROM audit_logs)>=1;
