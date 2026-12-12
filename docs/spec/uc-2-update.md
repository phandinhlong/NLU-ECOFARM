# UC-2 Specification Update

**Use Case:** Theo dõi hoạt động canh tác  
**Last Updated:** 2026-12-12  
**Version:** 2.0

## Summary of Changes

Three major enhancements applied to UC-2 between 2026-12-12 (Tasks 07-09):

1. **AF7 Defect Fix**: Farmer-created events now convertible to tasks; auto task obsolescence when batch advances
2. **Role-aware Task Assignment**: QC tasks (START_SAMPLE_TESTING, HARVEST) assigned to QUALITY_CONTROL users; farmer tasks to FARMER users
3. **Worker Assignment & UX**: Both FARMER and QUALITY_CONTROL workers assignable to batches; batch log event types grouped

---

## Updated Specification Sections

### 1. Alternative Flows (Additions)

#### AF2 - Giao việc (Enhanced)

```
2.2.2 AF2 - Giao việc:
  ENGINEER mở modal giao việc.
  ENGINEER chọn vai trò: Nông dân hoặc Kiểm định.
  Hệ thống hiển thị:
    - Danh sách công nhân theo vai trò (FARMER hoặc QUALITY_CONTROL)
    - Loại công việc tương ứng (farmer tasks hoặc QC tasks)
  ENGINEER chọn công nhân, loại công việc, hạn hoàn thành (tuỳ chọn), mô tả.
  Hệ thống kiểm tra:
    - Lô không bị khóa
    - Công nhân còn hoạt động
    - QC tasks: worker có role QUALITY_CONTROL
    - Farmer tasks: worker có role FARMER + được gán vào lô
  Hệ thống tạo BatchTask với trạng thái 'ASSIGNED', ghi sự kiện TASK_ASSIGNED.
  Use case tiếp tục.
```

**Task types by role:**
- **Farmer tasks**: SOWING, GROWTH_MILESTONE, VINE_TRAINING, TOPPING_PRUNING, FLOWER_SELECTION, POLLINATION, FRUIT_SELECTION, FRUIT_GROWTH_CHECK, NETTING, SWEETENING_START, POLLINATION_ISOLATION, IRRIGATE, FERTILIZE_IRRIGATE, PRUNE_SHOOTS, NOTE
- **QC tasks**: START_SAMPLE_TESTING, HARVEST

#### AF3 - Hủy công việc (Enhanced)

```
2.2.3 AF3 - Hủy công việc:
  ENGINEER chọn hủy một công việc đang 'ASSIGNED'.
  Hệ thống hiển thị popup yêu cầu nhập lý do hủy (bắt buộc).
  ENGINEER nhập lý do và xác nhận.
  Hệ thống kiểm tra trạng thái công việc = 'ASSIGNED'.
  Hệ thống đặt trạng thái 'CANCELLED', append "Hủy: <reason>" vào description.
  Hệ thống cập nhật danh sách công việc.
  Use case kết thúc.
```

**Note:** Cancel tracking fields (cancelReason, cancelledBy, cancelledAt) removed; reason stored in description field.

#### AF7a - Engineer chuyển sự kiện thành công việc (New)

```
2.2.7a AF7a - Engineer chuyển sự kiện thành công việc:
  Engineer xem sự kiện do Farmer tạo trong hàng đợi duyệt hoặc chi tiết lô.
  Engineer nhấn "Chuyển thành công việc".
  Hệ thống kiểm tra:
    - Sự kiện có trạng thái 'UNREVIEWED'
    - Người ghi nhận có vai trò FARMER và được gán vào lô
    - Sự kiện chưa liên kết với công việc (taskId == null)
    - Lô không bị khóa
  Hệ thống tạo:
    - Sự kiện TASK_ASSIGNED (meta, APPROVED, PRIVATE)
    - BatchTask với trạng thái 'COMPLETED' (công nhân đã làm xong khi tạo sự kiện)
    - Liên kết task.completionEvent → sự kiện gốc của Farmer
  Hệ thống cập nhật trạng thái lô (advanceBatchStage), tính lại ngày thu hoạch nếu là POLLINATION.
  Công việc xuất hiện trong panel Công việc với trạng thái 'COMPLETED', được gán cho Farmer gốc.
  Engineer vẫn cần duyệt sự kiện gốc (flow tiếp tục như bình thường).
  Use case tiếp tục.
```

---

### 2. Business Rules (Additions)

#### BR16 - Task obsolescence

```
BR16. Khi trạng thái lô tiến lên giai đoạn mới, các công việc 'ASSIGNED' thuộc giai đoạn đã qua 
      sẽ tự động chuyển sang 'UNCOMPLETED'. Các công việc 'COMPLETED' giữ nguyên trạng thái.
      Ví dụ: Lô chuyển từ TWO_LEAVES → SIX_LEAVES, công việc ASSIGNED cho POLLINATION (giai đoạn 
      tương lai) vẫn ASSIGNED, công việc ASSIGNED cho SEEDING (giai đoạn đã qua) chuyển UNCOMPLETED.
```

#### BR17 - Amendment restrictions

```
BR17. Đính chính sự kiện chỉ cho phép khi:
      - reviewStatus = 'UNREVIEWED' (Chưa duyệt) hoặc 'PENDING' (Chờ ghi chuỗi, chưa được duyệt)
      - status ≠ 'CONFIRMED' (chưa ghi chuỗi công khai)
      - status ≠ 'SUPERSEDED' (chưa bị thay thế)
      Không cho phép đính chính sự kiện đã APPROVED, REJECTED, hoặc CONFIRMED.
      Đối với sự kiện liên kết với công việc (completionEvent): chỉ cho phép đính chính khi 
      reviewStatus = 'UNREVIEWED'.
```

#### BR18 - QC task auto-completion

```
BR18. QC tasks (START_SAMPLE_TESTING, HARVEST) không được Farmer hoàn thành trực tiếp trong task list.
      - START_SAMPLE_TESTING: auto-complete khi Engineer/QC ghi kết quả QC
      - HARVEST: auto-complete khi Engineer/QC thực hiện thu hoạch
      Task status chuyển ASSIGNED → COMPLETED, không ghi sự kiện mới.
```

#### BR4 - Worker assignment (Updated)

```
BR4. Công nhân thực hiện công việc:
     - Farmer tasks: phải có vai trò FARMER và được gán vào lô
     - QC tasks: phải có vai trò QUALITY_CONTROL (không yêu cầu batch assignment)
     - Engineer có thể gán cả FARMER và QUALITY_CONTROL users vào lô
```

---

### 3. Data Model Updates

#### TaskStatus enum (Addition)

```
TaskStatus: ASSIGNED | COMPLETED | UNCOMPLETED | CANCELLED

UNCOMPLETED: Công việc bị lỗi thời do lô đã tiến qua giai đoạn của công việc. 
             Trạng thái cuối, không thể thay đổi.
```

#### BatchTask entity (Changes)

```
Removed fields:
  - cancelReason: String
  - cancelledBy: Long
  - cancelledAt: Long

Cancel reason now appended to description field: "Hủy: <reason>"
```

#### EventType (Additions)

```
START_SAMPLE_TESTING: Task type for QC role; auto-completes when QC recorded
HARVEST: Task type for QC role; auto-completes when harvest succeeds
```

#### BatchEvent naming standardization

```
Consistent naming pattern (duplicates removed):
- REACH_TWO_LEAVES (removed: TWO_LEAVES)
- REACH_SIX_LEAVES (removed: SIX_LEAVES)
- TRAIN_VINE (removed: VINE_TRAIN)
- TOP_VINE (removed: TOP)
- SELECT_FLOWER (removed: SELECT_FLOWERS)
- START_NETTING (removed: NET)

Pattern: REACH_*, TRAIN_*, TOP_*, SELECT_*, START_*
```

---

### 4. UI/UX Updates

#### Task List Display

**Grouping:**
- "Hiện trường" (farmer tasks)
- "Kiểm định" (QC tasks)

**Sort order:** ASSIGNED first, then by assignedAt desc (newest first)

**Actions:**
- Farmer tasks: "Hoàn thành" button (FARMER only, status = ASSIGNED)
- QC tasks: "Mở kiểm định" button → routes to `/batches/:id/qc`
- All tasks: "Hủy" button (ENGINEER only, status = ASSIGNED, requires reason)

#### Task Creation Modal

**Role selector:** Radio switch between "Nông dân" / "Kiểm định"
- Filters worker list by selected role
- Filters task type options by selected role
- Resets selections when role changes

#### Batch Log Event Filter

**Event type grouping:**
- "Thường xuyên": IRRIGATE, FERTILIZE_IRRIGATE, PRUNE_SHOOTS, NOTE
- "Canh tác": all other cultivation event types

**Disabled state:** Buttons for unavailable event types show blur effect + tooltip explaining stage restriction

#### Worker Assignment

**Engineer "Thêm công nhân" modal:** Shows both FARMER and QUALITY_CONTROL users (backend defaults to both when no role filter)

---

### 5. API Updates

#### Backend Endpoints

**Worker listing:**
- `GET /api/v1/batches/workers?role={FARMER|QUALITY_CONTROL}` — optional role filter; defaults to both FARMER + QUALITY_CONTROL when omitted
- `GET /api/v1/batches/{id}/workers?role={FARMER|QUALITY_CONTROL}` — assigned workers for batch; supports role filter

**Task operations:**
- `POST /api/v1/batches/{id}/tasks` — role-based validation per task type
- `POST /api/v1/tasks/{id}/complete` — `@RequireRoles({"FARMER"})` only
- `POST /api/v1/tasks/{id}/cancel` — `@RequireRoles({"ENGINEER"})`; requires reason

**QC operations:**
- `POST /api/v1/qc/batch/{id}` — auto-completes START_SAMPLE_TESTING tasks after QC save
- `POST /api/v1/batches/{id}/harvest` — auto-completes HARVEST tasks after harvest

---

### 6. Database Migrations

**003-drop-batch-task-cancel.sql** (new):
```sql
-- liquibase formatted sql
-- changeset thaniel:003-drop-batch-task-cancel
-- comment: Remove unused batch task cancel tracking columns
BEGIN;
ALTER TABLE "batch_tasks" DROP COLUMN IF EXISTS "cancel_reason";
ALTER TABLE "batch_tasks" DROP COLUMN IF EXISTS "cancelled_by_user_id";
ALTER TABLE "batch_tasks" DROP COLUMN IF EXISTS "cancelled_at";
COMMIT;
```

**Removed:** `002-batch-task-cancel.sql`

---

## Breaking Changes

1. **Cancel tracking fields removed** — cancel reason now in description field; existing cancel data must be migrated before applying 003 migration
2. **Worker dropdown behavior** — QC users only appear when backend defaults applied (no role param) or explicit `?role=QUALITY_CONTROL`
3. **Task completion** — QC tasks cannot be manually completed by farmer; auto-complete only

---

## Backward Compatibility

- Existing FARMER tasks unaffected
- Worker endpoint defaults to both roles when no param (graceful fallback)
- Old BatchEvent enum values dormant for serialization compatibility
- Existing ASSIGNED/COMPLETED/CANCELLED tasks remain valid

---

## Implementation Status

**Backend:** Complete  
- Role-based validation in `BatchTaskFacadeImpl`
- Auto-complete triggers in `QcServiceImpl` and `BatchFacadeImpl`
- Worker repository supports both roles by default
- Cancel tracking removed, description-based approach

**Frontend:** Complete  
- Role switcher in task creation modal
- Task list grouping by role category
- Batch log event type grouping with blur effect for disabled options
- Worker modal shows both FARMER and QUALITY_CONTROL users

**Testing:**
- Backend: `mvn compile` passes (237 tests in prior task)
- Frontend: `npm run type-check` passes

---

**Document version:** 2.0  
**Last updated:** 2026-12-12T13:08:00Z  
**Changes from:** Tasks 07, 08, 09  
**Authors:** System implementation via coder subagents
