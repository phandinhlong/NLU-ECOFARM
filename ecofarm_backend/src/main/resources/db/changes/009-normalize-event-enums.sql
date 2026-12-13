--liquibase formatted sql

--changeset ecofarm:009-normalize-event-enums splitStatements:false
--validCheckSum: ANY
--comment: Chuan hoa cac gia tri enum luu dang text sang ten hang Java Enum tuong ung.
--         (1) event_type/task_type: bo gia tri cu BRD (XUONG_GIONG, DO_BRIX...) va bo gia tri seed
--             (GIEO_HAT, GIEO_TRONG, CACH_LY, KIEM_DINH...) -> EventType tieng Anh.
--         (2) status: cac gia tri cu "RECORDED" / "Da xac thuc" -> CONFIRMED (EventChainStatus).
--         Idempotent: chay lai nhieu lan khong doi.
DO $$
BEGIN
    IF to_regclass('public.cultivation_events') IS NOT NULL THEN
        UPDATE cultivation_events SET event_type = 'SOWING'                WHERE event_type IN ('GIEO_HAT', 'GIEO_TRONG', 'XUONG_GIONG');
        UPDATE cultivation_events SET event_type = 'POLLINATION'           WHERE event_type = 'THU_PHAN';
        UPDATE cultivation_events SET event_type = 'FERTILIZE_IRRIGATE'    WHERE event_type = 'BON_PHAN_TUOI';
        UPDATE cultivation_events SET event_type = 'POLLINATION_ISOLATION' WHERE event_type IN ('CACH_LY', 'NGUNG_PHAN_CACH_LY');
        UPDATE cultivation_events SET event_type = 'BRIX_MEASUREMENT'      WHERE event_type = 'DO_BRIX';
        UPDATE cultivation_events SET event_type = 'QC'                    WHERE event_type = 'KIEM_DINH';
        UPDATE cultivation_events SET event_type = 'HARVEST'               WHERE event_type = 'THU_HOACH';
        UPDATE cultivation_events SET event_type = 'NOTE'                  WHERE event_type = 'GHI_CHU';

        UPDATE cultivation_events SET status = 'CONFIRMED' WHERE status IN ('RECORDED', 'Da xac thuc', 'Đã xác thực', 'DA_XAC_THUC');
    END IF;

    IF to_regclass('public.batch_tasks') IS NOT NULL THEN
        UPDATE batch_tasks SET task_type = 'SOWING'                WHERE task_type IN ('GIEO_HAT', 'GIEO_TRONG', 'XUONG_GIONG');
        UPDATE batch_tasks SET task_type = 'POLLINATION'           WHERE task_type = 'THU_PHAN';
        UPDATE batch_tasks SET task_type = 'FERTILIZE_IRRIGATE'    WHERE task_type = 'BON_PHAN_TUOI';
        UPDATE batch_tasks SET task_type = 'POLLINATION_ISOLATION' WHERE task_type IN ('CACH_LY', 'NGUNG_PHAN_CACH_LY');
        UPDATE batch_tasks SET task_type = 'BRIX_MEASUREMENT'      WHERE task_type = 'DO_BRIX';
        UPDATE batch_tasks SET task_type = 'QC'                    WHERE task_type = 'KIEM_DINH';
        UPDATE batch_tasks SET task_type = 'HARVEST'               WHERE task_type = 'THU_HOACH';
        UPDATE batch_tasks SET task_type = 'NOTE'                  WHERE task_type = 'GHI_CHU';
    END IF;
END $$;
--rollback SELECT 1;
