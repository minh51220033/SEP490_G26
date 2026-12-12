# Hướng dẫn Nạp Data & Chạy 35 Integration Test Cases (IT17)

Áp dụng cho 4 phân hệ trong `Report-5.2_Integration Test`:
- **5. Service Catalog** (4 TCs)
- **6. Membership & Promotions** (6 TCs)
- **7. Billing & Finance** (15 TCs)
- **8. Reports & Payroll** (10 TCs)

---

## 0. Chuẩn bị Database & Tài khoản đăng nhập

### Bước 1: Nạp dữ liệu vào MySQL (`cv_dcms_v2_compact`)
Mở **MySQL Workbench** (hoặc DBeaver / MySQL CLI), chọn DB `cv_dcms_v2_compact` và chạy toàn bộ file:
- **Seed (nạp dữ liệu test — tự dọn dữ liệu IT17 cũ trước khi nạp)**: `database/seed_it17_integration_test.sql`
- **Reset (xóa sạch dữ liệu IT17 sau khi test xong)**: `database/reset_it17_integration_test.sql`

> **Lưu ý**: Bộ dữ liệu IT17 dùng ID từ `9001` trở lên và 4 chi nhánh riêng biệt nên **không làm hỏng dữ liệu cũ** và **không bị nhiễu số liệu báo cáo/công nợ/lương** giữa các phân hệ.

### Bước 2: Danh sách tài khoản test (Mật khẩu chung: `12345678`)

| Username | Password | Vai trò | Phạm vi chi nhánh | Dùng cho Test Case |
|---|---|---|---|---|
| `it17_admin` | `12345678` | `ADMIN` | Tất cả (`9001–9004`) | Module 5 (`ITC-CS-*`), Module 6 (`ITC-CT-*`, `ITC-UT-*`, `ITC-CP-*`), Module 8 (`ITC-FIN-*`, `ITC-XLS-*`, `ITC-PRD-*`, `ITC-ADV-*`) |
| `it17_ketoan_a` | `12345678` | `ACCOUNTANT` | **Chỉ Chi nhánh A (`9001`)** | Toàn bộ Module 7 (`ITC-INV-*`, `ITC-PAY-*`, `ITC-DEP-*`, `ITC-REF-*`, `ITC-EXP-001`, **`ITC-EXP-007`**) |
| `it17_ketoan_ab` | `12345678` | `ACCOUNTANT` | Chi nhánh A, B, Báo cáo (`9001`, `9002`, `9003`) | `ITC-CP-008` (áp khuyến mãi tại A và B), đối chiếu Báo cáo (`9003`) |

### Bước 3: Danh sách Chi nhánh test
| `branch_id` | Mã | Tên chi nhánh | Mục đích |
|---|---|---|---|
| `9001` | `IT17-BR-A` | **Chi nhánh A (IT17)** | Promotions (A), toàn bộ Billing & Finance (A) |
| `9002` | `IT17-BR-B` | **Chi nhánh B (IT17)** | Promotions ngoài chi nhánh (B), Expense bị chặn (B), Công nợ/Báo cáo B |
| `9003` | `IT17-BR-RPT` | **Chi nhánh A - Báo cáo (IT17)** | Riêng cho `ITC-FIN-001..005` & `ITC-XLS-001, 003` (kỳ `T = 2026-10-01 .. 2026-10-31`) |
| `9004` | `IT17-BR-PAY` | **Chi nhánh A - Lương (IT17)** | Riêng cho `ITC-PRD-001, 006` & `ITC-ADV-001, 008` (kỳ lương `11/2026`) |

---

## MODULE 5: SERVICE CATALOG (4 TCs)
**Đăng nhập**: `it17_admin` / `12345678`

### 1. `ITC-CS-001` — Tạo dịch vụ và nạp vào danh sách chọn
1. Mở `/admin/services` → bấm **Thêm dịch vụ mới** (hoặc mở `/admin/services/create`).
2. Nhập:
   - Mã dịch vụ: `IT17_SVC01`
   - Tên dịch vụ: `Cạo vôi IT`
   - Nhóm danh mục: `Thủ thuật điều trị (C_PROC)` (tự đồng bộ loại `PROCEDURE`)
   - Đơn giá chuẩn: `250000`
   - Thời lượng: `30` phút
   - Trạng thái: `ACTIVE` (tích *Đặt lịch online* nếu muốn kiểm tra thêm ở `/portal/appointments`).
3. Bấm **Thêm dịch vụ** → tải lại `/admin/services`, kiểm tra thêm ở màn hình chọn dịch vụ như `/services` (Bảng giá công khai), `/reception/appointments`, hoặc `/admin/promotions/create` (dropdown *Dịch vụ áp dụng*).
4. **Đối chiếu DB**:
   ```sql
   SELECT service_id, service_code, service_name, category_code, service_type, base_price,
          JSON_EXTRACT(scheduling_config_json, '$.estimatedDurationMinutes') AS duration_min, is_active
   FROM services WHERE service_code = 'IT17_SVC01';
   ```
   - **Kỳ vọng**: Đúng 1 bản ghi `C_PROC`, `PROCEDURE`, `250000.00`, `duration_min = 30`, `is_active = 1`.

### 2. `ITC-CS-006` — Cập nhật giá và đọc lại dịch vụ
1. Tại `/admin/services`, tìm `IT17_SVC02` (hiện `250.000 đ`, `service_id = 9001`) → bấm icon **Sửa** (`/admin/services/9001/edit`).
2. Đổi **Đơn giá chuẩn** từ `250000` thành `300000` → bấm **Lưu thay đổi**.
3. Tìm lại theo mã `IT17_SVC02` trên `/admin/services` (và `/services`).
4. **Đối chiếu DB**:
   ```sql
   SELECT service_id, service_code, base_price FROM services WHERE service_code = 'IT17_SVC02';
   ```
   - **Kỳ vọng**: Vẫn là `service_id = 9001`, `base_price = 300000.00`, chỉ có 1 bản ghi.

### 3. `ITC-CS-004` — Chặn tạo dịch vụ trong nhóm INACTIVE (`C_OFF`)
> UI ẩn nhóm `C_OFF` khỏi dropdown để tránh thao tác nhầm. Để test đúng tầng BE + DB:
1. Mở `/admin/services/create`, điền mã `IT17_SVC_OFF`, tên `DV nhóm tắt`, giá `200000`, thời lượng `30`.
2. Mở **DevTools (F12) → Elements**, tìm `<select name="categoryId">`, thêm tạm `<option value="9002" selected>C_OFF</option>` (hoặc mở tab 2 `/admin/services/categories` bật `C_OFF` sang ACTIVE → chọn ở tab 1 → quay tab 2 tắt `C_OFF` về INACTIVE → quay tab 1 bấm Submit).
3. Bấm **Thêm dịch vụ**.
4. **Kỳ vọng**: Hệ thống báo lỗi `"Không thể thêm dịch vụ vào nhóm đã ngừng sử dụng."`.
5. **Đối chiếu DB**:
   ```sql
   SELECT * FROM services WHERE service_code = 'IT17_SVC_OFF'; -- Kết quả phải 0 dòng
   ```

### 4. `ITC-CS-009` — Bảo vệ dịch vụ đang được tham chiếu (`S_LINK`)
1. Tại `/admin/services`, tìm dịch vụ `S_LINK` (`service_id = 9003`, đang được khuyến mãi `IT17_PROMO_LINK` tham chiếu).
2. Bấm nút đỏ **Xóa** → xác nhận `OK`.
3. **Kỳ vọng**: Báo lỗi `"Không thể xóa dịch vụ vì dữ liệu đang được sử dụng trong lịch hẹn, điều trị, hóa đơn hoặc cấu hình liên quan..."`, không có lỗi 500/FK.
4. **Đối chiếu DB**:
   ```sql
   SELECT service_id, service_code FROM services WHERE service_code = 'S_LINK';
   SELECT promotion_id, promo_code, JSON_EXTRACT(conditions_json, '$.applicableServiceId') AS linked_svc
   FROM promotions WHERE promo_code = 'IT17_PROMO_LINK';
   ```
   - Cả dịch vụ `9003` và liên kết trong `IT17_PROMO_LINK` vẫn còn nguyên.

---

## MODULE 6: MEMBERSHIP & PROMOTIONS (6 TCs)
**Đăng nhập**: `it17_admin` / `12345678` (và `it17_ketoan_a` / `it17_ketoan_ab` khi lập hóa đơn)

### 5. `ITC-CT-001` — Tạo hạng và nạp vào khuyến mãi
1. Mở `/admin/membership-tiers` → bấm **Thêm hạng mới**.
2. Nhập:
   - Mã hạng (`tierCode`): `IT17_GOLD`
   - Tên hạng (`tierName`): `Vàng IT17`
   - Ngưỡng chi tiêu (`minTotalSpent`): `20000000`
   - Mức giảm (`discountPercent`): `10`
   - Chi tiêu/điểm (`spendPerPoint`): `10000`
   - Giá trị điểm (`pointValue`): `10`
   - Thứ tự (`displayOrder`): `3`, Trạng thái: `ACTIVE`.
3. Lưu → tải lại `/admin/membership-tiers` và mở `/admin/promotions/create` kiểm tra dropdown **Hạng thành viên áp dụng** đã xuất hiện `Vàng IT17`.
4. **Đối chiếu DB**:
   ```sql
   SELECT promotion_id, promo_code, promo_name, discount_value, min_accumulated_spend, conditions_json, is_active
   FROM promotions WHERE promo_code = 'IT17_GOLD';
   ```
   *(Ghi lại `promotion_id` của `IT17_GOLD` để dùng ở `ITC-UT-001`.)*

### 6. `ITC-UT-001` — Cập nhật hạng hiện có
1. Tại `/admin/membership-tiers`, bấm **Sửa** trên dòng `IT17_GOLD`.
2. Giữ nguyên mã `IT17_GOLD`, sửa ngưỡng chi tiêu thành `25000000` và mức giảm thành `12` → Lưu.
3. Tải lại danh sách và kiểm tra DB:
   ```sql
   SELECT promotion_id, promo_code, discount_value, min_accumulated_spend
   FROM promotions WHERE promo_code = 'IT17_GOLD';
   ```
   - **Kỳ vọng**: Giữ nguyên `promotion_id` như bước trên, `min_accumulated_spend = 25000000.00`, `discount_value = 12.00`, chỉ 1 bản ghi.

### 7. `ITC-UT-005` — Giữ hạng cơ sở duy nhất hoạt động
1. Tại `/admin/membership-tiers`, tìm hạng cơ sở `IT17_BASE` (`promotion_id = 9001`, ngưỡng `0 đ`).
2. Bấm **Sửa**, bỏ tích **Hoạt động (`isActive`)** rồi bấm Lưu (hoặc bấm nút **Tắt hoạt động** ngoài danh sách).
3. **Kỳ vọng**: Bị từ chối với thông báo không thể vô hiệu hóa hạng thành viên cơ sở duy nhất ngưỡng `0 đ`.
4. **Đối chiếu DB**:
   ```sql
   SELECT promotion_id, promo_code, min_accumulated_spend, is_active
   FROM promotions WHERE record_kind = 'MEMBERSHIP_TIER' AND min_accumulated_spend = 0;
   ```
   - `IT17_BASE` vẫn có `is_active = 1`.

### 8. `ITC-CP-001` — Lưu ưu đãi phần trăm và áp dụng hóa đơn
1. (Admin) Mở `/admin/promotions/create`, tạo:
   - Mã KM: `IT17_PROMO`, Tên: `Ưu đãi 10% S_IT GOLD A`
   - Loại: **Phần trăm (`PERCENTAGE`)**, Giá trị: `10`
   - Ngày bắt đầu / kết thúc: bao phủ thời điểm hiện tại (ví dụ từ hôm qua đến tháng sau)
   - Chi nhánh áp dụng: `Chi nhánh A (IT17)` (`9001`)
   - Hạng thành viên áp dụng: `Hạng GOLD (IT17)` (`9002` — *lưu ý: chọn đúng hạng `GOLD` có 0% chiết khấu riêng để không bị cộng dồn*)
   - Dịch vụ áp dụng: `Dịch vụ Test 1 triệu (S_IT)` (`9004`)
   - Trạng thái: `ACTIVE` → Lưu.
2. Đăng nhập `it17_ketoan_a` → mở `/invoices/create?visitId=9001` (`BN IT17 Hạng GOLD`, dịch vụ `S_IT` `1.000.000 đ`, Chi nhánh A).
3. Chọn khuyến mãi `IT17_PROMO` → xem phần **Preview tính tiền** (Giảm KM `100.000 đ`, Phải thanh toán `900.000 đ`) → bấm **Lưu hóa đơn**.
4. **Đối chiếu DB**:
   ```sql
   SELECT invoice_code, total_amount, paid_amount, promotion_id, pricing_breakdown_json
   FROM invoices WHERE visit_id = 9001;
   ```
   - **Kỳ vọng**: `total_amount = 900000.00`, `promotionDiscount = 100000`.

### 9. `ITC-CP-002` — Lưu ưu đãi số tiền cố định
1. (Admin) Mở `/admin/promotions/create`, tạo:
   - Mã KM: `IT17_FIXED`, Tên: `Giảm cố định 50k IT17`
   - Loại: **Số tiền cố định (`FIXED_AMOUNT`)**, Giá trị: `50000`
   - Ngày bắt đầu / kết thúc: bao phủ thời điểm hiện tại, `ACTIVE` → Lưu.
2. (Kế toán `it17_ketoan_a`) Mở `/invoices/create?visitId=9002` (dịch vụ `S_IT` `1.000.000 đ`) → chọn `IT17_FIXED` → Preview thấy giảm `50.000 đ`, còn `950.000 đ` → Lưu hóa đơn.
3. **Đối chiếu DB**:
   ```sql
   SELECT promo_code, discount_type, discount_value FROM promotions WHERE promo_code = 'IT17_FIXED';
   SELECT invoice_code, total_amount, pricing_breakdown_json FROM invoices WHERE visit_id = 9002;
   ```
   - **Kỳ vọng**: `discount_type = 'FIXED'`, `discount_value = 50000.00`; hóa đơn `total_amount = 950000.00`.

### 10. `ITC-CP-008` — Chặn ưu đãi ngoài phạm vi áp dụng
1. (Admin) Tạo 2 mã (hoặc tạo 1 mã rồi sửa kỳ):
   - Mã 1: `IT17_SCOPE` chỉ áp dụng tại **Chi nhánh A (`9001`)** trong kỳ `T` đang hiệu lực (bao phủ hôm nay). Ghi lại `promotion_id` của `IT17_SCOPE` (ví dụ `P_ID`).
2. Đăng nhập `it17_ketoan_ab` (có quyền cả A và B):
   - **Kiểm tra tại B trong kỳ T**: Mở `/invoices/create?visitId=9004` (Branch B `9002`). Trên dropdown khuyến mãi sẽ **không có** `IT17_SCOPE`. Để kiểm tra chặn tầng BE, mở DevTools Console chạy:
     ```js
     fetch('/api/invoices/preview', {
       method: 'POST', headers: {'Content-Type': 'application/json'},
       body: JSON.stringify({visitId: 9004, promotionId: P_ID, items: [{performedId: 9004, quantity: 1}]})
     }).then(r => r.json()).then(console.log);
     ```
     → Trả lỗi `"Chương trình khuyến mãi chỉ áp dụng tại chi nhánh: Chi nhánh A (IT17)"`.
   - **Kiểm tra tại A ngoài kỳ T**: (Admin) Sửa `IT17_SCOPE` sang kỳ đã hết hạn (ví dụ `2026-01-01` → `2026-01-31`) → quay lại `it17_ketoan_ab` mở `/invoices/create?visitId=9003` (Branch A `9001`) → `IT17_SCOPE` không hiện trên dropdown và gọi preview/create với `promotionId: P_ID` bị từ chối.
3. **Đối chiếu DB**:
   ```sql
   SELECT promo_code, used_count FROM promotions WHERE promo_code = 'IT17_SCOPE'; -- used_count = 0
   SELECT * FROM invoices WHERE visit_id IN (9003, 9004); -- 0 dòng
   ```

---

## MODULE 7: BILLING & FINANCE (15 TCs)
**Đăng nhập**: `it17_ketoan_a` / `12345678` (Chi nhánh A `9001`)

### 11. `ITC-INV-001` — Lưu hóa đơn từ dịch vụ được chọn
1. Mở `/invoices/create?visitId=9005` (`BN IT17 Hóa đơn chọn DV` — có sẵn 2 dịch vụ: `1.000.000 đ` và `700.000 đ`).
2. Giữ tích chọn dịch vụ `1.000.000 đ`, **bỏ chọn** dịch vụ `700.000 đ` → Preview thấy tổng `1.000.000 đ` → bấm **Lưu hóa đơn**.
3. Mở chi tiết hóa đơn vừa tạo và đối chiếu DB:
   ```sql
   SELECT invoice_id, invoice_code, visit_id, patient_id, branch_id, total_amount, paid_amount, payment_status
   FROM invoices WHERE visit_id = 9005;
   SELECT invoice_item_id, item_name, payable_amount FROM invoice_items
   WHERE invoice_id = (SELECT invoice_id FROM invoices WHERE visit_id = 9005);
   ```
   - **Kỳ vọng**: Tổng `1000000.00`, `paid_amount = 0.00`, `UNPAID`, chỉ có đúng 1 dòng dịch vụ `1.000.000 đ`.

### 12. `ITC-INV-003` — Đồng bộ hóa đơn dịch vụ và thuốc
1. Trước khi lưu, ghi lại tồn kho lô `9001`: `qty_on_hand = 50.00`.
2. Mở `/invoices/create?visitId=9006` (`BN IT17 Hóa đơn DV+Thuốc`).
3. Chọn dịch vụ `500.000 đ` và chọn mua **10 viên** thuốc `Thuốc Test Đủ Tồn 5k/viên` (`50.000 đ`) → Lưu hóa đơn.
4. **Đối chiếu DB**:
   ```sql
   SELECT invoice_code, invoice_type, total_amount FROM invoices WHERE visit_id = 9006;
   SELECT item_type, item_name, quantity, unit_price, payable_amount FROM invoice_items
   WHERE invoice_id = (SELECT invoice_id FROM invoices WHERE visit_id = 9006);
   SELECT batch_id, qty_on_hand FROM inventory_batches WHERE batch_id = 9001;
   SELECT movement_type, qty_change, qty_balance_after FROM stock_movements WHERE batch_id = 9001;
   SELECT JSON_EXTRACT(prescription_json, '$.prescriptions[0].items[0].boughtQuantity') AS bought_qty
   FROM visits WHERE visit_id = 9006;
   ```
   - **Kỳ vọng**: `invoice_type = 'MIXED'`, `total_amount = 550000.00`, dòng thuốc `50000.00`, `bought_qty = 10`, tồn kho lô `9001` giảm đúng 1 lần từ `50.00` → `40.00`, có 1 dòng `PRESCRIPTION_DISPENSE` `-10.00`.

### 13. `ITC-INV-005` — Đổi điểm khi lập hóa đơn
1. Mở `/invoices/create?visitId=9007` (`BN IT17 Đổi 100 điểm`, đang có `100` điểm, `pointValue = 10`).
2. Nhập **Số điểm quy đổi** = `100` → Preview thấy giảm điểm `1.000 đ`, phải trả `999.000 đ` → Lưu hóa đơn.
3. > **Lưu ý nghiệp vụ thực tế của hệ thống**: Ở bước tạo hóa đơn (`UNPAID`), hệ thống giữ chỗ `pointsRedeemed = 100`, `pointDiscount = 1000` trong `invoices.pricing_breakdown_json` và **chỉ trừ chính thức `patients.loyalty_points_balance` + ghi `patient_loyalty_ledger` (`POINT_REDEEM`) khi hóa đơn được thu đủ `PAID`** (bằng `finalizeInvoiceBenefits`). Để thấy đủ cả ví và lịch sử điểm, bấm thu tiền đủ `999.000 đ` cho hóa đơn vừa tạo.
4. **Đối chiếu DB**:
   ```sql
   SELECT invoice_code, total_amount, payment_status,
          JSON_EXTRACT(pricing_breakdown_json, '$.pointsRedeemed') AS pts_used,
          JSON_EXTRACT(pricing_breakdown_json, '$.pointDiscount') AS pts_discount
   FROM invoices WHERE visit_id = 9007;
   SELECT patient_code, loyalty_points_balance FROM patients WHERE patient_id = 9004;
   SELECT entry_type, points_delta, points_balance_after, reference_type
   FROM patient_loyalty_ledger WHERE patient_id = 9004;
   ```

### 14. `ITC-INV-006` — Chặn lập lại dịch vụ đã có hóa đơn
1. Mở `/invoices/create?visitId=9008` (`performed_id = 9009`) ở **2 tab trình duyệt cùng lúc** (Tab 1 và Tab 2).
2. Ở **Tab 1**: bấm **Lưu hóa đơn** → thành công (tạo hóa đơn chứa `performed_id = 9009`).
3. Chuyển sang **Tab 2**: bấm **Lưu hóa đơn** lần nữa với cùng `performed_id = 9009`.
4. **Kỳ vọng**: Tab 2 bị từ chối với thông báo `"Dịch vụ ... đã được lập hóa đơn còn hiệu lực trước đó."`.
5. **Đối chiếu DB**:
   ```sql
   SELECT COUNT(*) AS active_invoice_count
   FROM invoice_items ii JOIN invoices i ON ii.invoice_id = i.invoice_id
   WHERE ii.performed_id = 9009 AND i.payment_status <> 'CANCELLED'; -- Phải bằng 1
   ```

### 15. `ITC-INV-007` — Rollback khi lập hóa đơn lỗi tồn kho
1. Trước khi test, kiểm tra mốc ban đầu: lô `9002` có `qty_on_hand = 5.00`, bệnh nhân `9006` có `loyalty_points_balance = 100`, số hóa đơn của `visit_id = 9009` là `0`.
2. Mở `/invoices/create?visitId=9009` (`BN IT17 Rollback tồn kho`).
3. Chọn dịch vụ `500.000 đ`, nhập đổi điểm (nếu muốn kiểm tra thêm) và chọn mua **20 viên** thuốc `Thuốc Test Thiếu Tồn` (vượt tồn kho hiện có là `5` viên) → bấm **Lưu hóa đơn**.
4. **Kỳ vọng**: Hệ thống báo lỗi không đủ tồn kho và **rollback toàn bộ**.
5. **Đối chiếu DB**:
   ```sql
   SELECT COUNT(*) FROM invoices WHERE visit_id = 9009; -- Phải = 0
   SELECT qty_on_hand FROM inventory_batches WHERE batch_id = 9002; -- Vẫn = 5.00
   SELECT loyalty_points_balance FROM patients WHERE patient_id = 9006; -- Vẫn = 100
   SELECT JSON_EXTRACT(prescription_json, '$.prescriptions[0].items[0].boughtQuantity') FROM visits WHERE visit_id = 9009; -- Vẫn = 0
   ```

### 16. `ITC-PAY-001` — Thu hai đợt và cập nhật công nợ
1. Mở chi tiết hóa đơn `/invoices/9001` (`IT17-INV-PAY01`, tổng `1.000.000 đ`, `UNPAID`).
2. **Đợt 1**: Bấm **Thu tiền**, nhập `300000`, phương thức `CASH` → Xác nhận. Tải lại trang → trạng thái `PARTIAL`, còn nợ `700.000 đ`.
3. **Đợt 2**: Bấm **Thu tiền**, nhập `700000`, phương thức `CASH` → Xác nhận. Tải lại trang → trạng thái `PAID`, còn nợ `0 đ`.
4. **Đối chiếu DB**:
   ```sql
   SELECT invoice_code, total_amount, paid_amount, payment_status FROM invoices WHERE invoice_id = 9001;
   SELECT tx_code, amount, payment_method, status FROM financial_transactions WHERE invoice_id = 9001;
   ```
   - **Kỳ vọng**: `paid_amount = 1000000.00`, `PAID`, có đúng 2 phiếu thu tổng `1.000.000 đ`.

### 17. `ITC-PAY-004` — Gửi lại yêu cầu không thu trùng (`IT17_PAY_DUP`)
1. Mở `/invoices/9002` (`IT17-INV-PAY04`, nợ `1.000.000 đ`).
2. Mở **DevTools (F12) → Console**, chạy 2 lần liên tiếp cùng `idempotencyKey = "IT17_PAY_DUP"`:
   ```js
   const payload = { invoiceId: 9002, amount: 300000, paymentMethod: 'CASH', idempotencyKey: 'IT17_PAY_DUP', notes: 'Test dup' };
   await fetch('/api/invoices/9002/quick-pay', { method: 'POST', headers: {'Content-Type':'application/json'}, body: JSON.stringify(payload) }).then(r=>r.json()).then(console.log);
   await fetch('/api/invoices/9002/quick-pay', { method: 'POST', headers: {'Content-Type':'application/json'}, body: JSON.stringify(payload) }).then(r=>r.json()).then(console.log);
   ```
   *(Hoặc mở modal Thu tiền trên `/invoices/9002`, đổi giá trị input ẩn `#quickPayIdempotencyKey` thành `IT17_PAY_DUP` rồi submit 2 lần).*
3. **Đối chiếu DB**:
   ```sql
   SELECT tx_id, tx_code, amount, allocations_json
   FROM financial_transactions WHERE invoice_id = 9002;
   SELECT paid_amount, payment_status FROM invoices WHERE invoice_id = 9002;
   ```
   - **Kỳ vọng**: Chỉ đúng **1** phiếu thu `300000.00`, `paid_amount = 300000.00`, không tăng allocation hay điểm lần 2.

### 18. `ITC-PAY-007` — Phân bổ tiền vào chi tiết hóa đơn
1. Mở `/invoices/9003` (`IT17-INV-PAY07` gồm 2 dòng cố định: dòng 1 = `300.000 đ`, dòng 2 = `700.000 đ`).
2. Thu `500000` (`CASH`) → mở chi tiết phân bổ trên hóa đơn (hoặc gọi `/api/payments/invoice/9003/allocations`).
3. **Đối chiếu DB**:
   ```sql
   SELECT line_order, item_name, payable_amount, paid_amount, payment_status
   FROM invoice_items WHERE invoice_id = 9003 ORDER BY line_order;
   SELECT allocations_json FROM financial_transactions WHERE invoice_id = 9003;
   ```
   - **Kỳ vọng**:
     - Dòng 1 (`300.000`): `paid_amount = 300000.00`, `PAID`.
     - Dòng 2 (`700.000`): `paid_amount = 200000.00`, còn nợ `500.000`, `PARTIAL`.
     - Tổng phân bổ trong `allocations_json` = `500.000`.

### 19. `ITC-DEP-006` — Gửi lại yêu cầu không nạp ví trùng (`IT17_DEP_DUP`)
1. Mở `/payments/deposits/create?profileId=9008` (`BN IT17 Nạp ví trùng key`, ví hiện `0 đ`).
2. Mở **DevTools Console**, gọi 2 lần liên tiếp cùng `idempotencyKey = "IT17_DEP_DUP"`:
   ```js
   const dep = { profileId: 9008, branchId: 9001, amount: 1000000, paymentMethod: 'CASH', paymentType: 'ADVANCE_DEPOSIT', idempotencyKey: 'IT17_DEP_DUP', notes: 'Test dup deposit' };
   await fetch('/api/payments/deposit', { method: 'POST', headers: {'Content-Type':'application/json'}, body: JSON.stringify(dep) }).then(r=>r.json()).then(console.log);
   await fetch('/api/payments/deposit', { method: 'POST', headers: {'Content-Type':'application/json'}, body: JSON.stringify(dep) }).then(r=>r.json()).then(console.log);
   ```
3. **Đối chiếu DB**:
   ```sql
   SELECT deposit_balance FROM patients WHERE patient_id = 9008; -- Phải = 1000000.00
   SELECT tx_id, tx_code, tx_category, amount FROM financial_transactions WHERE patient_id = 9008; -- Chỉ 1 dòng PATIENT_DEPOSIT
   ```

### 20. `ITC-DEP-007` — Nạp và dùng ví thanh toán
1. Mở `/payments/deposits/create?profileId=9009` (`BN IT17 Nạp và dùng ví`, ví ban đầu `0 đ`) → nạp `1000000` (`CASH`) → Xác nhận.
2. Mở `/invoices/9004` (`IT17-INV-DEP07`, nợ `1.000.000 đ`) → bấm **Thu tiền**, chọn phương thức **Ví cọc (`DEPOSIT_WALLET`)**, nhập `400000` → Xác nhận.
3. **Đối chiếu DB**:
   ```sql
   SELECT deposit_balance FROM patients WHERE patient_id = 9009; -- Còn 600000.00
   SELECT total_amount, paid_amount, payment_status FROM invoices WHERE invoice_id = 9004; -- paid = 400000, nợ 600000
   SELECT tx_code, tx_category, payment_method, amount FROM financial_transactions WHERE patient_id = 9009 ORDER BY tx_id;
   ```
   - **Kỳ vọng**: Có đúng 2 giao dịch tách biệt: `PATIENT_DEPOSIT` (`CASH`, `1.000.000`) và `PATIENT_PAYMENT` (`WALLET_DEPOSIT`, `400.000`).

### 21. `ITC-REF-001` — Hoàn tiền giữ nguyên giá trị hóa đơn
1. Mở `/payments/refunds` → tạo yêu cầu hoàn tiền cho bệnh nhân `IT17-BN-REF` (`9010`), chọn hóa đơn `IT17-INV-REF01` (`invoice_id = 9005`, đã thu đủ `1.000.000 đ`).
2. Nhập số tiền hoàn: `200000`, phương thức `CASH`, lý do `Hoàn test ITC-REF-001`, **BỎ TÍCH** *Giảm tổng hóa đơn (`reduceInvoiceTotal = false`)* → Xác nhận.
3. **Đối chiếu DB**:
   ```sql
   SELECT invoice_code, total_amount, paid_amount, payment_status FROM invoices WHERE invoice_id = 9005;
   SELECT tx_code, direction, tx_category, amount, bank_snapshot_json FROM financial_transactions WHERE invoice_id = 9005 AND tx_category = 'PATIENT_REFUND';
   SELECT action_code, metadata_json FROM audit_logs WHERE entity_type = 'INVOICE' AND entity_id = 9005;
   ```
   - **Kỳ vọng**: `total_amount = 1000000.00`, `paid_amount = 800000.00` (nợ `200.000`, `PARTIAL`), có 1 `PATIENT_REFUND` `200000.00` và 1 `audit_logs` action `REFUND`.

### 22. `ITC-REF-002` — Hoàn tiền kèm giảm nghĩa vụ hóa đơn
1. Tại `/payments/refunds`, chọn hóa đơn `IT17-INV-REF02` (`invoice_id = 9006`, đã thu đủ `1.000.000 đ`).
2. Nhập số tiền hoàn: `200000`, phương thức `CASH`, lý do `Hoàn test ITC-REF-002`, **TÍCH CHỌN** *Giảm tổng hóa đơn (`reduceInvoiceTotal = true`)* → Xác nhận.
3. **Đối chiếu DB**:
   ```sql
   SELECT invoice_code, total_amount, paid_amount, payment_status FROM invoices WHERE invoice_id = 9006;
   SELECT action_code, metadata_json FROM audit_logs WHERE entity_type = 'INVOICE' AND entity_id = 9006;
   ```
   - **Kỳ vọng**: `total_amount = 800000.00`, `paid_amount = 800000.00`, nợ `0` (`PAID`); `audit_logs` có đủ 2 dòng `REFUND` và `ADJUST` (không giảm tổng 2 lần).

### 23. `ITC-REF-004` — Chặn hoàn vượt số tiền được hoàn
1. Tại `/payments/refunds`, chọn hóa đơn `IT17-INV-REF04` (`invoice_id = 9007`, đã thu `1.000.000 đ`).
2. Nhập số tiền hoàn: `1000001` → gửi form (nếu UI chặn `max`, gửi qua DevTools hoặc sửa attribute `max`).
3. **Kỳ vọng**: Bị từ chối; DB giữ nguyên `paid_amount = 1000000.00`, không tạo `PATIENT_REFUND` hay `audit_logs` mới.

### 24. `ITC-EXP-001` — Lưu phiếu chi và đồng bộ báo cáo
1. Vào `/admin/reports?branchId=9001&startDate=2026-10-01&endDate=2026-10-31&tab=financial`, ghi lại tổng **Chi phí vận hành** hiện tại của Chi nhánh A (`9001`) trong kỳ `2026-10-01 .. 2026-10-31` (ban đầu = `0 đ`).
2. Mở `/expenses/create`, tạo phiếu chi:
   - Chi nhánh: `Chi nhánh A (IT17)` (`9001`)
   - Số tiền: `500000`
   - Phương thức: `CASH`
   - Ngày chi: một ngày trong kỳ `T` (ví dụ `2026-10-15`, chú ý cột `transacted_at` để kiểm tra báo cáo dùng `transacted_at` — nếu chọn kỳ `T` là hôm nay `CURDATE()` thì chắc chắn khớp `transacted_at`!)
   - Danh mục / Người nhận / Mô tả: `Văn phòng phẩm` / `NCC Test` / `Chi test ITC-EXP-001`.
   - > **Mẹo**: Vì báo cáo tài chính lọc chi phí theo `transacted_at` (thời điểm tạo phiếu), hãy chọn kỳ `T` là **hôm nay (`CURDATE() .. CURDATE()`)** cho `ITC-EXP-001` để thấy chi phí báo cáo Chi nhánh A tăng ngay lập tức đúng `+500.000 đ`!
3. **Đối chiếu DB**:
   ```sql
   SELECT tx_code, branch_id, amount, payment_method, created_by_user_id, bank_snapshot_json
   FROM financial_transactions
   WHERE branch_id = 9001 AND tx_category = 'OPERATING_EXPENSE' ORDER BY tx_id DESC LIMIT 1;
   ```

### 25. `ITC-EXP-007` — Chặn phiếu chi ngoài chi nhánh
1. Đang đăng nhập `it17_ketoan_a` (chỉ có quyền `branchId = 9001`, không có quyền `9002`).
2. Mở `/expenses/create`, điền đầy đủ form hợp lệ nhưng đổi `branchId` sang `9002` (Branch B) bằng DevTools Elements hoặc gửi POST bằng DevTools Console:
   ```js
   const fd = new URLSearchParams({ branchId: '9002', amount: '500000', paymentMethod: 'CASH', expenseCategory: 'Khác', expenseDate: '2026-12-10', recipientName: 'Test B', description: 'Test chan chi nhanh B' });
   fetch('/expenses/create', { method: 'POST', body: fd }).then(r => console.log('HTTP:', r.status, r.url));
   ```
3. **Kỳ vọng**: Bị từ chối (`403` / thông báo không có quyền truy cập chi nhánh).
4. **Đối chiếu DB**:
   ```sql
   SELECT * FROM financial_transactions WHERE branch_id = 9002 AND tx_category = 'OPERATING_EXPENSE'; -- Phải 0 dòng
   ```

---

## MODULE 8: REPORTS & PAYROLL (10 TCs)
**Đăng nhập**: `it17_admin` / `12345678`
*(Lưu ý: với Admin, `/admin/reports` tự chuyển hướng về `/home` có cùng bộ lọc & tab; hoặc dùng `it17_ketoan_ab` để mở thẳng `/admin/reports`.)*

### 26. `ITC-FIN-001` — Đối soát thực thu và tiền ví
1. Mở `/home?branchId=9003&startDate=2026-10-01&endDate=2026-10-31&tab=financial` (Chi nhánh `Chi nhánh A - Báo cáo (IT17)`, kỳ `T = 01/10/2026 – 31/10/2026`).
2. **Kỳ vọng trên UI & đối chiếu DB**:
   - Tiền mặt (`CASH`): `300.000 đ`
   - Chuyển khoản (`BANK_TRANSFER`): `200.000 đ`
   - Quẹt thẻ POS (`CARD`): `100.000 đ`
   - Nạp cọc mới (`PATIENT_DEPOSIT`): `1.000.000 đ`
   - **Tổng thực thu**: **`1.600.000 đ`**
   - **Thanh toán bằng ví cọc (`WALLET_DEPOSIT`)**: **`400.000 đ`** hiển thị tách riêng, **KHÔNG** cộng trùng vào `1.600.000 đ`.

### 27. `ITC-FIN-002` — Đối soát thuần, chi phí và lợi nhuận
1. Trên cùng màn hình `/home?branchId=9003&startDate=2026-10-01&endDate=2026-10-31&tab=financial`:
   - Tổng thực thu: `1.600.000 đ`
   - Tổng hoàn tiền (`PATIENT_REFUND`): `200.000 đ`
   - **Thực thu thuần**: **`1.400.000 đ`** (`1.600.000 - 200.000`)
   - **Chi phí vận hành**: **`400.000 đ`**
   - **Chênh lệch Thu - Chi (Thặng dư hoạt động)**: **`1.000.000 đ`** (`1.400.000 - 400.000`)
2. > **Lưu ý quan trọng về Thuế 20% trong code hiện tại**: Hiện tại `ReportServiceImpl` và `FinancialReportDTO` chỉ tính đến **Chênh lệch Thu - Chi = `1.000.000 đ`** (chưa có trường cấu hình thuế suất 20% và lợi nhuận sau thuế `800.000 đ` trên UI/BE). Nếu bộ test của bạn bắt buộc có chỉ tiêu Thuế 20% = `200.000` / Sau thuế = `800.000`, cần ghi chú hoặc bổ sung tính năng đó vào báo cáo trước khi nghiệm thu TC này.

### 28. `ITC-FIN-004` — Lọc đúng chi nhánh và trọn kỳ
1. Vẫn ở bộ lọc `branchId = 9003`, `2026-10-01` → `2026-10-31`:
   - Giao dịch **đầu kỳ** `IT17-RPT-CASH` (`2026-10-01 00:00:00`, `300.000`) → **ĐƯỢC TÍNH**.
   - Giao dịch **cuối ngày kết thúc** `IT17-RPT-DEP` (`2026-10-31 23:59:59`, `1.000.000`) → **ĐƯỢC TÍNH**.
   - Giao dịch **trước kỳ 1 giây** `IT17-RPT-BEFORE` (`2026-09-30 23:59:59`, `999.000`) → **BỊ LOẠI**.
   - Giao dịch **sau kỳ** `IT17-RPT-AFTER` (`2026-11-01 00:00:00`, `888.000`) → **BỊ LOẠI**.
   - Giao dịch **tại Chi nhánh B** `IT17-RPT-BRB` (`branch_id = 9002`, `2026-10-15`, `777.000`) → **BỊ LOẠI**.
2. Tổng thực thu giữ nguyên đúng **`1.600.000 đ`**, không lẫn `999k`, `888k` hay `777k`.

### 29. `ITC-FIN-005` — Đối soát công nợ kỳ và hiện tại
1. Trên cùng bộ lọc `branchId = 9003`, `2026-10-01` → `2026-10-31`, kiểm tra tab **Báo cáo Tài chính** & tab **Công nợ Bệnh nhân** (`tab=debts`):
   - **Công nợ phát sinh trong kỳ T**: **`700.000 đ`** (chỉ tính `IT17-INV-DEBT-IN` ngày `2026-10-18`).
   - **Công nợ lũy kế hiện tại (phạm vi A)**: **`1.000.000 đ`** (`IT17-INV-DEBT-PRE` `300.000` ngày `2026-09-25` + `IT17-INV-DEBT-IN` `700.000`).
   - Không lẫn khoản nợ `555.000 đ` của Chi nhánh B (`9002`).

### 30. `ITC-XLS-001` — Xuất báo cáo tài chính theo bộ lọc
1. Bấm **Xuất Excel (.xlsx)** → chọn loại **Báo cáo Tài chính (`FINANCIAL`)**, Chi nhánh `9003`, từ `2026-10-01` đến `2026-10-31` → bấm **Tải file Excel (.xlsx)** (hoặc mở thẳng `/admin/reports/export?reportType=FINANCIAL&branchId=9003&startDate=2026-10-01&endDate=2026-10-31`).
2. Mở file `Bao_Cao_Tai_Chinh_2026-10-01_den_2026-10-31.xlsx`: đối chiếu đủ 3 sheet (*Tài chính & Dòng tiền*, *Chi tiết Hóa đơn*, *Công nợ Bệnh nhân*) khớp 100% số liệu trên UI (`1.600.000`, `400.000` ví, `200.000` hoàn, `1.400.000` thuần, `400.000` chi, `1.000.000` chênh lệch).

### 31. `ITC-XLS-003` — Xuất danh sách công nợ hiện tại
1. Xuất Excel loại **`DEBTS`** cho Chi nhánh `9003` (`/admin/reports/export?reportType=DEBTS&branchId=9003&startDate=2026-10-01&endDate=2026-10-31`).
2. Mở file `Bao_Cao_Cong_No_...xlsx`:
   - Chỉ có bệnh nhân `IT17-BN-RPT-A` (`BN IT17 Báo cáo & Nợ A`) với tổng nợ hiện tại **`1.000.000 đ`**.
   - **KHÔNG** lẫn bệnh nhân `IT17-BN-RPT-B` (`555.000 đ`) của Chi nhánh B.

---

### Thứ tự chạy Payroll & Salary Advances (QUAN TRỌNG)
> Hãy chạy **`ITC-PRD-001` + `ITC-PRD-006` TRƯỚC**, rồi mới chạy **`ITC-ADV-001` + `ITC-ADV-008`** (vì `ITC-ADV-008` sẽ chi thêm 1 khoản tạm ứng `2.000.000 đ` nữa cho `N1`, nếu chạy trước thì kỳ lương sẽ thấy 2 khoản tạm ứng `PAID` thay vì 1 khoản `2.000.000 đ`).

### 32 & 33. `ITC-PRD-001` & `ITC-PRD-006` — Tạo kỳ lương 11/2026 & Giữ chỗ tạm ứng DRAFT
1. Mở `/payroll` → bấm **Khởi tạo kỳ lương mới**.
2. Chọn:
   - Chi nhánh: **`Chi nhánh A - Lương (IT17)` (`9004`)**
   - Tháng: **`11`**, Năm: **`2026`**
   - Bấm **Khởi tạo**.
3. Kiểm tra trang chi tiết kỳ lương vừa mở:
   - **Trạng thái kỳ**: `DRAFT`.
   - **Danh sách nhân viên (`ITC-PRD-001`)**:
     - **CÓ** `IT17-N1` (`Nguyễn Văn N1 - Active`, lương cơ bản `12.000.000 đ`, ngày công `2`).
     - **KHÔNG CÓ** `IT17-N2` (`INACTIVE`).
     - **KHÔNG CÓ** `IT17-N3` (hết phân công tại `9004` từ `2026-10-31`).
   - **Giữ chỗ tạm ứng (`ITC-PRD-006`)**:
     - Dòng lương của `N1` hiển thị tạm ứng cấn trừ / giữ chỗ = **`2.000.000 đ`**, thực lĩnh còn lại = **`10.000.000 đ`**.
4. **Đối chiếu DB**:
   ```sql
   SELECT payroll_id, period_code, staff_id, period_status, base_salary_snapshot, net_salary, calculation_breakdown_json
   FROM payrolls WHERE branch_id = 9004 AND period_code = '2026-11';
   -- Kiểm tra khoản tạm ứng 9014 CHƯA bị chuyển sang SETTLED và remainingAmount vẫn là 2000000:
   SELECT tx_id, tx_code, status, amount, bank_snapshot_json, allocations_json
   FROM financial_transactions WHERE tx_id = 9014;
   ```
   - **Kỳ vọng**: Trong `payrolls.calculation_breakdown_json`, `advanceAllocations[0].status = "RESERVED"`, `allocatedAmount = 2000000`; trong `financial_transactions` (`tx_id = 9014`), `status` vẫn là **`PAID`** (chưa `SETTLED`) và `remainingAmount` vẫn là **`2000000`**.

### 34. `ITC-ADV-001` — Admin tạo yêu cầu tạm ứng cho nhân viên
1. Mở `/payroll/advances` → bấm **Tạo yêu cầu tạm ứng**.
2. Chọn:
   - Chi nhánh: `Chi nhánh A - Lương (IT17)` (`9004`)
   - Nhân viên: `Nguyễn Văn N1 (IT17 - Active)` (`staff_id = 9005`)
   - Số tiền: `2000000`
   - Phương thức: `CASH`
   - Lý do: `Tạm ứng test ITC-ADV-001`
   - Bấm **Gửi yêu cầu**.
3. Tải lại `/payroll/advances` và đối chiếu DB:
   ```sql
   SELECT tx_id, tx_code, branch_id, staff_id, amount, status, created_by_user_id, bank_snapshot_json
   FROM financial_transactions
   WHERE branch_id = 9004 AND tx_category = 'SALARY_ADVANCE' ORDER BY tx_id DESC LIMIT 1;
   -- Đảm bảo CHƯA có phiếu chi thực tế cho đơn mới tạo:
   SELECT * FROM financial_transactions
   WHERE branch_id = 9004 AND tx_category = 'OPERATING_EXPENSE'
     AND JSON_EXTRACT(bank_snapshot_json, '$.salaryAdvanceTxId') = (
       SELECT MAX(tx_id) FROM financial_transactions WHERE branch_id = 9004 AND tx_category = 'SALARY_ADVANCE'
     ); -- Phải 0 dòng
   ```
   - **Kỳ vọng**: Đơn mới ở trạng thái `PENDING`, chưa có `paidAt`, chưa có phiếu chi `OPERATING_EXPENSE`.

### 35. `ITC-ADV-008` — Duyệt và chi tạm ứng liên kết phiếu chi
1. Tại `/payroll/advances` (mặc định đang lọc `PENDING`), tìm đơn có sẵn **`IT17-TU-PEND01`** (`tx_id = 9015`, `N1`, `2.000.000 đ`).
2. Bấm **Duyệt** trên đơn `IT17-TU-PEND01` → đơn chuyển sang `APPROVED`.
3. > **Lưu ý bộ lọc UI**: `/payroll/advances` mặc định chỉ hiển thị `PENDING`, nên sau khi duyệt hãy chọn bộ lọc trạng thái = **`Đã duyệt (APPROVED)`** (hoặc mở `/payroll/advances?status=APPROVED&branchId=9004`).
4. Bấm **Chi tiền** trên `IT17-TU-PEND01`, chọn `CASH` → bấm **Xác nhận giải ngân**.
5. **Đối chiếu DB**:
   ```sql
   -- 1) Đơn 9015 đã chuyển PAID và có paidAt, remainingAmount = 2000000:
   SELECT tx_id, tx_code, status, amount, bank_snapshot_json
   FROM financial_transactions WHERE tx_id = 9015;

   -- 2) Có ĐÚNG 1 phiếu chi OPERATING_EXPENSE liên kết salaryAdvanceTxId = 9015:
   SELECT tx_id, tx_code, tx_category, amount, status, bank_snapshot_json
   FROM financial_transactions
   WHERE tx_category = 'OPERATING_EXPENSE'
     AND JSON_EXTRACT(bank_snapshot_json, '$.salaryAdvanceTxId') = 9015;
   ```
   - **Kỳ vọng**: Cùng đơn `9015` chuyển sang `PAID`, có đúng 1 phiếu chi `2.000.000 đ` liên kết `salaryAdvanceTxId = 9015`; nếu vào lại kỳ lương `DRAFT` (hoặc bấm **Tính lại** trên `/payroll/{periodId}`), khoản tạm ứng vừa chi được tự động nạp làm nguồn cấn trừ lương của `N1`.
