# TEST_DATA_CATALOG.md

**File SQL nạp dữ liệu độc lập:** [post_refactor_test_seed.sql](file:///c:/SEP490_G26/src/test/resources/sql/post_refactor_test_seed.sql)  
**Cấu hình test cô lập:** [application-postrefactor-mysql.properties](file:///c:/SEP490_G26/src/test/resources/application-postrefactor-mysql.properties)  
**Database đích:** `cv_dcms_post_refactor_test` trên container MySQL 8.0 độc lập `cv-dcms-post-refactor-mysql` (`127.0.0.1:3307`)  
**Ràng buộc toàn vẹn:** Nạp **100% với `SET FOREIGN_KEY_CHECKS = 1`**, theo đúng thứ tự phụ thuộc khóa ngoại Level 0 → Level 8 đã được Agent 4 xác minh; kiểm tra hợp lệ 100% JSON (`JSON_VALID`), công nợ NCC và số dư tồn kho.

---

## 1. Bảng thống kê dữ liệu đã nạp (25 bảng có dữ liệu / 39 bảng schema)

| Bảng | Số dòng seed | Mục đích kiểm thử chính |
|---|---:|---|
| `branches` | 3 | CN1 `CN-HN` (Active + VCB), CN2 `CN-HCM` (Active + MB), CN3 `CN-OLD` (Inactive) |
| `roles` | 6 | 6 vai trò chuẩn (`role_id` 1..6) đồng bộ 100% quyền mặc định từ `RbacCatalog` |
| `users` | 16 | Đủ mọi vai trò + trường hợp đặc biệt (`branch1_admin`, `inv_mgr_b1`, `inv_readonly_b1`, `staff_unassigned`, `patient_locked`) |
| `staff_profiles` | 10 | Hồ sơ nhân sự gắn CN1 & CN2 (`inv_mgr_b1` cố ý không có từ `"kho"` trong chức danh để kiểm thử leo thang Chat) |
| `patients` | 5 | Bệnh nhân CN1 & CN2 (`patient_a` sở hữu 2 hồ sơ `BN-TEST-001` & `BN-TEST-002` kiểm thử đa hồ sơ) |
| `clinic_resources` | 4 | 2 phòng khám + 2 ghế nha (ROOM trước CHAIR theo self-FK) |
| `services` | 3 | Khám tổng quát, Trám răng, Cấy ghép Implant trả góp |
| `icd10_diseases` | 2 | Mã bệnh RHM (`K02.1`, `K04.0`) |
| `work_shifts` | 5 | Ca Sáng / Chiều / Tối cho CN1 & CN2 |
| `staff_shifts` | 3 | Ca trực bác sĩ `doctor_b1` phục vụ kiểm thử duyệt nghỉ phép |
| `suppliers` | 4 | `SUP-ACTIVE-1` (nợ mở 575k), `SUP-ACTIVE-2` (đã trả đủ 18M), `SUP-ACTIVE-3` (0 nợ), `SUP-INACTIVE` (ngừng hợp tác, còn nợ cũ 150k) |
| `inventory_items` | 6 | 3 thuốc (`MED-PARA`, `MED-AMOX`, `MED-ZERO`), 2 vật tư (`MAT-COMP`, `MAT-INACTIVE`), 1 tiêu hao (`CON-GLOVE`) |
| `inventory_batches` | 13 | Đủ trạng thái: còn hạn dài, cận hạn (+15d), biên hôm nay (`today`), hết hạn (`-10d`/`-5d`), tồn 0 (`OUT_OF_STOCK`), `LOCKED`, `RECALLED`, tồn thấp (`8 <= 15`), CN2 |
| `stock_movements` | 14 | 13 phiếu nhập `RECEIPT` + 1 phiếu xuất `ISSUE` khớp chính xác tồn kho từng lô và công nợ NCC |
| `leave_requests` | 2 | 1 đơn `PENDING` (`MORNING`), 1 đơn `REJECTED` (`FULL_DAY`) |
| `appointments` | 5 | `CHECKED_IN`, `CONFIRMED`, `PENDING` gồm cả ca biên `07:45–08:15` và ca `null time + AFTERNOON` kiểm thử `CSKH-BUG-02` |
| `visits` | 4 | `IN_EXAM`, `WAITING_PAYMENT` (có `prescription_json`), `COMPLETED` CN1 & CN2 |
| `treatment_plans` | 2 | 1 kế hoạch trả góp 4 đợt CN1 (`OVERDUE`, `T_ZERO`, `T_MINUS_3`, `T+5`) + 1 kế hoạch CN2 |
| `treatment_plan_items` | 2 | Chi tiết hạng mục kế hoạch CN1 & CN2 |
| `crm_tasks` | 4 | `PENDING` (sau khám), `IN_PROGRESS` (có `ContactResult.FAILED` trong JSON), `COMPLETED` (có `CONNECTED`), `PENDING` quá hạn CN2 (`CRM-SEED-004`) |
| `invoices` / `invoice_items` | 1 / 1 | Hóa đơn dịch vụ đã thanh toán của Bệnh nhân A |
| `financial_transactions` | 4 | 1 chi NCC gắn phiếu (200k), 1 chi NCC không gắn phiếu (100k), 1 chi NCC trả đủ (18M), 1 thu bệnh nhân (100k) |
| `chat_conversations` | 4 | 1 hội thoại CN1 chưa đọc, 1 đã đọc, 1 hội thoại CN2 (cách ly chi nhánh), 1 hội thoại 1-1 nội bộ (`doctor_b1` ↔ `inv_mgr_b1`) |
| `chat_messages` | 6 | Đủ 2 bộ cột (`sender_id`+`sender_user_id`, `message_text`+`content`) và `read_by_json` chuẩn ISO-8601 |

---

## 2. Danh mục tài khoản kiểm thử (Mật khẩu mặc định: `12345678`)

| ID | Username | `primary_role` | Chi nhánh | Vai trò trong kịch bản test |
|---:|---|---|---:|---|
| 1 | `sys_admin` | `ADMIN` | `NULL` (toàn hệ thống) | Toàn quyền hệ thống, mở lại task CSKH, STOMP `/admin` |
| 2 | `branch1_admin` | `ADMIN` | 1 (`managedBranchIds=[1]`) | Kiểm thử chặn Admin chi nhánh 1 truy cập CN2 (REST + STOMP) |
| 3 | `inv_mgr_b1` | `INVENTORY_MANAGER` | 1 | Quản lý kho CN1 + kiểm thử chống leo thang `LE_TAN` trên Chat/STOMP |
| 4 | `inv_mgr_b2` | `INVENTORY_MANAGER` | 2 | Cách ly kho CN2 |
| 5 | `inv_readonly_b1` | `INVENTORY_MANAGER` | 1 | Quyền tùy biến chỉ có `INVENTORY_STOCK` → kiểm thử chặn ghi `403` |
| 6 | `accountant_b1` | `ACCOUNTANT` | 1 | Thu tiền trả góp, lập hóa đơn thuốc, chi NCC; bị chặn CSKH & kho |
| 7 | `doctor_b1` | `DOCTOR` | 1 | Kê đơn, phản hồi CSKH, nghỉ phép; bị chặn `POST /api/materials` |
| 8 | `doctor_b2` | `DOCTOR` | 2 | Bác sĩ CN2 |
| 9–10 | `recep_b1_a`, `recep_b1_b` | `RECEPTIONIST` | 1 | Xử lý CSKH, chat bệnh nhân, kiểm thử đồng thời 2 nhân viên |
| 11 | `recep_b2` | `RECEPTIONIST` | 2 | Cách ly CSKH & Chat CN2 |
| 12 | `staff_unassigned` | `RECEPTIONIST` | `NULL` (0 `staff_profiles`) | Kiểm thử fail-closed `403` |
| 13–15 | `patient_a`, `patient_b`, `patient_c` | `PATIENT` | 1, 1, 2 | Cách ly bệnh nhân, đa hồ sơ (`patient_a`), cách ly chi nhánh (`patient_c`) |
| 16 | `patient_locked` | `PATIENT` (`LOCKED`) | 1 | Kiểm thử chặn WebSocket/Chat tài khoản bị khóa |

---

## 3. Đối soát toán học công nợ NCC (Chi nhánh 1 — trước khi chạy test)
- `SUP-ACTIVE-1`: Nhập `875,000.00` − Chi `300,000.00` (`200k` gắn phiếu + `100k` chung) = Còn nợ **`575,000.00 đ`**.
- `SUP-ACTIVE-2`: Nhập `18,000,000.00` − Chi `18,000,000.00` = Còn nợ **`0.00 đ`**.
- `SUP-ACTIVE-3`: Nhập `0.00` − Chi `0.00` = Còn nợ **`0.00 đ`**.
- `SUP-INACTIVE`: Nhập `150,000.00` − Chi `0.00` = Còn nợ **`150,000.00 đ`**.
