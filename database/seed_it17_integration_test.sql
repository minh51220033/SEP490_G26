-- ============================================================================
-- CV-DCMS (cv_dcms_v2_compact) - INTEGRATION TEST SEED DATA (IT17)
-- Pham vi: 4 Module (35 Integration Test Cases)
--   5. Service Catalog         (ITC-CS-001, 006, 004, 009)
--   6. Membership & Promotions (ITC-CT-001, ITC-UT-001, 005, ITC-CP-001, 002, 008)
--   7. Billing & Finance       (ITC-INV-001, 003, 005, 006, 007;
--                               ITC-PAY-001, 004, 007; ITC-DEP-006, 007;
--                               ITC-REF-001, 002, 004; ITC-EXP-001, 007)
--   8. Reports & Payroll       (ITC-FIN-001, 002, 004, 005; ITC-XLS-001, 003;
--                               ITC-PRD-001, 006; ITC-ADV-001, 008)
--
-- DUNG ID CO DINH TU 9001 TRO LEN & PREFIX 'IT17' DE KHONG ANH HUONG DU LIEU CU.
-- Mat khau tat ca tai khoan test: "12345678" (BCrypt cost 10).
-- Co the chay lai nhieu lan (tu dong don sach du lieu IT17 cu truoc khi nap).
-- ============================================================================

USE `cv_dcms_v2_compact`;
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;
SET SQL_SAFE_UPDATES = 0;

-- ============================================================================
-- 0. DON SACH DU LIEU TEST IT17 CU (IDEMPOTENT RESET)
-- ============================================================================
DELETE FROM `audit_logs`
 WHERE `branch_id` IN (9001, 9002, 9003, 9004)
    OR `actor_user_id` BETWEEN 9001 AND 9010
    OR (`entity_type` = 'INVOICE' AND `entity_id` IN (SELECT `invoice_id` FROM `invoices` WHERE `branch_id` IN (9001, 9002, 9003, 9004)));

DELETE FROM `patient_loyalty_ledger`
 WHERE `patient_id` BETWEEN 9001 AND 9020;

DELETE FROM `stock_movements`
 WHERE `branch_id` IN (9001, 9002, 9003, 9004)
    OR `item_id` IN (9001, 9002);

DELETE FROM `financial_transactions`
 WHERE `branch_id` IN (9001, 9002, 9003, 9004)
    OR `tx_id` BETWEEN 9001 AND 9050
    OR JSON_UNQUOTE(JSON_EXTRACT(`bank_snapshot_json`, '$.idempotencyKey')) IN ('IT17_PAY_DUP', 'IT17_DEP_DUP');

DELETE FROM `invoice_items`
 WHERE `invoice_id` IN (SELECT `invoice_id` FROM `invoices` WHERE `branch_id` IN (9001, 9002, 9003, 9004))
    OR `invoice_item_id` BETWEEN 9001 AND 9050;

DELETE FROM `invoices`
 WHERE `branch_id` IN (9001, 9002, 9003, 9004)
    OR `invoice_id` BETWEEN 9001 AND 9050;

DELETE FROM `performed_services`
 WHERE `visit_id` BETWEEN 9001 AND 9050
    OR `performed_id` BETWEEN 9001 AND 9050;

DELETE FROM `visits`
 WHERE `branch_id` IN (9001, 9002, 9003, 9004)
    OR `visit_id` BETWEEN 9001 AND 9050;

DELETE FROM `payrolls`
 WHERE `branch_id` IN (9001, 9002, 9003, 9004);

DELETE FROM `staff_shifts`
 WHERE `branch_id` IN (9001, 9002, 9003, 9004)
    OR `shift_id` BETWEEN 9001 AND 9050;

DELETE FROM `inventory_batches`
 WHERE `branch_id` IN (9001, 9002, 9003, 9004)
    OR `batch_id` IN (9001, 9002);

DELETE FROM `inventory_items`
 WHERE `item_id` IN (9001, 9002)
    OR `item_code` IN ('IT17-MED-OK', 'IT17-MED-LOW');

DELETE FROM `patients`
 WHERE `patient_id` BETWEEN 9001 AND 9020
    OR `patient_code` LIKE 'IT17-BN-%';

DELETE FROM `promotions`
 WHERE `promotion_id` BETWEEN 9001 AND 9020
    OR `promo_code` IN ('IT17_BASE', 'GOLD', 'IT17_GOLD', 'IT17_PROMO_LINK', 'IT17_PROMO', 'IT17_FIXED', 'IT17_SCOPE');

DELETE FROM `services`
 WHERE `service_id` BETWEEN 9001 AND 9020
    OR `service_code` IN ('IT17_SVC01', 'IT17_SVC02', 'IT17_OFF_MARKER', 'S_LINK', 'S_IT', 'IT17_SVC_700K', 'IT17_SVC_500K', 'IT17_SVC_300K')
    OR `category_code` IN ('C_PROC', 'C_OFF');

DELETE FROM `staff_profiles`
 WHERE `staff_id` BETWEEN 9001 AND 9020
    OR `staff_code` LIKE 'IT17-%';

DELETE FROM `users`
 WHERE `user_id` BETWEEN 9001 AND 9020
    OR `username` LIKE 'it17_%';

DELETE FROM `branches`
 WHERE `branch_id` IN (9001, 9002, 9003, 9004)
    OR `branch_code` LIKE 'IT17-BR-%';

-- ============================================================================
-- 1. BRANCHES (4 chi nhanh tach biet giup so lieu bao cao/cong no/luong luon sach)
--   9001: Chi nhanh A (IT17)         -> Promotions (A), Billing & Finance (A)
--   9002: Chi nhanh B (IT17)         -> Promotions ngoai pham vi (B), Expense bi chan (B), No/Bao cao B, N3
--   9003: Chi nhanh A - Bao cao      -> Reports & Debt Exports (ITC-FIN-001..005, ITC-XLS-001, 003)
--   9004: Chi nhanh A - Luong        -> Payroll & Salary Advances (ITC-PRD-001, 006, ITC-ADV-001, 008)
-- ============================================================================
INSERT INTO `branches` (
  `branch_id`, `branch_code`, `branch_name`, `address`, `phone`, `email`, `tax_code`,
  `bank_accounts_json`, `session_policies_json`, `room_transition_rules_json`, `is_active`
) VALUES
(
  9001, 'IT17-BR-A', 'Chi nhánh A (IT17)', '100 Test Street A, Q1, TP.HCM',
  '02890010001', 'it17.bra@cuongvietdental.vn', '0319001001',
  JSON_ARRAY(
    JSON_OBJECT('accountId', 9001, 'bankBin', '970436', 'bankName', 'Vietcombank', 'bankShortName', 'VCB', 'accountNumber', '0071009001001', 'accountHolderName', 'CV DENTAL IT17 BRANCH A', 'isDefault', true, 'isActive', true)
  ),
  JSON_OBJECT('windows', JSON_ARRAY(), 'datePolicies', JSON_ARRAY()),
  JSON_ARRAY(),
  1
),
(
  9002, 'IT17-BR-B', 'Chi nhánh B (IT17)', '200 Test Street B, Thủ Đức, TP.HCM',
  '02890010002', 'it17.brb@cuongvietdental.vn', '0319001002',
  JSON_ARRAY(
    JSON_OBJECT('accountId', 9002, 'bankBin', '970422', 'bankName', 'MB Bank', 'bankShortName', 'MB', 'accountNumber', '0909009002002', 'accountHolderName', 'CV DENTAL IT17 BRANCH B', 'isDefault', true, 'isActive', true)
  ),
  JSON_OBJECT('windows', JSON_ARRAY(), 'datePolicies', JSON_ARRAY()),
  JSON_ARRAY(),
  1
),
(
  9003, 'IT17-BR-RPT', 'Chi nhánh A - Báo cáo (IT17)', '300 Report Street, Q1, TP.HCM',
  '02890010003', 'it17.rpt@cuongvietdental.vn', '0319001003',
  JSON_ARRAY(
    JSON_OBJECT('accountId', 9003, 'bankBin', '970436', 'bankName', 'Vietcombank', 'bankShortName', 'VCB', 'accountNumber', '0071009003003', 'accountHolderName', 'CV DENTAL IT17 REPORT', 'isDefault', true, 'isActive', true)
  ),
  JSON_OBJECT('windows', JSON_ARRAY(), 'datePolicies', JSON_ARRAY()),
  JSON_ARRAY(),
  1
),
(
  9004, 'IT17-BR-PAY', 'Chi nhánh A - Lương (IT17)', '400 Payroll Street, Q1, TP.HCM',
  '02890010004', 'it17.pay@cuongvietdental.vn', '0319001004',
  JSON_ARRAY(
    JSON_OBJECT('accountId', 9004, 'bankBin', '970436', 'bankName', 'Vietcombank', 'bankShortName', 'VCB', 'accountNumber', '0071009004004', 'accountHolderName', 'CV DENTAL IT17 PAYROLL', 'isDefault', true, 'isActive', true)
  ),
  JSON_OBJECT('windows', JSON_ARRAY(), 'datePolicies', JSON_ARRAY()),
  JSON_ARRAY(),
  1
);

-- ============================================================================
-- 2. USERS (Password tat ca: "12345678")
--   9001: it17_admin     (ADMIN - toan quyen moi chi nhanh)
--   9002: it17_ketoan_a  (ACCOUNTANT - CHI DUOC CAP CHI NHANH A = 9001 -> test ITC-EXP-007)
--   9003: it17_ketoan_ab (ACCOUNTANT - duoc cap A/B/RPT = 9001, 9002, 9003 -> test ITC-CP-008 & Reports)
--   9004: it17_bs_a      (DOCTOR - bac si kham cho cac luot test)
--   9005: it17_n1        (RECEPTIONIST - tai khoan nhan vien N1 cho Payroll)
-- ============================================================================
INSERT INTO `users` (
  `user_id`, `username`, `email`, `phone_number`, `password_hash`, `primary_role`,
  `primary_branch_id`, `access_control_json`, `status`
) VALUES
(9001, 'it17_admin', 'it17.admin@cuongvietdental.vn', '0999009001',
 '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'ADMIN', 9001,
 JSON_OBJECT('extraRoles', JSON_ARRAY(), 'permissions', JSON_ARRAY('ALL')), 'ACTIVE'),

(9002, 'it17_ketoan_a', 'it17.ketoan.a@cuongvietdental.vn', '0999009002',
 '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'ACCOUNTANT', 9001,
 JSON_OBJECT('managedBranchIds', JSON_ARRAY(9001)), 'ACTIVE'),

(9003, 'it17_ketoan_ab', 'it17.ketoan.ab@cuongvietdental.vn', '0999009003',
 '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'ACCOUNTANT', 9001,
 JSON_OBJECT('managedBranchIds', JSON_ARRAY(9001, 9002, 9003)), 'ACTIVE'),

(9004, 'it17_bs_a', 'it17.bs.a@cuongvietdental.vn', '0999009004',
 '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'DOCTOR', 9001,
 JSON_OBJECT('managedBranchIds', JSON_ARRAY(9001, 9002, 9003)), 'ACTIVE'),

(9005, 'it17_n1', 'it17.n1@cuongvietdental.vn', '0999009005',
 '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'RECEPTIONIST', 9004,
 JSON_OBJECT('managedBranchIds', JSON_ARRAY(9004)), 'ACTIVE');

-- ============================================================================
-- 3. STAFF PROFILES
--   9002: Ke toan A (chi 9001)
--   9003: Ke toan A/B/RPT (9001, 9002, 9003 - KHONG thuoc 9004)
--   9004: Bac si A (9001, 9002, 9003)
--   9005: N1 (ACTIVE, phan cong 9004, base_salary = 12,000,000)  -> DUOC NAP vao ky luong 2026-11
--   9006: N2 (INACTIVE, thuoc 9004)                              -> BI LOAI khoi ky luong 2026-11
--   9007: N3 (ACTIVE, primary_branch=9002, phan cong 9004 ket thuc 2026-10-31) -> BI LOAI khoi ky luong 2026-11 tai 9004
-- ============================================================================
INSERT INTO `staff_profiles` (
  `staff_id`, `user_id`, `primary_branch_id`, `staff_code`, `full_name`, `gender`, `dob`,
  `phone_number`, `email`, `position_title`, `base_salary`,
  `tax_insurance_profile_json`, `employment_profile_json`, `status`
) VALUES
(9002, 9002, 9001, 'IT17-KT-A', 'Kế toán Chi nhánh A (IT17)', 'FEMALE', '1994-05-10',
 '0999009002', 'it17.ketoan.a@cuongvietdental.vn', 'Kế toán chi nhánh A', 14000000.00,
 JSON_OBJECT('allowanceAmount', 0),
 JSON_OBJECT('branchAssignments', JSON_ARRAY(
   JSON_OBJECT('assignmentId', 90021, 'branchId', 9001, 'branchCode', 'IT17-BR-A', 'branchName', 'Chi nhánh A (IT17)', 'isPrimary', true, 'startDate', '2026-01-01', 'endDate', NULL, 'status', 'ACTIVE')
 )), 'ACTIVE'),

(9003, 9003, 9001, 'IT17-KT-AB', 'Kế toán Liên Chi nhánh A/B (IT17)', 'FEMALE', '1993-04-12',
 '0999009003', 'it17.ketoan.ab@cuongvietdental.vn', 'Kế toán tổng hợp A/B', 16000000.00,
 JSON_OBJECT('allowanceAmount', 0),
 JSON_OBJECT('branchAssignments', JSON_ARRAY(
   JSON_OBJECT('assignmentId', 90031, 'branchId', 9001, 'branchCode', 'IT17-BR-A', 'branchName', 'Chi nhánh A (IT17)', 'isPrimary', true, 'startDate', '2026-01-01', 'endDate', NULL, 'status', 'ACTIVE'),
   JSON_OBJECT('assignmentId', 90032, 'branchId', 9002, 'branchCode', 'IT17-BR-B', 'branchName', 'Chi nhánh B (IT17)', 'isPrimary', false, 'startDate', '2026-01-01', 'endDate', NULL, 'status', 'ACTIVE'),
   JSON_OBJECT('assignmentId', 90033, 'branchId', 9003, 'branchCode', 'IT17-BR-RPT', 'branchName', 'Chi nhánh A - Báo cáo (IT17)', 'isPrimary', false, 'startDate', '2026-01-01', 'endDate', NULL, 'status', 'ACTIVE')
 )), 'ACTIVE'),

(9004, 9004, 9001, 'IT17-BS-A', 'BS. Test Lâm Sàng (IT17)', 'MALE', '1989-07-15',
 '0999009004', 'it17.bs.a@cuongvietdental.vn', 'Bác sĩ điều trị', 25000000.00,
 JSON_OBJECT('allowanceAmount', 0),
 JSON_OBJECT('branchAssignments', JSON_ARRAY(
   JSON_OBJECT('assignmentId', 90041, 'branchId', 9001, 'branchCode', 'IT17-BR-A', 'branchName', 'Chi nhánh A (IT17)', 'isPrimary', true, 'startDate', '2026-01-01', 'endDate', NULL, 'status', 'ACTIVE'),
   JSON_OBJECT('assignmentId', 90042, 'branchId', 9002, 'branchCode', 'IT17-BR-B', 'branchName', 'Chi nhánh B (IT17)', 'isPrimary', false, 'startDate', '2026-01-01', 'endDate', NULL, 'status', 'ACTIVE')
 )), 'ACTIVE'),

(9005, 9005, 9004, 'IT17-N1', 'Nguyễn Văn N1 (IT17 - Active)', 'MALE', '1995-03-20',
 '0999009005', 'it17.n1@cuongvietdental.vn', 'Chuyên viên phòng khám', 12000000.00,
 JSON_OBJECT('allowanceAmount', 0),
 JSON_OBJECT('branchAssignments', JSON_ARRAY(
   JSON_OBJECT('assignmentId', 90051, 'branchId', 9004, 'branchCode', 'IT17-BR-PAY', 'branchName', 'Chi nhánh A - Lương (IT17)', 'isPrimary', true, 'startDate', '2026-01-01', 'endDate', NULL, 'status', 'ACTIVE')
 )), 'ACTIVE'),

(9006, NULL, 9004, 'IT17-N2', 'Trần Thị N2 (IT17 - Inactive)', 'FEMALE', '1996-08-14',
 '0999009006', 'it17.n2@cuongvietdental.vn', 'Nhân viên nghỉ việc', 10000000.00,
 JSON_OBJECT('allowanceAmount', 0),
 JSON_OBJECT('branchAssignments', JSON_ARRAY(
   JSON_OBJECT('assignmentId', 90061, 'branchId', 9004, 'branchCode', 'IT17-BR-PAY', 'branchName', 'Chi nhánh A - Lương (IT17)', 'isPrimary', true, 'startDate', '2026-01-01', 'endDate', NULL, 'status', 'ACTIVE')
 )), 'INACTIVE'),

(9007, NULL, 9002, 'IT17-N3', 'Lê Văn N3 (IT17 - Hết phân công A trước 11/2026)', 'MALE', '1992-11-05',
 '0999009007', 'it17.n3@cuongvietdental.vn', 'Nhân viên điều chuyển', 10000000.00,
 JSON_OBJECT('allowanceAmount', 0),
 JSON_OBJECT('branchAssignments', JSON_ARRAY(
   JSON_OBJECT('assignmentId', 90071, 'branchId', 9004, 'branchCode', 'IT17-BR-PAY', 'branchName', 'Chi nhánh A - Lương (IT17)', 'isPrimary', false, 'startDate', '2026-01-01', 'endDate', '2026-10-31', 'status', 'ENDED'),
   JSON_OBJECT('assignmentId', 90072, 'branchId', 9002, 'branchCode', 'IT17-BR-B', 'branchName', 'Chi nhánh B (IT17)', 'isPrimary', true, 'startDate', '2026-11-01', 'endDate', NULL, 'status', 'ACTIVE')
 )), 'ACTIVE');

-- Cham cong mau thang 11/2026 cho N1 (de ky luong 2026-11 hien so ngay cong = 2)
INSERT INTO `staff_shifts` (
  `shift_id`, `branch_id`, `staff_id`, `shift_date`, `shift_code`,
  `start_time`, `end_time`, `actual_check_in`, `actual_check_out`, `attendance_status`, `status`, `notes`
) VALUES
(9001, 9004, 9005, '2026-11-02', 'FULL_DAY', '08:00:00', '17:30:00', '2026-11-02 07:55:00', '2026-11-02 17:35:00', 'ON_TIME', 'ACTIVE', 'Ca lam viec IT17 N1'),
(9002, 9004, 9005, '2026-11-03', 'FULL_DAY', '08:00:00', '17:30:00', '2026-11-03 07:58:00', '2026-11-03 17:32:00', 'ON_TIME', 'ACTIVE', 'Ca lam viec IT17 N1');

-- ============================================================================
-- 4. SERVICES & CATEGORIES (C_PROC ACTIVE/PROCEDURE, C_OFF INACTIVE)
--   LUU Y: He thong sinh nhom danh muc tu services.clinical_specs_json.
--   - IT17_SVC01 KHONG duoc seed san (de ITC-CS-001 tao moi).
--   - IT17_SVC02 (gia 250000, nhom C_PROC) -> ITC-CS-006 & khoi tao nhom C_PROC.
--   - IT17_OFF_MARKER (nhom C_OFF, categoryIsActive=false) -> khoi tao nhom C_OFF cho ITC-CS-004.
--   - S_LINK -> duoc khuyen mai 9003 tham chieu (ITC-CS-009).
--   - S_IT (1,000,000), IT17_SVC_700K, IT17_SVC_500K, IT17_SVC_300K -> Promotions & Billing.
-- ============================================================================
INSERT INTO `services` (
  `service_id`, `category_code`, `category_name`, `service_code`, `service_name`,
  `service_type`, `unit`, `base_price`, `requires_tooth`, `is_paraclinical`, `is_bookable_online`,
  `scheduling_config_json`, `commercial_policy_json`, `clinical_specs_json`, `workflow_definition_json`, `is_active`
) VALUES
(9001, 'C_PROC', 'Thủ thuật điều trị (C_PROC)', 'IT17_SVC02', 'Cạo vôi răng IT17_SVC02',
 'PROCEDURE', 'Lần', 250000.00, 0, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 30, 'preparationDurationMinutes', 0, 'procedureDurationMinutes', 30, 'turnoverDurationMinutes', 0, 'requiresChair', true, 'allowSameVisit', true),
 JSON_OBJECT('surchargeAmount', 0, 'vatRate', 0),
 JSON_OBJECT('categoryId', 9001, 'categoryType', 'PROCEDURE', 'categoryDisplayOrder', 10, 'categoryIsActive', true, 'description', 'Dịch vụ dùng cho ITC-CS-006'),
 NULL, 1),

(9002, 'C_OFF', 'Nhóm ngừng hoạt động (C_OFF)', 'IT17_OFF_MARKER', 'Dịch vụ mẫu nhóm C_OFF (Đã ngừng)',
 'PROCEDURE', 'Lần', 100000.00, 0, 0, 0,
 JSON_OBJECT('estimatedDurationMinutes', 30, 'preparationDurationMinutes', 0, 'procedureDurationMinutes', 30, 'turnoverDurationMinutes', 0, 'requiresChair', true, 'allowSameVisit', true),
 JSON_OBJECT('surchargeAmount', 0, 'vatRate', 0),
 JSON_OBJECT('categoryId', 9002, 'categoryType', 'PROCEDURE', 'categoryDisplayOrder', 99, 'categoryIsActive', false, 'description', 'Bản ghi giữ nhóm C_OFF ở trạng thái INACTIVE cho ITC-CS-004'),
 NULL, 0),

(9003, 'C_PROC', 'Thủ thuật điều trị (C_PROC)', 'S_LINK', 'Dịch vụ đang liên kết KM (S_LINK)',
 'PROCEDURE', 'Lần', 400000.00, 0, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 30, 'preparationDurationMinutes', 0, 'procedureDurationMinutes', 30, 'turnoverDurationMinutes', 0, 'requiresChair', true, 'allowSameVisit', true),
 JSON_OBJECT('surchargeAmount', 0, 'vatRate', 0),
 JSON_OBJECT('categoryId', 9001, 'categoryType', 'PROCEDURE', 'categoryDisplayOrder', 10, 'categoryIsActive', true, 'description', 'Dịch vụ bị khuyến mãi IT17_PROMO_LINK tham chiếu (ITC-CS-009)'),
 NULL, 1),

(9004, 'C_PROC', 'Thủ thuật điều trị (C_PROC)', 'S_IT', 'Dịch vụ Test 1 triệu (S_IT)',
 'PROCEDURE', 'Lần', 1000000.00, 0, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 30, 'preparationDurationMinutes', 0, 'procedureDurationMinutes', 30, 'turnoverDurationMinutes', 0, 'requiresChair', true, 'allowSameVisit', true),
 JSON_OBJECT('surchargeAmount', 0, 'vatRate', 0),
 JSON_OBJECT('categoryId', 9001, 'categoryType', 'PROCEDURE', 'categoryDisplayOrder', 10, 'categoryIsActive', true, 'description', 'Dịch vụ 1.000.000đ dùng cho Promotions & Billing IT17'),
 NULL, 1),

(9005, 'C_PROC', 'Thủ thuật điều trị (C_PROC)', 'IT17_SVC_700K', 'Dịch vụ Test 700k (IT17)',
 'PROCEDURE', 'Lần', 700000.00, 0, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 30, 'preparationDurationMinutes', 0, 'procedureDurationMinutes', 30, 'turnoverDurationMinutes', 0, 'requiresChair', true, 'allowSameVisit', true),
 JSON_OBJECT('surchargeAmount', 0, 'vatRate', 0),
 JSON_OBJECT('categoryId', 9001, 'categoryType', 'PROCEDURE', 'categoryDisplayOrder', 10, 'categoryIsActive', true),
 NULL, 1),

(9006, 'C_PROC', 'Thủ thuật điều trị (C_PROC)', 'IT17_SVC_500K', 'Dịch vụ Test 500k (IT17)',
 'PROCEDURE', 'Lần', 500000.00, 0, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 30, 'preparationDurationMinutes', 0, 'procedureDurationMinutes', 30, 'turnoverDurationMinutes', 0, 'requiresChair', true, 'allowSameVisit', true),
 JSON_OBJECT('surchargeAmount', 0, 'vatRate', 0),
 JSON_OBJECT('categoryId', 9001, 'categoryType', 'PROCEDURE', 'categoryDisplayOrder', 10, 'categoryIsActive', true),
 NULL, 1),

(9007, 'C_PROC', 'Thủ thuật điều trị (C_PROC)', 'IT17_SVC_300K', 'Dịch vụ Test 300k (IT17)',
 'PROCEDURE', 'Lần', 300000.00, 0, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 30, 'preparationDurationMinutes', 0, 'procedureDurationMinutes', 30, 'turnoverDurationMinutes', 0, 'requiresChair', true, 'allowSameVisit', true),
 JSON_OBJECT('surchargeAmount', 0, 'vatRate', 0),
 JSON_OBJECT('categoryId', 9001, 'categoryType', 'PROCEDURE', 'categoryDisplayOrder', 10, 'categoryIsActive', true),
 NULL, 1);

-- ============================================================================
-- 5. PROMOTIONS & MEMBERSHIP TIERS
--   - Dam bao DB CHI CO DUY NHAT 1 hang ACTIVE nguong 0 (IT17_BASE) cho ITC-UT-005.
--   - Hang GOLD (9002) dat discount_value = 0.00 de KHONG bi cong don chiet khau hang the
--     khi test ITC-CP-001 (yeu cau "khong thue hay giam khac; giam 100000, con 900000").
--   - IT17_PROMO_LINK (9003) tham chieu applicableServiceId = 9003 (dang so JSON) cho ITC-CS-009.
--   - IT17_GOLD, IT17_PROMO, IT17_FIXED, IT17_SCOPE KHONG seed san (do test case tu tao).
-- ============================================================================
UPDATE `promotions`
   SET `is_active` = 0
 WHERE `record_kind` = 'MEMBERSHIP_TIER'
   AND `min_accumulated_spend` = 0
   AND `promo_code` <> 'IT17_BASE';

INSERT INTO `promotions` (
  `promotion_id`, `promo_code`, `promo_name`, `record_kind`, `discount_type`, `discount_value`,
  `min_accumulated_spend`, `point_earn_multiplier`, `start_date`, `end_date`, `used_count`,
  `conditions_json`, `is_active`
) VALUES
(9001, 'IT17_BASE', 'Thành viên Cơ sở (IT17)', 'MEMBERSHIP_TIER', 'PERCENT', 0.00,
 0.00, 1.00, NULL, NULL, 0,
 JSON_OBJECT('spendPerPoint', 10000.00, 'pointValue', 10.00, 'displayOrder', 1, 'description', 'Hạng cơ sở duy nhất ngưỡng 0 cho ITC-UT-005 và ITC-INV-005'),
 1),

(9002, 'GOLD', 'Hạng GOLD (IT17)', 'MEMBERSHIP_TIER', 'PERCENT', 0.00,
 20000000.00, 1.00, NULL, NULL, 0,
 JSON_OBJECT('spendPerPoint', 10000.00, 'pointValue', 10.00, 'displayOrder', 2, 'description', 'Hạng GOLD (0% chiết khấu riêng) để test khuyến mãi ITC-CP-001 không bị cộng dồn'),
 1),

(9003, 'IT17_PROMO_LINK', 'Khuyến mãi bảo vệ S_LINK (IT17)', 'PROMOTION', 'PERCENT', 5.00,
 0.00, 1.00, '2026-01-01', '2026-12-31', 0,
 JSON_OBJECT(
   'description', 'Khuyến mãi tham chiếu dịch vụ S_LINK cho ITC-CS-009',
   'branchId', 9001,
   'branchName', 'Chi nhánh A (IT17)',
   'maxDiscountAmount', NULL,
   'minBillAmount', 0,
   'usageLimit', 100,
   'applicableServiceId', 9003,
   'applicableServiceName', 'Dịch vụ đang liên kết KM (S_LINK)'
 ),
 1);

-- ============================================================================
-- 6. INVENTORY ITEMS & BATCHES (FEFO) CHO ITC-INV-003 & ITC-INV-007
--   9001: IT17-MED-OK  (gia ban 5,000/vien, ton kho 50 vien -> du cho 10 vien o ITC-INV-003)
--   9002: IT17-MED-LOW (gia ban 5,000/vien, ton kho 5 vien  -> thieu cho 20 vien o ITC-INV-007)
-- ============================================================================
INSERT INTO `inventory_items` (
  `item_id`, `item_code`, `item_name`, `item_type`, `category_name`, `base_unit`,
  `cost_price`, `selling_price`, `min_stock_threshold`, `is_prescription_drug`, `pharma_specs_json`, `is_active`
) VALUES
(9001, 'IT17-MED-OK', 'Thuốc Test Đủ Tồn 5k/viên (IT17)', 'MEDICATION', 'Thuốc test IT17', 'Viên',
 3000.00, 5000.00, 5.00, 1,
 JSON_OBJECT('activeIngredient', 'Paracetamol 500mg', 'route', 'Uống', 'usageInstruction', 'Uống sau ăn'), 1),

(9002, 'IT17-MED-LOW', 'Thuốc Test Thiếu Tồn 5k/viên (IT17)', 'MEDICATION', 'Thuốc test IT17', 'Viên',
 3000.00, 5000.00, 5.00, 1,
 JSON_OBJECT('activeIngredient', 'Amoxicillin 500mg', 'route', 'Uống', 'usageInstruction', 'Uống sau ăn'), 1);

INSERT INTO `inventory_batches` (
  `batch_id`, `branch_id`, `item_id`, `supplier_id`, `batch_number`,
  `manufacturing_date`, `expiry_date`, `import_unit_cost`, `qty_imported`, `qty_on_hand`, `qty_reserved`, `status`
) VALUES
(9001, 9001, 9001, NULL, 'IT17-LOT-OK-01',  '2026-01-01', '2027-12-31', 3000.00, 50.00, 50.00, 0.00, 'AVAILABLE'),
(9002, 9001, 9002, NULL, 'IT17-LOT-LOW-01', '2026-01-01', '2027-12-31', 3000.00,  5.00,  5.00, 0.00, 'AVAILABLE');

-- ============================================================================
-- 7. PATIENTS (12 benh nhan rieng biet theo tung kich ban de khong lan diem/vi/no)
-- ============================================================================
INSERT INTO `patients` (
  `patient_id`, `owner_user_id`, `preferred_branch_id`, `membership_tier_id`, `patient_code`,
  `full_name`, `dob`, `gender`, `phone_number`, `id_card_number`,
  `medical_history_json`, `contact_guardian_json`, `odontogram_state_json`,
  `loyalty_points_balance`, `total_accumulated_spend`, `deposit_balance`, `status`
) VALUES
(9001, NULL, 9001, 9002, 'IT17-BN-GOLD',  'BN IT17 Hạng GOLD (CP-001/002/008)', '1990-01-01', 'MALE',   '0999170001', '079917000001',
 JSON_OBJECT('medicalHistoryCompleted', true), JSON_OBJECT('address', 'Test A'), JSON_OBJECT('entries', JSON_ARRAY()),
 0, 25000000.00, 0.00, 'ACTIVE'),

(9002, NULL, 9001, 9001, 'IT17-BN-INV01', 'BN IT17 Hóa đơn chọn DV (INV-001)', '1991-01-01', 'FEMALE', '0999170002', '079917000002',
 JSON_OBJECT('medicalHistoryCompleted', true), JSON_OBJECT('address', 'Test A'), JSON_OBJECT('entries', JSON_ARRAY()),
 0, 0.00, 0.00, 'ACTIVE'),

(9003, NULL, 9001, 9001, 'IT17-BN-INV03', 'BN IT17 Hóa đơn DV+Thuốc (INV-003)', '1992-01-01', 'MALE',   '0999170003', '079917000003',
 JSON_OBJECT('medicalHistoryCompleted', true), JSON_OBJECT('address', 'Test A'), JSON_OBJECT('entries', JSON_ARRAY()),
 0, 0.00, 0.00, 'ACTIVE'),

(9004, NULL, 9001, 9001, 'IT17-BN-INV05', 'BN IT17 Đổi 100 điểm (INV-005)', '1993-01-01', 'FEMALE', '0999170004', '079917000004',
 JSON_OBJECT('medicalHistoryCompleted', true), JSON_OBJECT('address', 'Test A'), JSON_OBJECT('entries', JSON_ARRAY()),
 100, 0.00, 0.00, 'ACTIVE'),

(9005, NULL, 9001, 9001, 'IT17-BN-INV06', 'BN IT17 Chặn lập lại DV (INV-006)', '1994-01-01', 'MALE',   '0999170005', '079917000005',
 JSON_OBJECT('medicalHistoryCompleted', true), JSON_OBJECT('address', 'Test A'), JSON_OBJECT('entries', JSON_ARRAY()),
 0, 0.00, 0.00, 'ACTIVE'),

(9006, NULL, 9001, 9001, 'IT17-BN-INV07', 'BN IT17 Rollback tồn kho (INV-007)', '1995-01-01', 'FEMALE', '0999170006', '079917000006',
 JSON_OBJECT('medicalHistoryCompleted', true), JSON_OBJECT('address', 'Test A'), JSON_OBJECT('entries', JSON_ARRAY()),
 100, 0.00, 0.00, 'ACTIVE'),

(9007, NULL, 9001, 9001, 'IT17-BN-PAY',   'BN IT17 Thu tiền & Phân bổ (PAY-001/004/007)', '1990-06-01', 'MALE',   '0999170007', '079917000007',
 JSON_OBJECT('medicalHistoryCompleted', true), JSON_OBJECT('address', 'Test A'), JSON_OBJECT('entries', JSON_ARRAY()),
 0, 0.00, 0.00, 'ACTIVE'),

(9008, NULL, 9001, 9001, 'IT17-BN-DEP06', 'BN IT17 Nạp ví trùng key (DEP-006)', '1991-06-01', 'FEMALE', '0999170008', '079917000008',
 JSON_OBJECT('medicalHistoryCompleted', true), JSON_OBJECT('address', 'Test A'), JSON_OBJECT('entries', JSON_ARRAY()),
 0, 0.00, 0.00, 'ACTIVE'),

(9009, NULL, 9001, 9001, 'IT17-BN-DEP07', 'BN IT17 Nạp và dùng ví (DEP-007)', '1992-06-01', 'MALE',   '0999170009', '079917000009',
 JSON_OBJECT('medicalHistoryCompleted', true), JSON_OBJECT('address', 'Test A'), JSON_OBJECT('entries', JSON_ARRAY()),
 0, 0.00, 0.00, 'ACTIVE'),

(9010, NULL, 9001, 9001, 'IT17-BN-REF',   'BN IT17 Hoàn tiền (REF-001/002/004)', '1993-06-01', 'FEMALE', '0999170010', '079917000010',
 JSON_OBJECT('medicalHistoryCompleted', true), JSON_OBJECT('address', 'Test A'), JSON_OBJECT('entries', JSON_ARRAY()),
 0, 3000000.00, 0.00, 'ACTIVE'),

(9011, NULL, 9003, 9001, 'IT17-BN-RPT-A', 'BN IT17 Báo cáo & Nợ A (FIN/XLS)', '1988-02-02', 'MALE',   '0999170011', '079917000011',
 JSON_OBJECT('medicalHistoryCompleted', true), JSON_OBJECT('address', 'Report A'), JSON_OBJECT('entries', JSON_ARRAY()),
 0, 1000000.00, 400000.00, 'ACTIVE'),

(9012, NULL, 9002, 9001, 'IT17-BN-RPT-B', 'BN IT17 Báo cáo & Nợ B (FIN-004/XLS-003)', '1988-03-03', 'FEMALE', '0999170012', '079917000012',
 JSON_OBJECT('medicalHistoryCompleted', true), JSON_OBJECT('address', 'Branch B'), JSON_OBJECT('entries', JSON_ARRAY()),
 0, 0.00, 0.00, 'ACTIVE');

-- ============================================================================
-- 8. VISITS (status = 'WAITING_PAYMENT') & PERFORMED SERVICES (status = 'COMPLETED')
--    Dung cho lap hoa don o Promotions (CP-001/002/008) & Billing (INV-001/003/005/006/007)
-- ============================================================================
INSERT INTO `visits` (
  `visit_id`, `visit_code`, `checkin_key_token`, `patient_id`, `branch_id`, `appointment_id`,
  `primary_doctor_id`, `visit_type`, `is_emergency`, `check_in_at`, `completed_at`,
  `status`, `emr_status`, `clinical_exam_json`, `prescription_json`, `emr_record_json`
) VALUES
-- CP-001 (Branch A, BN GOLD, S_IT 1,000,000)
(9001, 'IT17-V-CP01',  'it17-chk-cp01',  9001, 9001, NULL, 9004, 'WALK_IN', 0, NOW(), NULL, 'WAITING_PAYMENT', 'DRAFT',
 JSON_OBJECT('chiefComplaint', 'Test ITC-CP-001'), JSON_OBJECT('prescriptions', JSON_ARRAY()), JSON_OBJECT()),

-- CP-002 (Branch A, BN GOLD, S_IT 1,000,000)
(9002, 'IT17-V-CP02',  'it17-chk-cp02',  9001, 9001, NULL, 9004, 'WALK_IN', 0, NOW(), NULL, 'WAITING_PAYMENT', 'DRAFT',
 JSON_OBJECT('chiefComplaint', 'Test ITC-CP-002'), JSON_OBJECT('prescriptions', JSON_ARRAY()), JSON_OBJECT()),

-- CP-008 tai Branch A (ap dung ngoai ky T)
(9003, 'IT17-V-CP08A', 'it17-chk-cp08a', 9001, 9001, NULL, 9004, 'WALK_IN', 0, NOW(), NULL, 'WAITING_PAYMENT', 'DRAFT',
 JSON_OBJECT('chiefComplaint', 'Test ITC-CP-008 Branch A ngoai ky T'), JSON_OBJECT('prescriptions', JSON_ARRAY()), JSON_OBJECT()),

-- CP-008 tai Branch B (ap dung trong ky T nhung sai chi nhanh)
(9004, 'IT17-V-CP08B', 'it17-chk-cp08b', 9001, 9002, NULL, 9004, 'WALK_IN', 0, NOW(), NULL, 'WAITING_PAYMENT', 'DRAFT',
 JSON_OBJECT('chiefComplaint', 'Test ITC-CP-008 Branch B trong ky T'), JSON_OBJECT('prescriptions', JSON_ARRAY()), JSON_OBJECT()),

-- INV-001 (2 dich vu chua lap hoa don: 1,000,000 va 700,000)
(9005, 'IT17-V-INV01', 'it17-chk-inv01', 9002, 9001, NULL, 9004, 'WALK_IN', 0, NOW(), NULL, 'WAITING_PAYMENT', 'DRAFT',
 JSON_OBJECT('chiefComplaint', 'Test ITC-INV-001'), JSON_OBJECT('prescriptions', JSON_ARRAY()), JSON_OBJECT()),

-- INV-003 (Dich vu 500,000 + Don thuoc 10 vien x 5,000 = 50,000 -> tong MIXED 550,000)
(9006, 'IT17-V-INV03', 'it17-chk-inv03', 9003, 9001, NULL, 9004, 'WALK_IN', 0, NOW(), NULL, 'WAITING_PAYMENT', 'DRAFT',
 JSON_OBJECT('chiefComplaint', 'Test ITC-INV-003'),
 JSON_OBJECT('prescriptions', JSON_ARRAY(
   JSON_OBJECT(
     'prescriptionId', 9006,
     'prescriptionCode', 'IT17-RX-INV03',
     'doctorId', 9004,
     'doctorName', 'BS. Test Lâm Sàng (IT17)',
     'diagnosisText', 'Test đồng bộ hóa đơn dịch vụ và thuốc',
     'status', 'PENDING',
     'purchaseChoice', NULL,
     'inventoryDeducted', false,
     'createdAt', DATE_FORMAT(NOW(), '%Y-%m-%dT%H:%i:%s'),
     'items', JSON_ARRAY(
       JSON_OBJECT(
         'itemId', 90061,
         'medicationId', 9001,
         'drugName', 'Thuốc Test Đủ Tồn 5k/viên (IT17)',
         'dosage', '1 viên x 2 lần/ngày',
         'durationDays', 5,
         'quantity', 10,
         'boughtQuantity', 0,
         'unit', 'Viên',
         'usageInstruction', 'Uống sau ăn',
         'unitPrice', 5000.00
       )
     )
   )
 )),
 JSON_OBJECT()),

-- INV-005 (Dich vu 1,000,000, BN co 100 diem, pointValue = 10 -> giam 1,000)
(9007, 'IT17-V-INV05', 'it17-chk-inv05', 9004, 9001, NULL, 9004, 'WALK_IN', 0, NOW(), NULL, 'WAITING_PAYMENT', 'DRAFT',
 JSON_OBJECT('chiefComplaint', 'Test ITC-INV-005 doi 100 diem'), JSON_OBJECT('prescriptions', JSON_ARRAY()), JSON_OBJECT()),

-- INV-006 (Dich vu thuc hien X = performed_id 9009 chua lap hoa don)
(9008, 'IT17-V-INV06', 'it17-chk-inv06', 9005, 9001, NULL, 9004, 'WALK_IN', 0, NOW(), NULL, 'WAITING_PAYMENT', 'DRAFT',
 JSON_OBJECT('chiefComplaint', 'Test ITC-INV-006 chan lap lai DV X'), JSON_OBJECT('prescriptions', JSON_ARRAY()), JSON_OBJECT()),

-- INV-007 (Dich vu 500,000 hop le + Don thuoc 20 vien > ton kho 5 vien -> rollback)
(9009, 'IT17-V-INV07', 'it17-chk-inv07', 9006, 9001, NULL, 9004, 'WALK_IN', 0, NOW(), NULL, 'WAITING_PAYMENT', 'DRAFT',
 JSON_OBJECT('chiefComplaint', 'Test ITC-INV-007 rollback ton kho'),
 JSON_OBJECT('prescriptions', JSON_ARRAY(
   JSON_OBJECT(
     'prescriptionId', 9009,
     'prescriptionCode', 'IT17-RX-INV07',
     'doctorId', 9004,
     'doctorName', 'BS. Test Lâm Sàng (IT17)',
     'diagnosisText', 'Test rollback khi thuốc vượt tồn kho',
     'status', 'PENDING',
     'purchaseChoice', NULL,
     'inventoryDeducted', false,
     'createdAt', DATE_FORMAT(NOW(), '%Y-%m-%dT%H:%i:%s'),
     'items', JSON_ARRAY(
       JSON_OBJECT(
         'itemId', 90091,
         'medicationId', 9002,
         'drugName', 'Thuốc Test Thiếu Tồn 5k/viên (IT17)',
         'dosage', '2 viên x 2 lần/ngày',
         'durationDays', 5,
         'quantity', 20,
         'boughtQuantity', 0,
         'unit', 'Viên',
         'usageInstruction', 'Uống sau ăn',
         'unitPrice', 5000.00
       )
     )
   )
 )),
 JSON_OBJECT());

INSERT INTO `performed_services` (
  `performed_id`, `visit_id`, `plan_item_id`, `service_id`, `doctor_id`, `assistant_id`,
  `step_name`, `tooth_numbers`, `quantity`, `unit_price`, `discount_amount`, `final_price`,
  `execution_and_result_json`, `status`, `clinical_notes`, `completed_at`
) VALUES
(9001, 9001, NULL, 9004, 9004, NULL, 'Dịch vụ S_IT 1tr (CP-001)',         NULL, 1.00, 1000000.00, 0.00, 1000000.00, NULL, 'COMPLETED', 'ITC-CP-001', NOW()),
(9002, 9002, NULL, 9004, 9004, NULL, 'Dịch vụ S_IT 1tr (CP-002)',         NULL, 1.00, 1000000.00, 0.00, 1000000.00, NULL, 'COMPLETED', 'ITC-CP-002', NOW()),
(9003, 9003, NULL, 9004, 9004, NULL, 'Dịch vụ S_IT 1tr (CP-008 Branch A)',NULL, 1.00, 1000000.00, 0.00, 1000000.00, NULL, 'COMPLETED', 'ITC-CP-008A', NOW()),
(9004, 9004, NULL, 9004, 9004, NULL, 'Dịch vụ S_IT 1tr (CP-008 Branch B)',NULL, 1.00, 1000000.00, 0.00, 1000000.00, NULL, 'COMPLETED', 'ITC-CP-008B', NOW()),
(9005, 9005, NULL, 9004, 9004, NULL, 'Dịch vụ 1.000.000đ (Chọn - INV-001)',NULL,1.00, 1000000.00, 0.00, 1000000.00, NULL, 'COMPLETED', 'ITC-INV-001 chọn', NOW()),
(9006, 9005, NULL, 9005, 9004, NULL, 'Dịch vụ 700.000đ (Bỏ chọn - INV-001)',NULL,1.00, 700000.00, 0.00,  700000.00, NULL, 'COMPLETED', 'ITC-INV-001 bỏ chọn', NOW()),
(9007, 9006, NULL, 9006, 9004, NULL, 'Dịch vụ 500.000đ (INV-003)',        NULL, 1.00,  500000.00, 0.00,  500000.00, NULL, 'COMPLETED', 'ITC-INV-003', NOW()),
(9008, 9007, NULL, 9004, 9004, NULL, 'Dịch vụ 1.000.000đ (INV-005)',      NULL, 1.00, 1000000.00, 0.00, 1000000.00, NULL, 'COMPLETED', 'ITC-INV-005', NOW()),
(9009, 9008, NULL, 9004, 9004, NULL, 'Dịch vụ thực hiện X (INV-006)',     NULL, 1.00, 1000000.00, 0.00, 1000000.00, NULL, 'COMPLETED', 'ITC-INV-006 X', NOW()),
(9010, 9009, NULL, 9006, 9004, NULL, 'Dịch vụ 500.000đ (INV-007)',        NULL, 1.00,  500000.00, 0.00,  500000.00, NULL, 'COMPLETED', 'ITC-INV-007', NOW());

-- ============================================================================
-- 9. INVOICES & INVOICE ITEMS (Payments, Deposits, Refunds, Reports & Debts)
-- ============================================================================
INSERT INTO `invoices` (
  `invoice_id`, `invoice_code`, `invoice_type`, `visit_id`, `plan_id`, `patient_id`,
  `branch_id`, `cashier_id`, `promotion_id`, `loyalty_voucher_ledger_id`,
  `total_amount`, `paid_amount`, `payment_status`, `pricing_breakdown_json`, `notes`, `issued_at`
) VALUES
-- ITC-PAY-001 (No 1,000,000, thu 2 dot 300k + 700k)
(9001, 'IT17-INV-PAY01', 'SERVICE', NULL, NULL, 9007, 9001, 9002, NULL, NULL,
 1000000.00, 0.00, 'UNPAID',
 JSON_OBJECT('invoiceStatus', 'CONFIRMED', 'totalServiceAmount', 1000000, 'totalMedicineAmount', 0, 'surchargeAmount', 0, 'surchargePaidAmount', 0, 'surchargeRemainingDebt', 0, 'discountAmount', 0, 'promotionDiscount', 0, 'pointDiscount', 0, 'pointsRedeemed', 0, 'totalVatAmount', 0),
 'Hóa đơn test ITC-PAY-001 (Thu 2 đợt)', NOW()),

-- ITC-PAY-004 (No 1,000,000, idempotencyKey = IT17_PAY_DUP)
(9002, 'IT17-INV-PAY04', 'SERVICE', NULL, NULL, 9007, 9001, 9002, NULL, NULL,
 1000000.00, 0.00, 'UNPAID',
 JSON_OBJECT('invoiceStatus', 'CONFIRMED', 'totalServiceAmount', 1000000, 'totalMedicineAmount', 0, 'surchargeAmount', 0, 'surchargePaidAmount', 0, 'surchargeRemainingDebt', 0, 'discountAmount', 0, 'promotionDiscount', 0, 'pointDiscount', 0, 'pointsRedeemed', 0, 'totalVatAmount', 0),
 'Hóa đơn test ITC-PAY-004 (Idempotency IT17_PAY_DUP)', NOW()),

-- ITC-PAY-007 (No 1,000,000 gom 2 dong: 300,000 + 700,000 -> thu 500,000)
(9003, 'IT17-INV-PAY07', 'SERVICE', NULL, NULL, 9007, 9001, 9002, NULL, NULL,
 1000000.00, 0.00, 'UNPAID',
 JSON_OBJECT('invoiceStatus', 'CONFIRMED', 'totalServiceAmount', 1000000, 'totalMedicineAmount', 0, 'surchargeAmount', 0, 'surchargePaidAmount', 0, 'surchargeRemainingDebt', 0, 'discountAmount', 0, 'promotionDiscount', 0, 'pointDiscount', 0, 'pointsRedeemed', 0, 'totalVatAmount', 0),
 'Hóa đơn test ITC-PAY-007 (Phân bổ 2 dòng 300k + 700k)', NOW()),

-- ITC-DEP-007 (No 1,000,000 cho BN 9009 vi ban dau 0 -> nap 1,000k, tra bang vi 400k)
(9004, 'IT17-INV-DEP07', 'SERVICE', NULL, NULL, 9009, 9001, 9002, NULL, NULL,
 1000000.00, 0.00, 'UNPAID',
 JSON_OBJECT('invoiceStatus', 'CONFIRMED', 'totalServiceAmount', 1000000, 'totalMedicineAmount', 0, 'surchargeAmount', 0, 'surchargePaidAmount', 0, 'surchargeRemainingDebt', 0, 'discountAmount', 0, 'promotionDiscount', 0, 'pointDiscount', 0, 'pointsRedeemed', 0, 'totalVatAmount', 0),
 'Hóa đơn test ITC-DEP-007 (Thanh toán bằng ví 400k)', NOW()),

-- ITC-REF-001 (Da thu du 1,000,000 -> hoan 200,000 reduceInvoiceTotal = false)
(9005, 'IT17-INV-REF01', 'SERVICE', NULL, NULL, 9010, 9001, 9002, NULL, NULL,
 1000000.00, 1000000.00, 'PAID',
 JSON_OBJECT('invoiceStatus', 'CONFIRMED', 'totalServiceAmount', 1000000, 'totalMedicineAmount', 0, 'surchargeAmount', 0, 'surchargePaidAmount', 0, 'surchargeRemainingDebt', 0, 'discountAmount', 0, 'promotionDiscount', 0, 'pointDiscount', 0, 'pointsRedeemed', 0, 'totalVatAmount', 0),
 'Hóa đơn test ITC-REF-001 (Hoàn giữ nguyên tổng 1tr)', '2026-08-15 10:00:00'),

-- ITC-REF-002 (Da thu du 1,000,000 -> hoan 200,000 reduceInvoiceTotal = true)
(9006, 'IT17-INV-REF02', 'SERVICE', NULL, NULL, 9010, 9001, 9002, NULL, NULL,
 1000000.00, 1000000.00, 'PAID',
 JSON_OBJECT('invoiceStatus', 'CONFIRMED', 'totalServiceAmount', 1000000, 'totalMedicineAmount', 0, 'surchargeAmount', 0, 'surchargePaidAmount', 0, 'surchargeRemainingDebt', 0, 'discountAmount', 0, 'promotionDiscount', 0, 'pointDiscount', 0, 'pointsRedeemed', 0, 'totalVatAmount', 0),
 'Hóa đơn test ITC-REF-002 (Hoàn kèm giảm tổng còn 800k)', '2026-08-15 11:00:00'),

-- ITC-REF-004 (Da thu du 1,000,000 -> chan hoan 1,000,001)
(9007, 'IT17-INV-REF04', 'SERVICE', NULL, NULL, 9010, 9001, 9002, NULL, NULL,
 1000000.00, 1000000.00, 'PAID',
 JSON_OBJECT('invoiceStatus', 'CONFIRMED', 'totalServiceAmount', 1000000, 'totalMedicineAmount', 0, 'surchargeAmount', 0, 'surchargePaidAmount', 0, 'surchargeRemainingDebt', 0, 'discountAmount', 0, 'promotionDiscount', 0, 'pointDiscount', 0, 'pointsRedeemed', 0, 'totalVatAmount', 0),
 'Hóa đơn test ITC-REF-004 (Chặn hoàn vượt 1.000.001đ)', '2026-08-15 12:00:00'),

-- Reports Branch 9003 (Ky T = 2026-10-01 .. 2026-10-31):
-- 9008: Hoa don da thu du 1,000,000 (gan voi 4 phieu thu CASH 300k + BANK 200k + CARD 100k + WALLET 400k)
(9008, 'IT17-INV-RPT-PAID', 'SERVICE', NULL, NULL, 9011, 9003, 9003, NULL, NULL,
 1000000.00, 1000000.00, 'PAID',
 JSON_OBJECT('invoiceStatus', 'CONFIRMED', 'totalServiceAmount', 1000000, 'totalMedicineAmount', 0, 'surchargeAmount', 0, 'surchargePaidAmount', 0, 'surchargeRemainingDebt', 0, 'discountAmount', 0, 'promotionDiscount', 0, 'pointDiscount', 0, 'pointsRedeemed', 0, 'totalVatAmount', 0),
 'Hóa đơn đã thu đủ phục vụ báo cáo kỳ T (2026-10)', '2026-10-01 00:00:00'),

-- 9009: Hoa don no 300,000 TRUOC ky T (2026-09-25) -> tinh vao No hien tai, KHONG tinh vao No phat sinh ky T
(9009, 'IT17-INV-DEBT-PRE', 'SERVICE', NULL, NULL, 9011, 9003, 9003, NULL, NULL,
 300000.00, 0.00, 'UNPAID',
 JSON_OBJECT('invoiceStatus', 'CONFIRMED', 'totalServiceAmount', 300000, 'totalMedicineAmount', 0, 'surchargeAmount', 0, 'surchargePaidAmount', 0, 'surchargeRemainingDebt', 0, 'discountAmount', 0, 'promotionDiscount', 0, 'pointDiscount', 0, 'pointsRedeemed', 0, 'totalVatAmount', 0),
 'Hóa đơn nợ 300k trước kỳ T (ITC-FIN-005)', '2026-09-25 10:00:00'),

-- 9010: Hoa don no 700,000 TRONG ky T (2026-10-18) -> tinh vao ca No ky T (700k) va No hien tai (1,000k)
(9010, 'IT17-INV-DEBT-IN', 'SERVICE', NULL, NULL, 9011, 9003, 9003, NULL, NULL,
 700000.00, 0.00, 'UNPAID',
 JSON_OBJECT('invoiceStatus', 'CONFIRMED', 'totalServiceAmount', 700000, 'totalMedicineAmount', 0, 'surchargeAmount', 0, 'surchargePaidAmount', 0, 'surchargeRemainingDebt', 0, 'discountAmount', 0, 'promotionDiscount', 0, 'pointDiscount', 0, 'pointsRedeemed', 0, 'totalVatAmount', 0),
 'Hóa đơn nợ 700k trong kỳ T (ITC-FIN-005)', '2026-10-18 10:00:00'),

-- 9011: Hoa don no 555,000 tai Branch B (9002) -> kiem tra xuat DEBTS/bao cao A khong lan B (ITC-XLS-003)
(9011, 'IT17-INV-DEBT-B', 'SERVICE', NULL, NULL, 9012, 9002, 9003, NULL, NULL,
 555000.00, 0.00, 'UNPAID',
 JSON_OBJECT('invoiceStatus', 'CONFIRMED', 'totalServiceAmount', 555000, 'totalMedicineAmount', 0, 'surchargeAmount', 0, 'surchargePaidAmount', 0, 'surchargeRemainingDebt', 0, 'discountAmount', 0, 'promotionDiscount', 0, 'pointDiscount', 0, 'pointsRedeemed', 0, 'totalVatAmount', 0),
 'Hóa đơn nợ 555k tại Chi nhánh B (ITC-XLS-003)', '2026-10-18 11:00:00');

INSERT INTO `invoice_items` (
  `invoice_item_id`, `invoice_id`, `item_type`, `performed_id`, `service_id`,
  `inventory_item_id`, `batch_id`, `item_name`, `line_order`, `quantity`, `unit`,
  `unit_price`, `discount_amount`, `payable_amount`, `paid_amount`, `payment_status`
) VALUES
(9001, 9001, 'SERVICE', NULL, 9004, NULL, NULL, 'Dịch vụ Test 1 triệu (PAY-001)',  1, 1.00, 'Lần', 1000000.00, 0.00, 1000000.00,       0.00, 'UNPAID'),
(9002, 9002, 'SERVICE', NULL, 9004, NULL, NULL, 'Dịch vụ Test 1 triệu (PAY-004)',  1, 1.00, 'Lần', 1000000.00, 0.00, 1000000.00,       0.00, 'UNPAID'),
-- ITC-PAY-007: thu tu 2 dong ro rang line_order=1 (300k), line_order=2 (700k)
(9003, 9003, 'SERVICE', NULL, 9007, NULL, NULL, 'Dòng 1: Dịch vụ 300k (PAY-007)',  1, 1.00, 'Lần',  300000.00, 0.00,  300000.00,       0.00, 'UNPAID'),
(9004, 9003, 'SERVICE', NULL, 9005, NULL, NULL, 'Dòng 2: Dịch vụ 700k (PAY-007)',  2, 1.00, 'Lần',  700000.00, 0.00,  700000.00,       0.00, 'UNPAID'),
(9005, 9004, 'SERVICE', NULL, 9004, NULL, NULL, 'Dịch vụ Test 1 triệu (DEP-007)',  1, 1.00, 'Lần', 1000000.00, 0.00, 1000000.00,       0.00, 'UNPAID'),
(9006, 9005, 'SERVICE', NULL, 9004, NULL, NULL, 'Dịch vụ Test 1 triệu (REF-001)',  1, 1.00, 'Lần', 1000000.00, 0.00, 1000000.00, 1000000.00, 'PAID'),
(9007, 9006, 'SERVICE', NULL, 9004, NULL, NULL, 'Dịch vụ Test 1 triệu (REF-002)',  1, 1.00, 'Lần', 1000000.00, 0.00, 1000000.00, 1000000.00, 'PAID'),
(9008, 9007, 'SERVICE', NULL, 9004, NULL, NULL, 'Dịch vụ Test 1 triệu (REF-004)',  1, 1.00, 'Lần', 1000000.00, 0.00, 1000000.00, 1000000.00, 'PAID'),
(9009, 9008, 'SERVICE', NULL, 9004, NULL, NULL, 'Dịch vụ Báo cáo kỳ T (PAID)',     1, 1.00, 'Lần', 1000000.00, 0.00, 1000000.00, 1000000.00, 'PAID'),
(9010, 9009, 'SERVICE', NULL, 9007, NULL, NULL, 'Dịch vụ Nợ trước kỳ T (300k)',    1, 1.00, 'Lần',  300000.00, 0.00,  300000.00,       0.00, 'UNPAID'),
(9011, 9010, 'SERVICE', NULL, 9005, NULL, NULL, 'Dịch vụ Nợ trong kỳ T (700k)',    1, 1.00, 'Lần',  700000.00, 0.00,  700000.00,       0.00, 'UNPAID'),
(9012, 9011, 'SERVICE', NULL, 9006, NULL, NULL, 'Dịch vụ Nợ Chi nhánh B (555k)',   1, 1.00, 'Lần',  555000.00, 0.00,  555000.00,       0.00, 'UNPAID');

-- ============================================================================
-- 10. FINANCIAL TRANSACTIONS
--   a) Phieu thu cho 3 hoa don da thanh toan du (ITC-REF-001, 002, 004)
--   b) So lieu bao cao ky T = 2026-10-01 .. 2026-10-31 tai Branch 9003 (IT17-BR-RPT):
--        - CASH 300k (2026-10-01 00:00:00 - dau ky)
--        - BANK_TRANSFER 200k (2026-10-10)
--        - CARD / POS 100k (2026-10-15)
--        - PATIENT_DEPOSIT 1,000k (2026-10-31 23:59:59 - cuoi ngay ket thuc)
--        => Tong thuc thu = 1,600,000
--        - WALLET_DEPOSIT 400k (2026-10-20 - hien thi rieng, KHONG cong vao thuc thu)
--        - PATIENT_REFUND 200k (2026-10-22) => Thuc thu thuan = 1,400,000
--        - OPERATING_EXPENSE 400k (2026-10-25) => Chenh lech Thu-Chi = 1,000,000
--   c) Giao dich ngoai ky & tai Branch B de test loc (ITC-FIN-004)
--   d) 2 don tam ung luong cho N1 (9005) tai Branch 9004:
--        - 9014 (PAID, 2,000,000, chua phan bo) -> ITC-PRD-006
--        - 9015 (PENDING, 2,000,000)            -> ITC-ADV-008
-- ============================================================================
INSERT INTO `financial_transactions` (
  `tx_id`, `tx_code`, `branch_id`, `direction`, `tx_category`, `payment_method`, `amount`,
  `invoice_id`, `patient_id`, `supplier_id`, `staff_id`, `payroll_id`,
  `bank_snapshot_json`, `allocations_json`, `status`, `created_by_user_id`, `approved_by_user_id`, `transacted_at`
) VALUES
-- a) Phieu thu cho 3 hoa don Refund (Branch 9001, ngay 2026-08-15)
(9001, 'IT17-TT-REF01', 9001, 'IN', 'PATIENT_PAYMENT', 'CASH', 1000000.00,
 9005, 9010, NULL, 9002, NULL,
 JSON_OBJECT('notes', 'Thu đủ hóa đơn ITC-REF-001'),
 JSON_ARRAY(JSON_OBJECT('allocationId', 900101, 'invoiceId', 9005, 'invoiceItemId', 9006, 'itemType', 'SERVICE', 'itemTitle', 'Dịch vụ Test 1 triệu (REF-001)', 'lineOrder', 1, 'amount', 1000000.00, 'notes', 'Phân bổ ITC-REF-001', 'createdAt', '2026-08-15T10:05:00')),
 'COMPLETED', 9002, 9002, '2026-08-15 10:05:00'),

(9002, 'IT17-TT-REF02', 9001, 'IN', 'PATIENT_PAYMENT', 'CASH', 1000000.00,
 9006, 9010, NULL, 9002, NULL,
 JSON_OBJECT('notes', 'Thu đủ hóa đơn ITC-REF-002'),
 JSON_ARRAY(JSON_OBJECT('allocationId', 900201, 'invoiceId', 9006, 'invoiceItemId', 9007, 'itemType', 'SERVICE', 'itemTitle', 'Dịch vụ Test 1 triệu (REF-002)', 'lineOrder', 1, 'amount', 1000000.00, 'notes', 'Phân bổ ITC-REF-002', 'createdAt', '2026-08-15T11:05:00')),
 'COMPLETED', 9002, 9002, '2026-08-15 11:05:00'),

(9003, 'IT17-TT-REF04', 9001, 'IN', 'PATIENT_PAYMENT', 'CASH', 1000000.00,
 9007, 9010, NULL, 9002, NULL,
 JSON_OBJECT('notes', 'Thu đủ hóa đơn ITC-REF-004'),
 JSON_ARRAY(JSON_OBJECT('allocationId', 900301, 'invoiceId', 9007, 'invoiceItemId', 9008, 'itemType', 'SERVICE', 'itemTitle', 'Dịch vụ Test 1 triệu (REF-004)', 'lineOrder', 1, 'amount', 1000000.00, 'notes', 'Phân bổ ITC-REF-004', 'createdAt', '2026-08-15T12:05:00')),
 'COMPLETED', 9002, 9002, '2026-08-15 12:05:00'),

-- b) Bao cao tai chinh Branch 9003 trong ky T = 2026-10-01 .. 2026-10-31
(9004, 'IT17-RPT-CASH',   9003, 'IN', 'PATIENT_PAYMENT', 'CASH', 300000.00,
 9008, 9011, NULL, 9003, NULL,
 JSON_OBJECT('notes', 'Thu CASH đầu kỳ T (2026-10-01 00:00:00)'),
 JSON_ARRAY(JSON_OBJECT('allocationId', 900401, 'invoiceId', 9008, 'invoiceItemId', 9009, 'itemType', 'SERVICE', 'itemTitle', 'Dịch vụ Báo cáo kỳ T (PAID)', 'lineOrder', 1, 'amount', 300000.00, 'createdAt', '2026-10-01T00:00:00')),
 'COMPLETED', 9003, 9003, '2026-10-01 00:00:00'),

(9005, 'IT17-RPT-BANK',   9003, 'IN', 'PATIENT_PAYMENT', 'BANK_TRANSFER', 200000.00,
 9008, 9011, NULL, 9003, NULL,
 JSON_OBJECT('notes', 'Thu BANK_TRANSFER trong kỳ T', 'bankName', 'Vietcombank', 'bankAccountNumber', '0071009003003'),
 JSON_ARRAY(JSON_OBJECT('allocationId', 900501, 'invoiceId', 9008, 'invoiceItemId', 9009, 'itemType', 'SERVICE', 'itemTitle', 'Dịch vụ Báo cáo kỳ T (PAID)', 'lineOrder', 1, 'amount', 200000.00, 'createdAt', '2026-10-10T10:00:00')),
 'COMPLETED', 9003, 9003, '2026-10-10 10:00:00'),

(9006, 'IT17-RPT-POS',    9003, 'IN', 'PATIENT_PAYMENT', 'CARD', 100000.00,
 9008, 9011, NULL, 9003, NULL,
 JSON_OBJECT('notes', 'Thu POS/CARD trong kỳ T'),
 JSON_ARRAY(JSON_OBJECT('allocationId', 900601, 'invoiceId', 9008, 'invoiceItemId', 9009, 'itemType', 'SERVICE', 'itemTitle', 'Dịch vụ Báo cáo kỳ T (PAID)', 'lineOrder', 1, 'amount', 100000.00, 'createdAt', '2026-10-15T14:00:00')),
 'COMPLETED', 9003, 9003, '2026-10-15 14:00:00'),

(9007, 'IT17-RPT-DEP',    9003, 'IN', 'PATIENT_DEPOSIT', 'CASH', 1000000.00,
 NULL, 9011, NULL, 9003, NULL,
 JSON_OBJECT('notes', 'Nạp cọc 1.000.000 cuối ngày kết thúc kỳ T (2026-10-31 23:59:59)'),
 JSON_ARRAY(),
 'COMPLETED', 9003, 9003, '2026-10-31 23:59:59'),

(9008, 'IT17-RPT-WALLET', 9003, 'IN', 'PATIENT_PAYMENT', 'WALLET_DEPOSIT', 400000.00,
 9008, 9011, NULL, 9003, NULL,
 JSON_OBJECT('notes', 'Thanh toán bằng ví 400.000 (hiển thị riêng, không cộng vào thực thu)'),
 JSON_ARRAY(JSON_OBJECT('allocationId', 900801, 'invoiceId', 9008, 'invoiceItemId', 9009, 'itemType', 'SERVICE', 'itemTitle', 'Dịch vụ Báo cáo kỳ T (PAID)', 'lineOrder', 1, 'amount', 400000.00, 'createdAt', '2026-10-20T11:00:00')),
 'COMPLETED', 9003, 9003, '2026-10-20 11:00:00'),

(9009, 'IT17-RPT-REF',    9003, 'OUT', 'PATIENT_REFUND', 'CASH', 200000.00,
 NULL, 9011, NULL, 9003, NULL,
 JSON_OBJECT('reason', 'Hoàn tiền ví 200k kỳ T (ITC-FIN-002)', 'reduceInvoiceTotal', false),
 JSON_ARRAY(),
 'COMPLETED', 9003, 9003, '2026-10-22 15:00:00'),

(9010, 'IT17-RPT-EXP',    9003, 'OUT', 'OPERATING_EXPENSE', 'CASH', 400000.00,
 NULL, NULL, NULL, 9003, NULL,
 JSON_OBJECT('expenseCategory', 'Điện nước & Tiện ích', 'expenseDate', '2026-10-25', 'recipientName', 'NCC Tiện ích IT17', 'expenseSourceType', 'MANUAL', 'description', 'Chi phí vận hành kỳ T (ITC-FIN-002)'),
 JSON_ARRAY(),
 'COMPLETED', 9003, 9003, '2026-10-25 16:00:00'),

-- c) Giao dich doi chung ngoai ky & Chi nhanh B (ITC-FIN-004 - PHAI BI LOAI khi loc 9003 + 2026-10)
(9011, 'IT17-RPT-BEFORE', 9003, 'IN', 'PATIENT_PAYMENT', 'CASH', 999000.00,
 NULL, 9011, NULL, 9003, NULL,
 JSON_OBJECT('notes', 'Ngoài kỳ T - trước 1 giây (2026-09-30 23:59:59) -> PHẢI BỊ LOẠI'),
 JSON_ARRAY(),
 'COMPLETED', 9003, 9003, '2026-09-30 23:59:59'),

(9012, 'IT17-RPT-AFTER',  9003, 'IN', 'PATIENT_PAYMENT', 'CASH', 888000.00,
 NULL, 9011, NULL, 9003, NULL,
 JSON_OBJECT('notes', 'Ngoài kỳ T - sau kỳ (2026-11-01 00:00:00) -> PHẢI BỊ LOẠI'),
 JSON_ARRAY(),
 'COMPLETED', 9003, 9003, '2026-11-01 00:00:00'),

(9013, 'IT17-RPT-BRB',    9002, 'IN', 'PATIENT_PAYMENT', 'CASH', 777000.00,
 NULL, 9012, NULL, 9003, NULL,
 JSON_OBJECT('notes', 'Giao dịch tại Chi nhánh B trong kỳ T -> PHẢI BỊ LOẠI khi lọc A'),
 JSON_ARRAY(),
 'COMPLETED', 9003, 9003, '2026-10-15 12:00:00'),

-- d) Tam ung luong tai Branch 9004 (IT17-BR-PAY) cho N1 (staff_id = 9005)
(9014, 'IT17-TU-PAID01',  9004, 'OUT', 'SALARY_ADVANCE', 'CASH', 2000000.00,
 NULL, NULL, NULL, 9005, NULL,
 JSON_OBJECT('reason', 'Tạm ứng đã chi sẵn 2.000.000đ cho ITC-PRD-006', 'notes', 'ITC-PRD-006', 'allocatedAmount', 0, 'remainingAmount', 2000000, 'paidAt', '2026-11-10T09:00:00'),
 JSON_ARRAY(),
 'PAID', 9001, 9001, '2026-11-10 09:00:00'),

(9015, 'IT17-TU-PEND01',  9004, 'OUT', 'SALARY_ADVANCE', 'CASH', 2000000.00,
 NULL, NULL, NULL, 9005, NULL,
 JSON_OBJECT('reason', 'Đơn tạm ứng PENDING 2.000.000đ cho ITC-ADV-008', 'notes', 'ITC-ADV-008', 'allocatedAmount', 0, 'remainingAmount', 2000000),
 JSON_ARRAY(),
 'PENDING', 9001, NULL, '2026-11-15 09:00:00');

SET SQL_SAFE_UPDATES = 1;
SET FOREIGN_KEY_CHECKS = 1;

-- ============================================================================
-- KIEM TRA NHANH SAU KHI NAP SEED
-- ============================================================================
SELECT 'branches' AS entity, COUNT(*) AS total FROM branches WHERE branch_id BETWEEN 9001 AND 9004
UNION ALL SELECT 'users', COUNT(*) FROM users WHERE user_id BETWEEN 9001 AND 9005
UNION ALL SELECT 'staff_profiles', COUNT(*) FROM staff_profiles WHERE staff_id BETWEEN 9002 AND 9007
UNION ALL SELECT 'services', COUNT(*) FROM services WHERE service_id BETWEEN 9001 AND 9007
UNION ALL SELECT 'promotions_and_tiers', COUNT(*) FROM promotions WHERE promotion_id BETWEEN 9001 AND 9003
UNION ALL SELECT 'active_base_tiers_zero', COUNT(*) FROM promotions WHERE record_kind = 'MEMBERSHIP_TIER' AND min_accumulated_spend = 0 AND is_active = 1
UNION ALL SELECT 'patients', COUNT(*) FROM patients WHERE patient_id BETWEEN 9001 AND 9012
UNION ALL SELECT 'visits_waiting_payment', COUNT(*) FROM visits WHERE visit_id BETWEEN 9001 AND 9009 AND status = 'WAITING_PAYMENT'
UNION ALL SELECT 'invoices', COUNT(*) FROM invoices WHERE invoice_id BETWEEN 9001 AND 9011
UNION ALL SELECT 'financial_transactions', COUNT(*) FROM financial_transactions WHERE tx_id BETWEEN 9001 AND 9015;
