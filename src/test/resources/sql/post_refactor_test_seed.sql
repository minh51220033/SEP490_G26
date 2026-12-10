-- ============================================================================
-- CV-DCMS Post-Refactor Comprehensive Test Dataset
-- Target ONLY: cv_dcms_post_refactor_test (isolated MySQL 8.0 container, port 3307)
-- Strict FK integrity: SET FOREIGN_KEY_CHECKS = 1 (ZERO constraint bypasses)
-- Insertion order: Level 0 -> Level 8 (verified by Agent 4 DB Auditor)
-- Default password for all test accounts: "12345678" (BCrypt cost 10)
-- ============================================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 1;

-- ============================================================================
-- LEVEL 0: branches, roles, services, icd10_diseases, promotions, suppliers, inventory_items
-- ============================================================================

INSERT INTO `branches` (
  `branch_id`, `branch_code`, `branch_name`, `address`, `phone`, `email`, `tax_code`,
  `bank_accounts_json`, `session_policies_json`, `room_transition_rules_json`, `is_active`
) VALUES
(
  1, 'CN-HN', 'Cơ sở Hà Nội – Cầu Giấy', '100 Cầu Giấy, Hà Nội', '02439001001', 'hn@cvdcms.test', '0101000001',
  JSON_ARRAY(
    JSON_OBJECT('accountId', 1, 'bankBin', '970436', 'bankName', 'Vietcombank', 'bankShortName', 'VCB', 'accountNumber', '0011009998881', 'accountHolderName', 'NHA KHOA CUONG VIET HN', 'isDefault', true, 'isActive', true)
  ),
  JSON_OBJECT(
    'windows', JSON_ARRAY(
      JSON_OBJECT('windowId', 1, 'preferredSession', 'MORNING', 'startTime', '08:00:00', 'endTime', '12:00:00', 'isActive', true),
      JSON_OBJECT('windowId', 2, 'preferredSession', 'AFTERNOON', 'startTime', '13:30:00', 'endTime', '17:30:00', 'isActive', true),
      JSON_OBJECT('windowId', 3, 'preferredSession', 'EVENING', 'startTime', '18:00:00', 'endTime', '21:00:00', 'isActive', true)
    ),
    'datePolicies', JSON_ARRAY()
  ),
  JSON_ARRAY(),
  1
),
(
  2, 'CN-HCM', 'Cơ sở TP.HCM – Quận 1', '200 Nguyễn Trãi, Quận 1, TP.HCM', '02839002002', 'hcm@cvdcms.test', '0101000002',
  JSON_ARRAY(
    JSON_OBJECT('accountId', 2, 'bankBin', '970422', 'bankName', 'MB Bank', 'bankShortName', 'MB', 'accountNumber', '0022008887772', 'accountHolderName', 'NHA KHOA CUONG VIET HCM', 'isDefault', true, 'isActive', true)
  ),
  JSON_OBJECT(
    'windows', JSON_ARRAY(
      JSON_OBJECT('windowId', 4, 'preferredSession', 'MORNING', 'startTime', '08:00:00', 'endTime', '12:00:00', 'isActive', true),
      JSON_OBJECT('windowId', 5, 'preferredSession', 'AFTERNOON', 'startTime', '13:30:00', 'endTime', '17:30:00', 'isActive', true)
    ),
    'datePolicies', JSON_ARRAY()
  ),
  JSON_ARRAY(),
  1
),
(
  3, 'CN-OLD', 'Cơ sở Cũ (Ngừng hoạt động)', '99 Đường Cũ, Hà Nội', '02439003003', 'old@cvdcms.test', '0101000003',
  JSON_ARRAY(),
  JSON_OBJECT('windows', JSON_ARRAY(), 'datePolicies', JSON_ARRAY()),
  JSON_ARRAY(),
  0
);

INSERT INTO `roles` (`role_id`, `role_code`, `primary_role`, `display_name`, `description`, `permissions_json`, `is_system`, `is_active`) VALUES
(1, 'ADMIN', 'ADMIN', 'Quản trị hệ thống', 'Toàn quyền hệ thống',
 JSON_ARRAY('PATIENT_PROFILE_MANAGE','RECEPTION_MEMBERSHIPS','APPOINTMENT_MANAGE','RECEPTION_CHECKIN','APPOINTMENT_VIEW','RECEPTION_DISPATCH','CUSTOMER_CARE_MANAGE','CLINICAL_DAILY_VISITS','CLINICAL_WORKFLOWS','CLINICAL_DISPATCH','PRESCRIPTION_WRITE','TREATMENT_PLAN_MANAGE','CLINICAL_PHOTOS','CLINICAL_XRAY','MEDICAL_RECORD_VIEW','CLINICAL_LABO','LABO_SUPPLIERS','LABO_PRICING','FINANCE_DASHBOARD','INVOICE_CREATE','FINANCE_DEBT','FINANCE_DEPOSIT','REFUND_MANAGE','PAYMENT_COLLECT','FINANCE_EXPENSES','FINANCE_PAYROLL','FINANCE_PAYROLL_ADVANCES','FINANCE_COMMISSION_CONFIG','FINANCE_OWNER_DISTRIBUTIONS','INVENTORY_STOCK','INVENTORY_BATCHES','INVENTORY_RECEIPT','INVENTORY_ISSUE','INVENTORY_TRANSFER','INVENTORY_MATERIALS','INVENTORY_CATEGORIES','SUPPLIER_MANAGE','STAFF_MANAGE','SCHEDULE_MANAGE','HR_BRANCH_ATTENDANCE','HR_LEAVE_APPROVE','ACCOUNT_MANAGE','ROLE_MANAGE','SYSTEM_BANS','BRANCH_MANAGE','CATALOG_SERVICES','CATALOG_SERVICE_CATEGORIES','CATALOG_MEDICATIONS','CATALOG_ICD10','CATALOG_MEMBERSHIP_TIERS','CATALOG_PROMOTIONS','CATALOG_NEWS','NEWS_COMMENTS_MODERATE','SYSTEM_AUDIT','FINANCE_REPORTS','REPORT_FINANCIAL','REPORT_DEBTS','REPORT_OPERATIONAL'), 1, 1),
(2, 'BAC_SI', 'DOCTOR', 'Bác sĩ nha khoa', 'Khám, chẩn đoán, điều trị, kê đơn',
 JSON_ARRAY('CLINICAL_DAILY_VISITS','CLINICAL_WORKFLOWS','CLINICAL_DISPATCH','PRESCRIPTION_WRITE','TREATMENT_PLAN_MANAGE','CLINICAL_PHOTOS','CLINICAL_XRAY','CLINICAL_LABO','LABO_SUPPLIERS','LABO_PRICING','MEDICAL_RECORD_VIEW','APPOINTMENT_VIEW','RECEPTION_MEMBERSHIPS','CUSTOMER_CARE_MANAGE','SCHEDULE_MY','HR_MY_ATTENDANCE','HR_LEAVE_REQUESTS'), 1, 1),
(3, 'LE_TAN', 'RECEPTIONIST', 'Lễ tân', 'Tiếp đón, lịch hẹn, CSKH',
 JSON_ARRAY('PATIENT_PROFILE_MANAGE','RECEPTION_MEMBERSHIPS','APPOINTMENT_MANAGE','RECEPTION_CHECKIN','APPOINTMENT_VIEW','RECEPTION_DISPATCH','CUSTOMER_CARE_MANAGE','SCHEDULE_MY','HR_MY_ATTENDANCE'), 1, 1),
(4, 'KE_TOAN', 'ACCOUNTANT', 'Thu ngân / Kế toán', 'Hóa đơn, thu chi, công nợ NCC',
 JSON_ARRAY('FINANCE_DASHBOARD','INVOICE_CREATE','PAYMENT_COLLECT','FINANCE_DEPOSIT','FINANCE_DEBT','REFUND_MANAGE','FINANCE_EXPENSES','FINANCE_PAYROLL','FINANCE_PAYROLL_ADVANCES','FINANCE_COMMISSION_CONFIG','FINANCE_OWNER_DISTRIBUTIONS','FINANCE_REPORTS','REPORT_FINANCIAL','REPORT_DEBTS','REPORT_OPERATIONAL','SCHEDULE_MY','HR_MY_ATTENDANCE','HR_LEAVE_REQUESTS'), 1, 1),
(5, 'BENH_NHAN', 'PATIENT', 'Bệnh nhân', 'Cổng bệnh nhân',
 JSON_ARRAY(), 1, 1),
(6, 'QUAN_LY_KHO', 'INVENTORY_MANAGER', 'Quản lý Kho', 'Quản lý kho và nhà cung cấp',
 JSON_ARRAY('INVENTORY_STOCK','INVENTORY_BATCHES','INVENTORY_RECEIPT','INVENTORY_ISSUE','INVENTORY_TRANSFER','INVENTORY_MATERIALS','INVENTORY_CATEGORIES','SUPPLIER_MANAGE','SCHEDULE_MY','HR_MY_ATTENDANCE'), 1, 1);

INSERT INTO `services` (
  `service_id`, `category_code`, `category_name`, `service_code`, `service_name`, `service_type`,
  `unit`, `base_price`, `requires_tooth`, `is_paraclinical`, `is_bookable_online`,
  `scheduling_config_json`, `commercial_policy_json`, `is_active`
) VALUES
(1, 'GENERAL', 'Khám tổng quát', 'DV-KHAM', 'Khám & tư vấn tổng quát', 'CONSULTATION', 'Lần', 100000.00, 0, 0, 1,
 JSON_OBJECT('prepMinutes', 5, 'procMinutes', 20, 'turnoverMinutes', 5, 'allowSameVisit', true), JSON_OBJECT('vatPercent', 0), 1),
(2, 'RESTORATIVE', 'Điều trị phục hồi', 'DV-TRAM', 'Trám răng Composite thẩm mỹ', 'PROCEDURE', 'Răng', 500000.00, 1, 0, 1,
 JSON_OBJECT('prepMinutes', 5, 'procMinutes', 30, 'turnoverMinutes', 10, 'allowSameVisit', true), JSON_OBJECT('vatPercent', 0), 1),
(3, 'IMPLANT', 'Implant & Phục hình', 'DV-IMPLANT', 'Cấy ghép Implant trọn gói', 'PROCEDURE', 'Trụ', 15000000.00, 1, 0, 0,
 JSON_OBJECT('prepMinutes', 15, 'procMinutes', 60, 'turnoverMinutes', 15, 'allowSameVisit', false), JSON_OBJECT('vatPercent', 0), 1);

INSERT INTO `icd10_diseases` (`icd10_id`, `icd10_code`, `disease_name_vi`, `disease_name_en`, `is_dental_common`, `is_active`) VALUES
(1, 'K02.1', 'Sâu ngà răng', 'Caries of dentine', 1, 1),
(2, 'K04.0', 'Viêm tủy răng', 'Pulpitis', 1, 1);

INSERT INTO `suppliers` (
  `supplier_id`, `supplier_code`, `supplier_name`, `supplier_type`, `contact_person`,
  `phone`, `phone_number`, `email`, `address`, `tax_code`, `debt_balance`, `is_active`
) VALUES
(1, 'SUP-ACTIVE-1', 'Công ty Dược Phẩm Việt Nam Test', 'MIXED', 'Nguyễn Văn A', '0901112233', '0901112233', 'sup1@test.vn', '12 Láng Hạ, Hà Nội', '0101234567', 0.00, 1),
(2, 'SUP-ACTIVE-2', 'Công ty Vật Tư Nha Khoa 3M Test', 'MATERIAL', 'Trần Thị B', '0902223344', '0902223344', 'sup2@test.vn', '45 Điện Biên Phủ, TP.HCM', '0102345678', 0.00, 1),
(3, 'SUP-ACTIVE-3', 'Công ty Thiết Bị Y Tế Zero Debt', 'PHARMACY', 'Lê Văn C', '0903334455', '0903334455', 'sup3@test.vn', '78 Cầu Giấy, Hà Nội', '0103456789', 0.00, 1),
(4, 'SUP-INACTIVE', 'Nhà Cung Cấp Ngừng Hợp Tác', 'MATERIAL', 'Phạm Văn D', '0904445566', '0904445566', 'sup4@test.vn', '99 Giải Phóng, Hà Nội', '0104567890', 0.00, 0);

INSERT INTO `inventory_items` (
  `item_id`, `item_code`, `item_name`, `item_type`, `category_name`, `base_unit`,
  `cost_price`, `selling_price`, `min_stock_threshold`, `is_prescription_drug`, `pharma_specs_json`, `is_active`
) VALUES
(1, 'MED-PARA', 'Paracetamol 500mg', 'MEDICATION', 'Thuốc', 'Viên', 1000.00, 2500.00, 20.00, 1,
 JSON_OBJECT('activeIngredient', 'Paracetamol', 'concentration', '500mg', 'dosageForm', 'Viên nén', 'route', 'Uống', 'defaultUsage', 'Uống 1 viên/lần khi đau, cách 6 giờ'), 1),
(2, 'MED-AMOX', 'Amoxicillin 500mg', 'MEDICATION', 'Thuốc', 'Viên', 2000.00, 5000.00, 10.00, 1,
 JSON_OBJECT('activeIngredient', 'Amoxicillin', 'concentration', '500mg', 'dosageForm', 'Viên nang', 'route', 'Uống', 'defaultUsage', 'Uống 1 viên x 3 lần/ngày sau ăn'), 1),
(3, 'MED-ZERO', 'Ibuprofen 400mg (Zero Stock)', 'MEDICATION', 'Thuốc', 'Viên', 1500.00, 3000.00, 10.00, 1,
 JSON_OBJECT('activeIngredient', 'Ibuprofen', 'concentration', '400mg', 'dosageForm', 'Viên nén', 'route', 'Uống', 'defaultUsage', 'Uống sau ăn no'), 1),
(4, 'MAT-COMP', 'Composite 3M Filtek Z350', 'DENTAL_MATERIAL', 'Trám răng', 'Ống', 450000.00, 0.00, 10.00, 0, NULL, 1),
(5, 'CON-GLOVE', 'Găng tay y tế không bột', 'CONSUMABLE', 'Tiêu hao', 'Hộp', 80000.00, 0.00, 15.00, 0, NULL, 1),
(6, 'MAT-INACTIVE', 'Vật tư cũ ngừng sử dụng', 'DENTAL_MATERIAL', 'Khác', 'Gói', 50000.00, 0.00, 5.00, 0, NULL, 0);

-- ============================================================================
-- LEVEL 1: clinic_resources (ROOM before CHAIR), users, work_shifts, inventory_batches
-- ============================================================================

INSERT INTO `clinic_resources` (`resource_id`, `branch_id`, `parent_resource_id`, `resource_type`, `resource_code`, `resource_name`, `room_category`, `is_exclusive`, `turnover_minutes`, `status`) VALUES
(1, 1, NULL, 'ROOM', 'P101', 'Phòng Khám 101 HN', 'GENERAL', 0, 10, 'ACTIVE'),
(2, 2, NULL, 'ROOM', 'P201', 'Phòng Khám 201 HCM', 'GENERAL', 0, 10, 'ACTIVE'),
(3, 1, 1, 'DENTAL_CHAIR', 'G101-01', 'Ghế 01 (P101)', 'GENERAL', 0, 5, 'AVAILABLE'),
(4, 2, 2, 'DENTAL_CHAIR', 'G201-01', 'Ghế 01 (P201)', 'GENERAL', 0, 5, 'AVAILABLE');

INSERT INTO `users` (
  `user_id`, `username`, `email`, `phone_number`, `password_hash`, `primary_role`,
  `primary_branch_id`, `access_control_json`, `status`
) VALUES
(1, 'sys_admin', 'sys_admin@cvdcms.test', '0910000001', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'ADMIN', NULL, JSON_OBJECT(), 'ACTIVE'),
(2, 'branch1_admin', 'b1_admin@cvdcms.test', '0910000002', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'ADMIN', 1, JSON_OBJECT('managedBranchIds', JSON_ARRAY(1)), 'ACTIVE'),
(3, 'inv_mgr_b1', 'inv_b1@cvdcms.test', '0910000003', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'INVENTORY_MANAGER', 1, JSON_OBJECT(), 'ACTIVE'),
(4, 'inv_mgr_b2', 'inv_b2@cvdcms.test', '0910000004', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'INVENTORY_MANAGER', 2, JSON_OBJECT(), 'ACTIVE'),
(5, 'inv_readonly_b1', 'inv_ro_b1@cvdcms.test', '0910000005', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'INVENTORY_MANAGER', 1,
 JSON_OBJECT('customPermissionsEnabled', true, 'grantedPermissions', JSON_ARRAY('INVENTORY_STOCK')), 'ACTIVE'),
(6, 'accountant_b1', 'acc_b1@cvdcms.test', '0910000006', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'ACCOUNTANT', 1, JSON_OBJECT(), 'ACTIVE'),
(7, 'doctor_b1', 'doc_b1@cvdcms.test', '0910000007', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'DOCTOR', 1, JSON_OBJECT(), 'ACTIVE'),
(8, 'doctor_b2', 'doc_b2@cvdcms.test', '0910000008', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'DOCTOR', 2, JSON_OBJECT(), 'ACTIVE'),
(9, 'recep_b1_a', 'recep_b1_a@cvdcms.test', '0910000009', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'RECEPTIONIST', 1, JSON_OBJECT(), 'ACTIVE'),
(10, 'recep_b1_b', 'recep_b1_b@cvdcms.test', '0910000010', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'RECEPTIONIST', 1, JSON_OBJECT(), 'ACTIVE'),
(11, 'recep_b2', 'recep_b2@cvdcms.test', '0910000011', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'RECEPTIONIST', 2, JSON_OBJECT(), 'ACTIVE'),
(12, 'staff_unassigned', 'unassigned@cvdcms.test', '0910000012', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'RECEPTIONIST', NULL, JSON_OBJECT(), 'ACTIVE'),
(13, 'patient_a', 'patient_a@cvdcms.test', '0920000001', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'PATIENT', 1, JSON_OBJECT(), 'ACTIVE'),
(14, 'patient_b', 'patient_b@cvdcms.test', '0920000002', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'PATIENT', 1, JSON_OBJECT(), 'ACTIVE'),
(15, 'patient_c', 'patient_c@cvdcms.test', '0920000003', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'PATIENT', 2, JSON_OBJECT(), 'ACTIVE'),
(16, 'patient_locked', 'patient_locked@cvdcms.test', '0920000004', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'PATIENT', 1, JSON_OBJECT(), 'LOCKED');

INSERT INTO `work_shifts` (`work_shift_id`, `branch_id`, `shift_code`, `shift_name`, `start_time`, `end_time`, `is_active`) VALUES
(1, 1, 'MORNING', 'Ca Sáng HN', '08:00:00', '12:00:00', 1),
(2, 1, 'AFTERNOON', 'Ca Chiều HN', '13:30:00', '17:30:00', 1),
(3, 1, 'EVENING', 'Ca Tối HN', '18:00:00', '21:00:00', 1),
(4, 2, 'MORNING', 'Ca Sáng HCM', '08:00:00', '12:00:00', 1),
(5, 2, 'AFTERNOON', 'Ca Chiều HCM', '13:30:00', '17:30:00', 1);

-- 12 Inventory Batches covering valid, near-expiry, boundary (today), expired, zero, LOCKED, RECALLED, Branch 2
INSERT INTO `inventory_batches` (
  `batch_id`, `branch_id`, `item_id`, `supplier_id`, `batch_number`,
  `manufacturing_date`, `expiry_date`, `import_unit_cost`, `qty_imported`, `qty_on_hand`, `qty_reserved`, `status`
) VALUES
-- MED-PARA (Branch 1): expired + today-boundary + near-expiry (+15d) + long-expiry (+180d) + zero OUT_OF_STOCK
(1, 1, 1, 1, 'PARA-EXP-01', DATE_SUB(CURDATE(), INTERVAL 180 DAY), DATE_SUB(CURDATE(), INTERVAL 10 DAY), 1000.00, 30.00, 30.00, 0.00, 'EXPIRED'),
(2, 1, 1, 1, 'PARA-TODAY-02', DATE_SUB(CURDATE(), INTERVAL 90 DAY), CURDATE(), 1000.00, 10.00, 10.00, 0.00, 'ACTIVE'),
(3, 1, 1, 1, 'PARA-NEAR-03', DATE_SUB(CURDATE(), INTERVAL 60 DAY), DATE_ADD(CURDATE(), INTERVAL 15 DAY), 1000.00, 25.00, 25.00, 0.00, 'ACTIVE'),
(4, 1, 1, 1, 'PARA-LONG-04', DATE_SUB(CURDATE(), INTERVAL 10 DAY), DATE_ADD(CURDATE(), INTERVAL 180 DAY), 1000.00, 50.00, 50.00, 0.00, 'ACTIVE'),
(5, 1, 1, 1, 'PARA-ZERO-05', DATE_SUB(CURDATE(), INTERVAL 30 DAY), DATE_ADD(CURDATE(), INTERVAL 90 DAY), 1000.00, 20.00, 0.00, 0.00, 'OUT_OF_STOCK'),
-- MED-AMOX: expired-only at Branch 1 (qty 50 -> tests INV-BUG-06 masking lowStock!), valid at Branch 2
(6, 1, 2, 1, 'AMOX-EXP-B1', DATE_SUB(CURDATE(), INTERVAL 200 DAY), DATE_SUB(CURDATE(), INTERVAL 5 DAY), 2000.00, 50.00, 50.00, 0.00, 'EXPIRED'),
(7, 2, 2, 2, 'AMOX-VAL-B2', DATE_SUB(CURDATE(), INTERVAL 15 DAY), DATE_ADD(CURDATE(), INTERVAL 200 DAY), 2000.00, 40.00, 40.00, 0.00, 'ACTIVE'),
-- MAT-COMP (Branch 1): near-expiry + long-expiry + LOCKED + RECALLED
(8, 1, 4, 2, 'COMP-NEAR-01', DATE_SUB(CURDATE(), INTERVAL 60 DAY), DATE_ADD(CURDATE(), INTERVAL 20 DAY), 450000.00, 5.00, 5.00, 0.00, 'ACTIVE'),
(9, 1, 4, 2, 'COMP-LONG-02', DATE_SUB(CURDATE(), INTERVAL 10 DAY), DATE_ADD(CURDATE(), INTERVAL 240 DAY), 450000.00, 15.00, 15.00, 0.00, 'ACTIVE'),
(10, 1, 4, 2, 'COMP-LOCK-03', DATE_SUB(CURDATE(), INTERVAL 10 DAY), DATE_ADD(CURDATE(), INTERVAL 240 DAY), 450000.00, 10.00, 10.00, 0.00, 'LOCKED'),
(11, 1, 4, 2, 'COMP-RECALL-04', DATE_SUB(CURDATE(), INTERVAL 10 DAY), DATE_ADD(CURDATE(), INTERVAL 240 DAY), 450000.00, 10.00, 10.00, 0.00, 'RECALLED'),
-- CON-GLOVE (Branch 1): low-stock (8 <= 15) + MAT-INACTIVE leftover (qty 3, SUP-INACTIVE)
(12, 1, 5, 1, 'GLOVE-LOW-01', DATE_SUB(CURDATE(), INTERVAL 20 DAY), DATE_ADD(CURDATE(), INTERVAL 120 DAY), 80000.00, 8.00, 8.00, 0.00, 'ACTIVE'),
(13, 1, 6, 4, 'INACT-OLD-01', DATE_SUB(CURDATE(), INTERVAL 120 DAY), DATE_ADD(CURDATE(), INTERVAL 60 DAY), 50000.00, 3.00, 3.00, 0.00, 'ACTIVE');

-- ============================================================================
-- LEVEL 2: staff_profiles, patients, stock_movements
-- ============================================================================

INSERT INTO `staff_profiles` (
  `staff_id`, `user_id`, `primary_branch_id`, `staff_code`, `full_name`, `gender`, `dob`,
  `phone_number`, `email`, `position_title`, `practice_license_no`, `base_salary`, `employment_profile_json`, `status`
) VALUES
(1, 2, 1, 'NV-ADM-B1', 'Nguyễn Quản Trị B1', 'MALE', '1985-05-10', '0910000002', 'b1_admin@cvdcms.test', 'Quản lý chi nhánh HN', NULL, 25000000.00, JSON_OBJECT('branches', JSON_ARRAY(1)), 'ACTIVE'),
-- Intentionally NO "kho"/"vật tư" in position_title or staff_code to test Chat CRITICAL-1!
(2, 3, 1, 'NV-OPS-B1', 'Trần Điều Hành B1', 'MALE', '1989-07-15', '0910000003', 'inv_b1@cvdcms.test', 'Chuyên viên điều hành chi nhánh', NULL, 14000000.00, JSON_OBJECT('branches', JSON_ARRAY(1)), 'ACTIVE'),
(3, 4, 2, 'NV-KHO-B2', 'Lê Thủ Kho B2', 'MALE', '1990-02-20', '0910000004', 'inv_b2@cvdcms.test', 'Quản lý kho HCM', NULL, 14000000.00, JSON_OBJECT('branches', JSON_ARRAY(2)), 'ACTIVE'),
(4, 5, 1, 'NV-KHO-RO', 'Phạm Xem Tồn B1', 'FEMALE', '1994-03-11', '0910000005', 'inv_ro_b1@cvdcms.test', 'Nhân viên kiểm kê kho', NULL, 10000000.00, JSON_OBJECT('branches', JSON_ARRAY(1)), 'ACTIVE'),
(5, 6, 1, 'NV-KT-B1', 'Hoàng Kế Toán B1', 'FEMALE', '1991-09-09', '0910000006', 'acc_b1@cvdcms.test', 'Kế toán trưởng chi nhánh', NULL, 18000000.00, JSON_OBJECT('branches', JSON_ARRAY(1)), 'ACTIVE'),
(6, 7, 1, 'BS-B1-01', 'BS. Đặng Minh Tuấn', 'MALE', '1987-04-04', '0910000007', 'doc_b1@cvdcms.test', 'Bác sĩ Răng Hàm Mặt', 'CCHN-HN-001', 35000000.00, JSON_OBJECT('branches', JSON_ARRAY(1)), 'ACTIVE'),
(7, 8, 2, 'BS-B2-01', 'BS. Võ Thanh Hà', 'FEMALE', '1988-08-08', '0910000008', 'doc_b2@cvdcms.test', 'Bác sĩ Chỉnh nha', 'CCHN-HCM-002', 34000000.00, JSON_OBJECT('branches', JSON_ARRAY(2)), 'ACTIVE'),
(8, 9, 1, 'LT-B1-A', 'Ngô Lễ Tân A', 'FEMALE', '1997-01-12', '0910000009', 'recep_b1_a@cvdcms.test', 'Lễ tân CSKH', NULL, 11000000.00, JSON_OBJECT('branches', JSON_ARRAY(1)), 'ACTIVE'),
(9, 10, 1, 'LT-B1-B', 'Bùi Lễ Tân B', 'FEMALE', '1998-06-22', '0910000010', 'recep_b1_b@cvdcms.test', 'Lễ tân tiếp đón', NULL, 11000000.00, JSON_OBJECT('branches', JSON_ARRAY(1)), 'ACTIVE'),
(10, 11, 2, 'LT-B2-01', 'Đỗ Lễ Tân HCM', 'FEMALE', '1996-11-30', '0910000011', 'recep_b2@cvdcms.test', 'Lễ tân chi nhánh HCM', NULL, 11500000.00, JSON_OBJECT('branches', JSON_ARRAY(2)), 'ACTIVE');
-- Notice user 12 (staff_unassigned) intentionally has NO staff_profiles row!

INSERT INTO `patients` (
  `patient_id`, `owner_user_id`, `preferred_branch_id`, `patient_code`, `full_name`,
  `dob`, `gender`, `phone_number`, `id_card_number`, `status`
) VALUES
(1, 13, 1, 'BN-TEST-001', 'Nguyễn Thị An', '1995-03-15', 'FEMALE', '0920000001', '001195000001', 'ACTIVE'),
-- Second profile owned by same user 13 (patient_a) to test multi-profile patient chat search
(2, 13, 1, 'BN-TEST-002', 'Bé Nguyễn Gia Huy', '2018-07-20', 'MALE', '0920000011', '001218000002', 'ACTIVE'),
(3, 14, 1, 'BN-TEST-003', 'Trần Minh Bình', '1990-10-05', 'MALE', '0920000002', '001190000003', 'ACTIVE'),
(4, 15, 2, 'BN-TEST-004', 'Lê Thị Cẩm (HCM)', '1992-12-12', 'FEMALE', '0920000003', '079192000004', 'ACTIVE'),
(5, 16, 1, 'BN-TEST-005', 'Phạm Văn Khóa', '1988-01-01', 'MALE', '0920000004', '001188000005', 'ACTIVE');

-- Initial Stock Movements reconciling 100% with seeded batches:
-- SUP-ACTIVE-1 (B1) total import = (30+10+25+50+20)*1000 + 50*2000 + 8*80000 = 135,000 + 100,000 + 640,000 = 875,000 VND
-- SUP-ACTIVE-2 (B1) total import = (5+15+10+10)*450,000 = 18,000,000 VND
-- SUP-ACTIVE-2 (B2) total import = 40*2,000 = 80,000 VND
-- SUP-INACTIVE (B1) total import = 3*50,000 = 150,000 VND
INSERT INTO `stock_movements` (
  `movement_id`, `movement_code`, `movement_type`, `branch_id`, `supplier_id`, `item_id`, `batch_id`,
  `reference_type`, `qty_change`, `qty_balance_after`, `unit_cost`, `performed_by_user_id`, `notes`, `movement_at`
) VALUES
(1, 'PN-SEED-001', 'RECEIPT', 1, 1, 1, 1, 'PURCHASE_ORDER', 30.00, 30.00, 1000.00, 3, 'META|inv=HD-SEED-01|att=/uploads/invoices/seed-01.pdf|note=Nhap lo het han test', DATE_SUB(NOW(), INTERVAL 30 DAY)),
(2, 'PN-SEED-001', 'RECEIPT', 1, 1, 1, 2, 'PURCHASE_ORDER', 10.00, 10.00, 1000.00, 3, 'META|inv=HD-SEED-01|att=/uploads/invoices/seed-01.pdf|note=Nhap lo hom nay', DATE_SUB(NOW(), INTERVAL 30 DAY)),
(3, 'PN-SEED-001', 'RECEIPT', 1, 1, 1, 3, 'PURCHASE_ORDER', 25.00, 25.00, 1000.00, 3, 'META|inv=HD-SEED-01|att=/uploads/invoices/seed-01.pdf|note=Nhap lo sap het han', DATE_SUB(NOW(), INTERVAL 30 DAY)),
(4, 'PN-SEED-002', 'RECEIPT', 1, 1, 1, 4, 'PURCHASE_ORDER', 50.00, 50.00, 1000.00, 3, 'META|inv=HD-SEED-02|att=/uploads/invoices/seed-02.pdf|note=Nhap lo han dai', DATE_SUB(NOW(), INTERVAL 15 DAY)),
(5, 'PN-SEED-002', 'RECEIPT', 1, 1, 1, 5, 'PURCHASE_ORDER', 20.00, 20.00, 1000.00, 3, 'META|inv=HD-SEED-02|att=/uploads/invoices/seed-02.pdf|note=Nhap lo da xuat het', DATE_SUB(NOW(), INTERVAL 15 DAY)),
(6, 'PX-SEED-001', 'ISSUE', 1, NULL, 1, 5, 'INTERNAL_USE', -20.00, 0.00, 1000.00, 3, 'META|rsn=INTERNAL_USE|note=Xuat het lo 5', DATE_SUB(NOW(), INTERVAL 10 DAY)),
(7, 'PN-SEED-003', 'RECEIPT', 1, 1, 2, 6, 'PURCHASE_ORDER', 50.00, 50.00, 2000.00, 3, 'META|inv=HD-SEED-03|att=/uploads/invoices/seed-03.pdf|note=Nhap Amox B1', DATE_SUB(NOW(), INTERVAL 20 DAY)),
(8, 'PN-SEED-004', 'RECEIPT', 1, 1, 5, 12, 'PURCHASE_ORDER', 8.00, 8.00, 80000.00, 3, 'META|inv=HD-SEED-04|att=/uploads/invoices/seed-04.pdf|note=Nhap gang tay', DATE_SUB(NOW(), INTERVAL 5 DAY)),
(9, 'PN-SEED-005', 'RECEIPT', 1, 2, 4, 8, 'PURCHASE_ORDER', 5.00, 5.00, 450000.00, 3, 'META|inv=HD-SEED-05|att=/uploads/invoices/seed-05.pdf|note=Nhap Composite lo 8', DATE_SUB(NOW(), INTERVAL 12 DAY)),
(10, 'PN-SEED-005', 'RECEIPT', 1, 2, 4, 9, 'PURCHASE_ORDER', 15.00, 15.00, 450000.00, 3, 'META|inv=HD-SEED-05|att=/uploads/invoices/seed-05.pdf|note=Nhap Composite lo 9', DATE_SUB(NOW(), INTERVAL 12 DAY)),
(11, 'PN-SEED-005', 'RECEIPT', 1, 2, 4, 10, 'PURCHASE_ORDER', 10.00, 10.00, 450000.00, 3, 'META|inv=HD-SEED-05|att=/uploads/invoices/seed-05.pdf|note=Nhap Composite lo 10', DATE_SUB(NOW(), INTERVAL 12 DAY)),
(12, 'PN-SEED-005', 'RECEIPT', 1, 2, 4, 11, 'PURCHASE_ORDER', 10.00, 10.00, 450000.00, 3, 'META|inv=HD-SEED-05|att=/uploads/invoices/seed-05.pdf|note=Nhap Composite lo 11', DATE_SUB(NOW(), INTERVAL 12 DAY)),
(13, 'PN-SEED-006', 'RECEIPT', 2, 2, 2, 7, 'PURCHASE_ORDER', 40.00, 40.00, 2000.00, 4, 'META|inv=HD-SEED-06|att=/uploads/invoices/seed-06.pdf|note=Nhap Amox B2', DATE_SUB(NOW(), INTERVAL 8 DAY)),
(14, 'PN-SEED-007', 'RECEIPT', 1, 4, 6, 13, 'PURCHASE_ORDER', 3.00, 3.00, 50000.00, 3, 'META|inv=HD-SEED-07|att=/uploads/invoices/seed-07.pdf|note=Nhap NCC ngung hop tac', DATE_SUB(NOW(), INTERVAL 40 DAY));

-- ============================================================================
-- LEVEL 3: staff_shifts, leave_requests, appointments, chat_conversations
-- ============================================================================

INSERT INTO `staff_shifts` (
  `shift_id`, `branch_id`, `staff_id`, `work_shift_id`, `room_resource_id`, `chair_resource_id`,
  `shift_date`, `shift_code`, `start_time`, `end_time`, `attendance_status`, `status`
) VALUES
(1, 1, 6, 1, 1, 3, DATE_ADD(CURDATE(), INTERVAL 2 DAY), 'MORNING', '08:00:00', '12:00:00', 'SCHEDULED', 'ACTIVE'),
(2, 1, 6, 2, 1, 3, DATE_ADD(CURDATE(), INTERVAL 2 DAY), 'AFTERNOON', '13:30:00', '17:30:00', 'SCHEDULED', 'ACTIVE'),
(3, 1, 6, 1, 1, 3, DATE_ADD(CURDATE(), INTERVAL 3 DAY), 'MORNING', '08:00:00', '12:00:00', 'SCHEDULED', 'ACTIVE');

INSERT INTO `leave_requests` (
  `leave_id`, `staff_id`, `branch_id`, `leave_type`, `start_date`, `end_date`, `shift_scope`, `reason`, `status`
) VALUES
(1, 6, 1, 'ANNUAL', DATE_ADD(CURDATE(), INTERVAL 2 DAY), DATE_ADD(CURDATE(), INTERVAL 2 DAY), 'MORNING', 'Nghỉ phép sáng có việc gia đình', 'PENDING'),
(2, 6, 1, 'PERSONAL', DATE_ADD(CURDATE(), INTERVAL 5 DAY), DATE_ADD(CURDATE(), INTERVAL 5 DAY), 'FULL_DAY', 'Yêu cầu đã từ chối', 'REJECTED');

-- CRITICAL: source MUST be valid AppointmentSource enum ('RECEPTIONIST', 'ONLINE', 'PHONE', 'CHATBOT' — NEVER 'RECEPTION')
INSERT INTO `appointments` (
  `appointment_id`, `appointment_code`, `patient_id`, `branch_id`, `doctor_id`, `service_id`,
  `room_resource_id`, `chair_resource_id`, `appointment_date`, `expected_time`, `expected_end_time`,
  `source`, `status`, `scheduling_snapshot_json`, `initial_symptoms`
) VALUES
(1, 'LH-SEED-001', 1, 1, 6, 2, 1, 3, CURDATE(), '09:00:00', '09:30:00', 'RECEPTIONIST', 'CHECKED_IN',
 JSON_OBJECT('preferredSession', 'MORNING', 'resourceStatus', 'OK'), 'Đau răng hàm dưới bên phải'),
(2, 'LH-SEED-002', 3, 1, 6, 1, 1, 3, DATE_ADD(CURDATE(), INTERVAL 2 DAY), '09:00:00', '09:30:00', 'ONLINE', 'CONFIRMED',
 JSON_OBJECT('preferredSession', 'MORNING', 'resourceStatus', 'OK'), 'Tái khám kiểm tra định kỳ (bị ảnh hưởng ca sáng)'),
-- Boundary overlap test appointment (07:45 - 08:15 overlaps MORNING 08:00-12:00 -> tests CSKH-BUG-02!)
(3, 'LH-SEED-003', 1, 1, 6, 1, 1, 3, DATE_ADD(CURDATE(), INTERVAL 2 DAY), '07:45:00', '08:15:00', 'PHONE', 'CONFIRMED',
 JSON_OBJECT('preferredSession', 'MORNING', 'resourceStatus', 'OK'), 'Khám sớm sát giờ ca sáng'),
-- Null expected_time + AFTERNOON session on same date as MORNING leave -> tests CSKH-BUG-02!
(4, 'LH-SEED-004', 2, 1, 6, 1, 1, 3, DATE_ADD(CURDATE(), INTERVAL 2 DAY), NULL, NULL, 'RECEPTIONIST', 'PENDING',
 JSON_OBJECT('preferredSession', 'AFTERNOON', 'resourceStatus', 'OK'), 'Đặt hẹn buổi chiều không giờ cố định'),
(5, 'LH-SEED-005', 4, 2, 7, 1, 2, 4, DATE_ADD(CURDATE(), INTERVAL 1 DAY), '10:00:00', '10:30:00', 'ONLINE', 'CONFIRMED',
 JSON_OBJECT('preferredSession', 'MORNING', 'resourceStatus', 'OK'), 'Khám tổng quát chi nhánh HCM');

-- CRITICAL for chat_conversations: fill BOTH (user_id + customer_user_id) and (profile_id + patient_id)
-- channel MUST be valid ChatChannel ('WEB_WIDGET'), status MUST be valid ChatStatus ('STAFF_HANDLING')
INSERT INTO `chat_conversations` (
  `conversation_id`, `conversation_code`, `branch_id`, `patient_id`, `profile_id`,
  `customer_user_id`, `user_id`, `recipient_user_id`, `assigned_staff_id`,
  `channel`, `status`, `user_states_json`, `handover_logs_json`, `last_message_at`, `created_at`
) VALUES
-- Conv 1: Patient A (Branch 1), unread for staff
(1, 'CHAT-SEED-001', 1, 1, 1, 13, 13, NULL, 8, 'WEB_WIDGET', 'STAFF_HANDLING',
 JSON_OBJECT('13', JSON_OBJECT('lastReadAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 2 MINUTE), '%Y-%m-%dT%H:%i:%s'), 'pinned', false, 'muted', false)),
 JSON_ARRAY(), DATE_SUB(NOW(), INTERVAL 2 MINUTE), DATE_SUB(NOW(), INTERVAL 2 HOUR)),
-- Conv 2: Patient B (Branch 1), already read by recep_b1_a (user 9)
(2, 'CHAT-SEED-002', 1, 3, 3, 14, 14, NULL, 8, 'WEB_WIDGET', 'STAFF_HANDLING',
 JSON_OBJECT(
   '14', JSON_OBJECT('lastReadAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 5 MINUTE), '%Y-%m-%dT%H:%i:%s'), 'pinned', false, 'muted', false),
   '9',  JSON_OBJECT('lastReadAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 1 MINUTE), '%Y-%m-%dT%H:%i:%s'), 'pinned', false, 'muted', false)
 ),
 JSON_ARRAY(), DATE_SUB(NOW(), INTERVAL 5 MINUTE), DATE_SUB(NOW(), INTERVAL 3 HOUR)),
-- Conv 3: Patient C (Branch 2) for strict branch isolation testing
(3, 'CHAT-SEED-003', 2, 4, 4, 15, 15, NULL, 10, 'WEB_WIDGET', 'STAFF_HANDLING',
 JSON_OBJECT(), JSON_ARRAY(), DATE_SUB(NOW(), INTERVAL 10 MINUTE), DATE_SUB(NOW(), INTERVAL 1 HOUR)),
-- Conv 4: Direct 1-1 Staff conversation between doctor_b1 (user 7) and inv_mgr_b1 (user 3) in Branch 1
(4, 'CHAT-SEED-004', 1, NULL, NULL, 7, 7, 3, NULL, 'WEB_WIDGET', 'STAFF_HANDLING',
 JSON_OBJECT('7', JSON_OBJECT('lastReadAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 3 MINUTE), '%Y-%m-%dT%H:%i:%s'), 'pinned', false, 'muted', false)),
 JSON_ARRAY(), DATE_SUB(NOW(), INTERVAL 3 MINUTE), DATE_SUB(NOW(), INTERVAL 1 HOUR));

-- ============================================================================
-- LEVEL 4: visits, crm_tasks, chat_messages
-- ============================================================================

INSERT INTO `visits` (
  `visit_id`, `visit_code`, `patient_id`, `branch_id`, `appointment_id`, `primary_doctor_id`,
  `room_resource_id`, `chair_resource_id`, `visit_type`, `is_emergency`, `check_in_at`, `completed_at`,
  `status`, `emr_status`, `clinical_exam_json`, `prescription_json`
) VALUES
-- Visit 1: IN_EXAM at Branch 1 (Patient A, Doctor B1) — ready for clinical exam / prescription tests
(1, 'VIS-SEED-001', 1, 1, 1, 6, 1, 3, 'APPOINTMENT', 0, DATE_SUB(NOW(), INTERVAL 1 HOUR), NULL, 'IN_EXAM', 'DRAFT',
 JSON_OBJECT('chiefComplaint', 'Đau răng 46', 'diagnosisNotes', 'Sâu ngà răng 46'), NULL),
-- Visit 2: WAITING_PAYMENT at Branch 1 with seeded prescription (not yet deducted from inventory)
(2, 'VIS-SEED-002', 3, 1, NULL, 6, 1, 3, 'WALK_IN', 0, DATE_SUB(NOW(), INTERVAL 2 HOUR), NULL, 'WAITING_PAYMENT', 'DRAFT',
 JSON_OBJECT('chiefComplaint', 'Viêm lợi nhẹ', 'diagnosisNotes', 'Kê đơn giảm đau'),
 JSON_OBJECT(
   'prescriptions', JSON_ARRAY(
     JSON_OBJECT(
       'prescriptionId', 900001,
       'prescriptionCode', 'DT-SEED-001',
       'doctorId', 6,
       'status', 'PENDING',
       'purchaseChoice', 'CLINIC',
       'inventoryDeducted', false,
       'adviceNotes', 'Uống sau khi ăn',
       'followupDate', DATE_FORMAT(DATE_ADD(CURDATE(), INTERVAL 3 DAY), '%Y-%m-%d'),
       'createdAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 90 MINUTE), '%Y-%m-%dT%H:%i:%s'),
       'items', JSON_ARRAY(
         JSON_OBJECT('itemId', 910001, 'medicationId', 1, 'drugName', 'Paracetamol 500mg', 'unit', 'Viên', 'quantity', 12, 'boughtQuantity', 0, 'dosage', '1 viên/lần', 'usageInstruction', '2 lần/ngày sau ăn', 'durationDays', 6, 'unitPrice', 2500.00)
       )
     )
   )
 )),
-- Visit 3: COMPLETED at Branch 1 (Patient A, no prescription)
(3, 'VIS-SEED-003', 1, 1, NULL, 6, 1, 3, 'WALK_IN', 0, DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY), 'COMPLETED', 'DRAFT',
 JSON_OBJECT('chiefComplaint', 'Khám tổng quát', 'diagnosisNotes', 'Răng ổn định'), NULL),
-- Visit 4: COMPLETED at Branch 2 (Patient C, Doctor B2)
(4, 'VIS-SEED-004', 4, 2, NULL, 7, 2, 4, 'WALK_IN', 0, DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY), 'COMPLETED', 'DRAFT',
 JSON_OBJECT('chiefComplaint', 'Kiểm tra răng HCM', 'diagnosisNotes', 'Ổn định'), NULL);

-- Chat Messages: fill BOTH (sender_id + sender_user_id) and (message_text + content)
-- sender_type MUST be in ('PATIENT','STAFF','BOT') — NEVER 'SYSTEM'
INSERT INTO `chat_messages` (
  `message_id`, `conversation_id`, `sender_user_id`, `sender_id`, `sender_type`, `message_type`,
  `content`, `message_text`, `is_read`, `is_edited`, `is_recalled`, `attachments_json`, `read_by_json`, `sent_at`
) VALUES
(1, 1, 13, 13, 'PATIENT', 'TEXT', 'Chào phòng khám, em muốn hỏi lịch tái khám răng 46 ạ.', 'Chào phòng khám, em muốn hỏi lịch tái khám răng 46 ạ.', 0, 0, 0, JSON_ARRAY(),
 JSON_OBJECT('13', JSON_OBJECT('isRead', true, 'readAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 30 MINUTE), '%Y-%m-%dT%H:%i:%s'), 'isDeleted', false)), DATE_SUB(NOW(), INTERVAL 30 MINUTE)),
(2, 1, 9, 9, 'STAFF', 'TEXT', 'Chào bạn An, lễ tân đã tiếp nhận thông tin của bạn nhé.', 'Chào bạn An, lễ tân đã tiếp nhận thông tin của bạn nhé.', 0, 0, 0, JSON_ARRAY(),
 JSON_OBJECT('9', JSON_OBJECT('isRead', true, 'readAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 20 MINUTE), '%Y-%m-%dT%H:%i:%s'), 'isDeleted', false)), DATE_SUB(NOW(), INTERVAL 20 MINUTE)),
(3, 1, 13, 13, 'PATIENT', 'TEXT', 'Sáng mai 9h em qua được không ạ?', 'Sáng mai 9h em qua được không ạ?', 0, 0, 0, JSON_ARRAY(),
 JSON_OBJECT('13', JSON_OBJECT('isRead', true, 'readAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 2 MINUTE), '%Y-%m-%dT%H:%i:%s'), 'isDeleted', false)), DATE_SUB(NOW(), INTERVAL 2 MINUTE)),
(4, 2, 14, 14, 'PATIENT', 'TEXT', 'Em đã nhận được đơn thuốc rồi ạ, cảm ơn phòng khám.', 'Em đã nhận được đơn thuốc rồi ạ, cảm ơn phòng khám.', 0, 0, 0, JSON_ARRAY(),
 JSON_OBJECT('14', JSON_OBJECT('isRead', true, 'readAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 5 MINUTE), '%Y-%m-%dT%H:%i:%s'), 'isDeleted', false)), DATE_SUB(NOW(), INTERVAL 5 MINUTE)),
(5, 3, 15, 15, 'PATIENT', 'TEXT', 'Tin nhắn riêng tư chi nhánh HCM không được lộ sang HN.', 'Tin nhắn riêng tư chi nhánh HCM không được lộ sang HN.', 0, 0, 0, JSON_ARRAY(),
 JSON_OBJECT('15', JSON_OBJECT('isRead', true, 'readAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 10 MINUTE), '%Y-%m-%dT%H:%i:%s'), 'isDeleted', false)), DATE_SUB(NOW(), INTERVAL 10 MINUTE)),
(6, 4, 7, 7, 'STAFF', 'TEXT', 'Anh ơi kiểm tra giúp em lô Composite Z350 còn bao nhiêu ống nhé.', 'Anh ơi kiểm tra giúp em lô Composite Z350 còn bao nhiêu ống nhé.', 0, 0, 0, JSON_ARRAY(),
 JSON_OBJECT('7', JSON_OBJECT('isRead', true, 'readAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 3 MINUTE), '%Y-%m-%dT%H:%i:%s'), 'isDeleted', false)), DATE_SUB(NOW(), INTERVAL 3 MINUTE));

-- ============================================================================
-- LEVEL 5: treatment_plans (with multi-stage & multi-installment JSON schedule)
-- ============================================================================

INSERT INTO `treatment_plans` (
  `plan_id`, `plan_code`, `patient_id`, `branch_id`, `origin_visit_id`, `doctor_id`,
  `plan_name`, `diagnosis_summary`, `stages_meta_json`, `is_installment`, `installments_schedule_json`,
  `final_estimated_cost`, `total_paid_amount`, `sent_to_accounting`, `status`, `start_date`, `expected_end_date`
) VALUES
-- Plan 1 (Patient A, Branch 1): 4 installments covering T+5 (not due), T+3 (T_MINUS_3), T_ZERO (today), OVERDUE (today-2)
(1, 'KHDT-SEED-001', 1, 1, 3, 6, 'Kế hoạch Cấy ghép Implant R46', 'Mất răng 46, cấy ghép Implant trả góp 4 đợt',
 JSON_ARRAY(
   JSON_OBJECT('stageId', 800001, 'stageOrder', 1, 'stageName', 'Giai đoạn 1: Đặt trụ Implant', 'expectedDate', DATE_FORMAT(CURDATE(), '%Y-%m-%d'), 'status', 'IN_PROGRESS'),
   JSON_OBJECT('stageId', 800002, 'stageOrder', 2, 'stageName', 'Giai đoạn 2: Gắn mão sứ', 'expectedDate', DATE_FORMAT(DATE_ADD(CURDATE(), INTERVAL 30 DAY), '%Y-%m-%d'), 'status', 'PENDING')
 ),
 1,
 JSON_ARRAY(
   JSON_OBJECT('installmentId', 810001, 'stageId', 800001, 'installmentOrder', 1, 'phaseName', 'Đợt 1 (Quá hạn 2 ngày)', 'expectedDate', DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 2 DAY), '%Y-%m-%d'), 'expectedAmount', 4000000.00, 'paidAmount', 1000000.00, 'status', 'PARTIAL', 'reminded', false),
   JSON_OBJECT('installmentId', 810002, 'stageId', 800001, 'installmentOrder', 2, 'phaseName', 'Đợt 2 (Đến hạn hôm nay)', 'expectedDate', DATE_FORMAT(CURDATE(), '%Y-%m-%d'), 'expectedAmount', 4000000.00, 'paidAmount', 0.00, 'status', 'PENDING', 'reminded', false),
   JSON_OBJECT('installmentId', 810003, 'stageId', 800002, 'installmentOrder', 3, 'phaseName', 'Đợt 3 (Sắp đến hạn T-3)', 'expectedDate', DATE_FORMAT(DATE_ADD(CURDATE(), INTERVAL 3 DAY), '%Y-%m-%d'), 'expectedAmount', 4000000.00, 'paidAmount', 0.00, 'status', 'PENDING', 'reminded', false),
   JSON_OBJECT('installmentId', 810004, 'stageId', 800002, 'installmentOrder', 4, 'phaseName', 'Đợt 4 (Chưa đến hạn T+5)', 'expectedDate', DATE_FORMAT(DATE_ADD(CURDATE(), INTERVAL 5 DAY), '%Y-%m-%d'), 'expectedAmount', 3000000.00, 'paidAmount', 0.00, 'status', 'PENDING', 'reminded', false)
 ),
 15000000.00, 1000000.00, 1, 'IN_PROGRESS', DATE_SUB(CURDATE(), INTERVAL 5 DAY), DATE_ADD(CURDATE(), INTERVAL 60 DAY)),
-- Plan 2 (Patient C, Branch 2): Branch 2 installment plan for branch isolation
(2, 'KHDT-SEED-002', 4, 2, 4, 7, 'Kế hoạch Phục hình HCM', 'Phục hình răng cửa chi nhánh HCM',
 JSON_ARRAY(
   JSON_OBJECT('stageId', 800003, 'stageOrder', 1, 'stageName', 'Giai đoạn 1', 'expectedDate', DATE_FORMAT(CURDATE(), '%Y-%m-%d'), 'status', 'IN_PROGRESS')
 ),
 1,
 JSON_ARRAY(
   JSON_OBJECT('installmentId', 810005, 'stageId', 800003, 'installmentOrder', 1, 'phaseName', 'Đợt 1 HCM', 'expectedDate', DATE_FORMAT(CURDATE(), '%Y-%m-%d'), 'expectedAmount', 5000000.00, 'paidAmount', 0.00, 'status', 'PENDING', 'reminded', false)
 ),
 5000000.00, 0.00, 1, 'IN_PROGRESS', DATE_SUB(CURDATE(), INTERVAL 2 DAY), DATE_ADD(CURDATE(), INTERVAL 30 DAY));

-- ============================================================================
-- LEVEL 4b (after treatment_plans for payload references): crm_tasks
-- CRITICAL: status MUST be valid CustomerCareTaskStatus ('PENDING','IN_PROGRESS','COMPLETED' — NEVER 'OPEN')
-- ============================================================================

INSERT INTO `crm_tasks` (
  `task_id`, `task_code`, `task_type`, `branch_id`, `patient_id`, `appointment_id`, `assigned_staff_id`,
  `priority`, `due_at`, `status`, `task_payload_json`, `interactions_log_json`, `outcome_notes`, `completed_at`, `created_at`
) VALUES
-- Task 1: PENDING post-visit care task (Branch 1, Patient A)
(1, 'CRM-SEED-001', 'POST_VISIT_CARE', 1, 1, 1, 8, 'NORMAL', DATE_ADD(NOW(), INTERVAL 1 DAY), 'PENDING',
 JSON_OBJECT('legacyCareTaskType', 'POST_TREATMENT_FOLLOWUP', 'visitId', 3), JSON_ARRAY(),
 'Chăm sóc sau khám tổng quát', NULL, DATE_SUB(NOW(), INTERVAL 1 DAY)),
-- Task 2: IN_PROGRESS task with ContactResult.FAILED interaction history (Branch 1, Patient B)
(2, 'CRM-SEED-002', 'RECALL_REMINDER', 1, 3, NULL, 8, 'NORMAL', DATE_ADD(NOW(), INTERVAL 6 HOUR), 'IN_PROGRESS',
 JSON_OBJECT('legacyCareTaskType', 'MEDICATION_REMINDER', 'visitId', 2, 'prescriptionId', 900001),
 JSON_ARRAY(
   JSON_OBJECT('interactionId', 700001, 'channel', 'PHONE_CALL', 'contactResult', 'FAILED', 'staffId', 8, 'staffName', 'Ngô Lễ Tân A', 'notes', 'Thuê bao không liên lạc được', 'createdAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 3 HOUR), '%Y-%m-%dT%H:%i:%s'))
 ),
 'Nhắc uống thuốc sau kê đơn', NULL, DATE_SUB(NOW(), INTERVAL 4 HOUR)),
-- Task 3: COMPLETED task with CONNECTED interaction (Branch 1, Patient A)
(3, 'CRM-SEED-003', 'POST_VISIT_CARE', 1, 1, NULL, 9, 'NORMAL', DATE_SUB(NOW(), INTERVAL 1 DAY), 'COMPLETED',
 JSON_OBJECT('legacyCareTaskType', 'POST_TREATMENT_FOLLOWUP'),
 JSON_ARRAY(
   JSON_OBJECT('interactionId', 700002, 'channel', 'PHONE_CALL', 'contactResult', 'CONNECTED', 'staffId', 9, 'staffName', 'Bùi Lễ Tân B', 'notes', 'Bệnh nhân phản hồi tốt, không đau nhức', 'createdAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 1 DAY), '%Y-%m-%dT%H:%i:%s'))
 ),
 'Đã hoàn thành chăm sóc', DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY)),
-- Task 4: OVERDUE PENDING payment reminder for Branch 2 (tests cross-branch isolation & Branch-Admin bypass CSKH-BUG-01)
(4, 'CRM-SEED-004', 'RECALL_REMINDER', 2, 4, NULL, 10, 'HIGH', DATE_SUB(NOW(), INTERVAL 1 DAY), 'PENDING',
 JSON_OBJECT('legacyCareTaskType', 'PAYMENT_REMINDER', 'planId', 2, 'installmentId', 810005, 'reminderStage', 'OVERDUE'),
 JSON_ARRAY(),
 'Nhắc thanh toán quá hạn chi nhánh HCM', NULL, DATE_SUB(NOW(), INTERVAL 2 DAY));

-- ============================================================================
-- LEVEL 6: treatment_plan_items, invoices
-- ============================================================================

INSERT INTO `treatment_plan_items` (
  `plan_item_id`, `plan_id`, `stage_order`, `stage_name`, `stage_expected_date`, `service_id`,
  `step_name`, `tooth_numbers`, `quantity`, `estimated_price`, `discount_amount`, `final_price`, `status`
) VALUES
(1, 1, 1, 'Giai đoạn 1: Đặt trụ Implant', CURDATE(), 3, 'Cấy trụ Implant R46', '46', 1.00, 15000000.00, 0.00, 15000000.00, 'IN_PROGRESS'),
(2, 2, 1, 'Giai đoạn 1', CURDATE(), 2, 'Phục hình R11 HCM', '11', 1.00, 5000000.00, 0.00, 5000000.00, 'IN_PROGRESS');

INSERT INTO `invoices` (
  `invoice_id`, `invoice_code`, `invoice_type`, `visit_id`, `plan_id`, `patient_id`, `branch_id`, `cashier_id`,
  `total_amount`, `paid_amount`, `payment_status`, `notes`, `issued_at`
) VALUES
(1, 'HD-SEED-001', 'SERVICE', 3, NULL, 1, 1, 5, 100000.00, 100000.00, 'PAID', 'Hóa đơn khám tổng quát đã thanh toán', DATE_SUB(NOW(), INTERVAL 2 DAY));

-- ============================================================================
-- LEVEL 7: financial_transactions (Supplier Payments + Patient Payment)
-- ============================================================================
-- Supplier Payment 1: Partial payment of 200,000 VND linked to receipt PN-SEED-001 (SUP-ACTIVE-1 total import=875,000 -> remaining=675,000; unallocated payment 100,000 below -> remaining=575,000)
-- Supplier Payment 2: Unallocated payment of 100,000 VND to SUP-ACTIVE-1 (tests INV-BUG-09!)
-- Supplier Payment 3: Full payment of 18,000,000 VND to SUP-ACTIVE-2 at Branch 1 (remaining=0)
INSERT INTO `financial_transactions` (
  `tx_id`, `tx_code`, `branch_id`, `direction`, `tx_category`, `payment_method`, `amount`,
  `invoice_id`, `patient_id`, `supplier_id`, `staff_id`, `bank_snapshot_json`, `allocations_json`,
  `status`, `created_by_user_id`, `transacted_at`
) VALUES
(1, 'PC-SUP-SEED-001', 1, 'OUT', 'SUPPLIER_PAYMENT', 'BANK_TRANSFER', 200000.00, NULL, NULL, 1, 5,
 JSON_OBJECT('referenceNo', 'FT-SEED-001', 'receiptMovementId', 1, 'receiptCode', 'PN-SEED-001', 'notes', 'Thanh toán một phần PN-SEED-001'), JSON_ARRAY(),
 'COMPLETED', 6, DATE_SUB(NOW(), INTERVAL 10 DAY)),
(2, 'PC-SUP-SEED-002', 1, 'OUT', 'SUPPLIER_PAYMENT', 'CASH', 100000.00, NULL, NULL, 1, 5,
 JSON_OBJECT('referenceNo', 'FT-SEED-002', 'notes', 'Thanh toán công nợ chung không gắn phiếu'), JSON_ARRAY(),
 'COMPLETED', 6, DATE_SUB(NOW(), INTERVAL 4 DAY)),
(3, 'PC-SUP-SEED-003', 1, 'OUT', 'SUPPLIER_PAYMENT', 'BANK_TRANSFER', 18000000.00, NULL, NULL, 2, 5,
 JSON_OBJECT('referenceNo', 'FT-SEED-003', 'receiptMovementId', 9, 'receiptCode', 'PN-SEED-005', 'notes', 'Thanh toán đủ SUP-ACTIVE-2 B1'), JSON_ARRAY(),
 'COMPLETED', 6, DATE_SUB(NOW(), INTERVAL 6 DAY)),
(4, 'PT-BN-SEED-001', 1, 'IN', 'PATIENT_PAYMENT', 'CASH', 100000.00, 1, 1, NULL, 5,
 JSON_OBJECT('notes', 'Thu tiền khám tổng quát'), JSON_ARRAY(),
 'COMPLETED', 6, DATE_SUB(NOW(), INTERVAL 2 DAY));

-- ============================================================================
-- LEVEL 8: invoice_items
-- ============================================================================

INSERT INTO `invoice_items` (
  `invoice_item_id`, `invoice_id`, `item_type`, `service_id`, `item_name`,
  `line_order`, `quantity`, `unit`, `unit_price`, `discount_amount`, `payable_amount`, `paid_amount`, `payment_status`
) VALUES
(1, 1, 'SERVICE', 1, 'Khám & tư vấn tổng quát', 1, 1.00, 'Lần', 100000.00, 0.00, 100000.00, 100000.00, 'PAID');
