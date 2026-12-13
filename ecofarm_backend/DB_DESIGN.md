# EcoFarm Database Design - Comprehensive Schema for Agricultural Traceability

## Executive Summary

This document describes the redesigned database schema supporting the complete agricultural workflow:
- **Crop lifecycle**: Seed → Seedling → Trellising → Topping → Flowering → Pollination → Fruit Set → Thinning → Growing → Netting → Sweetening → Harvest
- **VietGAP QC**: Multi-criteria sampling (brix, color, net density, weight), pre-harvest testing windows, pesticide isolation tracking
- **Farmer Task Management**: QR-based task assignment, completion tracking (50% continue next day), area-level QR codes
- **Management Dashboard**: Data ingestion → Analysis → Manager verification → On-site audit
- **Batch QR Codes**: Each batch gets QR; scan → login → authorized batch access (Farmer App flow)

---

## 1. Core Domain Entities (Existing - Enhanced)

### 1.1 Batch (Lô trồng) - Enhanced
```sql
batches (
  id BIGSERIAL PRIMARY KEY,
  batch_code VARCHAR(64) UNIQUE NOT NULL,        -- Mã lô: GH-2024-001
  greenhouse_id BIGINT REFERENCES green_houses(id),
  variety_id BIGINT REFERENCES varieties(id),
  status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',   -- Enum: DRAFT, SEED_SOWING, SEEDLING, TRELLISING, TOPPING, FLOWERING, POLLINATION, FRUIT_SET, FRUIT_THINNING, FRUIT_GROWING, NETTING, SWEETENING, HARVESTING, HARVESTED, QC_PENDING, QC_PASSED, QC_FAILED, ANCHORING, ACTIVE, SHIPPED, RECALLED, REJECTED
  publish_public BOOLEAN DEFAULT false,
  sow_date DATE,
  expected_harvest_date DATE,
  actual_harvest_date DATE,
  salt_enc BIGINT,                               -- For Merkle tree
  created_by BIGINT REFERENCES users(id),
  activated_at BIGINT,
  current_growth_stage VARCHAR(32),              -- Tracks sub-stage within status
  target_plant_count INT,                        -- Số cây mục tiêu
  actual_plant_count INT,                        -- Số cây thực tế
  planting_density DECIMAL(5,2),                 -- Mật độ trồng (cây/m²)
  trellis_type VARCHAR(32),                      -- Loại giàn dây: A-frame, vertical, etc.
  notes TEXT,
  created_at TIMESTAMP DEFAULT NOW(),
  updated_at TIMESTAMP DEFAULT NOW()
);
```

### 1.2 Greenhouse (Nhà kính/Khu vực) - Enhanced
```sql
green_houses (
  id BIGSERIAL PRIMARY KEY,
  code VARCHAR(32) UNIQUE NOT NULL,              -- Mã khu: NK-01
  name VARCHAR(128) NOT NULL,
  gps_lat DOUBLE PRECISION,
  gps_lng DOUBLE PRECISION,
  area_m2 DOUBLE PRECISION,
  status VARCHAR(32) DEFAULT 'ACTIVE',           -- ACTIVE, MAINTENANCE, INACTIVE
  manager_id BIGINT REFERENCES users(id),        -- Quản lý trực tiếp
  zone_type VARCHAR(32),                         -- SEEDLING, GROWING, QUARANTINE, HARVEST
  notes TEXT,
  created_at TIMESTAMP DEFAULT NOW(),
  updated_at TIMESTAMP DEFAULT NOW()
);
```

### 1.3 CultivationEvent (Nhật ký canh tác) - Enhanced
```sql
cultivation_events (
  id BIGSERIAL PRIMARY KEY,
  batch_id BIGINT REFERENCES batches(id),
  seq INT NOT NULL,
  event_type VARCHAR(64) NOT NULL,               -- Extended enum (see below)
  payload JSONB,                                 -- Structured data per event type
  event_hash VARCHAR(64),                        -- SHA-256 for Merkle
  status VARCHAR(32) DEFAULT 'PENDING',          -- PENDING, CONFIRMED, REJECTED, AMENDED
  occurred_at BIGINT NOT NULL,                   -- Unix millis
  review_status VARCHAR(32) DEFAULT 'UNREVIEWED',-- UNREVIEWED, APPROVED, REJECTED
  reviewed_by BIGINT REFERENCES users(id),
  reviewed_at BIGINT,
  reject_reason TEXT,
  pending_approver_id BIGINT REFERENCES users(id),
  amend_reason VARCHAR(64),
  amend_note TEXT,
  recorded_by BIGINT REFERENCES users(id),
  recorded_at BIGINT,
  client_event_id VARCHAR(128) UNIQUE,           -- Idempotency key from mobile
  amends_event_id BIGINT REFERENCES cultivation_events(id),
  gps_lat DOUBLE PRECISION,                      -- Where event recorded
  gps_lng DOUBLE PRECISION,
  device_info JSONB,                             -- Device ID, app version
  offline_sync_at BIGINT,                        -- When synced from offline
  created_at TIMESTAMP DEFAULT NOW(),
  updated_at TIMESTAMP DEFAULT NOW()
);
```

**Extended EventType Enum** (supports full workflow):
```
SEED_SOWING              -- Gieo hạt
SEEDLING_EMERGENCE       -- Lá thật xuất hiện (2-3 lá)
TRELLISING_START         -- Bắt đầu vào dây
VINE_TRAINING            -- Quấn dây
TOPPING                  -- Bấm ngọn (25-30 lá thật)
FLOWER_PRUNING           -- Tuyển bông
POLLINATION              -- Thụ phấn
FRUIT_SET_CONFIRMATION   -- Xác nhận đậu quả
FRUIT_THINNING           -- Tuyển trái (chọn quả tốt)
FRUIT_GROWING            -- Nuôi trái (tưới, bón, bảo vệ)
NETTING                  -- Lên lưới che
SWEETENING_START         -- Bắt đầu tạo ngọt (giảm nước, tăng potassium)
SWEETENING_MONITORING    -- Theo dõi độ ngọt (Brix)
HARVEST                  -- Thu hoạch
FERTILIZE                -- Bón phân
IRRIGATE                 -- Tưới nước
PEST_CONTROL             -- Phun thuốc bảo vệ
WEEDING                  -- Cỏ dại
NOTE                     -- Ghi chú chung
TASK_ASSIGNED            -- Giao việc cho nông dân
TASK_COMPLETED           -- Nông dân hoàn thành
TASK_PARTIAL             -- Nông dân làm 50% (tiếp tục ngày mai)
MANAGER_VERIFICATION     -- Quản lý kiểm tra thực tế
QC_SAMPLING              -- Lấy mẫu QC
QC_TESTING               -- Test mẫu (Brix, màu, trọng lượng)
QC_RESULT                -- Kết quả QC
PESTICIDE_ISOLATION      -- Cách ly thuốc bảo vệ
VIETGAP_COMPLIANCE_CHECK -- Kiểm tra tuân thủ VietGAP
```

---

## 2. New Domain Entities

### 2.1 CropCycle (Vụ vụ/Season) - Groups batches by season
```sql
crop_cycles (
  id BIGSERIAL PRIMARY KEY,
  code VARCHAR(32) UNIQUE NOT NULL,              -- VU-2024-SPRING
  name VARCHAR(128) NOT NULL,                    -- Vụ Xuân 2024
  start_date DATE NOT NULL,
  end_date DATE,
  status VARCHAR(32) DEFAULT 'PLANNING',         -- PLANNING, ACTIVE, COMPLETED, ARCHIVED
  target_yield_kg DECIMAL(10,2),
  actual_yield_kg DECIMAL(10,2),
  notes TEXT,
  created_at TIMESTAMP DEFAULT NOW(),
  updated_at TIMESTAMP DEFAULT NOW()
);

-- Link batch to crop cycle
ALTER TABLE batches ADD COLUMN crop_cycle_id BIGINT REFERENCES crop_cycles(id);
```

### 2.2 GrowthStageTemplate (Template các giai đoạn phát triển)
```sql
growth_stage_templates (
  id BIGSERIAL PRIMARY KEY,
  variety_id BIGINT REFERENCES varieties(id),    -- Null = áp dụng cho tất cả
  stage_code VARCHAR(32) NOT NULL,               -- SEEDLING, TRELLISING, TOPPING, etc.
  stage_name VARCHAR(128) NOT NULL,
  stage_order INT NOT NULL,
  min_days_from_sow INT,                         -- Tối thiểu ngày từ gieo
  max_days_from_sow INT,                         -- Tối đa ngày từ gieo
  target_leaf_count_min INT,                     -- Số lá tối thiểu (vd: 5-6 lá cho vào dây)
  target_leaf_count_max INT,                     -- Số lá tối đa (vd: 25-30 lá cho bấm ngọn)
  required_events JSONB,                         -- Các event bắt buộc trong giai đoạn này
  optional_events JSONB,                         -- Các event tùy chọn
  success_criteria JSONB,                        -- Tiêu chí chuyển giai đoạn tiếp theo
  notes TEXT,
  created_at TIMESTAMP DEFAULT NOW()
);

-- Default templates for common crops (tomato, cucumber, melon, etc.)
```

### 2.3 BatchGrowthStage (Theo dõi giai đoạn thực tế của từng lô)
```sql
batch_growth_stages (
  id BIGSERIAL PRIMARY KEY,
  batch_id BIGINT REFERENCES batches(id) ON DELETE CASCADE,
  template_id BIGINT REFERENCES growth_stage_templates(id),
  stage_code VARCHAR(32) NOT NULL,
  stage_name VARCHAR(128) NOT NULL,
  started_at BIGINT,                             -- Khi bắt đầu giai đoạn này
  completed_at BIGINT,                           -- Khi hoàn thành
  status VARCHAR(32) DEFAULT 'NOT_STARTED',      -- NOT_STARTED, IN_PROGRESS, COMPLETED, SKIPPED, DELAYED
  actual_leaf_count INT,                         -- Số lá thực tế khi chuyển
  days_from_sow INT,                             -- Số ngày từ gieo
  notes TEXT,
  created_at TIMESTAMP DEFAULT NOW(),
  updated_at TIMESTAMP DEFAULT NOW(),
  UNIQUE(batch_id, stage_code)
);
```

### 2.4 FarmerTask (Công việc giao cho nông dân)
```sql
farmer_tasks (
  id BIGSERIAL PRIMARY KEY,
  batch_id BIGINT REFERENCES batches(id) ON DELETE CASCADE,
  greenhouse_id BIGINT REFERENCES green_houses(id),
  assigned_to BIGINT REFERENCES users(id),       -- Nông dân được giao
  assigned_by BIGINT REFERENCES users(id),       -- Người giao (quản lý)
  task_type VARCHAR(64) NOT NULL,                -- SEED_SOWING, TRELLISING, VINE_TRAINING, TOPPING, POLLINATION, FRUIT_THINNING, NETTING, HARVEST, FERTILIZE, IRRIGATE, PEST_CONTROL, WEEDING, QC_SAMPLING
  title VARCHAR(256) NOT NULL,
  description TEXT,
  priority VARCHAR(16) DEFAULT 'NORMAL',         -- LOW, NORMAL, HIGH, URGENT
  status VARCHAR(32) DEFAULT 'ASSIGNED',         -- ASSIGNED, IN_PROGRESS, PARTIAL_DONE (50%), COMPLETED, VERIFIED, REJECTED, OVERDUE
  scheduled_start_date DATE,
  scheduled_end_date DATE,
  actual_start_at BIGINT,
  actual_end_at BIGINT,
  completion_percentage INT DEFAULT 0,           -- 0-100, 50% = PARTIAL_DONE
  required_events JSONB,                         -- Các event_type phải tạo để hoàn thành
  verification_required BOOLEAN DEFAULT true,    -- Cần quản lý verify không
  verified_by BIGINT REFERENCES users(id),
  verified_at BIGINT,
  verification_notes TEXT,
  gps_lat DOUBLE PRECISION,                      -- Vị trí làm việc
  gps_lng DOUBLE PRECISION,
  area_qr_code_id BIGINT REFERENCES qr_codes(id),-- QR khu vực (nếu có)
  batch_qr_code_id BIGINT REFERENCES qr_codes(id),-- QR lô (nếu có)
  notes TEXT,
  created_at TIMESTAMP DEFAULT NOW(),
  updated_at TIMESTAMP DEFAULT NOW()
);
```

### 2.5 TaskProgress (Tiến độ chi tiết từng task)
```sql
task_progress (
  id BIGSERIAL PRIMARY KEY,
  task_id BIGINT REFERENCES farmer_tasks(id) ON DELETE CASCADE,
  farmer_id BIGINT REFERENCES users(id),
  event_id BIGINT REFERENCES cultivation_events(id), -- Event tạo ra từ task này
  progress_percentage INT DEFAULT 0,              -- Tiến độ tại thời điểm này
  quantity_done DECIMAL(10,2),                   -- Số lượng đã làm (vd: 500/1000 cây)
  quantity_unit VARCHAR(32),                     -- unit: plants, kg, m2, liters
  notes TEXT,
  photos JSONB,                                  -- Array of photo hashes/URLs
  gps_lat DOUBLE PRECISION,
  gps_lng DOUBLE PRECISION,
  recorded_at BIGINT NOT NULL,
  created_at TIMESTAMP DEFAULT NOW()
);
```

### 2.6 AreaQrCode (Mã QR cho từng khu vực/vùng)
```sql
area_qr_codes (
  id BIGSERIAL PRIMARY KEY,
  greenhouse_id BIGINT REFERENCES green_houses(id) ON DELETE CASCADE,
  zone_name VARCHAR(128) NOT NULL,               -- Tên khu vực: "Khu A - Dãy 1-5"
  zone_code VARCHAR(32) UNIQUE NOT NULL,         -- ZONE-GH01-A
  qr_code_id BIGINT REFERENCES qr_codes(id) UNIQUE, -- QR code gắn với khu vực
  zone_type VARCHAR(32),                         -- SEEDLING_BED, GROWING_ROW, HARVEST_ZONE, QUARANTINE
  row_range VARCHAR(64),                         -- Ví dụ: "Row 1-5"
  bed_range VARCHAR(64),                         -- Ví dụ: "Bed A-C"
  manager_id BIGINT REFERENCES users(id),        -- Người phụ trách khu vực
  active BOOLEAN DEFAULT true,
  notes TEXT,
  created_at TIMESTAMP DEFAULT NOW(),
  updated_at TIMESTAMP DEFAULT NOW()
);
```

### 2.7 BatchQrCode (Mã QR cho từng lô - mới)
```sql
batch_qr_codes (
  id BIGSERIAL PRIMARY KEY,
  batch_id BIGINT REFERENCES batches(id) ON DELETE CASCADE UNIQUE,
  qr_code_id BIGINT REFERENCES qr_codes(id) UNIQUE,
  qr_type VARCHAR(32) DEFAULT 'BATCH_ACCESS',    -- BATCH_ACCESS, FARMER_TASK, QC_SAMPLING, PUBLIC_TRACE
  access_roles JSONB,                            -- Roles được truy cập: ["FARMER", "MANAGER", "QC_STAFF", "PUBLIC"]
  redirect_url VARCHAR(512),                     -- URL redirect sau khi scan (deep link)
  expires_at BIGINT,                             -- Hết hạn (null = không hết hạn)
  scan_count INT DEFAULT 0,
  last_scanned_at BIGINT,
  created_at TIMESTAMP DEFAULT NOW()
);
```

### 2.8 QcCriteria (Tiêu chí QC VietGAP)
```sql
qc_criteria (
  id BIGSERIAL PRIMARY KEY,
  code VARCHAR(32) UNIQUE NOT NULL,              -- BRIX_MIN, COLOR_GRADE, NET_DENSITY, WEIGHT_MIN, PESTICIDE_RESIDUE
  name VARCHAR(128) NOT NULL,                    -- Độ ngọt tối thiểu, Màu sắc, Mật độ lưới, Khối lượng tối thiểu, Dư lượng thuốc
  category VARCHAR(32) NOT NULL,                 -- PHYSICAL, CHEMICAL, SENSORY, SAFETY
  data_type VARCHAR(16) NOT NULL,                -- NUMBER, BOOLEAN, ENUM, TEXT
  unit VARCHAR(32),                              -- °Brix, %, g, mg/kg
  min_value DECIMAL(10,4),                       -- Giá trị tối thiểu
  max_value DECIMAL(10,4),                       -- Giá trị tối đa
  enum_values JSONB,                             -- Giá trị enum nếu data_type=ENUM
  is_mandatory BOOLEAN DEFAULT true,             -- Bắt buộc kiểm tra
  vietgap_reference VARCHAR(128),                -- Tham chiếu tiêu chuẩn VietGAP
  applies_to_varieties JSONB,                    -- Áp dụng cho variety nào (null = tất cả)
  active BOOLEAN DEFAULT true,
  created_at TIMESTAMP DEFAULT NOW(),
  updated_at TIMESTAMP DEFAULT NOW()
);
```

### 2.9 QcSample (Mẫu kiểm tra QC)
```sql
qc_samples (
  id BIGSERIAL PRIMARY KEY,
  batch_id BIGINT REFERENCES batches(id) ON DELETE CASCADE,
  qc_record_id BIGINT REFERENCES qc_records(id),
  sample_code VARCHAR(64) UNIQUE NOT NULL,       -- SMP-GH01-001-001
  sampled_by BIGINT REFERENCES users(id),
  sampled_at BIGINT NOT NULL,
  sample_type VARCHAR(32) NOT NULL,              -- PRE_HARVEST (7-10 ngày trước), POST_HARVEST, PESTICIDE_ISOLATION (>15 ngày), RANDOM
  fruit_count INT,                               -- Số quả lấy mẫu
  fruit_weight_kg DECIMAL(8,3),                  -- Trọng lượng tổng mẫu
  gps_lat DOUBLE PRECISION,
  gps_lng DOUBLE PRECISION,
  photos JSONB,                                  -- Ảnh mẫu
  notes TEXT,
  status VARCHAR(32) DEFAULT 'COLLECTED',        -- COLLECTED, IN_TESTING, TESTED, ARCHIVED
  created_at TIMESTAMP DEFAULT NOW()
);
```

### 2.10 QcTestResult (Kết quả test từng tiêu chí)
```sql
qc_test_results (
  id BIGSERIAL PRIMARY KEY,
  qc_sample_id BIGINT REFERENCES qc_samples(id) ON DELETE CASCADE,
  criteria_id BIGINT REFERENCES qc_criteria(id),
  value_numeric DECIMAL(10,4),                   -- Giá trị số
  value_boolean BOOLEAN,                         -- Giá trị true/false
  value_enum VARCHAR(64),                        -- Giá trị enum
  value_text TEXT,                               -- Giá trị text
  passed BOOLEAN NOT NULL,                       -- Đạt/Không đạt
  tested_by BIGINT REFERENCES users(id),
  tested_at BIGINT NOT NULL,
  lab_name VARCHAR(128),                         -- Tên phòng test (nếu gửi ngoài)
  lab_report_code VARCHAR(128),                  -- Mã báo cáo phòng lab
  notes TEXT,
  created_at TIMESTAMP DEFAULT NOW()
);
```

### 2.11 VietGapCompliance (Tuân thủ VietGAP theo lô)
```sql
vietgap_compliance (
  id BIGSERIAL PRIMARY KEY,
  batch_id BIGINT REFERENCES batches(id) ON DELETE CASCADE UNIQUE,
  overall_status VARCHAR(32) DEFAULT 'PENDING',  -- PENDING, COMPLIANT, NON_COMPLIANT, UNDER_REVIEW
  compliance_score DECIMAL(5,2),                 -- Điểm tuân thủ 0-100
  checked_by BIGINT REFERENCES users(id),
  checked_at BIGINT,
  certificate_code VARCHAR(128),                 -- Mã chứng nhận VietGAP (nếu có)
  certificate_issued_at BIGINT,
  certificate_expires_at BIGINT,
  certification_body VARCHAR(128),               -- Tổ chức cấp chứng nhận
  non_compliance_items JSONB,                    -- Danh mục không đạt
  corrective_actions JSONB,                      -- Hành động khắc phục
  next_audit_date DATE,
  notes TEXT,
  created_at TIMESTAMP DEFAULT NOW(),
  updated_at TIMESTAMP DEFAULT NOW()
);
```

### 2.12 ManagerVerification (Quản lý kiểm tra thực tế)
```sql
manager_verifications (
  id BIGSERIAL PRIMARY KEY,
  batch_id BIGINT REFERENCES batches(id) ON DELETE CASCADE,
  task_id BIGINT REFERENCES farmer_tasks(id),    -- Null nếu verify tổng quát
  verified_by BIGINT REFERENCES users(id),       -- Quản lý
  verified_at BIGINT NOT NULL,
  verification_type VARCHAR(32) NOT NULL,        -- TASK_VERIFICATION, SPOT_CHECK, HARVEST_AUDIT, QC_AUDIT, FULL_INSPECTION
  status VARCHAR(32) NOT NULL,                   -- PASSED, FAILED, PARTIAL, REQUIRES_ACTION
  findings TEXT,                                 -- Phát hiện
  photos JSONB,                                  -- Ảnh minh chứng
  gps_lat DOUBLE PRECISION,                      -- Vị trí kiểm tra
  gps_lng DOUBLE PRECISION,
  farmer_present BOOLEAN DEFAULT false,          -- Nông dân có mặt không
  corrective_action_required BOOLEAN DEFAULT false,
  corrective_action_notes TEXT,
  corrective_action_deadline DATE,
  follow_up_verification_id BIGINT REFERENCES manager_verifications(id), -- Verify lại sau khắc phục
  notes TEXT,
  created_at TIMESTAMP DEFAULT NOW()
);
```

### 2.13 PesticideApplication (Theo dõi thuốc bảo vệ cho cách ly)
```sql
pesticide_applications (
  id BIGSERIAL PRIMARY KEY,
  batch_id BIGINT REFERENCES batches(id) ON DELETE CASCADE,
  event_id BIGINT REFERENCES cultivation_events(id), -- Event PHUN_THUOC
  product_name VARCHAR(128) NOT NULL,            -- Tên thuốc
  active_ingredient VARCHAR(128),                -- Hoạt chất chính
  concentration VARCHAR(64),                     -- Nồng độ
  dosage_per_ha VARCHAR(64),                     -- Liều lượng/ha
  application_method VARCHAR(32),                -- SPRAY, DRENCH, FUMIGATION
  target_pest VARCHAR(128),                      -- Sâu bệnh mục tiêu
  pre_harvest_interval_days INT NOT NULL,        -- Thời gian cách ly thu hoạch (ngày)
  applied_by BIGINT REFERENCES users(id),
  applied_at BIGINT NOT NULL,
  earliest_harvest_date DATE,                    -- Ngày thu hoạch sớm nhất = applied_at + pre_harvest_interval
  is_isolation_period BOOLEAN DEFAULT true,      -- Đang trong kỳ cách ly không
  notes TEXT,
  created_at TIMESTAMP DEFAULT NOW()
);
```

### 2.14 UserRole / Permission Enhancement
```sql
-- Existing roles: ADMIN, ENGINEER, PACKER, FARMER, MANAGER, QC_STAFF
-- Add permissions table for fine-grained access
user_permissions (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT REFERENCES users(id) ON DELETE CASCADE,
  permission_code VARCHAR(64) NOT NULL,          -- BATCH_CREATE, BATCH_READ, BATCH_UPDATE, TASK_ASSIGN, TASK_VERIFY, QC_CREATE, QC_APPROVE, MANAGER_VERIFY, QR_SCAN_BATCH, QR_SCAN_AREA, FARMER_APP_ACCESS
  resource_type VARCHAR(32),                     -- BATCH, TASK, QC, QR, GREENHOUSE
  resource_id BIGINT,                            -- Null = tất cả resource
  granted_by BIGINT REFERENCES users(id),
  granted_at TIMESTAMP DEFAULT NOW(),
  expires_at TIMESTAMP,
  UNIQUE(user_id, permission_code, resource_type, resource_id)
);
```

---

## 3. QR Code System Design

### 3.1 QR Code Types & Flow

```
┌─────────────────────────────────────────────────────────────────┐
│                    QR CODE ECOSYSTEM                            │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│  1. BATCH QR (Mã QR lô)                                        │
│     - Tạo khi batch tạo (DRAFT)                                 │
│     - Deep link: ecofarm://batch/{batchCode}?role=FARMER       │
│     - Roles: FARMER, MANAGER, QC_STAFF, PUBLIC                 │
│     - Scan → Login → Redirect to batch detail                  │
│                                                                 │
│  2. AREA QR (Mã QR khu vực)                                    │
│     - Tạo cho từng zone trong greenhouse                        │
│     - Deep link: ecofarm://area/{zoneCode}?task={taskId}       │
│     - Dùng cho: check-in, nhập liệu nhanh, attendance          │
│                                                                 │
│  3. PACKAGE QR (Mã QR bao bì - existing)                       │
│     - Tạo khi đóng gói                                          │
│     - Traceability cho consumer                                 │
│                                                                 │
│  4. QC SAMPLE QR (Mã QR mẫu QC)                                │
│     - Gắn trên mẫu quả test                                     │
│     - Link đến qc_sample detail                                 │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

### 3.2 Farmer App Flow (Quét QR → Login → Truy cập lô)
```
1. Nông dân quét QR lô (hoặc QR khu vực)
2. App đọc deep link → nhận diện batch_code / zone_code
3. Nếu chưa login → mở màn hình login
4. Login thành công → check permission (user_permissions)
5. Nếu có quyền FARMER_APP_ACCESS cho batch này → mở màn hình BatchDetail
6. Hiển thị: tasks assigned, growth stage, nhập liệu event, progress
6. Nếu không có quyền → hiển thị "Bạn không được phân công lô này"
```

---

## 4. Business Workflow Implementation

### 4.1 Crop Lifecycle State Machine (BatchStatus Extended)
```
DRAFT 
  → SEED_SOWING (gieo hạt)
    → SEEDLING (lá thật 2-3)
      → TRELLISING (vào dây 5-6 lá)
        → VINE_TRAINING (quấn dây)
          → TOPPING (bấm ngọn 25-30 lá)
            → FLOWERING (đẻ bông)
              → FLOWER_PRUNING (tuyển bông)
                → POLLINATION (thụ phấn)
                  → FRUIT_SET (đậu quả)
                    → FRUIT_THINNING (tuyển trái)
                      → FRUIT_GROWING (nuôi trái)
                        → NETTING (lên lưới)
                          → SWEETENING (tạo ngọt)
                            → HARVESTING (thu hoạch)
                              → HARVESTED
                                → QC_PENDING (chờ QC)
                                  → QC_PASSED / QC_FAILED
                                    → ANCHORING (neo blockchain)
                                      → ACTIVE
                                        → SHIPPED / RECALLED / REJECTED
```

### 4.2 Task Assignment Flow
```
Manager creates FarmerTask
  → Assign to farmer (user_id)
  → Generate AREA QR if needed
  → Notify farmer (push notification)
Farmer scans AREA QR / BATCH QR
  → Login → See assigned tasks
  → Start task → Create CultivationEvent(s)
  → Update TaskProgress (quantity, photos, GPS)
  → Mark 50% → PARTIAL_DONE (continue tomorrow)
  → Mark 100% → COMPLETED
Manager verifies (ManagerVerification)
  → PASSED → Task VERIFIED
  → FAILED → Requires rework
```

### 4.3 QC VietGAP Flow
```
Harvest approaching (7-10 days before)
  → Manager creates QC_SAMPLING task
  → QC staff collects samples → QcSample
  → Lab testing (internal/external) → QcTestResult per criteria
  → System evaluates → QcRecord (passed/failed)
  → If PASSED → VietGapCompliance update
  → If FAILED → Corrective action → Re-test
Pesticide applied
  → Record PesticideApplication
  → Calculate earliest_harvest_date
  → Block harvest until isolation period ends
  → QC_SAMPLING type = PESTICIDE_ISOLATION (after 15 days)
```

---

## 5. Indexing Strategy

```sql
-- Batch indexes
CREATE INDEX idx_batches_greenhouse_status ON batches(greenhouse_id, status);
CREATE INDEX idx_batches_crop_cycle ON batches(crop_cycle_id);
CREATE INDEX idx_batches_sow_date ON batches(sow_date);
CREATE INDEX idx_batches_status ON batches(status);

-- CultivationEvent indexes
CREATE INDEX idx_cultivation_events_batch_seq ON cultivation_events(batch_id, seq);
CREATE INDEX idx_cultivation_events_type_occurred ON cultivation_events(event_type, occurred_at);
CREATE INDEX idx_cultivation_events_recorded_by ON cultivation_events(recorded_by);
CREATE INDEX idx_cultivation_events_client_id ON cultivation_events(client_event_id);

-- FarmerTask indexes
CREATE INDEX idx_farmer_tasks_assignee_status ON farmer_tasks(assigned_to, status);
CREATE INDEX idx_farmer_tasks_batch ON farmer_tasks(batch_id);
CREATE INDEX idx_farmer_tasks_scheduled ON farmer_tasks(scheduled_start_date, scheduled_end_date);
CREATE INDEX idx_farmer_tasks_area_qr ON farmer_tasks(area_qr_code_id);

-- TaskProgress indexes
CREATE INDEX idx_task_progress_task ON task_progress(task_id);
CREATE INDEX idx_task_progress_farmer ON task_progress(farmer_id);

-- QC indexes
CREATE INDEX idx_qc_samples_batch ON qc_samples(batch_id);
CREATE INDEX idx_qc_samples_type ON qc_samples(sample_type);
CREATE INDEX idx_qc_test_results_sample ON qc_test_results(qc_sample_id);
CREATE INDEX idx_qc_test_results_criteria ON qc_test_results(criteria_id);

-- Verification indexes
CREATE INDEX idx_manager_verifications_batch ON manager_verifications(batch_id);
CREATE INDEX idx_manager_verifications_verified_by ON manager_verifications(verified_by);

-- Pesticide indexes
CREATE INDEX idx_pesticide_batch ON pesticide_applications(batch_id);
CREATE INDEX idx_pesticide_isolation ON pesticide_applications(batch_id, is_isolation_period);

-- QR indexes
CREATE INDEX idx_qr_codes_code ON qr_codes(code);
CREATE INDEX idx_batch_qr_codes_batch ON batch_qr_codes(batch_id);
CREATE INDEX idx_area_qr_codes_greenhouse ON area_qr_codes(greenhouse_id);
```

---

## 6. Migration Strategy (Liquibase)

### Changelog Structure
```
db/changelog/
├── db.changelog-master.xml
├── changes/
│   ├── 001-create-enums-and-core-tables.xml
│   ├── 002-create-growth-stages-and-templates.xml
│   ├── 003-create-farmer-tasks-and-progress.xml
│   ├── 004-create-qr-code-system.xml
│   ├── 005-create-qc-vietgap-system.xml
│   ├── 006-create-verification-and-audit.xml
│   ├── 007-create-pesticide-tracking.xml
│   ├── 008-add-indexes-and-constraints.xml
│   └── 009-seed-reference-data.xml
```

### Key Migration Principles
1. **Never drop columns** - mark deprecated, add new
2. **Backfill data** in same changeset or separate data changeset
3. **Test on copy of production** before applying
4. **Rollback scripts** for every changeset
5. **Preconditions** to prevent double-apply

---

## 7. API Endpoints Needed (For Implementation)

### Batch Management
- `POST /v1/batches` - Create batch (auto-generate BATCH QR)
- `GET /v1/batches/{id}/growth-stages` - Get growth stage progress
- `POST /v1/batches/{id}/advance-stage` - Advance to next growth stage
- `GET /v1/batches/{id}/timeline` - Full cultivation timeline

### Farmer Tasks
- `POST /v1/tasks` - Assign task to farmer
- `GET /v1/tasks/my` - Farmer sees own tasks
- `POST /v1/tasks/{id}/start` - Farmer starts task
- `POST /v1/tasks/{id}/progress` - Update progress (quantity, photos)
- `POST /v1/tasks/{id}/complete` - Mark complete/partial

### QR System
- `POST /v1/qr/batch/{batchId}` - Generate batch QR
- `POST /v1/qr/area` - Create area QR
- `GET /v1/qr/scan/{code}` - Scan QR → return deep link + permissions

### QC VietGAP
- `POST /v1/qc/criteria` - Define QC criteria
- `POST /v1/qc/samples` - Create sample record
- `POST /v1/qc/samples/{id}/results` - Submit test results
- `GET /v1/qc/batches/{id}/compliance` - VietGAP compliance status

### Manager Verification
- `POST /v1/verifications` - Create verification record
- `GET /v1/verifications/batch/{id}` - All verifications for batch
- `POST /v1/verifications/{id}/followup` - Schedule follow-up

---

## 8. Data Seeding (Reference Data)

### Default Growth Stage Templates (Tomato example)
```yaml
- stage_code: SEED_SOWING
  stage_name: "Gieo hạt"
  stage_order: 1
  min_days_from_sow: 0
  max_days_from_sow: 0
  required_events: [SEED_SOWING]

- stage_code: SEEDLING
  stage_name: "Chăm sóc mầm (2-3 lá thật)"
  stage_order: 2
  min_days_from_sow: 7
  max_days_from_sow: 14
  target_leaf_count_min: 2
  target_leaf_count_max: 3
  required_events: [SEEDLING_EMERGENCE, IRRIGATE, FERTILIZE]

- stage_code: TRELLISING
  stage_name: "Vào dây, quấn dây (5-6 lá thật)"
  stage_order: 3
  min_days_from_sow: 21
  max_days_from_sow: 30
  target_leaf_count_min: 5
  target_leaf_count_max: 6
  required_events: [TRELLISING_START, VINE_TRAINING]

- stage_code: TOPPING
  stage_name: "Bấm ngọn (25-30 lá thật)"
  stage_order: 4
  min_days_from_sow: 45
  max_days_from_sow: 60
  target_leaf_count_min: 25
  target_leaf_count_max: 30
  required_events: [TOPPING]

- stage_code: FLOWERING
  stage_name: "Đổ bông, thụ phấn"
  stage_order: 5
  min_days_from_sow: 60
  max_days_from_sow: 80
  required_events: [FLOWER_PRUNING, POLLINATION]

- stage_code: FRUIT_SET
  stage_name: "Đậu quả, tuyển trái"
  stage_order: 6
  min_days_from_sow: 75
  max_days_from_sow: 100
  required_events: [FRUIT_SET_CONFIRMATION, FRUIT_THINNING]

- stage_code: FRUIT_GROWING
  stage_name: "Nuôi trái, lên lưới"
  stage_order: 7
  min_days_from_sow: 90
  max_days_from_sow: 120
  required_events: [FRUIT_GROWING, NETTING]

- stage_code: SWEETENING
  stage_name: "Tạo ngọt, chờ thu hoạch"
  stage_order: 8
  min_days_from_sow: 110
  max_days_from_sow: 140
  required_events: [SWEETENING_START, SWEETENING_MONITORING]

- stage_code: HARVEST
  stage_name: "Thu hoạch"
  stage_order: 9
  min_days_from_sow: 130
  max_days_from_sow: 160
  required_events: [HARVEST, QC_SAMPLING]
```

### Default QC Criteria (VietGAP for fruit vegetables)
```yaml
- code: BRIX_MIN
  name: "Độ ngọt tối thiểu (°Brix)"
  category: PHYSICAL
  data_type: NUMBER
  unit: "°Brix"
  min_value: 7.0
  max_value: 15.0
  is_mandatory: true
  vietgap_reference: "TCVN 11881:2017"

- code: FRUIT_COLOR
  name: "Màu sắc quả đạt chuẩn"
  category: SENSORY
  data_type: ENUM
  enum_values: ["GREEN", "TURNING", "PINK", "LIGHT_RED", "RED", "OVER_RIPE"]
  is_mandatory: true

- code: NET_DENSITY
  name: "Mật độ lưới che"
  category: PHYSICAL
  data_type: NUMBER
  unit: "%"
  min_value: 80
  max_value: 100
  is_mandatory: true

- code: AVG_WEIGHT
  name: "Khối lượng trung bình quả"
  category: PHYSICAL
  data_type: NUMBER
  unit: "g"
  min_value: 150
  max_value: 300
  is_mandatory: true

- code: PESTICIDE_RESIDUE
  name: "Dư lượng thuốc bảo vệ thực vật"
  category: SAFETY
  data_type: NUMBER
  unit: "mg/kg"
  max_value: 0.01
  is_mandatory: true
  vietgap_reference: "TCVN 11881:2017, QCVN 8-1:2011/BNNPTNT"
```

---

## 9. Implementation Priority

### Phase 1: Core Schema (Week 1-2)
- [ ] GrowthStageTemplate, BatchGrowthStage
- [ ] Extended BatchStatus enum + transitions
- [ ] Extended EventType enum
- [ ] AreaQrCode, BatchQrCode
- [ ] Indexes

### Phase 2: Farmer Task System (Week 2-3)
- [ ] FarmerTask, TaskProgress
- [ ] Task assignment API
- [ ] Farmer mobile flow (QR scan → login → task list)
- [ ] 50% partial completion logic

### Phase 3: QC VietGAP (Week 3-4)
- [ ] QcCriteria, QcSample, QcTestResult
- [ ] VietGapCompliance
- [ ] PesticideApplication + isolation tracking
- [ ] Pre-harvest sampling (7-10 days), pesticide isolation (>15 days)

### Phase 4: Manager Verification (Week 4)
- [ ] ManagerVerification
- [ ] On-site audit flow with GPS/photos
- [ ] Corrective action tracking

### Phase 5: Integration & Testing (Week 5)
- [ ] End-to-end flow testing
- [ ] Liquibase baseline generation
- [ ] Performance testing with indexes
- [ ] Documentation

---

## 10. Questions for Stakeholder Alignment

1. **Crop varieties**: Which crops initially? (Tomato, Cucumber, Melon, Strawberry, etc.) - affects growth stage templates
2. **VietGAP version**: TCVN 11881:2017 or newer? Any provincial additions?
3. **Pesticide list**: Approved active ingredients list for validation?
4. **Farmer app**: Separate mobile app or PWA? Deep link scheme?
5. **Offline support**: Farmers may work offline - sync strategy?
6. **Photo storage**: Local filesystem, S3, or database BLOB?
7. **Notification**: Push, SMS, or in-app only?
8. **Multi-tenant**: Single farm or multiple farms in one deployment?
9. **Historical data**: Migrate existing batches to new schema?
10. **Reporting**: What dashboards needed? (Yield, compliance rate, farmer productivity, etc.)

---

## Appendix: Enum Definitions (Java)

```java
// BatchStatus.java - Extended
public enum BatchStatus {
    DRAFT,
    SEED_SOWING,
    SEEDLING,
    TRELLISING,
    VINE_TRAINING,
    TOPPING,
    FLOWERING,
    FLOWER_PRUNING,
    POLLINATION,
    FRUIT_SET,
    FRUIT_THINNING,
    FRUIT_GROWING,
    NETTING,
    SWEETENING,
    HARVESTING,
    HARVESTED,
    QC_PENDING,
    QC_PASSED,
    QC_FAILED,
    ANCHORING,
    ANCHOR_FAILED,
    ACTIVE,
    SHIPPED,
    RECALLED,
    REJECTED;
}

// EventType.java - Extended
public enum EventType {
    SEED_SOWING,
    SEEDLING_EMERGENCE,
    TRELLISING_START,
    VINE_TRAINING,
    TOPPING,
    FLOWER_PRUNING,
    POLLINATION,
    FRUIT_SET_CONFIRMATION,
    FRUIT_THINNING,
    FRUIT_GROWING,
    NETTING,
    SWEETENING_START,
    SWEETENING_MONITORING,
    HARVEST,
    FERTILIZE,
    IRRIGATE,
    PEST_CONTROL,
    WEEDING,
    NOTE,
    TASK_ASSIGNED,
    TASK_COMPLETED,
    TASK_PARTIAL,
    MANAGER_VERIFICATION,
    QC_SAMPLING,
    QC_TESTING,
    QC_RESULT,
    PESTICIDE_ISOLATION,
    VIETGAP_COMPLIANCE_CHECK,
    PRUNE_SHOOTS,
    POLLINATION_ISOLATION,
    BRIX_MEASUREMENT,
    EVENT_APPROVED,
    EVENT_REJECTED
}
```

---

*Document version: 1.0*  
*Author: Database Architecture Team*  
*Date: 2026-12-10*