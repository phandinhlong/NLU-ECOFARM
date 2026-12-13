-- liquibase formatted sql

-- changeset thaniel:002-seed-roles-users splitStatements:false
-- comment: Seed 6 roles, 6 users (mat khau Ecofarm@123) va gan user_roles. Idempotent.

DO $$
DECLARE
    v_now BIGINT := (EXTRACT(EPOCH FROM CURRENT_TIMESTAMP) * 1000)::BIGINT;
BEGIN
    -- Roles (khop RoleEnum: USER, ADMIN, ENGINEER, FARMER, QUALITY_CONTROL, PACKER)
    INSERT INTO roles (role_name, version, is_active, created_at, updated_at) VALUES
        ('USER', 0, TRUE, v_now, v_now),
        ('ADMIN', 0, TRUE, v_now, v_now),
        ('ENGINEER', 0, TRUE, v_now, v_now),
        ('FARMER', 0, TRUE, v_now, v_now),
        ('QUALITY_CONTROL', 0, TRUE, v_now, v_now),
        ('PACKER', 0, TRUE, v_now, v_now)
    ON CONFLICT (role_name) DO NOTHING;

    -- Users (cot password; mat khau: Ecofarm@123)
    INSERT INTO users (email, password, full_name, version, is_active, created_at, updated_at) VALUES
        ('systemadmin@gmail.com', 'bveYDLSZX7iMV3dtkAuMsQ==$mX4hO4tX+aCRJ4nOmesobBxdPMHUhcOViHk3SlW7ncU=', 'System Admin', 0, TRUE, v_now, v_now),
        ('farmer@ecofarm.com', 'j4BvA2M26CHegOLFxkPYIw==$SpkONogrSukBeg40qmQusdI2wuvEDkRtVXNU91BIi/U=', 'Nguyễn Văn Nông', 0, TRUE, v_now, v_now),
        ('engineer@ecofarm.com', 'I1Mn82EJDODQi9hKM24v6A==$bcMBxcRKmX6zJgH+UYqLkEkCEChk4E1SNYBX3drrqek=', 'Trần Kỹ Sư', 0, TRUE, v_now, v_now),
        ('qc@ecofarm.com', 'QF9PFBtPI0KIXfRj+yRNDg==$bm4CRdDsIwlyJW3eZHEjGIaKBsrJhmB3gnyqN/OHAMg=', 'Lê Chất Lượng', 0, TRUE, v_now, v_now),
        ('packer@ecofarm.com', 'w683isVxG+U9OcQVDVQ/hQ==$FydGiELQjJ0evb4fZhEx5RwdLXagMzSDhlhmMm2DES8=', 'Phạm Đóng Gói', 0, TRUE, v_now, v_now),
        ('user@ecofarm.com', 'VR8PoCjiOaaHMo6LkRKlgQ==$Y/hM2PiArxszKJgfVaJejEBTKmsyYh91PswUP6KYXaM=', 'Người Tiêu Dùng', 0, TRUE, v_now, v_now)
    ON CONFLICT (email) DO NOTHING;

    -- user_roles: (user_id, role_id), PK ca hai cot
    INSERT INTO user_roles (user_id, role_id)
    SELECT u.id, r.id
    FROM (VALUES ('systemadmin@gmail.com', 'ADMIN'),
                 ('farmer@ecofarm.com', 'FARMER'),
                 ('engineer@ecofarm.com', 'ENGINEER'),
                 ('qc@ecofarm.com', 'QUALITY_CONTROL'),
                 ('packer@ecofarm.com', 'PACKER'),
                 ('user@ecofarm.com', 'USER')) AS v(email, role_name)
    JOIN users u ON u.email = v.email
    JOIN roles r ON r.role_name = v.role_name
    ON CONFLICT (user_id, role_id) DO NOTHING;

    -- Dong bo sequence tranh duplicate key (user_roles khong co sequence)
    PERFORM setval(pg_get_serial_sequence('users', 'id'), GREATEST((SELECT COALESCE(MAX(id), 1) FROM users), 1), TRUE);
    PERFORM setval(pg_get_serial_sequence('roles', 'id'), GREATEST((SELECT COALESCE(MAX(id), 1) FROM roles), 1), TRUE);
END $$;

-- rollback: DELETE FROM user_roles WHERE user_id IN (SELECT id FROM users WHERE email IN ('systemadmin@gmail.com','farmer@ecofarm.com','engineer@ecofarm.com','qc@ecofarm.com','packer@ecofarm.com','user@ecofarm.com')); DELETE FROM users WHERE email IN ('systemadmin@gmail.com','farmer@ecofarm.com','engineer@ecofarm.com','qc@ecofarm.com','packer@ecofarm.com','user@ecofarm.com'); DELETE FROM roles WHERE role_name IN ('USER','ADMIN','ENGINEER','FARMER','QUALITY_CONTROL','PACKER');
