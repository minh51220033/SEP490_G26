-- ============================================================================
-- CV-DCMS (Phòng khám Răng Hàm Mặt Cường Việt)
-- BỘ DỮ LIỆU DEMO TOÀN DIỆN (Lâm sàng + Danh mục + Thành viên/KM + Tài chính/Lương/Báo cáo)
-- Tương thích 100% với database/cv_dcms_v2_compact.sql (MySQL 8.0+ / utf8mb4)
-- Mật khẩu chung cho mọi tài khoản demo: "12345678" (BCrypt cost 10)
-- ============================================================================

USE `cv_dcms_v2_compact`;
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ============================================================================
-- 1. BRANCHES (2 Chi nhánh + Tài khoản ngân hàng VietQR)
-- ============================================================================
INSERT INTO `branches` (
  `branch_id`, `branch_code`, `branch_name`, `address`, `phone`, `email`, `tax_code`,
  `manager_user_id`, `opening_time`, `closing_time`, `working_days`,
  `bank_accounts_json`, `session_policies_json`, `room_transition_rules_json`, `is_active`
) VALUES
(
  1, 'CN-Q1', 'Cơ sở Quận 1 – Nguyễn Trãi', '128 Nguyễn Trãi, Phường Bến Thành, Quận 1, TP.HCM',
  '02839251234', 'q1@cuongvietdental.vn', '0316889901',
  1, '08:00:00', '20:30:00', '2,3,4,5,6,7,CN',
  JSON_ARRAY(
    JSON_OBJECT(
      'accountId', 1, 'bankBin', '970436', 'bankName', 'Vietcombank', 'bankShortName', 'VCB',
      'accountNumber', '0071001234567', 'accountHolderName', 'PHONG KHAM RHM CUONG VIET Q1',
      'isDefault', true, 'isActive', true
    ),
    JSON_OBJECT(
      'accountId', 2, 'bankBin', '970407', 'bankName', 'Techcombank', 'bankShortName', 'TCB',
      'accountNumber', '19038899112233', 'accountHolderName', 'PHONG KHAM RHM CUONG VIET Q1',
      'isDefault', false, 'isActive', true
    )
  ),
  JSON_OBJECT(
    'windows', JSON_ARRAY(
      JSON_OBJECT('windowId', 1, 'preferredSession', 'MORNING', 'startTime', '08:00:00', 'endTime', '12:00:00', 'isActive', true),
      JSON_OBJECT('windowId', 2, 'preferredSession', 'AFTERNOON', 'startTime', '13:30:00', 'endTime', '17:30:00', 'isActive', true),
      JSON_OBJECT('windowId', 3, 'preferredSession', 'EVENING', 'startTime', '18:00:00', 'endTime', '20:30:00', 'isActive', true)
    ),
    'datePolicies', JSON_ARRAY()
  ),
  JSON_ARRAY(),
  1
),
(
  2, 'CN-TD', 'Cơ sở Thủ Đức – Võ Văn Ngân', '245 Võ Văn Ngân, Phường Linh Chiểu, TP. Thủ Đức, TP.HCM',
  '02838965566', 'thuduc@cuongvietdental.vn', '0316889902',
  1, '08:00:00', '20:00:00', '2,3,4,5,6,7,CN',
  JSON_ARRAY(
    JSON_OBJECT(
      'accountId', 3, 'bankBin', '970422', 'bankName', 'MB Bank', 'bankShortName', 'MB',
      'accountNumber', '0909888777666', 'accountHolderName', 'PHONG KHAM RHM CUONG VIET TD',
      'isDefault', true, 'isActive', true
    )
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
);

-- ============================================================================
-- 2. CLINIC RESOURCES (Phòng khám, Ghế nha, Thiết bị)
-- ============================================================================
INSERT INTO `clinic_resources` (
  `resource_id`, `branch_id`, `parent_resource_id`, `resource_type`, `resource_code`,
  `resource_name`, `room_category`, `is_exclusive`, `turnover_minutes`, `status`, `specs_json`
) VALUES
(1, 1, NULL, 'ROOM', 'P101', 'Phòng Khám Tổng Quát & Nội Nha 101', 'GENERAL', 0, 10, 'ACTIVE', JSON_OBJECT('floor', 1, 'areaM2', 30)),
(2, 1, NULL, 'ROOM', 'P102', 'Phòng Tiểu Phẫu & Implant 102', 'SURGERY', 1, 15, 'ACTIVE', JSON_OBJECT('floor', 1, 'areaM2', 34, 'uvSterilizer', true)),
(3, 1, NULL, 'ROOM', 'P103', 'Phòng Chụp Phim X-Quang 103', 'IMAGING', 1, 5, 'ACTIVE', JSON_OBJECT('floor', 1, 'leadShielded', true)),
(4, 2, NULL, 'ROOM', 'P201', 'Phòng Khám Tổng Quát 201', 'GENERAL', 0, 10, 'ACTIVE', JSON_OBJECT('floor', 1, 'areaM2', 28)),
(5, 2, NULL, 'ROOM', 'P202', 'Phòng Phục Hình Thẩm Mỹ 202', 'TREATMENT', 0, 10, 'ACTIVE', JSON_OBJECT('floor', 1, 'areaM2', 26)),
(6, 1, 1, 'DENTAL_CHAIR', 'G101-01', 'Ghế điều trị 01 (P101)', 'GENERAL', 0, 5, 'AVAILABLE', JSON_OBJECT('brand', 'Osstem K3', 'serial', 'OSM-K3-101')),
(7, 1, 1, 'DENTAL_CHAIR', 'G101-02', 'Ghế điều trị 02 (P101)', 'GENERAL', 0, 5, 'AVAILABLE', JSON_OBJECT('brand', 'Osstem K3', 'serial', 'OSM-K3-102')),
(8, 1, 2, 'DENTAL_CHAIR', 'G102-01', 'Ghế Phẫu Thuật 01 (P102)', 'SURGERY', 1, 10, 'AVAILABLE', JSON_OBJECT('brand', 'Sirona Intego', 'serial', 'SIR-INT-01')),
(9, 2, 4, 'DENTAL_CHAIR', 'G201-01', 'Ghế điều trị 01 (P201)', 'GENERAL', 0, 5, 'AVAILABLE', JSON_OBJECT('brand', 'Osstem K3', 'serial', 'OSM-K3-201')),
(10, 2, 5, 'DENTAL_CHAIR', 'G202-01', 'Ghế Phục Hình 01 (P202)', 'TREATMENT', 0, 5, 'AVAILABLE', JSON_OBJECT('brand', 'Osstem K3', 'serial', 'OSM-K3-202')),
(11, 1, 3, 'EQUIPMENT', 'EQ-NANO-01', 'Cảm biến X-Quang NanoPix 1', 'IMAGING', 1, 5, 'ACTIVE', JSON_OBJECT('brand', 'Eighteeth', 'model', 'NanoPix 1', 'serial', 'NPX-2026-001')),
(12, 1, 2, 'EQUIPMENT', 'EQ-PIEZO-01', 'Máy nhổ răng siêu âm Piezotome', 'SURGERY', 1, 10, 'ACTIVE', JSON_OBJECT('brand', 'Acteon', 'model', 'Piezotome Cube', 'serial', 'PZT-2026-009'));

-- ============================================================================
-- 3. USERS (Đủ 6 vai trò, mật khẩu chung: "12345678")
-- ============================================================================
INSERT INTO `users` (
  `user_id`, `username`, `email`, `phone_number`, `password_hash`, `primary_role`,
  `primary_branch_id`, `access_control_json`, `status`
) VALUES
(1, 'admin', 'admin@cuongvietdental.vn', '0901000001',
 '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'ADMIN', 1,
 JSON_OBJECT('extraRoles', JSON_ARRAY(), 'permissions', JSON_ARRAY('ALL'), 'managedBranchIds', JSON_ARRAY(1, 2)), 'ACTIVE'),

(2, 'bs_khoi', 'bs.khoi@cuongvietdental.vn', '0901000002',
 '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'DOCTOR', 1,
 JSON_OBJECT('managedBranchIds', JSON_ARRAY(1, 2)), 'ACTIVE'),

(3, 'bs_nam', 'bs.nam@cuongvietdental.vn', '0901000003',
 '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'DOCTOR', 1,
 JSON_OBJECT('managedBranchIds', JSON_ARRAY(1, 2)), 'ACTIVE'),

(4, 'bs_hanh', 'bs.hanh@cuongvietdental.vn', '0901000004',
 '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'DOCTOR', 2,
 JSON_OBJECT('managedBranchIds', JSON_ARRAY(1, 2)), 'ACTIVE'),

(5, 'dd_lan', 'dd.lan@cuongvietdental.vn', '0901000005',
 '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'DOCTOR', 1,
 JSON_OBJECT('managedBranchIds', JSON_ARRAY(1)), 'ACTIVE'),

(6, 'letan_phuong', 'letan.phuong@cuongvietdental.vn', '0901000006',
 '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'RECEPTIONIST', 1,
 JSON_OBJECT('managedBranchIds', JSON_ARRAY(1, 2)), 'ACTIVE'),

(7, 'ketoan_linh', 'ketoan.linh@cuongvietdental.vn', '0901000007',
 '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'ACCOUNTANT', 1,
 JSON_OBJECT('managedBranchIds', JSON_ARRAY(1, 2)), 'ACTIVE'),

(8, 'ketoan_thu', 'ketoan.thu@cuongvietdental.vn', '0901000008',
 '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'ACCOUNTANT', 1,
 JSON_OBJECT('managedBranchIds', JSON_ARRAY(1)), 'ACTIVE'),

(9, 'kho_bao', 'kho.bao@cuongvietdental.vn', '0901000009',
 '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'INVENTORY_MANAGER', 1,
 JSON_OBJECT('managedBranchIds', JSON_ARRAY(1, 2)), 'ACTIVE'),

(10, 'bn_khanhvy', 'khanhvy@gmail.com', '0909002001',
 '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'PATIENT', 1,
 JSON_OBJECT('verified', true), 'ACTIVE'),

(11, 'bn_tuankiet', 'tuankiet@gmail.com', '0981110006',
 '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'PATIENT', 1,
 JSON_OBJECT('verified', true), 'ACTIVE');

-- ============================================================================
-- 4. STAFF PROFILES (Đầy đủ phân công chi nhánh + Thuế/BHXH để tính lương chuẩn)
-- ============================================================================
INSERT INTO `staff_profiles` (
  `staff_id`, `user_id`, `primary_branch_id`, `staff_code`, `full_name`, `gender`, `dob`,
  `phone_number`, `email`, `position_title`, `practice_license_no`, `base_salary`,
  `tax_insurance_profile_json`, `employment_profile_json`, `status`
) VALUES
(1, 1, 1, 'GD-001', 'BS. CKII Đặng Quốc Cường', 'MALE', '1980-03-15',
 '0901000001', 'admin@cuongvietdental.vn', 'Giám đốc chuyên môn / Cổ đông sáng lập', 'CCHN-HCM-008811', 40000000.00,
 JSON_OBJECT('taxCode', '8011112221', 'isTaxResident', true, 'contractType', 'FULL_CONTRACT', 'hasPersonalDeduction', true, 'dependentCount', 2, 'allowanceAmount', 3000000, 'insuranceSalary', 30000000, 'insuranceParticipationStatus', 'PARTICIPATING'),
 JSON_OBJECT('specialty', 'Quản trị & Phục hình chuyên sâu', 'bankName', 'Vietcombank', 'bankAccountNumber', '0071009990001', 'hireDate', '2022-01-01',
   'branchAssignments', JSON_ARRAY(
     JSON_OBJECT('assignmentId', 101, 'branchId', 1, 'branchCode', 'CN-Q1', 'branchName', 'Cơ sở Quận 1 – Nguyễn Trãi', 'roleId', 1, 'roleCode', 'ADMIN', 'roleDisplayName', 'Quản trị hệ thống', 'isPrimary', true, 'startDate', '2022-01-01', 'endDate', NULL, 'status', 'ACTIVE'),
     JSON_OBJECT('assignmentId', 102, 'branchId', 2, 'branchCode', 'CN-TD', 'branchName', 'Cơ sở Thủ Đức – Võ Văn Ngân', 'roleId', 1, 'roleCode', 'ADMIN', 'roleDisplayName', 'Quản trị hệ thống', 'isPrimary', false, 'startDate', '2023-01-01', 'endDate', NULL, 'status', 'ACTIVE')
   )), 'ACTIVE'),

(2, 2, 1, 'BS-001', 'BS. CKI Nguyễn Minh Khôi', 'MALE', '1988-08-20',
 '0901000002', 'bs.khoi@cuongvietdental.vn', 'Bác sĩ Chuyên khoa I – Nội nha & Phục hình', 'CCHN-HCM-019882', 28000000.00,
 JSON_OBJECT('taxCode', '8022223332', 'isTaxResident', true, 'contractType', 'FULL_CONTRACT', 'hasPersonalDeduction', true, 'dependentCount', 1, 'allowanceAmount', 2000000, 'insuranceSalary', 22000000, 'insuranceParticipationStatus', 'PARTICIPATING'),
 JSON_OBJECT('specialty', 'Nội nha & Phục hình Răng sứ', 'bankName', 'Vietcombank', 'bankAccountNumber', '0071009990002', 'hireDate', '2023-03-01',
   'branchAssignments', JSON_ARRAY(
     JSON_OBJECT('assignmentId', 201, 'branchId', 1, 'branchCode', 'CN-Q1', 'branchName', 'Cơ sở Quận 1 – Nguyễn Trãi', 'roleId', 2, 'roleCode', 'BAC_SI', 'roleDisplayName', 'Bác sĩ nha khoa', 'isPrimary', true, 'startDate', '2023-03-01', 'endDate', NULL, 'status', 'ACTIVE')
   )), 'ACTIVE'),

(3, 3, 1, 'BS-002', 'BS. CKI Lê Hoàng Nam', 'MALE', '1990-02-14',
 '0901000003', 'bs.nam@cuongvietdental.vn', 'Bác sĩ Tiểu phẫu & Implant / Cổ đông', 'CCHN-HCM-024519', 30000000.00,
 JSON_OBJECT('taxCode', '8033334443', 'isTaxResident', true, 'contractType', 'FULL_CONTRACT', 'hasPersonalDeduction', true, 'dependentCount', 1, 'allowanceAmount', 2000000, 'insuranceSalary', 25000000, 'insuranceParticipationStatus', 'PARTICIPATING'),
 JSON_OBJECT('specialty', 'Tiểu phẫu & Cấy ghép Implant', 'bankName', 'Techcombank', 'bankAccountNumber', '19034455667788', 'hireDate', '2023-01-15',
   'branchAssignments', JSON_ARRAY(
     JSON_OBJECT('assignmentId', 301, 'branchId', 1, 'branchCode', 'CN-Q1', 'branchName', 'Cơ sở Quận 1 – Nguyễn Trãi', 'roleId', 2, 'roleCode', 'BAC_SI', 'roleDisplayName', 'Bác sĩ nha khoa', 'isPrimary', true, 'startDate', '2023-01-15', 'endDate', NULL, 'status', 'ACTIVE'),
     JSON_OBJECT('assignmentId', 302, 'branchId', 2, 'branchCode', 'CN-TD', 'branchName', 'Cơ sở Thủ Đức – Võ Văn Ngân', 'roleId', 2, 'roleCode', 'BAC_SI', 'roleDisplayName', 'Bác sĩ nha khoa', 'isPrimary', false, 'startDate', '2024-01-01', 'endDate', NULL, 'status', 'ACTIVE')
   )), 'ACTIVE'),

(4, 4, 2, 'BS-003', 'BS. Trần Mỹ Hạnh', 'FEMALE', '1992-07-09',
 '0901000004', 'bs.hanh@cuongvietdental.vn', 'Bác sĩ Nha khoa Thẩm mỹ', 'CCHN-HCM-031204', 25000000.00,
 JSON_OBJECT('taxCode', '8044445554', 'isTaxResident', true, 'contractType', 'FULL_CONTRACT', 'hasPersonalDeduction', true, 'dependentCount', 0, 'allowanceAmount', 1500000, 'insuranceSalary', 20000000, 'insuranceParticipationStatus', 'PARTICIPATING'),
 JSON_OBJECT('specialty', 'Thẩm mỹ & Phục hình', 'bankName', 'MB Bank', 'bankAccountNumber', '0901000004888', 'hireDate', '2024-02-01',
   'branchAssignments', JSON_ARRAY(
     JSON_OBJECT('assignmentId', 401, 'branchId', 2, 'branchCode', 'CN-TD', 'branchName', 'Cơ sở Thủ Đức – Võ Văn Ngân', 'roleId', 2, 'roleCode', 'BAC_SI', 'roleDisplayName', 'Bác sĩ nha khoa', 'isPrimary', true, 'startDate', '2024-02-01', 'endDate', NULL, 'status', 'ACTIVE'),
     JSON_OBJECT('assignmentId', 402, 'branchId', 1, 'branchCode', 'CN-Q1', 'branchName', 'Cơ sở Quận 1 – Nguyễn Trãi', 'roleId', 2, 'roleCode', 'BAC_SI', 'roleDisplayName', 'Bác sĩ nha khoa', 'isPrimary', false, 'startDate', '2024-06-01', 'endDate', NULL, 'status', 'ACTIVE')
   )), 'ACTIVE'),

(5, 5, 1, 'DD-001', 'Nguyễn Thị Ngọc Lan', 'FEMALE', '1997-06-18',
 '0901000005', 'dd.lan@cuongvietdental.vn', 'Điều dưỡng nha khoa', 'CCHN-DD-098211', 11000000.00,
 JSON_OBJECT('taxCode', '8055556665', 'isTaxResident', true, 'contractType', 'FULL_CONTRACT', 'hasPersonalDeduction', true, 'dependentCount', 0, 'allowanceAmount', 1000000, 'insuranceSalary', 10000000, 'insuranceParticipationStatus', 'PARTICIPATING'),
 JSON_OBJECT('specialty', 'Phụ tá ghế nha & X-Quang', 'bankName', 'ACB', 'bankAccountNumber', '112233445566', 'hireDate', '2024-05-01',
   'branchAssignments', JSON_ARRAY(
     JSON_OBJECT('assignmentId', 501, 'branchId', 1, 'branchCode', 'CN-Q1', 'branchName', 'Cơ sở Quận 1 – Nguyễn Trãi', 'roleId', 2, 'roleCode', 'BAC_SI', 'roleDisplayName', 'Điều dưỡng nha khoa', 'isPrimary', true, 'startDate', '2024-05-01', 'endDate', NULL, 'status', 'ACTIVE')
   )), 'ACTIVE'),

(6, 6, 1, 'LT-001', 'Lê Phương Thảo', 'FEMALE', '1998-11-05',
 '0901000006', 'letan.phuong@cuongvietdental.vn', 'Lễ tân & CSKH', NULL, 10500000.00,
 JSON_OBJECT('taxCode', '8066667776', 'isTaxResident', true, 'contractType', 'FULL_CONTRACT', 'hasPersonalDeduction', true, 'dependentCount', 0, 'allowanceAmount', 800000, 'insuranceSalary', 9500000, 'insuranceParticipationStatus', 'PARTICIPATING'),
 JSON_OBJECT('bankName', 'Vietcombank', 'bankAccountNumber', '0071009990006', 'hireDate', '2024-04-01',
   'branchAssignments', JSON_ARRAY(
     JSON_OBJECT('assignmentId', 601, 'branchId', 1, 'branchCode', 'CN-Q1', 'branchName', 'Cơ sở Quận 1 – Nguyễn Trãi', 'roleId', 3, 'roleCode', 'LE_TAN', 'roleDisplayName', 'Lễ tân', 'isPrimary', true, 'startDate', '2024-04-01', 'endDate', NULL, 'status', 'ACTIVE')
   )), 'ACTIVE'),

(7, 7, 1, 'KT-001', 'Phạm Khánh Linh', 'FEMALE', '1993-09-22',
 '0901000007', 'ketoan.linh@cuongvietdental.vn', 'Kế toán trưởng', NULL, 16000000.00,
 JSON_OBJECT('taxCode', '8077778887', 'isTaxResident', true, 'contractType', 'FULL_CONTRACT', 'hasPersonalDeduction', true, 'dependentCount', 1, 'allowanceAmount', 1500000, 'insuranceSalary', 14000000, 'insuranceParticipationStatus', 'PARTICIPATING'),
 JSON_OBJECT('bankName', 'Vietcombank', 'bankAccountNumber', '0071009990007', 'hireDate', '2023-02-01',
   'branchAssignments', JSON_ARRAY(
     JSON_OBJECT('assignmentId', 701, 'branchId', 1, 'branchCode', 'CN-Q1', 'branchName', 'Cơ sở Quận 1 – Nguyễn Trãi', 'roleId', 4, 'roleCode', 'KE_TOAN', 'roleDisplayName', 'Thu ngân / Kế toán', 'isPrimary', true, 'startDate', '2023-02-01', 'endDate', NULL, 'status', 'ACTIVE'),
     JSON_OBJECT('assignmentId', 702, 'branchId', 2, 'branchCode', 'CN-TD', 'branchName', 'Cơ sở Thủ Đức – Võ Văn Ngân', 'roleId', 4, 'roleCode', 'KE_TOAN', 'roleDisplayName', 'Thu ngân / Kế toán', 'isPrimary', false, 'startDate', '2023-02-01', 'endDate', NULL, 'status', 'ACTIVE')
   )), 'ACTIVE'),

(8, 8, 1, 'KT-002', 'Ngô Minh Thư', 'FEMALE', '1996-04-12',
 '0901000008', 'ketoan.thu@cuongvietdental.vn', 'Thu ngân chi nhánh Q1', NULL, 12000000.00,
 JSON_OBJECT('taxCode', '8088889998', 'isTaxResident', true, 'contractType', 'FULL_CONTRACT', 'hasPersonalDeduction', true, 'dependentCount', 0, 'allowanceAmount', 1000000, 'insuranceSalary', 10500000, 'insuranceParticipationStatus', 'PARTICIPATING'),
 JSON_OBJECT('bankName', 'MB Bank', 'bankAccountNumber', '0901000008999', 'hireDate', '2024-08-01',
   'branchAssignments', JSON_ARRAY(
     JSON_OBJECT('assignmentId', 801, 'branchId', 1, 'branchCode', 'CN-Q1', 'branchName', 'Cơ sở Quận 1 – Nguyễn Trãi', 'roleId', 4, 'roleCode', 'KE_TOAN', 'roleDisplayName', 'Thu ngân / Kế toán', 'isPrimary', true, 'startDate', '2024-08-01', 'endDate', NULL, 'status', 'ACTIVE')
   )), 'ACTIVE'),

(9, 9, 1, 'KH-001', 'Trần Quốc Bảo', 'MALE', '1989-10-03',
 '0901000009', 'kho.bao@cuongvietdental.vn', 'Quản lý kho & Vật tư', NULL, 15000000.00,
 JSON_OBJECT('taxCode', '8099990009', 'isTaxResident', true, 'contractType', 'FULL_CONTRACT', 'hasPersonalDeduction', true, 'dependentCount', 1, 'allowanceAmount', 1200000, 'insuranceSalary', 13000000, 'insuranceParticipationStatus', 'PARTICIPATING'),
 JSON_OBJECT('bankName', 'Vietcombank', 'bankAccountNumber', '0071009990009', 'hireDate', '2023-05-01',
   'branchAssignments', JSON_ARRAY(
     JSON_OBJECT('assignmentId', 901, 'branchId', 1, 'branchCode', 'CN-Q1', 'branchName', 'Cơ sở Quận 1 – Nguyễn Trãi', 'roleId', 6, 'roleCode', 'QUAN_LY_KHO', 'roleDisplayName', 'Quản lý Kho', 'isPrimary', true, 'startDate', '2023-05-01', 'endDate', NULL, 'status', 'ACTIVE'),
     JSON_OBJECT('assignmentId', 902, 'branchId', 2, 'branchCode', 'CN-TD', 'branchName', 'Cơ sở Thủ Đức – Võ Văn Ngân', 'roleId', 6, 'roleCode', 'QUAN_LY_KHO', 'roleDisplayName', 'Quản lý Kho', 'isPrimary', false, 'startDate', '2023-05-01', 'endDate', NULL, 'status', 'ACTIVE')
   )), 'ACTIVE');

-- ============================================================================
-- 5a. WORK SHIFTS & 5. STAFF SHIFTS (Đảm bảo Bác sĩ CHECKED_IN 24/7 hôm nay + Chấm công tháng hiện tại cho Payroll)
-- ============================================================================
INSERT INTO `work_shifts` (
  `work_shift_id`, `branch_id`, `shift_code`, `shift_name`, `start_time`, `end_time`, `is_active`
) VALUES
(1, 1, 'MORNING',   'Ca Sáng (08:00 - 12:00)',  '08:00:00', '12:00:00', 1),
(2, 1, 'AFTERNOON', 'Ca Chiều (13:30 - 17:30)', '13:30:00', '17:30:00', 1),
(3, 1, 'EVENING',   'Ca Tối (18:00 - 20:30)',   '18:00:00', '20:30:00', 1),
(4, 2, 'MORNING',   'Ca Sáng (08:00 - 12:00)',  '08:00:00', '12:00:00', 1),
(5, 2, 'AFTERNOON', 'Ca Chiều (13:30 - 17:30)', '13:30:00', '17:30:00', 1),
(6, 2, 'EVENING',   'Ca Tối (18:00 - 20:30)',   '18:00:00', '20:30:00', 1);

INSERT INTO `staff_shifts` (
  `shift_id`, `branch_id`, `staff_id`, `work_shift_id`, `room_resource_id`, `chair_resource_id`,
  `shift_date`, `shift_code`, `start_time`, `end_time`, `actual_check_in`, `actual_check_out`,
  `attendance_status`, `status`, `notes`
) VALUES
-- Ca trực hôm nay (CURDATE()) phủ đủ 24h với CHECKED_IN để vào khám / gọi số mượt ở mọi khung giờ
(1,  1, 2, 1, 1, 6, CURDATE(), 'MORNING',   '00:00:00', '12:00:00', CONCAT(CURDATE(), ' 07:50:00'), NULL, 'CHECKED_IN', 'ACTIVE', 'Ca sáng BS Khôi – P101 Ghế 01'),
(2,  1, 2, 2, 1, 6, CURDATE(), 'AFTERNOON', '12:00:00', '18:00:00', CONCAT(CURDATE(), ' 12:00:00'), NULL, 'CHECKED_IN', 'ACTIVE', 'Ca chiều BS Khôi – P101 Ghế 01'),
(3,  1, 2, 3, 1, 6, CURDATE(), 'EVENING',   '18:00:00', '23:59:59', CONCAT(CURDATE(), ' 18:00:00'), NULL, 'CHECKED_IN', 'ACTIVE', 'Ca tối BS Khôi – P101 Ghế 01'),
(4,  1, 3, 1, 2, 8, CURDATE(), 'MORNING',   '00:00:00', '12:00:00', CONCAT(CURDATE(), ' 07:55:00'), NULL, 'CHECKED_IN', 'ACTIVE', 'Ca sáng BS Nam – P102 Ghế Phẫu Thuật'),
(5,  1, 3, 2, 2, 8, CURDATE(), 'AFTERNOON', '12:00:00', '18:00:00', CONCAT(CURDATE(), ' 12:00:00'), NULL, 'CHECKED_IN', 'ACTIVE', 'Ca chiều BS Nam – P102 Ghế Phẫu Thuật'),
(6,  1, 3, 3, 2, 8, CURDATE(), 'EVENING',   '18:00:00', '23:59:59', CONCAT(CURDATE(), ' 18:00:00'), NULL, 'CHECKED_IN', 'ACTIVE', 'Ca tối BS Nam – P102 Ghế Phẫu Thuật'),
(7,  2, 4, 4, 4, 9, CURDATE(), 'MORNING',   '00:00:00', '12:00:00', CONCAT(CURDATE(), ' 07:52:00'), NULL, 'CHECKED_IN', 'ACTIVE', 'Ca sáng BS Hạnh – P201 Thủ Đức'),
(8,  2, 4, 5, 4, 9, CURDATE(), 'AFTERNOON', '12:00:00', '18:00:00', CONCAT(CURDATE(), ' 12:00:00'), NULL, 'CHECKED_IN', 'ACTIVE', 'Ca chiều BS Hạnh – P201 Thủ Đức'),
(9,  2, 4, 6, 4, 9, CURDATE(), 'EVENING',   '18:00:00', '23:59:59', CONCAT(CURDATE(), ' 18:00:00'), NULL, 'CHECKED_IN', 'ACTIVE', 'Ca tối BS Hạnh – P201 Thủ Đức'),
(10, 1, 5, NULL, 1, 6, CURDATE(), 'FULL_DAY', '08:00:00', '17:30:00', CONCAT(CURDATE(), ' 07:45:00'), NULL, 'CHECKED_IN', 'ACTIVE', 'Điều dưỡng Ngọc Lan trực P101'),
(11, 1, 6, NULL, NULL, NULL, CURDATE(), 'FULL_DAY', '08:00:00', '17:30:00', CONCAT(CURDATE(), ' 07:40:00'), NULL, 'CHECKED_IN', 'ACTIVE', 'Lễ tân Phương Thảo trực quầy Q1'),
(12, 1, 7, NULL, NULL, NULL, CURDATE(), 'FULL_DAY', '08:00:00', '17:30:00', CONCAT(CURDATE(), ' 07:50:00'), NULL, 'CHECKED_IN', 'ACTIVE', 'Kế toán trưởng Khánh Linh'),
(13, 1, 8, NULL, NULL, NULL, CURDATE(), 'FULL_DAY', '08:00:00', '17:30:00', CONCAT(CURDATE(), ' 07:55:00'), NULL, 'CHECKED_IN', 'ACTIVE', 'Thu ngân Minh Thư quầy Q1'),

-- Chấm công các ngày đầu tháng hiện tại (ON_TIME) để khi demo Tạo bảng lương tháng này hiện số ngày công đẹp
(21, 1, 2, NULL, 1, 6, DATE_FORMAT(CURDATE(), '%Y-%m-01'), 'FULL_DAY', '08:00:00', '17:30:00', CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-01'), ' 07:55:00'), CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-01'), ' 17:35:00'), 'ON_TIME', 'ACTIVE', 'Chấm công đầu tháng'),
(22, 1, 2, NULL, 1, 6, DATE_FORMAT(CURDATE(), '%Y-%m-02'), 'FULL_DAY', '08:00:00', '17:30:00', CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-02'), ' 07:52:00'), CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-02'), ' 17:40:00'), 'ON_TIME', 'ACTIVE', 'Chấm công ngày 2'),
(23, 1, 2, NULL, 1, 6, DATE_FORMAT(CURDATE(), '%Y-%m-03'), 'FULL_DAY', '08:00:00', '17:30:00', CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-03'), ' 07:58:00'), CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-03'), ' 17:32:00'), 'ON_TIME', 'ACTIVE', 'Chấm công ngày 3'),
(24, 1, 3, NULL, 2, 8, DATE_FORMAT(CURDATE(), '%Y-%m-01'), 'FULL_DAY', '08:00:00', '17:30:00', CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-01'), ' 07:50:00'), CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-01'), ' 17:35:00'), 'ON_TIME', 'ACTIVE', 'Chấm công đầu tháng'),
(25, 1, 3, NULL, 2, 8, DATE_FORMAT(CURDATE(), '%Y-%m-02'), 'FULL_DAY', '08:00:00', '17:30:00', CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-02'), ' 07:54:00'), CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-02'), ' 17:38:00'), 'ON_TIME', 'ACTIVE', 'Chấm công ngày 2'),
(26, 1, 5, NULL, 1, 6, DATE_FORMAT(CURDATE(), '%Y-%m-01'), 'FULL_DAY', '08:00:00', '17:30:00', CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-01'), ' 07:45:00'), CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-01'), ' 17:30:00'), 'ON_TIME', 'ACTIVE', 'Chấm công đầu tháng'),
(27, 1, 5, NULL, 1, 6, DATE_FORMAT(CURDATE(), '%Y-%m-02'), 'FULL_DAY', '08:00:00', '17:30:00', CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-02'), ' 07:48:00'), CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-02'), ' 17:32:00'), 'ON_TIME', 'ACTIVE', 'Chấm công ngày 2'),
(28, 1, 6, NULL, NULL, NULL, DATE_FORMAT(CURDATE(), '%Y-%m-01'), 'FULL_DAY', '08:00:00', '17:30:00', CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-01'), ' 07:42:00'), CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-01'), ' 17:31:00'), 'ON_TIME', 'ACTIVE', 'Chấm công đầu tháng'),
(29, 1, 7, NULL, NULL, NULL, DATE_FORMAT(CURDATE(), '%Y-%m-01'), 'FULL_DAY', '08:00:00', '17:30:00', CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-01'), ' 07:55:00'), CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-01'), ' 17:35:00'), 'ON_TIME', 'ACTIVE', 'Chấm công đầu tháng'),
(30, 1, 8, NULL, NULL, NULL, DATE_FORMAT(CURDATE(), '%Y-%m-01'), 'FULL_DAY', '08:00:00', '17:30:00', CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-01'), ' 07:55:00'), CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-01'), ' 17:35:00'), 'ON_TIME', 'ACTIVE', 'Chấm công đầu tháng'),
(31, 2, 4, NULL, 4, 9, DATE_FORMAT(CURDATE(), '%Y-%m-01'), 'FULL_DAY', '08:00:00', '17:30:00', CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-01'), ' 07:50:00'), CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-01'), ' 17:35:00'), 'ON_TIME', 'ACTIVE', 'Chấm công đầu tháng CN Thủ Đức');

-- ============================================================================
-- 6. LEAVE REQUESTS (Nghỉ phép trong tương lai, KHÔNG trùng hôm nay)
-- ============================================================================
INSERT INTO `leave_requests` (
  `leave_id`, `staff_id`, `branch_id`, `leave_type`, `start_date`, `end_date`,
  `shift_scope`, `reason`, `status`, `approved_by_user_id`, `approved_at`
) VALUES
(1, 3, 1, 'ANNUAL', DATE_ADD(CURDATE(), INTERVAL 10 DAY), DATE_ADD(CURDATE(), INTERVAL 11 DAY),
 'FULL_DAY', 'Tham dự hội nghị Implant Nha khoa toàn quốc', 'APPROVED', 1, NOW());

-- ============================================================================
-- 7. PAYROLLS (Kỳ lương tháng trước đã chi trả đầy đủ; Tháng này để trống sẵn sàng demo Tính lương tự động!)
-- ============================================================================
INSERT INTO `payrolls` (
  `payroll_id`, `period_code`, `branch_id`, `staff_id`, `period_status`, `working_days`,
  `base_salary_snapshot`, `commission_amount`, `gross_income`, `net_salary`,
  `payment_status`, `approved_by_user_id`, `calculation_breakdown_json`, `notes`
) VALUES
(1, DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 1 MONTH), '%Y-%m'), 1, 2, 'CONFIRMED', 26.00,
 28000000.00, 6200000.00, 36200000.00, 29485000.00, 'PAID', 1,
 JSON_OBJECT(
   'periodName', CONCAT('Kỳ lương tháng ', DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 1 MONTH), '%m/%Y')),
   'month', MONTH(DATE_SUB(CURDATE(), INTERVAL 1 MONTH)),
   'year', YEAR(DATE_SUB(CURDATE(), INTERVAL 1 MONTH)),
   'workflowStatus', 'PAID',
   'allowanceAmount', 2000000, 'bonusAmount', 0, 'deductionAmount', 0,
   'advanceAllocatedAmount', 2000000, 'remainingPayable', 27485000, 'nonTaxableIncome', 0,
   'insuranceEmployeeDeduction', 2310000, 'insuranceEmployerAmount', 4730000,
   'insuranceParticipationStatus', 'PARTICIPATING', 'insuranceBaseSalarySnapshot', 22000000,
   'personalDeductionAmount', 11000000, 'dependentDeductionAmount', 4400000,
   'taxableIncome', 36200000, 'assessableIncome', 18490000, 'pitAmount', 2405000,
   'paymentMethod', 'BANK_TRANSFER', 'paymentReference', 'LUONG-BS001-T1',
   'paidAt', CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-05'), 'T10:00:00')
 ),
 'Đã chi trả lương & hoa hồng tháng trước (đã cấn trừ tạm ứng 2.000.000đ)'),

(2, DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 1 MONTH), '%Y-%m'), 1, 3, 'CONFIRMED', 26.00,
 30000000.00, 8500000.00, 40500000.00, 34475000.00, 'PAID', 1,
 JSON_OBJECT(
   'periodName', CONCAT('Kỳ lương tháng ', DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 1 MONTH), '%m/%Y')),
   'month', MONTH(DATE_SUB(CURDATE(), INTERVAL 1 MONTH)),
   'year', YEAR(DATE_SUB(CURDATE(), INTERVAL 1 MONTH)),
   'workflowStatus', 'PAID',
   'allowanceAmount', 2000000, 'bonusAmount', 0, 'deductionAmount', 0,
   'advanceAllocatedAmount', 0, 'remainingPayable', 34475000, 'nonTaxableIncome', 0,
   'insuranceEmployeeDeduction', 2625000, 'insuranceEmployerAmount', 5375000,
   'insuranceParticipationStatus', 'PARTICIPATING', 'insuranceBaseSalarySnapshot', 25000000,
   'personalDeductionAmount', 11000000, 'dependentDeductionAmount', 4400000,
   'taxableIncome', 40500000, 'assessableIncome', 22475000, 'pitAmount', 3400000,
   'paymentMethod', 'BANK_TRANSFER', 'paymentReference', 'LUONG-BS002-T1',
   'paidAt', CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-05'), 'T10:05:00')
 ),
 'Đã chi trả đầy đủ kỳ lương tháng trước'),

(3, DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 1 MONTH), '%Y-%m'), 1, 5, 'CONFIRMED', 26.00,
 11000000.00, 0.00, 12000000.00, 10950000.00, 'PAID', 1,
 JSON_OBJECT(
   'periodName', CONCAT('Kỳ lương tháng ', DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 1 MONTH), '%m/%Y')),
   'month', MONTH(DATE_SUB(CURDATE(), INTERVAL 1 MONTH)),
   'year', YEAR(DATE_SUB(CURDATE(), INTERVAL 1 MONTH)),
   'workflowStatus', 'PAID',
   'allowanceAmount', 1000000, 'bonusAmount', 0, 'deductionAmount', 0,
   'advanceAllocatedAmount', 0, 'remainingPayable', 10950000,
   'insuranceEmployeeDeduction', 1050000, 'insuranceEmployerAmount', 2150000,
   'insuranceParticipationStatus', 'PARTICIPATING', 'insuranceBaseSalarySnapshot', 10000000,
   'personalDeductionAmount', 11000000, 'dependentDeductionAmount', 0,
   'taxableIncome', 12000000, 'assessableIncome', 0, 'pitAmount', 0,
   'paymentMethod', 'BANK_TRANSFER', 'paymentReference', 'LUONG-DD001-T1',
   'paidAt', CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-05'), 'T10:10:00')
 ),
 'Đã chi trả đầy đủ kỳ lương tháng trước'),

(4, DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 1 MONTH), '%Y-%m'), 1, 7, 'CONFIRMED', 26.00,
 16000000.00, 0.00, 17500000.00, 15998500.00, 'PAID', 1,
 JSON_OBJECT(
   'periodName', CONCAT('Kỳ lương tháng ', DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 1 MONTH), '%m/%Y')),
   'month', MONTH(DATE_SUB(CURDATE(), INTERVAL 1 MONTH)),
   'year', YEAR(DATE_SUB(CURDATE(), INTERVAL 1 MONTH)),
   'workflowStatus', 'PAID',
   'allowanceAmount', 1500000, 'bonusAmount', 0, 'deductionAmount', 0,
   'advanceAllocatedAmount', 0, 'remainingPayable', 15998500,
   'insuranceEmployeeDeduction', 1470000, 'insuranceEmployerAmount', 3010000,
   'insuranceParticipationStatus', 'PARTICIPATING', 'insuranceBaseSalarySnapshot', 14000000,
   'personalDeductionAmount', 11000000, 'dependentDeductionAmount', 4400000,
   'taxableIncome', 17500000, 'assessableIncome', 630000, 'pitAmount', 31500,
   'paymentMethod', 'BANK_TRANSFER', 'paymentReference', 'LUONG-KT001-T1',
   'paidAt', CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-05'), 'T10:15:00')
 ),
 'Đã chi trả đầy đủ kỳ lương tháng trước'),

(5, DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 1 MONTH), '%Y-%m'), 2, 4, 'CONFIRMED', 25.00,
 25000000.00, 3800000.00, 30300000.00, 26350000.00, 'PAID', 1,
 JSON_OBJECT(
   'periodName', CONCAT('Kỳ lương tháng ', DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 1 MONTH), '%m/%Y')),
   'month', MONTH(DATE_SUB(CURDATE(), INTERVAL 1 MONTH)),
   'year', YEAR(DATE_SUB(CURDATE(), INTERVAL 1 MONTH)),
   'workflowStatus', 'PAID',
   'allowanceAmount', 1500000, 'bonusAmount', 0, 'deductionAmount', 0,
   'advanceAllocatedAmount', 0, 'remainingPayable', 26350000,
   'insuranceEmployeeDeduction', 2100000, 'insuranceEmployerAmount', 4300000,
   'insuranceParticipationStatus', 'PARTICIPATING', 'insuranceBaseSalarySnapshot', 20000000,
   'personalDeductionAmount', 11000000, 'dependentDeductionAmount', 0,
   'taxableIncome', 30300000, 'assessableIncome', 17200000, 'pitAmount', 1850000,
   'paymentMethod', 'BANK_TRANSFER', 'paymentReference', 'LUONG-BS003-T1',
   'paidAt', CONCAT(DATE_FORMAT(CURDATE(), '%Y-%m-05'), 'T10:20:00')
 ),
 'Đã chi trả đầy đủ kỳ lương tháng trước CN Thủ Đức');

-- ============================================================================
-- 8. SERVICES (6 Nhóm danh mục, 10 Dịch vụ + 2 Combo + 6 Quy trình mẫu + Chính sách Hoa hồng)
-- ============================================================================
INSERT INTO `services` (
  `service_id`, `category_code`, `category_name`, `service_code`, `service_name`,
  `service_type`, `unit`, `base_price`, `requires_tooth`, `is_paraclinical`, `is_bookable_online`,
  `scheduling_config_json`, `commercial_policy_json`, `clinical_specs_json`, `workflow_definition_json`, `is_active`
) VALUES
(1, 'KHAM_TV', 'Khám & Tư vấn', 'DV-KHAM', 'Khám & tư vấn răng hàm mặt tổng quát',
 'CONSULTATION', 'Lần', 100000.00, 0, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 30, 'preparationDurationMinutes', 5, 'procedureDurationMinutes', 20, 'turnoverDurationMinutes', 5, 'requiresChair', true, 'allowSameVisit', true, 'isDefaultConsultation', true),
 JSON_OBJECT('surchargeAmount', 0, 'vatRate', 0, 'commissionPolicies', JSON_ARRAY()),
 JSON_OBJECT('categoryId', 1, 'categoryType', 'CONSULTATION', 'categoryDisplayOrder', 1, 'categoryIsActive', true, 'description', 'Khám lâm sàng toàn diện, lập sơ đồ răng FDI và tư vấn phác đồ điều trị.'),
 JSON_OBJECT(
   'templateId', 1, 'templateCode', 'WF-KHAM-01', 'templateName', 'Quy trình Khám & Tư vấn tổng quát', 'status', 'ACTIVE',
   'description', 'Quy trình chuẩn tiếp nhận, thăm khám và tư vấn kế hoạch điều trị.',
   'createdAt', '2026-01-10T08:00:00',
   'versions', JSON_ARRAY(
     JSON_OBJECT('versionId', 1, 'versionNumber', 1, 'status', 'PUBLISHED', 'flowMode', 'CONTINUOUS', 'publishedAt', '2026-01-10T08:30:00',
       'steps', JSON_ARRAY(
         JSON_OBJECT('stepId', 101, 'stepCode', 'KHAM-B1', 'stepName', 'Khai thác bệnh sử & đo sinh hiệu', 'stepType', 'CLINICAL', 'frameKey', 'CLINICAL_EXAM', 'sequenceOrder', 1, 'estimatedDurationMinutes', 5, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 102, 'stepCode', 'KHAM-B2', 'stepName', 'Khám khoang miệng & cập nhật sơ đồ răng FDI', 'stepType', 'CLINICAL', 'frameKey', 'CLINICAL_EXAM', 'sequenceOrder', 2, 'estimatedDurationMinutes', 15, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 103, 'stepCode', 'KHAM-B3', 'stepName', 'Kết luận chẩn đoán & tư vấn kế hoạch điều trị', 'stepType', 'CLINICAL', 'frameKey', 'CLINICAL_EXAM', 'sequenceOrder', 3, 'estimatedDurationMinutes', 10, 'status', 'ACTIVE')
       )
     )
   )
 ), 1),

(2, 'TONG_QUAT', 'Nha khoa Tổng quát & Nội nha', 'DV-CAOVOI', 'Cạo vôi răng & đánh bóng siêu âm',
 'PROCEDURE', 'Lần', 300000.00, 0, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 35, 'preparationDurationMinutes', 5, 'procedureDurationMinutes', 25, 'turnoverDurationMinutes', 5, 'requiresChair', true, 'allowSameVisit', true),
 JSON_OBJECT('surchargeAmount', 0, 'vatRate', 0, 'commissionPolicies', JSON_ARRAY(
   JSON_OBJECT('policyId', 1, 'policyName', 'Hoa hồng Cạo vôi răng (Bác sĩ chính)', 'roleId', 2, 'staffId', NULL, 'commissionType', 'PERCENTAGE', 'commissionValue', 10.00, 'isActive', true)
 )),
 JSON_OBJECT('categoryId', 2, 'categoryType', 'PROCEDURE', 'categoryDisplayOrder', 2, 'categoryIsActive', true, 'description', 'Làm sạch mảng bám, cao răng 2 hàm bằng sóng siêu âm và đánh bóng men răng.'),
 JSON_OBJECT(
   'templateId', 2, 'templateCode', 'WF-CAOVOI-01', 'templateName', 'Quy trình Cạo vôi & Đánh bóng siêu âm', 'status', 'ACTIVE',
   'description', 'Quy trình vệ sinh răng miệng 3 bước an toàn, không ê buốt.',
   'createdAt', '2026-01-12T08:00:00',
   'versions', JSON_ARRAY(
     JSON_OBJECT('versionId', 2, 'versionNumber', 1, 'status', 'PUBLISHED', 'flowMode', 'CONTINUOUS', 'publishedAt', '2026-01-12T08:30:00',
       'steps', JSON_ARRAY(
         JSON_OBJECT('stepId', 201, 'stepCode', 'CV-B1', 'stepName', 'Sát khuẩn khoang miệng & đánh giá cao răng', 'stepType', 'CLINICAL', 'frameKey', 'PROCEDURE', 'sequenceOrder', 1, 'estimatedDurationMinutes', 5, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 202, 'stepCode', 'CV-B2', 'stepName', 'Lấy cao răng siêu âm 2 hàm trên/dưới', 'stepType', 'TREATMENT', 'frameKey', 'PROCEDURE', 'sequenceOrder', 2, 'estimatedDurationMinutes', 20, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 203, 'stepCode', 'CV-B3', 'stepName', 'Đánh bóng men răng & hướng dẫn vệ sinh', 'stepType', 'TREATMENT', 'frameKey', 'PROCEDURE', 'sequenceOrder', 3, 'estimatedDurationMinutes', 10, 'status', 'ACTIVE')
       )
     )
   )
 ), 1),

(3, 'TONG_QUAT', 'Nha khoa Tổng quát & Nội nha', 'DV-TRAM', 'Trám răng thẩm mỹ Composite quang trùng hợp',
 'PROCEDURE', 'Răng', 450000.00, 1, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 40, 'preparationDurationMinutes', 5, 'procedureDurationMinutes', 30, 'turnoverDurationMinutes', 5, 'requiresChair', true, 'allowSameVisit', true, 'warrantyMonths', 12),
 JSON_OBJECT('surchargeAmount', 0, 'vatRate', 0, 'commissionPolicies', JSON_ARRAY(
   JSON_OBJECT('policyId', 2, 'policyName', 'Hoa hồng Trám răng thẩm mỹ (12%)', 'roleId', 2, 'staffId', NULL, 'commissionType', 'PERCENTAGE', 'commissionValue', 12.00, 'isActive', true)
 )),
 JSON_OBJECT('categoryId', 2, 'categoryType', 'PROCEDURE', 'categoryDisplayOrder', 2, 'categoryIsActive', true, 'description', 'Phục hồi xoang sâu bằng vật liệu Composite thẩm mỹ đồng màu răng thật, bảo hành 12 tháng.'),
 JSON_OBJECT(
   'templateId', 3, 'templateCode', 'WF-TRAM-01', 'templateName', 'Quy trình Trám răng Composite', 'status', 'ACTIVE',
   'createdAt', '2026-01-15T08:00:00',
   'versions', JSON_ARRAY(
     JSON_OBJECT('versionId', 3, 'versionNumber', 1, 'status', 'PUBLISHED', 'flowMode', 'CONTINUOUS', 'publishedAt', '2026-01-15T09:00:00',
       'steps', JSON_ARRAY(
         JSON_OBJECT('stepId', 301, 'stepCode', 'TR-B1', 'stepName', 'Làm sạch mô sâu & tạo hình xoang trám', 'stepType', 'TREATMENT', 'frameKey', 'PROCEDURE', 'sequenceOrder', 1, 'estimatedDurationMinutes', 10, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 302, 'stepCode', 'TR-B2', 'stepName', 'Etching, bôi keo dán & đắp Composite quang trùng hợp', 'stepType', 'TREATMENT', 'frameKey', 'PROCEDURE', 'sequenceOrder', 2, 'estimatedDurationMinutes', 15, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 303, 'stepCode', 'TR-B3', 'stepName', 'Mài chỉnh khớp cắn & đánh bóng miếng trám', 'stepType', 'TREATMENT', 'frameKey', 'PROCEDURE', 'sequenceOrder', 3, 'estimatedDurationMinutes', 10, 'status', 'ACTIVE')
       )
     )
   )
 ), 1),

(4, 'TONG_QUAT', 'Nha khoa Tổng quát & Nội nha', 'DV-NOINHA', 'Điều trị tủy răng hàm lớn (Nội nha máy)',
 'PROCEDURE', 'Răng', 1500000.00, 1, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 60, 'preparationDurationMinutes', 10, 'procedureDurationMinutes', 45, 'turnoverDurationMinutes', 5, 'requiresChair', true, 'allowSameVisit', false, 'warrantyMonths', 24),
 JSON_OBJECT('surchargeAmount', 0, 'vatRate', 0, 'commissionPolicies', JSON_ARRAY(
   JSON_OBJECT('policyId', 3, 'policyName', 'Hoa hồng Nội nha máy (15%)', 'roleId', 2, 'staffId', NULL, 'commissionType', 'PERCENTAGE', 'commissionValue', 15.00, 'isActive', true)
 )),
 JSON_OBJECT('categoryId', 2, 'categoryType', 'PROCEDURE', 'categoryDisplayOrder', 2, 'categoryIsActive', true, 'description', 'Điều trị tủy bằng trâm máy Protaper kết hợp máy định vị chóp, giảm đau tối đa.'),
 JSON_OBJECT(
   'templateId', 4, 'templateCode', 'WF-NOINHA-01', 'templateName', 'Quy trình Điều trị tủy răng (Nội nha)', 'status', 'ACTIVE',
   'description', 'Quy trình nội nha 4 bước có thể tạm dừng giữa các buổi hẹn đặt thuốc.',
   'createdAt', '2026-01-18T08:00:00',
   'versions', JSON_ARRAY(
     JSON_OBJECT('versionId', 4, 'versionNumber', 1, 'status', 'PUBLISHED', 'flowMode', 'INTERRUPTIBLE', 'publishedAt', '2026-01-18T09:00:00',
       'steps', JSON_ARRAY(
         JSON_OBJECT('stepId', 401, 'stepCode', 'NN-B1', 'stepName', 'Chụp phim X-Quang chẩn đoán ống tủy', 'stepType', 'PARACLINICAL', 'frameKey', 'XRAY', 'sequenceOrder', 1, 'estimatedDurationMinutes', 10, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 402, 'stepCode', 'NN-B2', 'stepName', 'Gây tê, mở tủy & đo chiều dài làm việc', 'stepType', 'TREATMENT', 'frameKey', 'ENDODONTICS', 'sequenceOrder', 2, 'estimatedDurationMinutes', 25, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 403, 'stepCode', 'NN-B3', 'stepName', 'Tạo hình ống tủy bằng trâm máy & bơm rửa', 'stepType', 'TREATMENT', 'frameKey', 'ENDODONTICS', 'sequenceOrder', 3, 'estimatedDurationMinutes', 20, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 404, 'stepCode', 'NN-B4', 'stepName', 'Trám bít ống tủy Gutta-percha & chụp phim kiểm tra', 'stepType', 'TREATMENT', 'frameKey', 'ENDODONTICS', 'sequenceOrder', 4, 'estimatedDurationMinutes', 20, 'status', 'ACTIVE')
       )
     )
   )
 ), 1),

(5, 'PHUC_HINH', 'Phục hình Răng sứ & Thẩm mỹ', 'DV-BOCSU', 'Bọc răng sứ toàn sứ Zirconia HT (Đức)',
 'PROCEDURE', 'Răng', 4500000.00, 1, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 80, 'preparationDurationMinutes', 10, 'procedureDurationMinutes', 60, 'turnoverDurationMinutes', 10, 'requiresChair', true, 'allowSameVisit', false, 'warrantyMonths', 60),
 JSON_OBJECT('surchargeAmount', 0, 'vatRate', 0, 'commissionPolicies', JSON_ARRAY(
   JSON_OBJECT('policyId', 4, 'policyName', 'Hoa hồng Phục hình Răng sứ (15%)', 'roleId', 2, 'staffId', NULL, 'commissionType', 'PERCENTAGE', 'commissionValue', 15.00, 'isActive', true)
 )),
 JSON_OBJECT('categoryId', 3, 'categoryType', 'PROCEDURE', 'categoryDisplayOrder', 3, 'categoryIsActive', true, 'technicalRequirements', 'Lấy dấu mẫu hàm gửi Labo Việt Đức chế tác CAD/CAM', 'description', 'Răng toàn sứ Zirconia nhập khẩu Đức, thẩm mỹ tự nhiên, bảo hành chính hãng 5 năm.'),
 JSON_OBJECT(
   'templateId', 5, 'templateCode', 'WF-BOCSU-01', 'templateName', 'Quy trình Bọc răng sứ toàn sứ Zirconia', 'status', 'ACTIVE',
   'description', 'Quy trình phục hình cố định 4 bước phối hợp Labo.',
   'createdAt', '2026-01-20T08:00:00',
   'versions', JSON_ARRAY(
     JSON_OBJECT('versionId', 5, 'versionNumber', 1, 'status', 'PUBLISHED', 'flowMode', 'INTERRUPTIBLE', 'publishedAt', '2026-01-20T09:00:00',
       'steps', JSON_ARRAY(
         JSON_OBJECT('stepId', 501, 'stepCode', 'BS-B1', 'stepName', 'Mài cùi răng & so màu bảng Vita 3D', 'stepType', 'TREATMENT', 'frameKey', 'PROSTHETICS_LABO', 'sequenceOrder', 1, 'estimatedDurationMinutes', 30, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 502, 'stepCode', 'BS-B2', 'stepName', 'Lấy dấu cao su & tạo phiếu gửi Labo chế tác', 'stepType', 'TREATMENT', 'frameKey', 'PROSTHETICS_LABO', 'sequenceOrder', 2, 'estimatedDurationMinutes', 15, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 503, 'stepCode', 'BS-B3', 'stepName', 'Gắn răng tạm bảo vệ cùi răng', 'stepType', 'TREATMENT', 'frameKey', 'PROCEDURE', 'sequenceOrder', 3, 'estimatedDurationMinutes', 15, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 504, 'stepCode', 'BS-B4', 'stepName', 'Thử sứ, chỉnh khớp cắn & gắn cố định hoàn tất', 'stepType', 'FOLLOW_UP', 'frameKey', 'PROSTHETICS_LABO', 'sequenceOrder', 4, 'estimatedDurationMinutes', 25, 'status', 'ACTIVE')
       )
     )
   )
 ), 1),

(6, 'PHUC_HINH', 'Phục hình Răng sứ & Thẩm mỹ', 'DV-TAYTRANG', 'Tẩy trắng răng công nghệ Laser Whitening',
 'PROCEDURE', 'Lần', 2200000.00, 0, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 60, 'preparationDurationMinutes', 10, 'procedureDurationMinutes', 45, 'turnoverDurationMinutes', 5, 'requiresChair', true, 'allowSameVisit', true),
 JSON_OBJECT('surchargeAmount', 0, 'vatRate', 0, 'commissionPolicies', JSON_ARRAY(
   JSON_OBJECT('policyId', 5, 'policyName', 'Hoa hồng Tẩy trắng Laser (12%)', 'roleId', 2, 'staffId', NULL, 'commissionType', 'PERCENTAGE', 'commissionValue', 12.00, 'isActive', true)
 )),
 JSON_OBJECT('categoryId', 3, 'categoryType', 'PROCEDURE', 'categoryDisplayOrder', 3, 'categoryIsActive', true, 'description', 'Nâng tone trắng sáng 3–5 bậc ngay sau 1 buổi chiếu đèn Laser lạnh.'),
 NULL, 1),

(7, 'TIEU_PHAU', 'Tiểu phẫu & Cấy ghép Implant', 'DV-NHORANG', 'Nhổ răng khôn hàm dưới lệch ngầm (Piezotome)',
 'PROCEDURE', 'Răng', 2500000.00, 1, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 70, 'preparationDurationMinutes', 10, 'procedureDurationMinutes', 45, 'turnoverDurationMinutes', 15, 'requiresChair', true, 'allowSameVisit', true),
 JSON_OBJECT('surchargeAmount', 0, 'vatRate', 0, 'commissionPolicies', JSON_ARRAY(
   JSON_OBJECT('policyId', 6, 'policyName', 'Hoa hồng Tiểu phẫu răng khôn (15%)', 'roleId', 2, 'staffId', NULL, 'commissionType', 'PERCENTAGE', 'commissionValue', 15.00, 'isActive', true)
 )),
 JSON_OBJECT('categoryId', 4, 'categoryType', 'PROCEDURE', 'categoryDisplayOrder', 4, 'categoryIsActive', true, 'technicalRequirements', 'Bắt buộc có phim X-Quang cận chóp hoặc Panorama trước tiểu phẫu', 'description', 'Nhổ răng khôn không sang chấn bằng sóng siêu âm Piezotome, giảm sưng đau tối đa.'),
 JSON_OBJECT(
   'templateId', 6, 'templateCode', 'WF-NHORANG-01', 'templateName', 'Quy trình Nhổ răng khôn Piezotome', 'status', 'ACTIVE',
   'createdAt', '2026-01-22T08:00:00',
   'versions', JSON_ARRAY(
     JSON_OBJECT('versionId', 6, 'versionNumber', 1, 'status', 'PUBLISHED', 'flowMode', 'CONTINUOUS', 'publishedAt', '2026-01-22T09:00:00',
       'steps', JSON_ARRAY(
         JSON_OBJECT('stepId', 601, 'stepCode', 'NR-B1', 'stepName', 'Đọc phim X-Quang & đánh giá liên quan thần kinh', 'stepType', 'PARACLINICAL', 'frameKey', 'XRAY', 'sequenceOrder', 1, 'estimatedDurationMinutes', 10, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 602, 'stepCode', 'NR-B2', 'stepName', 'Gây tê vùng & tách nướu bằng Piezotome', 'stepType', 'TREATMENT', 'frameKey', 'PROCEDURE', 'sequenceOrder', 2, 'estimatedDurationMinutes', 30, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 603, 'stepCode', 'NR-B3', 'stepName', 'Khâu đóng vết thương, cầm máu & kê đơn thuốc', 'stepType', 'TREATMENT', 'frameKey', 'PROCEDURE', 'sequenceOrder', 3, 'estimatedDurationMinutes', 15, 'status', 'ACTIVE')
       )
     )
   )
 ), 1),

(8, 'TIEU_PHAU', 'Tiểu phẫu & Cấy ghép Implant', 'DV-IMPLANT', 'Cấy ghép trụ Implant Osstem Hàn Quốc',
 'PROCEDURE', 'Trụ', 14000000.00, 1, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 90, 'preparationDurationMinutes', 15, 'procedureDurationMinutes', 60, 'turnoverDurationMinutes', 15, 'requiresChair', true, 'allowSameVisit', false, 'warrantyMonths', 120),
 JSON_OBJECT('surchargeAmount', 0, 'vatRate', 0, 'commissionPolicies', JSON_ARRAY(
   JSON_OBJECT('policyId', 7, 'policyName', 'Hoa hồng Cấy ghép Implant (Cố định 1.5tr/trụ)', 'roleId', 2, 'staffId', 3, 'commissionType', 'FIXED_AMOUNT', 'commissionValue', 1500000.00, 'isActive', true)
 )),
 JSON_OBJECT('categoryId', 4, 'categoryType', 'PROCEDURE', 'categoryDisplayOrder', 4, 'categoryIsActive', true, 'technicalRequirements', 'Thực hiện tại phòng tiểu phẫu vô trùng P102', 'description', 'Trụ Implant Osstem chính hãng Hàn Quốc kèm khớp nối Abutment, bảo hành 10 năm.'),
 NULL, 1),

(9, 'CDHA_XRAY', 'Cận lâm sàng – Chẩn đoán hình ảnh', 'DV-XQUANG-CC', 'Chụp phim X-Quang cận chóp (NanoPix)',
 'XRAY', 'Phim', 150000.00, 1, 1, 0,
 JSON_OBJECT('estimatedDurationMinutes', 15, 'preparationDurationMinutes', 2, 'procedureDurationMinutes', 8, 'turnoverDurationMinutes', 5, 'requiresChair', false, 'allowSameVisit', true),
 JSON_OBJECT('surchargeAmount', 0, 'vatRate', 0, 'commissionPolicies', JSON_ARRAY(
   JSON_OBJECT('policyId', 8, 'policyName', 'Hoa hồng Đọc phim X-Quang cận chóp (5%)', 'roleId', 2, 'staffId', NULL, 'commissionType', 'PERCENTAGE', 'commissionValue', 5.00, 'isActive', true)
 )),
 JSON_OBJECT(
   'categoryId', 5, 'categoryType', 'XRAY', 'categoryDisplayOrder', 5, 'categoryIsActive', true,
   'technicalRequirements', 'Cảm biến kỹ thuật số NanoPix 1 – tự động đồng bộ ảnh về hồ sơ lượt khám',
   'description', 'Chụp phim cận chóp độ phân giải cao hỗ trợ chẩn đoán nội nha và tiểu phẫu.',
   'resultTemplateJson', '{"parameters":[{"key":"rootStatus","label":"Tình trạng chân răng","type":"TEXT","required":true},{"key":"apicalLesion","label":"Tổn thương vùng chóp","type":"TEXT","required":true},{"key":"boneLoss","label":"Tiêu xương ổ răng","type":"TEXT","required":false}]}'
 ),
 NULL, 1),

(10, 'CDHA_XRAY', 'Cận lâm sàng – Chẩn đoán hình ảnh', 'DV-XQUANG-PANO', 'Chụp phim toàn cảnh Panorama 2D',
 'XRAY', 'Phim', 350000.00, 0, 1, 1,
 JSON_OBJECT('estimatedDurationMinutes', 20, 'preparationDurationMinutes', 5, 'procedureDurationMinutes', 10, 'turnoverDurationMinutes', 5, 'requiresChair', false, 'allowSameVisit', true),
 JSON_OBJECT('surchargeAmount', 0, 'vatRate', 0, 'commissionPolicies', JSON_ARRAY()),
 JSON_OBJECT(
   'categoryId', 5, 'categoryType', 'XRAY', 'categoryDisplayOrder', 5, 'categoryIsActive', true,
   'technicalRequirements', 'Khảo sát tổng thể 2 cung hàm và khớp thái dương hàm',
   'description', 'Chụp phim toàn cảnh 2 hàm phục vụ nhổ răng khôn, chỉnh nha và cấy ghép Implant.',
   'resultTemplateJson', '{"parameters":[{"key":"wisdomTeeth","label":"Vị trí răng khôn","type":"TEXT","required":true},{"key":"sinusRelation","label":"Liên quan xoang hàm","type":"TEXT","required":false}]}'
 ),
 NULL, 1),

(11, 'COMBO_GOI', 'Gói chăm sóc & Combo ưu đãi', 'COMBO-CHAMSOC', 'Gói Chăm sóc Nụ cười Toàn diện (Khám + Cạo vôi + X-Quang)',
 'COMBO', 'Gói', 450000.00, 0, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 60, 'preparationDurationMinutes', 5, 'procedureDurationMinutes', 50, 'turnoverDurationMinutes', 5, 'requiresChair', true, 'allowSameVisit', true),
 JSON_OBJECT('surchargeAmount', 0, 'vatRate', 0,
   'comboItems', JSON_ARRAY(
     JSON_OBJECT('comboItemId', 1, 'serviceId', 1, 'serviceCode', 'DV-KHAM', 'serviceName', 'Khám & tư vấn răng hàm mặt tổng quát', 'sequenceOrder', 1, 'defaultQuantity', 1, 'notes', 'Khám tổng quát đầu buổi'),
     JSON_OBJECT('comboItemId', 2, 'serviceId', 9, 'serviceCode', 'DV-XQUANG-CC', 'serviceName', 'Chụp phim X-Quang cận chóp (NanoPix)', 'sequenceOrder', 2, 'defaultQuantity', 1, 'notes', 'Kiểm tra răng nghi sâu'),
     JSON_OBJECT('comboItemId', 3, 'serviceId', 2, 'serviceCode', 'DV-CAOVOI', 'serviceName', 'Cạo vôi răng & đánh bóng siêu âm', 'sequenceOrder', 3, 'defaultQuantity', 1, 'notes', 'Làm sạch 2 hàm')
   )
 ),
 JSON_OBJECT('categoryId', 6, 'categoryType', 'COMBO', 'categoryDisplayOrder', 6, 'categoryIsActive', true, 'description', 'Tiết kiệm 100.000đ so với thực hiện lẻ từng dịch vụ.'),
 NULL, 1),

(12, 'COMBO_GOI', 'Gói chăm sóc & Combo ưu đãi', 'COMBO-PHUCHINH', 'Gói Phục hồi Răng sâu (X-Quang + Nội nha + Bọc sứ Zirconia)',
 'COMBO', 'Gói', 5800000.00, 1, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 120, 'preparationDurationMinutes', 10, 'procedureDurationMinutes', 100, 'turnoverDurationMinutes', 10, 'requiresChair', true, 'allowSameVisit', false),
 JSON_OBJECT('surchargeAmount', 0, 'vatRate', 0,
   'comboItems', JSON_ARRAY(
     JSON_OBJECT('comboItemId', 4, 'serviceId', 9, 'serviceCode', 'DV-XQUANG-CC', 'serviceName', 'Chụp phim X-Quang cận chóp (NanoPix)', 'sequenceOrder', 1, 'defaultQuantity', 1, 'notes', 'Đánh giá chóp răng'),
     JSON_OBJECT('comboItemId', 5, 'serviceId', 4, 'serviceCode', 'DV-NOINHA', 'serviceName', 'Điều trị tủy răng hàm lớn (Nội nha máy)', 'sequenceOrder', 2, 'defaultQuantity', 1, 'notes', 'Điều trị tủy triệt để'),
     JSON_OBJECT('comboItemId', 6, 'serviceId', 5, 'serviceCode', 'DV-BOCSU', 'serviceName', 'Bọc răng sứ toàn sứ Zirconia HT (Đức)', 'sequenceOrder', 3, 'defaultQuantity', 1, 'notes', 'Phục hình sứ bảo vệ răng')
   )
 ),
 JSON_OBJECT('categoryId', 6, 'categoryType', 'COMBO', 'categoryDisplayOrder', 6, 'categoryIsActive', true, 'description', 'Trọn gói điều trị tủy và bọc sứ Zirconia cao cấp, tiết kiệm 350.000đ.'),
 NULL, 1),

(13, 'XET_NGHIEM', 'Cận lâm sàng – Xét nghiệm', 'CLS-XN-MAU', 'Xét nghiệm máu đông (PT/APTT/INR)',
 'LAB', 'Lần', 200000.00, 0, 1, 0,
 JSON_OBJECT('estimatedDurationMinutes', 20, 'preparationDurationMinutes', 5, 'procedureDurationMinutes', 10, 'turnoverDurationMinutes', 5, 'requiresChair', false, 'allowSameVisit', true),
 JSON_OBJECT('surchargeAmount', 0, 'vatRate', 0, 'commissionPolicies', JSON_ARRAY()),
 JSON_OBJECT(
   'categoryId', 7, 'categoryType', 'LAB', 'categoryDisplayOrder', 7, 'categoryIsActive', true,
   'technicalRequirements', 'Lấy mẫu máu xét nghiệm đông máu cơ bản trước tiểu phẫu / cấy ghép Implant',
   'description', 'Đánh giá thời gian đông máu PT, APTT, chỉ số INR đảm bảo an toàn trước nhổ răng khôn và phẫu thuật.',
   'resultTemplateJson', '{"parameters":[{"key":"pt","label":"Thời gian Prothrombin (PT)","type":"NUMBER","required":true,"unit":"giây","referenceRange":"11 - 13.5"},{"key":"aptt","label":"Thời gian APTT","type":"NUMBER","required":true,"unit":"giây","referenceRange":"25 - 35"},{"key":"inr","label":"Chỉ số INR","type":"NUMBER","required":true,"unit":"","referenceRange":"0.8 - 1.2"}]}'
 ),
 NULL, 1);

-- ============================================================================
-- 9. PROMOTIONS & MEMBERSHIP TIERS (4 Hạng thành viên + 4 Khuyến mãi)
-- ============================================================================
INSERT INTO `promotions` (
  `promotion_id`, `promo_code`, `promo_name`, `record_kind`, `discount_type`, `discount_value`,
  `min_accumulated_spend`, `point_earn_multiplier`, `start_date`, `end_date`, `used_count`,
  `conditions_json`, `is_active`
) VALUES
-- 4 Hạng thành viên (duy nhất 1 hạng ACTIVE ngưỡng 0)
(1, 'TIER-STANDARD', 'Thành viên Chuẩn', 'MEMBERSHIP_TIER', 'PERCENT', 0.00,
 0.00, 1.00, NULL, NULL, 0,
 JSON_OBJECT('spendPerPoint', 10000, 'pointValue', 10, 'displayOrder', 1, 'description', 'Hạng mặc định khi khách hàng đăng ký hồ sơ tại phòng khám.'), 1),

(2, 'TIER-SILVER', 'Thành viên Bạc', 'MEMBERSHIP_TIER', 'PERCENT', 5.00,
 5000000.00, 1.20, NULL, NULL, 0,
 JSON_OBJECT('spendPerPoint', 10000, 'pointValue', 10, 'displayOrder', 2, 'description', 'Giảm 5% hóa đơn dịch vụ và nhân 1.2x điểm tích lũy.'), 1),

(3, 'TIER-GOLD', 'Thành viên Vàng', 'MEMBERSHIP_TIER', 'PERCENT', 10.00,
 20000000.00, 1.50, NULL, NULL, 0,
 JSON_OBJECT('spendPerPoint', 10000, 'pointValue', 10, 'displayOrder', 3, 'description', 'Giảm 10% hóa đơn dịch vụ, ưu tiên đặt lịch và nhân 1.5x điểm tích lũy.'), 1),

(4, 'TIER-DIAMOND', 'Thành viên Kim Cương', 'MEMBERSHIP_TIER', 'PERCENT', 15.00,
 50000000.00, 2.00, NULL, NULL, 0,
 JSON_OBJECT('spendPerPoint', 10000, 'pointValue', 10, 'displayOrder', 4, 'description', 'Đặc quyền VIP giảm 15%, nhân đôi điểm thưởng và chăm sóc riêng 1-1.'), 1),

-- 4 Chương trình khuyến mãi
(5, 'KM-NUCUOI-10', 'Ưu đãi Chăm sóc Nụ cười 10%', 'PROMOTION', 'PERCENT', 10.00,
 0.00, 1.00, DATE_SUB(CURDATE(), INTERVAL 30 DAY), DATE_ADD(CURDATE(), INTERVAL 60 DAY), 3,
 JSON_OBJECT('description', 'Giảm 10% tối đa 1.000.000đ cho hóa đơn từ 500.000đ trên toàn hệ thống.', 'maxDiscountAmount', 1000000, 'minBillAmount', 500000, 'usageLimit', 200), 1),

(6, 'KM-BOCSU-500K', 'Trợ giá Bọc răng sứ Zirconia 500K', 'PROMOTION', 'FIXED', 500000.00,
 0.00, 1.00, DATE_SUB(CURDATE(), INTERVAL 15 DAY), DATE_ADD(CURDATE(), INTERVAL 45 DAY), 1,
 JSON_OBJECT('description', 'Giảm trực tiếp 500.000đ khi thực hiện Bọc răng sứ Zirconia tại Cơ sở Quận 1.', 'branchId', 1, 'branchName', 'Cơ sở Quận 1 – Nguyễn Trãi', 'minBillAmount', 3000000, 'usageLimit', 50, 'applicableServiceId', 5, 'applicableServiceName', 'Bọc răng sứ toàn sứ Zirconia HT (Đức)'), 1),

(7, 'KM-VIP-GOLD', 'Tri ân Thành viên Vàng & Kim Cương 15%', 'PROMOTION', 'PERCENT', 15.00,
 0.00, 1.00, DATE_SUB(CURDATE(), INTERVAL 10 DAY), DATE_ADD(CURDATE(), INTERVAL 90 DAY), 0,
 JSON_OBJECT('description', 'Ưu đãi riêng dành cho khách hàng từ hạng Thành viên Vàng trở lên.', 'maxDiscountAmount', 2000000, 'minBillAmount', 1000000, 'usageLimit', 100, 'applicableTierId', 3, 'applicableTierCode', 'TIER-GOLD', 'applicableTierName', 'Thành viên Vàng', 'applicableTierMinSpent', 20000000), 1),

(8, 'KM-HE-2026', 'Chương trình Chào Hè 2026 (Đã kết thúc)', 'PROMOTION', 'PERCENT', 8.00,
 0.00, 1.00, DATE_SUB(CURDATE(), INTERVAL 120 DAY), DATE_SUB(CURDATE(), INTERVAL 60 DAY), 14,
 JSON_OBJECT('description', 'Chương trình khuyến mãi mùa hè đã hết hạn áp dụng.', 'maxDiscountAmount', 500000, 'minBillAmount', 300000, 'usageLimit', 50), 0);

-- ============================================================================
-- 10. PATIENTS (8 Bệnh nhân tên tiếng Việt đẹp, phủ đủ 4 hạng & mọi kịch bản demo)
-- ============================================================================
INSERT INTO `patients` (
  `patient_id`, `owner_user_id`, `preferred_branch_id`, `membership_tier_id`, `patient_code`,
  `full_name`, `dob`, `gender`, `phone_number`, `id_card_number`,
  `medical_history_json`, `contact_guardian_json`, `odontogram_state_json`,
  `loyalty_points_balance`, `total_accumulated_spend`, `deposit_balance`, `status`
) VALUES
(1, 10, 1, 2, 'BN-2026-0001', 'Đỗ Khánh Vy', '1996-05-14', 'FEMALE', '0909002001', '079196001234',
 JSON_OBJECT('hasAllergies', false, 'allergyDetails', '', 'hasCardiovascularDisease', false, 'hasUnderlyingDisease', false, 'medicalHistoryCompleted', true),
 JSON_OBJECT('address', '42 Lê Lai, Phường Bến Thành, Quận 1, TP.HCM', 'customerSource', 'WEB_PORTAL', 'isDefault', true),
 JSON_OBJECT('nextSequenceId', 2, 'entries', JSON_ARRAY(
   JSON_OBJECT('odontogramId', 1, 'visitId', 1, 'visitCode', 'V-DEMO-001', 'chartDate', CURDATE(), 'chartType', 'ADULT', 'note', 'Răng 48 mọc lệch 45 độ đã nhổ; Răng 16 sâu mặt nhai chỉ định bọc sứ', 'payloadJson', '{"48":{"status":"EXTRACTED","note":"Đã nhổ Piezotome"},"16":{"status":"CARIES","note":"Sâu mặt nhai, dự kiến bọc sứ"}}', 'statusCount', 2, 'planCount', 2, 'affectedTeethCount', 2, 'isDeleted', false)
 )),
 680, 8200000.00, 1500000.00, 'ACTIVE'),

(2, 11, 1, 3, 'BN-2026-0002', 'Trương Tuấn Kiệt', '1991-10-08', 'MALE', '0981110006', '079091004567',
 JSON_OBJECT('hasAllergies', true, 'allergyDetails', 'Dị ứng Penicillin – lưu ý kê nhóm Macrolid/Cephalosporin', 'hasCardiovascularDisease', false, 'hasUnderlyingDisease', false, 'medicalHistoryCompleted', true),
 JSON_OBJECT('address', '89 Nguyễn Đình Chiểu, Quận 3, TP.HCM', 'customerSource', 'RECEPTION', 'isDefault', true),
 JSON_OBJECT('nextSequenceId', 2, 'entries', JSON_ARRAY(
   JSON_OBJECT('odontogramId', 2, 'visitId', 2, 'visitCode', 'V-DEMO-002', 'chartDate', CURDATE(), 'chartType', 'ADULT', 'note', 'Răng 36 viêm tủy cấp đang điều trị nội nha; Răng 16 sâu ngà', 'payloadJson', '{"36":{"status":"PULPITIS","note":"Viêm tủy cấp đang mở tủy"},"16":{"status":"CARIES","note":"Sâu ngà răng mặt gần"}}', 'statusCount', 2, 'planCount', 2, 'affectedTeethCount', 2, 'isDeleted', false)
 )),
 1450, 24500000.00, 3000000.00, 'ACTIVE'),

(3, NULL, 1, 1, 'BN-2026-0003', 'Nguyễn Thảo Nhi', '1999-03-22', 'FEMALE', '0912345603', '079199003344',
 JSON_OBJECT('hasAllergies', false, 'hasCardiovascularDisease', false, 'hasUnderlyingDisease', false, 'medicalHistoryCompleted', true),
 JSON_OBJECT('address', '156 Cách Mạng Tháng 8, Quận 3, TP.HCM', 'customerSource', 'ONLINE', 'isDefault', true),
 JSON_OBJECT('nextSequenceId', 1, 'entries', JSON_ARRAY()),
 250, 1800000.00, 0.00, 'ACTIVE'),

(4, NULL, 1, 4, 'BN-2026-0004', 'Lê Minh Quân', '1985-12-01', 'MALE', '0908889904', '079085007788',
 JSON_OBJECT('hasAllergies', false, 'hasCardiovascularDisease', false, 'hasUnderlyingDisease', false, 'medicalHistoryCompleted', true),
 JSON_OBJECT('address', '22 Thảo Điền, TP. Thủ Đức, TP.HCM', 'customerSource', 'REFERRAL', 'isDefault', true),
 JSON_OBJECT('nextSequenceId', 2, 'entries', JSON_ARRAY(
   JSON_OBJECT('odontogramId', 3, 'visitId', 4, 'visitCode', 'V-DEMO-004', 'chartDate', CURDATE(), 'chartType', 'ADULT', 'note', 'Răng cửa 11 bọc sứ Zirconia thẩm mỹ hoàn tất', 'payloadJson', '{"11":{"status":"CROWN","note":"Đã bọc sứ Zirconia HT màu A1"}}', 'statusCount', 1, 'planCount', 1, 'affectedTeethCount', 1, 'isDeleted', false)
 )),
 3200, 56000000.00, 5000000.00, 'ACTIVE'),

(5, NULL, 1, 2, 'BN-2026-0005', 'Phạm Hoàng Anh', '1994-07-19', 'MALE', '0933445505', '079094005566',
 JSON_OBJECT('hasAllergies', false, 'hasCardiovascularDisease', false, 'hasUnderlyingDisease', false, 'medicalHistoryCompleted', true),
 JSON_OBJECT('address', '78 Pasteur, Quận 1, TP.HCM', 'customerSource', 'RECEPTION', 'isDefault', true),
 JSON_OBJECT('nextSequenceId', 1, 'entries', JSON_ARRAY()),
 420, 6400000.00, 0.00, 'ACTIVE'),

(6, NULL, 1, 2, 'BN-2026-0006', 'Trần Ngọc Bích', '1990-11-28', 'FEMALE', '0977665506', '079190006677',
 JSON_OBJECT('hasAllergies', false, 'hasCardiovascularDisease', false, 'hasUnderlyingDisease', false, 'medicalHistoryCompleted', true),
 JSON_OBJECT('address', '310 Hai Bà Trưng, Quận 1, TP.HCM', 'customerSource', 'FACEBOOK', 'isDefault', true),
 JSON_OBJECT('nextSequenceId', 1, 'entries', JSON_ARRAY()),
 510, 9800000.00, 2000000.00, 'ACTIVE'),

(7, NULL, 1, 3, 'BN-2026-0007', 'Vũ Đức Thịnh', '1987-04-05', 'MALE', '0966554407', '079087008899',
 JSON_OBJECT('hasAllergies', false, 'hasCardiovascularDisease', false, 'hasUnderlyingDisease', false, 'medicalHistoryCompleted', true),
 JSON_OBJECT('address', '15 Điện Biên Phủ, Bình Thạnh, TP.HCM', 'customerSource', 'RECEPTION', 'isDefault', true),
 JSON_OBJECT('nextSequenceId', 1, 'entries', JSON_ARRAY()),
 900, 21000000.00, 0.00, 'ACTIVE'),

(8, NULL, 2, 1, 'BN-2026-0008', 'Hoàng Gia Huy', '1995-09-12', 'MALE', '0944332208', '079095009900',
 JSON_OBJECT('hasAllergies', false, 'hasCardiovascularDisease', false, 'hasUnderlyingDisease', false, 'medicalHistoryCompleted', true),
 JSON_OBJECT('address', '112 Võ Văn Ngân, TP. Thủ Đức, TP.HCM', 'customerSource', 'ONLINE', 'isDefault', true),
 JSON_OBJECT('nextSequenceId', 1, 'entries', JSON_ARRAY()),
 180, 3200000.00, 1000000.00, 'ACTIVE');

-- ============================================================================
-- 11. APPOINTMENTS
-- ============================================================================
INSERT INTO `appointments` (
  `appointment_id`, `appointment_code`, `booking_group_code`, `patient_id`, `branch_id`,
  `doctor_id`, `service_id`, `room_resource_id`, `chair_resource_id`,
  `appointment_date`, `expected_time`, `expected_end_time`, `source`, `status`,
  `scheduling_snapshot_json`, `initial_symptoms`
) VALUES
(1, 'BK-DEMO-001', NULL, 1, 1, 3, 7, 2, 8, CURDATE(), '08:30:00', '09:30:00', 'ONLINE', 'COMPLETED',
 JSON_OBJECT('session', 'MORNING', 'durationMinutes', 70), 'Đau âm ỉ góc hàm dưới phải, sưng lợi trùm răng 48'),
(2, 'BK-DEMO-002', NULL, 2, 1, 2, 4, 1, 6, CURDATE(), '09:30:00', '10:30:00', 'RECEPTIONIST', 'CHECKED_IN',
 JSON_OBJECT('session', 'MORNING', 'durationMinutes', 60, 'isDoctorRequested', true), 'Ê buốt kéo dài răng hàm dưới trái 36, đau nhiều về đêm'),
(3, 'BK-DEMO-003', NULL, 3, 1, 2, 1, 1, 6, CURDATE(), '10:30:00', '11:00:00', 'ONLINE', 'CHECKED_IN',
 JSON_OBJECT('session', 'MORNING', 'durationMinutes', 30), 'Khám tổng quát, cạo vôi răng và kiểm tra răng cửa bị mẻ nhẹ'),
(4, 'BK-DEMO-004', NULL, 4, 1, 2, 5, 1, 7, CURDATE(), '13:30:00', '14:50:00', 'RECEPTIONIST', 'CHECKED_IN',
 JSON_OBJECT('session', 'AFTERNOON', 'durationMinutes', 80), 'Gắn hoàn tất răng sứ Zirconia răng cửa 11'),
(5, 'BK-DEMO-005', NULL, 5, 1, 3, 3, 2, 8, CURDATE(), '14:30:00', '15:20:00', 'RECEPTIONIST', 'CHECKED_IN',
 JSON_OBJECT('session', 'AFTERNOON', 'durationMinutes', 40), 'Cạo vôi răng định kỳ và trám lỗ sâu răng 26'),
(6, 'BK-DEMO-006', NULL, 1, 1, 3, 1, 2, 8, DATE_ADD(CURDATE(), INTERVAL 7 DAY), '09:00:00', '09:30:00', 'RECEPTIONIST', 'CONFIRMED',
 JSON_OBJECT('session', 'MORNING', 'durationMinutes', 30), 'Tái khám cắt chỉ sau nhổ răng khôn 48');

-- ============================================================================
-- 12. CRM TASKS
-- ============================================================================
INSERT INTO `crm_tasks` (
  `task_id`, `task_code`, `task_type`, `branch_id`, `patient_id`, `appointment_id`,
  `assigned_staff_id`, `priority`, `due_at`, `status`, `task_payload_json`, `interactions_log_json`, `outcome_notes`
) VALUES
(1, 'CRM-DEMO-001', 'RECALL_REMINDER', 1, 1, 6, 6, 'HIGH', DATE_ADD(NOW(), INTERVAL 6 DAY), 'OPEN',
 JSON_OBJECT('channel', 'PHONE', 'patientPhone', '0909002001'),
 JSON_ARRAY(JSON_OBJECT('at', NOW(), 'by', 'Lê Phương Thảo', 'note', 'Đã đặt lịch nhắc cắt chỉ trước 24h')),
 'Nhắc chị Khánh Vy tái khám cắt chỉ răng 48'),
(2, 'CRM-DEMO-002', 'POST_VISIT_CARE', 1, 4, 4, 6, 'NORMAL', DATE_ADD(NOW(), INTERVAL 2 DAY), 'OPEN',
 JSON_OBJECT('channel', 'ZALO', 'patientPhone', '0908889904'),
 JSON_ARRAY(),
 'Hỏi thăm cảm giác ăn nhai sau gắn sứ Zirconia răng 11');

-- ============================================================================
-- 13. SUPPLIERS, INVENTORY ITEMS, BATCHES & STOCK MOVEMENTS (Tạo công nợ NCC thật cho /finance/supplier-payments)
-- ============================================================================
INSERT INTO `suppliers` (
  `supplier_id`, `supplier_code`, `supplier_name`, `supplier_type`, `contact_person`,
  `phone`, `phone_number`, `email`, `address`, `tax_code`, `bank_info_json`, `debt_balance`, `is_active`
) VALUES
(1, 'NCC-DUOC-01', 'Công ty CP Dược phẩm Minh Khang', 'PHARMACY', 'Nguyễn Văn Hải',
 '0903456789', '0903456789', 'sales@minhkhangpharma.vn', '15 Cộng Hòa, Tân Bình, TP.HCM', '0311223344',
 JSON_OBJECT('bankName', 'ACB', 'accountNo', '889900112233'), 2600000.00, 1),

(2, 'NCC-VT-01', 'Công ty Vật tư Nha khoa An Phát', 'MATERIAL', 'Lê Thị Thanh Mai',
 '0907112233', '0907112233', 'kinhdoanh@anphatdental.vn', '88 Lý Thường Kiệt, Quận 10, TP.HCM', '0314455667',
 JSON_OBJECT('bankName', 'Vietcombank', 'accountNo', '0071005544332'), 5000000.00, 1),

(3, 'NCC-LABO-01', 'Labo Phục Hình Răng Sứ Việt Đức', 'LABO', 'Trần Minh Tâm',
 '0908777666', '0908777666', 'order@labovietduc.vn', '210 Sư Vạn Hạnh, Quận 10, TP.HCM', '0315566778',
 JSON_OBJECT('bankName', 'Techcombank', 'accountNo', '19035566778899'), 2400000.00, 1);

INSERT INTO `inventory_items` (
  `item_id`, `item_code`, `item_name`, `item_type`, `category_name`, `base_unit`,
  `cost_price`, `selling_price`, `min_stock_threshold`, `is_prescription_drug`, `pharma_specs_json`, `is_active`
) VALUES
(1, 'TH-AUG-625', 'Augmentin 625mg (Amoxicillin + Clavulanic)', 'MEDICATION', 'Kháng sinh nha khoa', 'Viên',
 12000.00, 18000.00, 50.00, 1,
 JSON_OBJECT('activeIngredient', 'Amoxicillin 500mg + Acid Clavulanic 125mg', 'route', 'Uống sau ăn', 'usageInstruction', 'Ngày 2 lần, mỗi lần 1 viên'), 1),

(2, 'TH-EFF-500', 'Efferalgan 500mg (Paracetamol sủi)', 'MEDICATION', 'Giảm đau – Hạ sốt', 'Viên',
 3500.00, 6000.00, 100.00, 0,
 JSON_OBJECT('activeIngredient', 'Paracetamol 500mg', 'route', 'Hòa tan uống', 'usageInstruction', 'Uống 1 viên khi đau, cách nhau 6 giờ'), 1),

(3, 'TH-AZI-250', 'Azithromycin 250mg (Thay thế khi dị ứng Penicillin)', 'MEDICATION', 'Kháng sinh nha khoa', 'Viên',
 9000.00, 15000.00, 40.00, 1,
 JSON_OBJECT('activeIngredient', 'Azithromycin 250mg', 'route', 'Uống', 'usageInstruction', 'Ngày 1 lần, 2 viên ngày đầu, 1 viên các ngày sau'), 1),

(4, 'VT-LIDO-2', 'Thuốc tê nha khoa Lidocain 2% (Hộp 50 ống)', 'DENTAL_MATERIAL', 'Vật tư tiểu phẫu', 'Ống',
 15000.00, 0.00, 40.00, 0,
 JSON_OBJECT('concentration', '2%', 'dosageForm', 'Ống 1.8ml vô khuẩn'), 1),

(5, 'VT-COMP-A2', 'Composite thẩm mỹ 3M Filtek Z350 (Tuýp A2)', 'DENTAL_MATERIAL', 'Vật tư phục hồi', 'Tuýp',
 650000.00, 0.00, 5.00, 0,
 JSON_OBJECT('brand', '3M ESPE', 'shade', 'A2 Body'), 1);

INSERT INTO `inventory_batches` (
  `batch_id`, `branch_id`, `item_id`, `supplier_id`, `batch_number`,
  `manufacturing_date`, `expiry_date`, `import_unit_cost`, `qty_imported`, `qty_on_hand`, `qty_reserved`, `status`
) VALUES
(1, 1, 1, 1, 'LOT-AUG-2601', '2026-01-15', '2027-12-31', 12000.00, 300.00, 286.00, 0.00, 'AVAILABLE'),
(2, 1, 2, 1, 'LOT-EFF-2601', '2026-02-01', '2027-12-31',  3500.00, 400.00, 390.00, 0.00, 'AVAILABLE'),
(3, 1, 3, 1, 'LOT-AZI-2601', '2026-02-10', '2027-11-30',  9000.00, 200.00, 200.00, 0.00, 'AVAILABLE'),
(4, 1, 4, 2, 'LOT-LID-2601', '2026-03-01', '2027-09-30', 15000.00, 200.00, 196.00, 0.00, 'AVAILABLE'),
(5, 1, 5, 2, 'LOT-3M-2601',  '2026-03-10', '2028-03-10', 650000.00, 10.00,  10.00, 0.00, 'AVAILABLE'),
(6, 2, 1, 1, 'LOT-AUG-TD01', '2026-01-20', '2027-12-31', 12000.00, 150.00, 150.00, 0.00, 'AVAILABLE');

-- Phiếu nhập kho tạo công nợ thực tế cho SupplierPaymentServiceImpl:
-- NCC 1 (Minh Khang) tại Q1: PN-2026-0001 = 300*12k (3.6tr) + 400*3.5k (1.4tr) = 5.000.000đ; PN-2026-0002 = 200*9k = 1.800.000đ => Tổng nhập Q1 = 6.800.000đ (Đã trả 4.200.000đ -> Còn nợ 2.600.000đ!)
-- NCC 2 (An Phát) tại Q1: PN-2026-0003 = 200*15k (3.0tr) + 10*650k (6.5tr) = 9.500.000đ (Đã trả 4.500.000đ -> Còn nợ 5.000.000đ!)
-- NCC 1 (Minh Khang) tại Thủ Đức: PN-TD-0001 = 150*12k = 1.800.000đ (Chưa trả -> Còn nợ 1.800.000đ!)
INSERT INTO `stock_movements` (
  `movement_id`, `movement_code`, `movement_type`, `branch_id`, `supplier_id`,
  `item_id`, `batch_id`, `reference_type`, `reference_id`, `qty_change`,
  `qty_balance_after`, `unit_cost`, `performed_by_user_id`, `notes`, `movement_at`
) VALUES
(1, 'PN-2026-0001', 'RECEIPT', 1, 1, 1, 1, 'PURCHASE_ORDER', 1, 300.00, 300.00, 12000.00, 9, 'META|inv=HD-MK-202601|note=Nhập lô thuốc kháng sinh Augmentin đợt 1', DATE_SUB(NOW(), INTERVAL 20 DAY)),
(2, 'PN-2026-0001', 'RECEIPT', 1, 1, 2, 2, 'PURCHASE_ORDER', 1, 400.00, 400.00,  3500.00, 9, 'META|inv=HD-MK-202601|note=Nhập lô thuốc giảm đau Efferalgan đợt 1', DATE_SUB(NOW(), INTERVAL 20 DAY)),
(3, 'PN-2026-0002', 'RECEIPT', 1, 1, 3, 3, 'PURCHASE_ORDER', 2, 200.00, 200.00,  9000.00, 9, 'META|inv=HD-MK-202602|note=Nhập bổ sung kháng sinh Azithromycin', DATE_SUB(NOW(), INTERVAL 8 DAY)),
(4, 'PN-2026-0003', 'RECEIPT', 1, 2, 4, 4, 'PURCHASE_ORDER', 3, 200.00, 200.00, 15000.00, 9, 'META|inv=HD-AP-202601|note=Nhập thuốc tê Lidocain và vật tư phục hồi', DATE_SUB(NOW(), INTERVAL 12 DAY)),
(5, 'PN-2026-0003', 'RECEIPT', 1, 2, 5, 5, 'PURCHASE_ORDER', 3,  10.00,  10.00, 650000.00, 9, 'META|inv=HD-AP-202601|note=Nhập Composite 3M Filtek Z350', DATE_SUB(NOW(), INTERVAL 12 DAY)),
(6, 'PN-TD-0001',   'RECEIPT', 2, 1, 1, 6, 'PURCHASE_ORDER', 4, 150.00, 150.00, 12000.00, 9, 'META|inv=HD-MK-TD01|note=Nhập thuốc đợt đầu cho Cơ sở Thủ Đức', DATE_SUB(NOW(), INTERVAL 6 DAY)),
(7, 'PX-2026-0001', 'PRESCRIPTION_DISPENSE', 1, NULL, 1, 1, 'VISIT', 1, -14.00, 286.00, 12000.00, 7, 'Xuất thuốc theo đơn lượt khám V-DEMO-001', NOW()),
(8, 'PX-2026-0002', 'PRESCRIPTION_DISPENSE', 1, NULL, 2, 2, 'VISIT', 1, -10.00, 390.00,  3500.00, 7, 'Xuất giảm đau theo đơn lượt khám V-DEMO-001', NOW()),
(9, 'PX-2026-0003', 'CLINICAL_CONSUMPTION',  1, NULL, 4, 4, 'PERFORMED_SERVICE', 2, -4.00, 196.00, 15000.00, 5, 'Tiêu hao thuốc tê ca nhổ răng khôn 48', NOW());

-- ============================================================================
-- 14. ICD-10 DISEASES (25 mã bệnh Răng Hàm Mặt phổ biến)
-- ============================================================================
INSERT INTO `icd10_diseases` (
  `icd10_code`, `disease_name_vi`, `disease_name_en`, `is_dental_common`, `is_active`
) VALUES
('K00.6', 'Rối loạn mọc răng', 'Disturbances in tooth eruption', 1, 1),
('K01.0', 'Răng ngầm', 'Embedded teeth', 1, 1),
('K01.1', 'Răng mọc kẹt / Răng khôn mọc lệch ngầm', 'Impacted teeth', 1, 1),
('K02.0', 'Sâu men răng', 'Caries limited to enamel', 1, 1),
('K02.1', 'Sâu ngà răng', 'Caries of dentine', 1, 1),
('K02.2', 'Sâu xê-măng răng', 'Caries of cementum', 1, 1),
('K02.9', 'Sâu răng không đặc hiệu', 'Dental caries, unspecified', 1, 1),
('K03.0', 'Mòn răng quá mức', 'Excessive attrition of teeth', 1, 1),
('K03.6', 'Cao răng và mảng bám trên răng', 'Deposits [accretions] on teeth', 1, 1),
('K04.0', 'Viêm tủy răng', 'Pulpitis', 1, 1),
('K04.1', 'Hoại tử tủy răng', 'Necrosis of pulp', 1, 1),
('K04.4', 'Viêm quanh chóp cấp tính có nguồn gốc tủy', 'Acute apical periodontitis of pulpal origin', 1, 1),
('K04.5', 'Viêm quanh chóp mạn tính', 'Chronic apical periodontitis', 1, 1),
('K04.7', 'Áp-xe quanh chóp không có đường dò', 'Periapical abscess without sinus', 1, 1),
('K05.0', 'Viêm nướu cấp tính', 'Acute gingivitis', 1, 1),
('K05.1', 'Viêm nướu mạn tính', 'Chronic gingivitis', 1, 1),
('K05.2', 'Viêm nha chu cấp tính', 'Acute periodontitis', 1, 1),
('K05.3', 'Viêm nha chu mạn tính', 'Chronic periodontitis', 1, 1),
('K07.2', 'Bất thường tương quan cung răng (sai khớp cắn)', 'Anomalies of dental arch relationship', 1, 1),
('K07.3', 'Bất thường vị trí răng (răng chen chúc, lệch lạc)', 'Anomalies of tooth position', 1, 1),
('K08.1', 'Mất răng do tai nạn, nhổ răng hoặc bệnh nha chu', 'Loss of teeth due to accident, extraction or local periodontal disease', 1, 1),
('K08.3', 'Sót chân răng', 'Retained dental root', 1, 1),
('S02.5', 'Gãy, mẻ thân răng do chấn thương', 'Fracture of tooth', 1, 1);

-- ============================================================================
-- 15. VISITS (Đủ trạng thái: COMPLETED, IN_EXAM, WAITING, WAITING_PAYMENT ở cả Q1 & Thủ Đức + tháng trước)
-- ============================================================================
INSERT INTO `visits` (
  `visit_id`, `visit_code`, `checkin_key_token`, `patient_id`, `branch_id`, `appointment_id`,
  `primary_doctor_id`, `room_resource_id`, `chair_resource_id`, `visit_type`, `is_emergency`,
  `check_in_at`, `completed_at`, `status`, `emr_status`,
  `clinical_exam_json`, `prescription_json`, `emr_record_json`
) VALUES
-- Visit 1: BN Đỗ Khánh Vy (COMPLETED + EMR SIGNED_LOCKED, có đơn thuốc đã xuất kho, hóa đơn đã thu đủ)
(1, 'V-DEMO-001', 'chk-demo-001', 1, 1, 1, 3, 2, 8, 'APPOINTMENT', 0,
 CONCAT(CURDATE(), ' 08:25:00'), CONCAT(CURDATE(), ' 09:30:00'), 'COMPLETED', 'SIGNED_LOCKED',
 JSON_OBJECT(
   'initialSymptoms', 'Đau âm ỉ góc hàm dưới phải, sưng lợi trùm răng 48',
   'isBookedAndOnTime', true, 'examInitialized', true, 'examDoctorId', 3,
   'chiefComplaint', 'Đau âm ỉ góc hàm dưới phải, sưng lợi trùm răng 48',
   'vitalSignsJson', '{"bloodPressure":"115/75","heartRate":76,"temperature":36.7}',
   'summaryAssessment', 'Răng 48 mọc lệch 45 độ, đã nhổ trọn vẹn bằng Piezotome, khâu 2 mũi tự tiêu.',
   'notes', 'Theo dõi lành thương và cắt chỉ sau 7 ngày'
 ),
 JSON_OBJECT('prescriptions', JSON_ARRAY(
   JSON_OBJECT(
     'prescriptionId', 1, 'prescriptionCode', 'RX-DEMO-001', 'doctorId', 3, 'doctorName', 'BS. CKI Lê Hoàng Nam',
     'diagnosisText', 'Răng khôn hàm dưới mọc lệch ngầm (Răng 48)',
     'adviceNotes', 'Cắn gạc 30 phút, chườm lạnh 24h đầu, ăn mềm nguội, tái khám cắt chỉ sau 7 ngày.',
     'followupDate', DATE_ADD(CURDATE(), INTERVAL 7 DAY),
     'status', 'CLINIC_PURCHASE_COMPLETED', 'purchaseChoice', 'CLINIC', 'inventoryDeducted', true,
     'items', JSON_ARRAY(
       JSON_OBJECT('itemId', 1, 'medicationId', 1, 'drugName', 'Augmentin 625mg (Amoxicillin + Clavulanic)', 'dosage', 'Sáng 1 viên, Tối 1 viên sau ăn', 'durationDays', 7, 'quantity', 14, 'boughtQuantity', 14, 'unit', 'Viên', 'usageInstruction', 'Uống sau ăn', 'unitPrice', 18000),
       JSON_OBJECT('itemId', 2, 'medicationId', 2, 'drugName', 'Efferalgan 500mg (Paracetamol sủi)', 'dosage', '1 viên khi đau, cách nhau 6 giờ', 'durationDays', 5, 'quantity', 10, 'boughtQuantity', 10, 'unit', 'Viên', 'usageInstruction', 'Hòa tan trong nước', 'unitPrice', 6000)
     )
   )
 )),
 JSON_OBJECT('recordCode', 'EMR-DEMO-001', 'status', 'SIGNED', 'currentVersionNumber', 1,
   'versions', JSON_ARRAY(JSON_OBJECT('versionId', 1, 'versionNumber', 1, 'status', 'SIGNED', 'contentHash', '8a9f21c44b1e78d5f2c091a8b6d5e4f3c2a1b0d9e8f7a6b5c4d3e2f1a0b9c8d7', 'signedAt', CONCAT(CURDATE(), 'T09:30:00')))
 )),

-- Visit 2: BN Trương Tuấn Kiệt (IN_EXAM hôm nay với BS Khôi -> DEMO LÂM SÀNG: Chẩn đoán, Kế hoạch, Workflow Nội nha đang chạy dở bước 2/4!)
(2, 'V-DEMO-002', 'chk-demo-002', 2, 1, 2, 2, 1, 6, 'APPOINTMENT', 0,
 CONCAT(CURDATE(), ' 09:20:00'), NULL, 'IN_EXAM', 'DRAFT',
 JSON_OBJECT(
   'initialSymptoms', 'Ê buốt kéo dài răng hàm dưới trái 36, đau nhói về đêm',
   'isBookedAndOnTime', true, 'examInitialized', true, 'examDoctorId', 2,
   'chiefComplaint', 'Ê buốt kéo dài răng hàm dưới trái 36, đau nhói về đêm',
   'vitalSignsJson', '{"bloodPressure":"120/80","heartRate":78,"temperature":36.8}',
   'summaryAssessment', 'Răng 36 sâu lớn thấu tủy gây viêm tủy cấp; Răng 16 sâu ngà mặt gần. Lưu ý bệnh nhân dị ứng Penicillin.',
   'notes', 'Đang tiến hành mở tủy bước 2/4 quy trình Nội nha'
 ),
 JSON_OBJECT('prescriptions', JSON_ARRAY()),
 JSON_OBJECT()),

-- Visit 3: BN Nguyễn Thảo Nhi (WAITING hôm nay với BS Khôi -> DEMO GỌI SỐ, VÀO KHÁM, TẠO MỚI CHẨN ĐOÁN / KẾ HOẠCH / WORKFLOW)
(3, 'V-DEMO-003', 'chk-demo-003', 3, 1, 3, 2, 1, 6, 'APPOINTMENT', 0,
 CONCAT(CURDATE(), ' 10:15:00'), NULL, 'WAITING', 'DRAFT',
 JSON_OBJECT('initialSymptoms', 'Khám tổng quát, cạo vôi răng và kiểm tra răng cửa 21 mẻ nhẹ', 'isBookedAndOnTime', true, 'examDoctorId', 2),
 JSON_OBJECT('prescriptions', JSON_ARRAY()),
 JSON_OBJECT()),

-- Visit 4: BN Lê Minh Quân (WAITING_PAYMENT hôm nay tại Q1 -> DEMO LẬP HÓA ĐƠN MIXED: Bọc sứ 4.5tr + X-Quang 150k + Đơn thuốc + Áp KM/Điểm + VietQR/Ví!)
(4, 'V-DEMO-004', 'chk-demo-004', 4, 1, 4, 2, 1, 7, 'APPOINTMENT', 0,
 CONCAT(CURDATE(), ' 13:20:00'), NULL, 'WAITING_PAYMENT', 'DRAFT',
 JSON_OBJECT('chiefComplaint', 'Gắn hoàn tất răng sứ Zirconia răng cửa 11', 'examInitialized', true, 'examDoctorId', 2, 'summaryAssessment', 'Sứ khít sát đường hoàn tất, khớp cắn ổn định, thẩm mỹ tốt.'),
 JSON_OBJECT('prescriptions', JSON_ARRAY(
   JSON_OBJECT(
     'prescriptionId', 4, 'prescriptionCode', 'RX-DEMO-004', 'doctorId', 2, 'doctorName', 'BS. CKI Nguyễn Minh Khôi',
     'diagnosisText', 'Hoàn tất phục hình sứ Zirconia răng 11 – dự phòng nhạy cảm',
     'adviceNotes', 'Tránh cắn đồ cứng trong 24 giờ đầu, dùng chỉ nha khoa vệ sinh hàng ngày.',
     'status', 'PENDING', 'purchaseChoice', NULL, 'inventoryDeducted', false,
     'createdAt', DATE_FORMAT(NOW(), '%Y-%m-%dT%H:%i:%s'),
     'items', JSON_ARRAY(
       JSON_OBJECT('itemId', 41, 'medicationId', 1, 'drugName', 'Augmentin 625mg (Amoxicillin + Clavulanic)', 'dosage', '1 viên x 2 lần/ngày', 'durationDays', 5, 'quantity', 10, 'boughtQuantity', 0, 'unit', 'Viên', 'usageInstruction', 'Uống sau ăn', 'unitPrice', 18000.00),
       JSON_OBJECT('itemId', 42, 'medicationId', 2, 'drugName', 'Efferalgan 500mg (Paracetamol sủi)', 'dosage', '1 viên khi ê buốt', 'durationDays', 3, 'quantity', 6, 'boughtQuantity', 0, 'unit', 'Viên', 'usageInstruction', 'Hòa tan trong nước', 'unitPrice', 6000.00)
     )
   )
 )),
 JSON_OBJECT()),

-- Visit 5: BN Phạm Hoàng Anh (WAITING_PAYMENT hôm nay tại Q1 -> DEMO LẬP HÓA ĐƠN CHỌN DỊCH VỤ: Cạo vôi 300k + Trám răng 450k)
(5, 'V-DEMO-005', 'chk-demo-005', 5, 1, 5, 3, 2, 8, 'APPOINTMENT', 0,
 CONCAT(CURDATE(), ' 14:25:00'), NULL, 'WAITING_PAYMENT', 'DRAFT',
 JSON_OBJECT('chiefComplaint', 'Cạo vôi răng và trám răng sâu 26', 'examInitialized', true, 'examDoctorId', 3),
 JSON_OBJECT('prescriptions', JSON_ARRAY()),
 JSON_OBJECT()),

-- Visit 6: BN Trần Ngọc Bích (10 ngày trước, đã xuất hóa đơn PARTIAL + UNPAID để demo Công nợ)
(6, 'V-DEMO-006', 'chk-demo-006', 6, 1, NULL, 2, 1, 6, 'WALK_IN', 0,
 DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY), 'COMPLETED', 'SIGNED_LOCKED',
 JSON_OBJECT('chiefComplaint', 'Điều trị tủy và bọc sứ răng 24', 'examInitialized', true, 'examDoctorId', 2),
 JSON_OBJECT('prescriptions', JSON_ARRAY()),
 JSON_OBJECT()),

-- Visit 7: BN Vũ Đức Thịnh (5 ngày trước, đã thu đủ PAID để demo Hoàn tiền & In/Điều chỉnh hóa đơn)
(7, 'V-DEMO-007', 'chk-demo-007', 7, 1, NULL, 4, 1, 7, 'WALK_IN', 0,
 DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY), 'COMPLETED', 'SIGNED_LOCKED',
 JSON_OBJECT('chiefComplaint', 'Tẩy trắng răng Laser Whitening thẩm mỹ', 'examInitialized', true, 'examDoctorId', 4),
 JSON_OBJECT('prescriptions', JSON_ARRAY()),
 JSON_OBJECT()),

-- Visit 8: BN Hoàng Gia Huy (3 ngày trước tại CN Thủ Đức -> demo lọc đa chi nhánh & Báo cáo)
(8, 'V-DEMO-008', 'chk-demo-008', 8, 2, NULL, 4, 4, 9, 'WALK_IN', 0,
 DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY), 'COMPLETED', 'SIGNED_LOCKED',
 JSON_OBJECT('chiefComplaint', 'Nhổ răng khôn và cạo vôi tại Cơ sở Thủ Đức', 'examInitialized', true, 'examDoctorId', 4),
 JSON_OBJECT('prescriptions', JSON_ARRAY()),
 JSON_OBJECT()),

-- Visit 9: Lượt khám tháng trước tại Q1 (Phục vụ số liệu Báo cáo so sánh 2 tháng)
(9, 'V-DEMO-009', 'chk-demo-009', 4, 1, NULL, 3, 2, 8, 'APPOINTMENT', 0,
 DATE_SUB(NOW(), INTERVAL 25 DAY), DATE_SUB(NOW(), INTERVAL 25 DAY), 'COMPLETED', 'SIGNED_LOCKED',
 JSON_OBJECT('chiefComplaint', 'Cấy ghép Implant răng 46 (tháng trước)', 'examInitialized', true, 'examDoctorId', 3),
 JSON_OBJECT('prescriptions', JSON_ARRAY()),
 JSON_OBJECT()),

-- Visit 10: Lượt khám tháng trước tại Thủ Đức (Phục vụ Báo cáo CN Thủ Đức)
(10, 'V-DEMO-010', 'chk-demo-010', 8, 2, NULL, 4, 5, 10, 'WALK_IN', 0,
 DATE_SUB(NOW(), INTERVAL 22 DAY), DATE_SUB(NOW(), INTERVAL 22 DAY), 'COMPLETED', 'SIGNED_LOCKED',
 JSON_OBJECT('chiefComplaint', 'Bọc sứ thẩm mỹ răng 21 tại Thủ Đức', 'examInitialized', true, 'examDoctorId', 4),
 JSON_OBJECT('prescriptions', JSON_ARRAY()),
 JSON_OBJECT());

-- ============================================================================
-- 16. QUEUE TICKETS (Hàng chờ hôm nay cho BS Khôi & BS Nam)
-- ============================================================================
INSERT INTO `queue_tickets` (
  `ticket_id`, `visit_id`, `branch_id`, `assigned_doctor_id`, `queue_type`, `queue_date`,
  `ticket_number`, `display_number`, `is_priority`, `is_emergency`, `priority_score`,
  `priority_reason`, `status`, `issued_at`, `called_at`, `completed_at`
) VALUES
(1, 1, 1, 3, 'EXAM', CURDATE(), 1, 'P-01', 1, 0, 80, 'Đặt lịch đúng giờ – Tiểu phẫu', 'DONE',       CONCAT(CURDATE(), ' 08:25:00'), CONCAT(CURDATE(), ' 08:30:00'), CONCAT(CURDATE(), ' 09:30:00')),
(2, 2, 1, 2, 'EXAM', CURDATE(), 2, 'P-02', 1, 0, 75, 'Thành viên Vàng đặt đích danh BS Khôi', 'IN_SERVICE', CONCAT(CURDATE(), ' 09:20:00'), CONCAT(CURDATE(), ' 09:25:00'), NULL),
(3, 3, 1, 2, 'EXAM', CURDATE(), 3, 'P-03', 1, 0, 70, 'Đặt lịch trực tuyến đúng giờ', 'WAITING',    CONCAT(CURDATE(), ' 10:15:00'), NULL, NULL),
(4, 4, 1, 2, 'PAYMENT', CURDATE(), 4, 'TN-01', 1, 0, 90, 'Thành viên Kim Cương chờ lập hóa đơn', 'WAITING', CONCAT(CURDATE(), ' 14:40:00'), NULL, NULL),
(5, 5, 1, 3, 'PAYMENT', CURDATE(), 5, 'TN-02', 0, 0, 50, 'Hoàn tất thủ thuật chờ thanh toán', 'WAITING', CONCAT(CURDATE(), ' 15:15:00'), NULL, NULL);

-- ============================================================================
-- 17. VISIT DIAGNOSES (Chẩn đoán ICD-10 cho các lượt khám)
-- ============================================================================
INSERT INTO `visit_diagnoses` (
  `diagnosis_id`, `visit_id`, `doctor_id`, `icd10_code`, `diagnosis_text`,
  `diagnosis_type`, `tooth_numbers`, `surface_codes`, `notes`
) VALUES
(1, 1, 3, 'K01.1', 'Răng khôn hàm dưới mọc lệch ngầm (Răng 48)', 'MAIN', '48', NULL, 'Chỉ định nhổ tiểu phẫu Piezotome'),
(2, 1, 3, 'K05.2', 'Viêm lợi trùm cấp tính vùng răng 48', 'SECONDARY', '48', NULL, 'Kê kháng sinh dự phòng sau tiểu phẫu'),
(3, 2, 2, 'K04.0', 'Viêm tủy răng cấp tính không hồi phục (Răng 36)', 'MAIN', '36', 'O,M', 'Sâu lớn mặt nhai-gần thấu tủy, chỉ định điều trị nội nha máy'),
(4, 2, 2, 'K02.1', 'Sâu ngà răng mặt nhai (Răng 16)', 'SECONDARY', '16', 'O', 'Chỉ định trám Composite thẩm mỹ ở buổi kế tiếp'),
(5, 4, 2, 'S02.5', 'Mẻ thân răng cửa trên phải (Răng 11)', 'MAIN', '11', 'I,M', 'Phục hình bọc sứ toàn sứ Zirconia HT'),
(6, 5, 3, 'K03.6', 'Cao răng và mảng bám 2 hàm', 'MAIN', NULL, NULL, 'Cạo vôi siêu âm & đánh bóng'),
(7, 5, 3, 'K02.1', 'Sâu ngà răng hàm lớn trên trái (Răng 26)', 'SECONDARY', '26', 'O', 'Trám Composite thẩm mỹ');

-- ============================================================================
-- 18. TREATMENT PLANS & ITEMS (Kế hoạch điều trị 2 giai đoạn + Trả góp)
-- ============================================================================
INSERT INTO `treatment_plans` (
  `plan_id`, `plan_code`, `patient_id`, `branch_id`, `origin_visit_id`, `doctor_id`,
  `plan_name`, `diagnosis_summary`, `stages_meta_json`, `is_installment`,
  `installments_schedule_json`, `final_estimated_cost`, `total_paid_amount`,
  `sent_to_accounting`, `status`, `start_date`, `expected_end_date`
) VALUES
(1, 'TP-DEMO-001', 1, 1, 1, 3,
 'Phác đồ Nhổ răng khôn 48 & Bọc sứ phục hồi răng 16',
 '[K01.1] Răng 48 mọc lệch ngầm; [K02.1] Sâu lớn răng 16 cần phục hình sứ',
 JSON_ARRAY(
   JSON_OBJECT('stageId', 101, 'stageOrder', 1, 'stageName', 'Giai đoạn 1: Chụp phim & Nhổ răng khôn 48', 'status', 'COMPLETED', 'expectedEndDate', CURDATE()),
   JSON_OBJECT('stageId', 102, 'stageOrder', 2, 'stageName', 'Giai đoạn 2: Tái khám cắt chỉ & Bọc sứ răng 16', 'status', 'PENDING', 'expectedEndDate', DATE_ADD(CURDATE(), INTERVAL 14 DAY))
 ),
 1,
 JSON_ARRAY(
   JSON_OBJECT('installmentId', 1, 'stageId', 101, 'installmentOrder', 1, 'phaseName', 'Đợt 1 (Tiểu phẫu răng 48)', 'expectedDate', CURDATE(), 'expectedAmount', 2650000, 'paidAmount', 2650000, 'status', 'PAID'),
   JSON_OBJECT('installmentId', 2, 'stageId', 102, 'installmentOrder', 2, 'phaseName', 'Đợt 2 (Bọc sứ Zirconia răng 16)', 'expectedDate', DATE_ADD(CURDATE(), INTERVAL 14 DAY), 'expectedAmount', 4500000, 'paidAmount', 0, 'status', 'PENDING')
 ),
 7150000.00, 2650000.00, 1, 'IN_PROGRESS', CURDATE(), DATE_ADD(CURDATE(), INTERVAL 21 DAY)),

(2, 'TP-DEMO-002', 2, 1, 2, 2,
 'Phác đồ Nội nha răng 36, Bọc sứ & Trám răng 16',
 '[K04.0] Viêm tủy răng 36; [K02.1] Sâu ngà răng 16',
 JSON_ARRAY(
   JSON_OBJECT('stageId', 201, 'stageOrder', 1, 'stageName', 'Giai đoạn 1: Chụp phim & Điều trị tủy răng 36', 'status', 'IN_PROGRESS', 'description', 'Thực hiện nội nha máy 4 bước cho răng 36', 'expectedEndDate', DATE_ADD(CURDATE(), INTERVAL 5 DAY)),
   JSON_OBJECT('stageId', 202, 'stageOrder', 2, 'stageName', 'Giai đoạn 2: Trám răng 16 & Bọc sứ Zirconia răng 36', 'status', 'PENDING', 'description', 'Phục hình bảo vệ răng 36 sau nội nha và trám Composite răng 16', 'expectedEndDate', DATE_ADD(CURDATE(), INTERVAL 14 DAY))
 ),
 1,
 JSON_ARRAY(
   JSON_OBJECT('installmentId', 3, 'stageId', 201, 'installmentOrder', 1, 'phaseName', 'Đợt 1 (Nội nha + X-Quang)', 'expectedDate', CURDATE(), 'expectedAmount', 1650000, 'paidAmount', 0, 'status', 'PENDING'),
   JSON_OBJECT('installmentId', 4, 'stageId', 202, 'installmentOrder', 2, 'phaseName', 'Đợt 2 (Phục hình sứ + Trám răng)', 'expectedDate', DATE_ADD(CURDATE(), INTERVAL 14 DAY), 'expectedAmount', 4950000, 'paidAmount', 0, 'status', 'PENDING')
 ),
 6600000.00, 0.00, 1, 'IN_PROGRESS', CURDATE(), DATE_ADD(CURDATE(), INTERVAL 14 DAY));

INSERT INTO `treatment_plan_items` (
  `plan_item_id`, `plan_id`, `stage_order`, `stage_name`, `stage_expected_date`,
  `service_id`, `step_name`, `tooth_numbers`, `quantity`, `estimated_price`,
  `discount_amount`, `final_price`, `executed_visit_id`, `status`, `notes`
) VALUES
(1, 1, 1, 'Giai đoạn 1: Chụp phim & Nhổ răng khôn 48', CURDATE(), 9, 'Chụp phim X-Quang cận chóp răng 48', '48', 1.00, 150000.00, 0.00, 150000.00, 1, 'COMPLETED', 'Đã đồng bộ phim NanoPix'),
(2, 1, 1, 'Giai đoạn 1: Chụp phim & Nhổ răng khôn 48', CURDATE(), 7, 'Nhổ răng khôn hàm dưới lệch ngầm (Piezotome)', '48', 1.00, 2500000.00, 0.00, 2500000.00, 1, 'COMPLETED', 'Nhổ trọn vẹn không biến chứng'),
(3, 1, 2, 'Giai đoạn 2: Tái khám cắt chỉ & Bọc sứ răng 16', DATE_ADD(CURDATE(), INTERVAL 14 DAY), 5, 'Bọc răng sứ toàn sứ Zirconia HT răng 16', '16', 1.00, 4500000.00, 0.00, 4500000.00, NULL, 'PLANNED', 'Chờ lành thương ổ nhổ'),

(4, 2, 1, 'Giai đoạn 1: Chụp phim & Điều trị tủy răng 36', CURDATE(), 9, 'Chụp phim X-Quang cận chóp răng 36', '36', 1.00, 150000.00, 0.00, 150000.00, 2, 'COMPLETED', 'Thấy rõ 3 ống tủy răng 36'),
(5, 2, 1, 'Giai đoạn 1: Chụp phim & Điều trị tủy răng 36', DATE_ADD(CURDATE(), INTERVAL 5 DAY), 4, 'Điều trị tủy răng hàm lớn (Nội nha máy)', '36', 1.00, 1500000.00, 0.00, 1500000.00, 2, 'IN_PROGRESS', 'Đang chạy quy trình nội nha bước 2/4'),
(6, 2, 2, 'Giai đoạn 2: Trám răng 16 & Bọc sứ Zirconia răng 36', DATE_ADD(CURDATE(), INTERVAL 14 DAY), 3, 'Trám răng thẩm mỹ Composite răng 16', '16', 1.00, 450000.00, 0.00, 450000.00, NULL, 'PLANNED', NULL),
(7, 2, 2, 'Giai đoạn 2: Trám răng 16 & Bọc sứ Zirconia răng 36', DATE_ADD(CURDATE(), INTERVAL 14 DAY), 5, 'Bọc răng sứ toàn sứ Zirconia HT răng 36', '36', 1.00, 4500000.00, 0.00, 4500000.00, NULL, 'PLANNED', NULL);

-- ============================================================================
-- 19. PERFORMED SERVICES & CLINICAL WORKFLOW EXECUTIONS
-- ============================================================================
INSERT INTO `performed_services` (
  `performed_id`, `visit_id`, `plan_item_id`, `service_id`, `doctor_id`, `assistant_id`,
  `step_name`, `tooth_numbers`, `quantity`, `unit_price`, `discount_amount`, `final_price`,
  `nanopix_study_uid`, `execution_and_result_json`, `status`, `clinical_notes`, `completed_at`
) VALUES
-- Visit 1 (Đỗ Khánh Vy - COMPLETED)
(1, 1, 1, 9, 3, 5, 'Chụp phim X-Quang cận chóp răng 48', '48', 1.00, 150000.00, 0.00, 150000.00, 'NP_DEMO_0001',
 JSON_OBJECT('recordType', 'PARACLINICAL', 'paraclinical', JSON_OBJECT('orderId', 1, 'orderCode', 'CLS-DEMO-001', 'orderStatus', 'COMPLETED', 'itemStatus', 'COMPLETED', 'technicianId', 5, 'technicianName', 'Nguyễn Thị Ngọc Lan', 'resultSummary', 'Răng 48 lệch gần 45 độ, 2 chân hội tụ, cách ống thần kinh dưới 2mm', 'syncedToBilling', true)),
 'COMPLETED', 'Phim rõ nét, đủ điều kiện tiểu phẫu', CONCAT(CURDATE(), ' 08:40:00')),

(2, 1, 2, 7, 3, 5, 'Nhổ răng khôn hàm dưới lệch ngầm (Piezotome)', '48', 1.00, 2500000.00, 0.00, 2500000.00, NULL,
 JSON_OBJECT('recordType', 'WORKFLOW', 'workflow', JSON_OBJECT(
   'versionId', 6, 'versionNumber', 1, 'planStageId', 101, 'currentStepId', 603, 'currentStepName', 'Khâu đóng vết thương, cầm máu & kê đơn thuốc', 'status', 'COMPLETED',
   'startedAt', CONCAT(CURDATE(), 'T08:45:00'), 'completedAt', CONCAT(CURDATE(), 'T09:25:00'),
   'steps', JSON_ARRAY(
     JSON_OBJECT('stepExecutionId', 101, 'stepId', 601, 'stepCode', 'NR-B1', 'stepName', 'Đọc phim X-Quang & đánh giá liên quan thần kinh', 'stepType', 'PARACLINICAL', 'frameKey', 'XRAY', 'sequenceOrder', 1, 'stepOrder', 1, 'status', 'COMPLETED', 'assignedStaffId', 3, 'assignedStaffName', 'BS. CKI Lê Hoàng Nam', 'resultNote', 'Chân răng tách rời ống thần kinh'),
     JSON_OBJECT('stepExecutionId', 102, 'stepId', 602, 'stepCode', 'NR-B2', 'stepName', 'Gây tê vùng & tách nướu bằng Piezotome', 'stepType', 'TREATMENT', 'frameKey', 'PROCEDURE', 'sequenceOrder', 2, 'stepOrder', 2, 'status', 'COMPLETED', 'assignedStaffId', 3, 'assignedStaffName', 'BS. CKI Lê Hoàng Nam', 'resultNote', 'Lấy trọn chân răng 48 không vỡ'),
     JSON_OBJECT('stepExecutionId', 103, 'stepId', 603, 'stepCode', 'NR-B3', 'stepName', 'Khâu đóng vết thương, cầm máu & kê đơn thuốc', 'stepType', 'TREATMENT', 'frameKey', 'PROCEDURE', 'sequenceOrder', 3, 'stepOrder', 3, 'status', 'COMPLETED', 'assignedStaffId', 3, 'assignedStaffName', 'BS. CKI Lê Hoàng Nam', 'resultNote', 'Khâu 2 mũi chỉ tự tiêu, cầm máu tốt')
   )
 )),
 'COMPLETED', 'Tiểu phẫu an toàn, bệnh nhân ổn định', CONCAT(CURDATE(), ' 09:25:00')),

-- Visit 2 (Trương Tuấn Kiệt - IN_EXAM: X-Quang đã xong + Workflow Nội nha đang chạy bước 2/4 IN_PROGRESS -> DEMO BẤM BƯỚC WORKFLOW!)
(3, 2, 4, 9, 2, 5, 'Chụp phim X-Quang cận chóp răng 36', '36', 1.00, 150000.00, 0.00, 150000.00, 'NP_DEMO_0002',
 JSON_OBJECT('recordType', 'PARACLINICAL', 'paraclinical', JSON_OBJECT('orderId', 2, 'orderCode', 'CLS-DEMO-002', 'orderStatus', 'COMPLETED', 'itemStatus', 'COMPLETED', 'technicianId', 5, 'technicianName', 'Nguyễn Thị Ngọc Lan', 'resultSummary', 'Lỗ sâu sát buồng tủy răng 36, 3 ống tủy thông thoáng, chưa tiêu xương chóp', 'syncedToBilling', true)),
 'COMPLETED', 'Đủ điều kiện mở tủy và tạo hình bằng trâm máy', CONCAT(CURDATE(), ' 09:32:00')),

(4, 2, 5, 4, 2, 5, 'Điều trị tủy răng hàm lớn (Nội nha máy)', '36', 1.00, 1500000.00, 0.00, 1500000.00, NULL,
 JSON_OBJECT('recordType', 'WORKFLOW', 'workflow', JSON_OBJECT(
   'versionId', 4, 'versionNumber', 1, 'planStageId', 201, 'currentStepId', 402, 'currentStepName', 'Gây tê, mở tủy & đo chiều dài làm việc', 'status', 'IN_PROGRESS',
   'startedAt', CONCAT(CURDATE(), 'T09:35:00'),
   'steps', JSON_ARRAY(
     JSON_OBJECT('stepExecutionId', 201, 'stepId', 401, 'stepCode', 'NN-B1', 'stepName', 'Chụp phim X-Quang chẩn đoán ống tủy', 'stepType', 'PARACLINICAL', 'frameKey', 'XRAY', 'sequenceOrder', 1, 'stepOrder', 1, 'status', 'COMPLETED', 'assignedStaffId', 2, 'assignedStaffName', 'BS. CKI Nguyễn Minh Khôi', 'startedAt', CONCAT(CURDATE(), 'T09:30:00'), 'completedAt', CONCAT(CURDATE(), 'T09:35:00'), 'resultNote', 'Đã đọc phim cận chóp, xác định 3 ống tủy'),
     JSON_OBJECT('stepExecutionId', 202, 'stepId', 402, 'stepCode', 'NN-B2', 'stepName', 'Gây tê, mở tủy & đo chiều dài làm việc', 'stepType', 'TREATMENT', 'frameKey', 'ENDODONTICS', 'sequenceOrder', 2, 'stepOrder', 2, 'status', 'IN_PROGRESS', 'assignedStaffId', 2, 'assignedStaffName', 'BS. CKI Nguyễn Minh Khôi', 'startedAt', CONCAT(CURDATE(), 'T09:36:00'), 'resultNote', 'Đang đo chiều dài làm việc ống tủy MB/ML/D'),
     JSON_OBJECT('stepExecutionId', 203, 'stepId', 403, 'stepCode', 'NN-B3', 'stepName', 'Tạo hình ống tủy bằng trâm máy & bơm rửa', 'stepType', 'TREATMENT', 'frameKey', 'ENDODONTICS', 'sequenceOrder', 3, 'stepOrder', 3, 'status', 'PENDING', 'assignedStaffId', 2, 'assignedStaffName', 'BS. CKI Nguyễn Minh Khôi'),
     JSON_OBJECT('stepExecutionId', 204, 'stepId', 404, 'stepCode', 'NN-B4', 'stepName', 'Trám bít ống tủy Gutta-percha & chụp phim kiểm tra', 'stepType', 'TREATMENT', 'frameKey', 'ENDODONTICS', 'sequenceOrder', 4, 'stepOrder', 4, 'status', 'PENDING', 'assignedStaffId', 2, 'assignedStaffName', 'BS. CKI Nguyễn Minh Khôi')
   )
 )),
 'IN_PROGRESS', 'Đang thực hiện bước 2 quy trình nội nha răng 36', NULL),

-- Visit 4 (Lê Minh Quân - WAITING_PAYMENT -> CHƯA LẬP HÓA ĐƠN -> Demo lập hóa đơn MIXED!)
(5, 4, NULL, 9, 2, 5, 'Chụp phim X-Quang cận chóp kiểm tra cùi răng 11', '11', 1.00, 150000.00, 0.00, 150000.00, NULL, NULL, 'COMPLETED', 'Cùi răng tốt, không viêm chóp', CONCAT(CURDATE(), ' 13:45:00')),
(6, 4, NULL, 5, 2, 5, 'Bọc răng sứ toàn sứ Zirconia HT (Đức)', '11', 1.00, 4500000.00, 0.00, 4500000.00, NULL, NULL, 'COMPLETED', 'Gắn cố định sứ Zirconia màu A1 hoàn tất', CONCAT(CURDATE(), ' 14:35:00')),

-- Visit 5 (Phạm Hoàng Anh - WAITING_PAYMENT -> CHƯA LẬP HÓA ĐƠN -> Demo lập hóa đơn chọn lọc!)
(7, 5, NULL, 2, 3, 5, 'Cạo vôi răng & đánh bóng siêu âm', NULL, 1.00, 300000.00, 0.00, 300000.00, NULL, NULL, 'COMPLETED', 'Sạch mảng bám 2 hàm', CONCAT(CURDATE(), ' 14:50:00')),
(8, 5, NULL, 3, 3, 5, 'Trám răng thẩm mỹ Composite quang trùng hợp', '26', 1.00, 450000.00, 0.00, 450000.00, NULL, NULL, 'COMPLETED', 'Trám kín mặt nhai răng 26', CONCAT(CURDATE(), ' 15:10:00')),

-- Visit 6 (Trần Ngọc Bích - đã lập hóa đơn PARTIAL & UNPAID)
(9,  6, NULL, 5, 2, 5, 'Bọc răng sứ toàn sứ Zirconia HT (Đức)', '24', 1.00, 4500000.00, 0.00, 4500000.00, NULL, NULL, 'COMPLETED', 'Phục hình sứ răng 24', DATE_SUB(NOW(), INTERVAL 10 DAY)),
(10, 6, NULL, 4, 2, 5, 'Điều trị tủy răng hàm lớn (Nội nha máy)', '24', 1.00, 1500000.00, 0.00, 1500000.00, NULL, NULL, 'COMPLETED', 'Điều trị tủy răng 24 trước bọc sứ', DATE_SUB(NOW(), INTERVAL 10 DAY)),

-- Visit 7 (Vũ Đức Thịnh - đã thanh toán PAID -> Demo Hoàn tiền)
(11, 7, NULL, 6, 4, 5, 'Tẩy trắng răng công nghệ Laser Whitening', NULL, 1.00, 2200000.00, 0.00, 2200000.00, NULL, NULL, 'COMPLETED', 'Lên tone sáng 4 bậc', DATE_SUB(NOW(), INTERVAL 5 DAY)),

-- Visit 8 (Hoàng Gia Huy - Thủ Đức)
(12, 8, NULL, 7, 4, NULL, 'Nhổ răng khôn hàm dưới lệch ngầm (Piezotome)', '38', 1.00, 2500000.00, 0.00, 2500000.00, NULL, NULL, 'COMPLETED', 'Nhổ răng 38 tại CN Thủ Đức', DATE_SUB(NOW(), INTERVAL 3 DAY)),
(13, 8, NULL, 2, 4, NULL, 'Cạo vôi răng & đánh bóng siêu âm', NULL, 1.00, 300000.00, 0.00, 300000.00, NULL, NULL, 'COMPLETED', 'Vệ sinh răng miệng định kỳ', DATE_SUB(NOW(), INTERVAL 3 DAY)),

-- Visit 9 & 10 (Tháng trước -> Báo cáo & Hoa hồng đã quyết toán)
(14, 9,  NULL, 8, 3, 5, 'Cấy ghép trụ Implant Osstem Hàn Quốc', '46', 1.00, 14000000.00, 0.00, 14000000.00, NULL, NULL, 'COMPLETED', 'Cấy trụ Implant 46 tháng trước', DATE_SUB(NOW(), INTERVAL 25 DAY)),
(15, 10, NULL, 5, 4, NULL, 'Bọc răng sứ toàn sứ Zirconia HT (Đức)', '21', 1.00, 4500000.00, 0.00, 4500000.00, NULL, NULL, 'COMPLETED', 'Phục hình sứ răng 21 tháng trước', DATE_SUB(NOW(), INTERVAL 22 DAY));

-- ============================================================================
-- 19a. SERVICE COMMISSIONS (Hoa hồng tháng trước PAID + tháng này PENDING chờ tính lương!)
-- ============================================================================
INSERT INTO `service_commissions` (
  `commission_id`, `performed_id`, `staff_id`, `payroll_id`, `role_type`,
  `commission_amount`, `status`, `calculated_at`, `notes`
) VALUES
-- Tháng trước đã chốt vào bảng lương kỳ trước
(1, 14, 3, 2, 'MAIN_DOCTOR', 1500000.00, 'PAID', DATE_SUB(NOW(), INTERVAL 25 DAY), 'Hoa hồng cấy ghép Implant răng 46 (tháng trước)'),
(2, 15, 4, 5, 'MAIN_DOCTOR',  675000.00, 'PAID', DATE_SUB(NOW(), INTERVAL 22 DAY), 'Hoa hồng bọc sứ răng 21 CN Thủ Đức (tháng trước)'),
-- Tháng này đang PENDING -> tự động gom vào khi demo Tính lương tháng hiện tại!
(3, 1,  3, NULL, 'MAIN_DOCTOR',   7500.00, 'PENDING', NOW(), 'Hoa hồng đọc phim X-Quang răng 48'),
(4, 2,  3, NULL, 'MAIN_DOCTOR', 375000.00, 'PENDING', NOW(), 'Hoa hồng tiểu phẫu nhổ răng khôn 48 (15%)'),
(5, 6,  2, NULL, 'MAIN_DOCTOR', 675000.00, 'PENDING', NOW(), 'Hoa hồng bọc sứ Zirconia răng 11 (15%)'),
(6, 7,  3, NULL, 'MAIN_DOCTOR',  30000.00, 'PENDING', NOW(), 'Hoa hồng cạo vôi răng siêu âm (10%)'),
(7, 8,  3, NULL, 'MAIN_DOCTOR',  54000.00, 'PENDING', NOW(), 'Hoa hồng trám răng thẩm mỹ 26 (12%)'),
(8, 9,  2, NULL, 'MAIN_DOCTOR', 675000.00, 'PENDING', DATE_SUB(NOW(), INTERVAL 10 DAY), 'Hoa hồng bọc sứ răng 24 (15%)'),
(9, 10, 2, NULL, 'MAIN_DOCTOR', 225000.00, 'PENDING', DATE_SUB(NOW(), INTERVAL 10 DAY), 'Hoa hồng nội nha răng 24 (15%)'),
(10,11, 4, NULL, 'MAIN_DOCTOR', 264000.00, 'PENDING', DATE_SUB(NOW(), INTERVAL 5 DAY), 'Hoa hồng tẩy trắng Laser Whitening (12%)'),
(11,12, 4, NULL, 'MAIN_DOCTOR', 375000.00, 'PENDING', DATE_SUB(NOW(), INTERVAL 3 DAY), 'Hoa hồng nhổ răng khôn 38 CN Thủ Đức (15%)');

-- ============================================================================
-- 20. LABO ORDERS
-- ============================================================================
INSERT INTO `labo_orders` (
  `labo_id`, `labo_code`, `visit_id`, `doctor_id`, `supplier_id`, `order_type`,
  `tooth_positions`, `quantity`, `unit_price`, `cost_to_clinic`, `expected_date`,
  `labo_specs_json`, `status`, `notes`
) VALUES
(1, 'LAB-DEMO-001', 1, 2, 3, 'NEW', '16', 1, 4500000.00, 1200000.00, DATE_ADD(CURDATE(), INTERVAL 10 DAY),
 JSON_OBJECT('materialType', 'Zirconia HT Đức', 'shadeColor', 'A2', 'labStatus', 'SENT'),
 'SENT', 'Đặt phôi sứ Zirconia màu A2 cho giai đoạn 2 chị Khánh Vy'),
(2, 'LAB-DEMO-002', 4, 2, 3, 'NEW', '11', 1, 4500000.00, 1200000.00, CURDATE(),
 JSON_OBJECT('materialType', 'Zirconia HT Đức', 'shadeColor', 'A1', 'labStatus', 'RESULT_RECEIVED'),
 'FITTED_SUCCESS', 'Đã nhận mẫu sứ và gắn hoàn tất cho anh Lê Minh Quân');

-- ============================================================================
-- 21. PATIENT LOYALTY LEDGER (Lịch sử tích điểm & Voucher)
-- ============================================================================
INSERT INTO `patient_loyalty_ledger` (
  `ledger_id`, `patient_id`, `promotion_id`, `entry_type`, `voucher_code`,
  `points_delta`, `points_balance_after`, `discount_value_snapshot`, `expires_at`,
  `reference_type`, `reference_id`, `notes`
) VALUES
(1, 1, 5, 'VOUCHER_REDEEMED', 'VCH-VY-202601', 0, 680, 250000.00, DATE_ADD(NOW(), INTERVAL 30 DAY),
 'INVOICE', 1, 'Áp dụng ưu đãi 10% trên hóa đơn INV-DEMO-001'),
(2, 1, NULL, 'POINT_EARN', NULL, 271, 680, NULL, NULL,
 'INVOICE', 1, 'Tích điểm tự động từ hóa đơn INV-DEMO-001'),
(3, 2, 7, 'VOUCHER_ISSUED', 'VCH-KIET-GOLD01', 0, 1450, 500000.00, DATE_ADD(NOW(), INTERVAL 60 DAY),
 'PROMOTION', 7, 'Voucher tri ân Thành viên Vàng sẵn sàng sử dụng'),
(4, 4, NULL, 'POINT_EARN', NULL, 1400, 3200, NULL, NULL,
 'INVOICE', 6, 'Tích điểm 2x hạng Kim Cương từ ca cấy ghép Implant');

-- ============================================================================
-- 22. INVOICES & INVOICE ITEMS (Đủ PAID, PARTIAL, UNPAID, MIXED, SERVICE ở cả 2 chi nhánh)
-- ============================================================================
INSERT INTO `invoices` (
  `invoice_id`, `invoice_code`, `invoice_type`, `visit_id`, `plan_id`, `patient_id`,
  `branch_id`, `cashier_id`, `promotion_id`, `loyalty_voucher_ledger_id`,
  `total_amount`, `paid_amount`, `payment_status`, `pricing_breakdown_json`, `notes`, `issued_at`
) VALUES
-- INV 1: Đỗ Khánh Vy - MIXED - PAID (VietQR hôm nay)
(1, 'INV-DEMO-001', 'MIXED', 1, 1, 1, 1, 7, 5, 1,
 2712000.00, 2712000.00, 'PAID',
 JSON_OBJECT('invoiceStatus', 'CONFIRMED', 'totalServiceAmount', 2650000, 'totalMedicineAmount', 312000, 'surchargeAmount', 0, 'surchargePaidAmount', 0, 'surchargeRemainingDebt', 0, 'discountAmount', 0, 'promotionDiscount', 250000, 'pointDiscount', 0, 'pointsRedeemed', 0, 'totalVatAmount', 0),
 'Thanh toán đợt 1: X-Quang + Nhổ răng khôn 48 + Đơn thuốc sau nhổ', CONCAT(CURDATE(), ' 09:35:00')),

-- INV 2: Trần Ngọc Bích - SERVICE - PARTIAL (Tổng 4.500.000, đã thu 2.000.000, còn nợ 2.500.000 -> DEMO CÔNG NỢ & THU TIẾP!)
(2, 'INV-DEMO-002', 'SERVICE', 6, NULL, 6, 1, 8, NULL, NULL,
 4500000.00, 2000000.00, 'PARTIAL',
 JSON_OBJECT('invoiceStatus', 'CONFIRMED', 'totalServiceAmount', 4500000, 'totalMedicineAmount', 0, 'surchargeAmount', 0, 'surchargePaidAmount', 0, 'surchargeRemainingDebt', 0, 'discountAmount', 0, 'promotionDiscount', 0, 'pointDiscount', 0, 'pointsRedeemed', 0, 'totalVatAmount', 0),
 'Bọc răng sứ Zirconia răng 24 – khách thanh toán trước 2.000.000đ, hẹn đóng phần còn lại', DATE_SUB(NOW(), INTERVAL 10 DAY)),

-- INV 3: Trần Ngọc Bích - SERVICE - UNPAID (1.500.000 chưa thanh toán -> DEMO PHÂN BỔ / THU TỪ VÍ CỌC 2TR!)
(3, 'INV-DEMO-003', 'SERVICE', 6, NULL, 6, 1, 8, NULL, NULL,
 1500000.00, 0.00, 'UNPAID',
 JSON_OBJECT('invoiceStatus', 'CONFIRMED', 'totalServiceAmount', 1500000, 'totalMedicineAmount', 0, 'surchargeAmount', 0, 'surchargePaidAmount', 0, 'surchargeRemainingDebt', 0, 'discountAmount', 0, 'promotionDiscount', 0, 'pointDiscount', 0, 'pointsRedeemed', 0, 'totalVatAmount', 0),
 'Điều trị tủy răng 24 – chờ tất toán công nợ', DATE_SUB(NOW(), INTERVAL 10 DAY)),

-- INV 4: Vũ Đức Thịnh - SERVICE - PAID (2.200.000 -> DEMO HOÀN TIỀN / ĐIỀU CHỈNH / IN HÓA ĐƠN!)
(4, 'INV-DEMO-004', 'SERVICE', 7, NULL, 7, 1, 7, NULL, NULL,
 2200000.00, 2200000.00, 'PAID',
 JSON_OBJECT('invoiceStatus', 'CONFIRMED', 'totalServiceAmount', 2200000, 'totalMedicineAmount', 0, 'surchargeAmount', 0, 'surchargePaidAmount', 0, 'surchargeRemainingDebt', 0, 'discountAmount', 0, 'promotionDiscount', 0, 'pointDiscount', 0, 'pointsRedeemed', 0, 'totalVatAmount', 0),
 'Tẩy trắng răng Laser Whitening – đã thu đủ bằng thẻ POS', DATE_SUB(NOW(), INTERVAL 5 DAY)),

-- INV 5: Hoàng Gia Huy - SERVICE - PARTIAL tại CN Thủ Đức (2.800.000, đã thu 1.800.000, nợ 1.000.000 -> DEMO ĐA CHI NHÁNH!)
(5, 'INV-TD-005', 'SERVICE', 8, NULL, 8, 2, 7, NULL, NULL,
 2800000.00, 1800000.00, 'PARTIAL',
 JSON_OBJECT('invoiceStatus', 'CONFIRMED', 'totalServiceAmount', 2800000, 'totalMedicineAmount', 0, 'surchargeAmount', 0, 'surchargePaidAmount', 0, 'surchargeRemainingDebt', 0, 'discountAmount', 0, 'promotionDiscount', 0, 'pointDiscount', 0, 'pointsRedeemed', 0, 'totalVatAmount', 0),
 'Nhổ răng khôn 38 + Cạo vôi tại Cơ sở Thủ Đức (2 dòng dịch vụ)', DATE_SUB(NOW(), INTERVAL 3 DAY)),

-- INV 6: Lê Minh Quân - SERVICE - PAID (Tháng trước 14.000.000 tại Q1 -> Báo cáo)
(6, 'INV-DEMO-006', 'SERVICE', 9, NULL, 4, 1, 7, NULL, NULL,
 14000000.00, 14000000.00, 'PAID',
 JSON_OBJECT('invoiceStatus', 'CONFIRMED', 'totalServiceAmount', 14000000, 'totalMedicineAmount', 0, 'surchargeAmount', 0, 'surchargePaidAmount', 0, 'surchargeRemainingDebt', 0, 'discountAmount', 0, 'promotionDiscount', 0, 'pointDiscount', 0, 'pointsRedeemed', 0, 'totalVatAmount', 0),
 'Cấy ghép trụ Implant Osstem răng 46 (kỳ tháng trước)', DATE_SUB(NOW(), INTERVAL 25 DAY)),

-- INV 7: Hoàng Gia Huy - SERVICE - PAID (Tháng trước 4.500.000 tại Thủ Đức -> Báo cáo)
(7, 'INV-TD-007', 'SERVICE', 10, NULL, 8, 2, 7, NULL, NULL,
 4500000.00, 4500000.00, 'PAID',
 JSON_OBJECT('invoiceStatus', 'CONFIRMED', 'totalServiceAmount', 4500000, 'totalMedicineAmount', 0, 'surchargeAmount', 0, 'surchargePaidAmount', 0, 'surchargeRemainingDebt', 0, 'discountAmount', 0, 'promotionDiscount', 0, 'pointDiscount', 0, 'pointsRedeemed', 0, 'totalVatAmount', 0),
 'Bọc răng sứ toàn sứ Zirconia răng 21 tại Cơ sở Thủ Đức (kỳ tháng trước)', DATE_SUB(NOW(), INTERVAL 22 DAY));

INSERT INTO `invoice_items` (
  `invoice_item_id`, `invoice_id`, `item_type`, `performed_id`, `service_id`,
  `inventory_item_id`, `batch_id`, `item_name`, `line_order`, `quantity`, `unit`,
  `unit_price`, `discount_amount`, `payable_amount`, `paid_amount`, `payment_status`
) VALUES
(1, 1, 'SERVICE',  1, 9, NULL, NULL, 'Chụp phim X-Quang cận chóp (NanoPix)', 1, 1.00, 'Phim', 150000.00, 0.00, 150000.00, 150000.00, 'PAID'),
(2, 1, 'SERVICE',  2, 7, NULL, NULL, 'Nhổ răng khôn hàm dưới lệch ngầm (Piezotome)', 2, 1.00, 'Răng', 2500000.00, 250000.00, 2250000.00, 2250000.00, 'PAID'),
(3, 1, 'MEDICINE', NULL, NULL, 1, 1, 'Augmentin 625mg (Amoxicillin + Clavulanic)', 3, 14.00, 'Viên', 18000.00, 0.00, 252000.00, 252000.00, 'PAID'),
(4, 1, 'MEDICINE', NULL, NULL, 2, 2, 'Efferalgan 500mg (Paracetamol sủi)', 4, 10.00, 'Viên', 6000.00, 0.00, 60000.00, 60000.00, 'PAID'),

(5, 2, 'SERVICE',  9, 5, NULL, NULL, 'Bọc răng sứ toàn sứ Zirconia HT (Đức)', 1, 1.00, 'Răng', 4500000.00, 0.00, 4500000.00, 2000000.00, 'PARTIAL'),
(6, 3, 'SERVICE', 10, 4, NULL, NULL, 'Điều trị tủy răng hàm lớn (Nội nha máy)', 1, 1.00, 'Răng', 1500000.00, 0.00, 1500000.00, 0.00, 'UNPAID'),
(7, 4, 'SERVICE', 11, 6, NULL, NULL, 'Tẩy trắng răng công nghệ Laser Whitening', 1, 1.00, 'Lần', 2200000.00, 0.00, 2200000.00, 2200000.00, 'PAID'),

(8, 5, 'SERVICE', 13, 2, NULL, NULL, 'Cạo vôi răng & đánh bóng siêu âm', 1, 1.00, 'Lần', 300000.00, 0.00, 300000.00, 300000.00, 'PAID'),
(9, 5, 'SERVICE', 12, 7, NULL, NULL, 'Nhổ răng khôn hàm dưới lệch ngầm (Piezotome)', 2, 1.00, 'Răng', 2500000.00, 0.00, 2500000.00, 1500000.00, 'PARTIAL'),

(10, 6, 'SERVICE', 14, 8, NULL, NULL, 'Cấy ghép trụ Implant Osstem Hàn Quốc', 1, 1.00, 'Trụ', 14000000.00, 0.00, 14000000.00, 14000000.00, 'PAID'),
(11, 7, 'SERVICE', 15, 5, NULL, NULL, 'Bọc răng sứ toàn sứ Zirconia HT (Đức)', 1, 1.00, 'Răng', 4500000.00, 0.00, 4500000.00, 4500000.00, 'PAID');

-- ============================================================================
-- 23. FINANCIAL TRANSACTIONS (Đủ cả 8 loại giao dịch: Thu tiền, Đặt cọc, Hoàn tiền, Chi phí VH, Chi NCC, Tạm ứng lương, Chi lương, Phân chia lợi nhuận!)
-- ============================================================================
INSERT INTO `financial_transactions` (
  `tx_id`, `tx_code`, `branch_id`, `direction`, `tx_category`, `payment_method`, `amount`,
  `invoice_id`, `patient_id`, `supplier_id`, `staff_id`, `payroll_id`,
  `bank_snapshot_json`, `allocations_json`, `status`, `created_by_user_id`, `approved_by_user_id`, `transacted_at`
) VALUES
-- A) THU TIỀN BỆNH NHÂN (Đủ VIETQR, CASH, CARD, BANK_TRANSFER, WALLET_DEPOSIT)
(1, 'TT-2026-0001', 1, 'IN', 'PATIENT_PAYMENT', 'VIETQR', 2712000.00,
 1, 1, NULL, 7, NULL,
 JSON_OBJECT('bankAccountId', 1, 'bankBin', '970436', 'bankName', 'Vietcombank', 'bankAccountNumber', '0071001234567', 'bankAccountHolder', 'PHONG KHAM RHM CUONG VIET Q1', 'transactionRef', 'VQR2026DEMO001', 'notes', 'Quét mã VietQR thanh toán đợt 1 INV-DEMO-001'),
 JSON_ARRAY(
   JSON_OBJECT('allocationId', 101, 'invoiceId', 1, 'invoiceItemId', 1, 'itemType', 'SERVICE',  'itemTitle', 'Chụp phim X-Quang cận chóp (NanoPix)', 'lineOrder', 1, 'amount', 150000.00, 'createdAt', DATE_FORMAT(NOW(), '%Y-%m-%dT09:40:00')),
   JSON_OBJECT('allocationId', 102, 'invoiceId', 1, 'invoiceItemId', 2, 'itemType', 'SERVICE',  'itemTitle', 'Nhổ răng khôn hàm dưới lệch ngầm (Piezotome)', 'lineOrder', 2, 'amount', 2250000.00, 'createdAt', DATE_FORMAT(NOW(), '%Y-%m-%dT09:40:00')),
   JSON_OBJECT('allocationId', 103, 'invoiceId', 1, 'invoiceItemId', 3, 'itemType', 'MEDICINE', 'itemTitle', 'Augmentin 625mg (Amoxicillin + Clavulanic)', 'lineOrder', 3, 'amount', 252000.00, 'createdAt', DATE_FORMAT(NOW(), '%Y-%m-%dT09:40:00')),
   JSON_OBJECT('allocationId', 104, 'invoiceId', 1, 'invoiceItemId', 4, 'itemType', 'MEDICINE', 'itemTitle', 'Efferalgan 500mg (Paracetamol sủi)', 'lineOrder', 4, 'amount', 60000.00, 'createdAt', DATE_FORMAT(NOW(), '%Y-%m-%dT09:40:00'))
 ),
 'COMPLETED', 7, 7, CONCAT(CURDATE(), ' 09:40:00')),

(2, 'TT-2026-0002', 1, 'IN', 'PATIENT_PAYMENT', 'CASH', 2000000.00,
 2, 6, NULL, 8, NULL,
 JSON_OBJECT('notes', 'Thu đợt 1 tiền mặt bọc sứ răng 24 (Trần Ngọc Bích)'),
 JSON_ARRAY(JSON_OBJECT('allocationId', 201, 'invoiceId', 2, 'invoiceItemId', 5, 'itemType', 'SERVICE', 'itemTitle', 'Bọc răng sứ toàn sứ Zirconia HT (Đức)', 'lineOrder', 1, 'amount', 2000000.00, 'createdAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 10 DAY), '%Y-%m-%dT10:30:00'))),
 'COMPLETED', 8, 8, DATE_SUB(NOW(), INTERVAL 10 DAY)),

(3, 'TT-2026-0003', 1, 'IN', 'PATIENT_PAYMENT', 'CARD', 2200000.00,
 4, 7, NULL, 7, NULL,
 JSON_OBJECT('transactionRef', 'POS-778899', 'notes', 'Quẹt thẻ POS thanh toán tẩy trắng răng Laser'),
 JSON_ARRAY(JSON_OBJECT('allocationId', 301, 'invoiceId', 4, 'invoiceItemId', 7, 'itemType', 'SERVICE', 'itemTitle', 'Tẩy trắng răng công nghệ Laser Whitening', 'lineOrder', 1, 'amount', 2200000.00, 'createdAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 5 DAY), '%Y-%m-%dT15:10:00'))),
 'COMPLETED', 7, 7, DATE_SUB(NOW(), INTERVAL 5 DAY)),

(4, 'TT-TD-0004', 2, 'IN', 'PATIENT_PAYMENT', 'BANK_TRANSFER', 1800000.00,
 5, 8, NULL, 7, NULL,
 JSON_OBJECT('bankAccountId', 3, 'bankBin', '970422', 'bankName', 'MB Bank', 'bankAccountNumber', '0909888777666', 'transactionRef', 'MB2026TD004', 'notes', 'Chuyển khoản đợt 1 tại Cơ sở Thủ Đức'),
 JSON_ARRAY(
   JSON_OBJECT('allocationId', 401, 'invoiceId', 5, 'invoiceItemId', 8, 'itemType', 'SERVICE', 'itemTitle', 'Cạo vôi răng & đánh bóng siêu âm', 'lineOrder', 1, 'amount', 300000.00, 'createdAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 3 DAY), '%Y-%m-%dT11:00:00')),
   JSON_OBJECT('allocationId', 402, 'invoiceId', 5, 'invoiceItemId', 9, 'itemType', 'SERVICE', 'itemTitle', 'Nhổ răng khôn hàm dưới lệch ngầm (Piezotome)', 'lineOrder', 2, 'amount', 1500000.00, 'createdAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 3 DAY), '%Y-%m-%dT11:00:00'))
 ),
 'COMPLETED', 7, 7, DATE_SUB(NOW(), INTERVAL 3 DAY)),

(5, 'TT-2026-0005', 1, 'IN', 'PATIENT_PAYMENT', 'BANK_TRANSFER', 10000000.00,
 6, 4, NULL, 7, NULL,
 JSON_OBJECT('bankAccountId', 1, 'bankBin', '970436', 'bankName', 'Vietcombank', 'bankAccountNumber', '0071001234567', 'transactionRef', 'VCB-IMP-006', 'notes', 'Chuyển khoản cấy ghép Implant răng 46'),
 JSON_ARRAY(JSON_OBJECT('allocationId', 501, 'invoiceId', 6, 'invoiceItemId', 10, 'itemType', 'SERVICE', 'itemTitle', 'Cấy ghép trụ Implant Osstem Hàn Quốc', 'lineOrder', 1, 'amount', 10000000.00)),
 'COMPLETED', 7, 7, DATE_SUB(NOW(), INTERVAL 25 DAY)),

(6, 'TT-2026-0006', 1, 'IN', 'PATIENT_PAYMENT', 'WALLET_DEPOSIT', 4000000.00,
 6, 4, NULL, 7, NULL,
 JSON_OBJECT('notes', 'Cấn trừ từ Ví đặt cọc của anh Lê Minh Quân cho hóa đơn Implant'),
 JSON_ARRAY(JSON_OBJECT('allocationId', 601, 'invoiceId', 6, 'invoiceItemId', 10, 'itemType', 'SERVICE', 'itemTitle', 'Cấy ghép trụ Implant Osstem Hàn Quốc', 'lineOrder', 1, 'amount', 4000000.00)),
 'COMPLETED', 7, 7, DATE_SUB(NOW(), INTERVAL 25 DAY)),

(7, 'TT-TD-0007', 2, 'IN', 'PATIENT_PAYMENT', 'CASH', 4500000.00,
 7, 8, NULL, 7, NULL,
 JSON_OBJECT('notes', 'Thu tiền mặt bọc sứ răng 21 tại Thủ Đức'),
 JSON_ARRAY(JSON_OBJECT('allocationId', 701, 'invoiceId', 7, 'invoiceItemId', 11, 'itemType', 'SERVICE', 'itemTitle', 'Bọc răng sứ toàn sứ Zirconia HT (Đức)', 'lineOrder', 1, 'amount', 4500000.00)),
 'COMPLETED', 7, 7, DATE_SUB(NOW(), INTERVAL 22 DAY)),

-- B) ĐẶT CỌC VÍ BỆNH NHÂN (PATIENT_DEPOSIT)
(8,  'TU-COC-001', 1, 'IN', 'PATIENT_DEPOSIT', 'BANK_TRANSFER', 1500000.00,
 NULL, 1, NULL, 7, NULL,
 JSON_OBJECT('bankAccountId', 1, 'bankName', 'Vietcombank', 'transactionRef', 'COC-VY-01', 'notes', 'Đặt cọc giữ ưu đãi bọc sứ giai đoạn 2 (Đỗ Khánh Vy)'),
 JSON_ARRAY(), 'COMPLETED', 7, 7, DATE_SUB(NOW(), INTERVAL 2 DAY)),

(9,  'TU-COC-002', 1, 'IN', 'PATIENT_DEPOSIT', 'VIETQR', 3000000.00,
 NULL, 2, NULL, 7, NULL,
 JSON_OBJECT('bankAccountId', 1, 'bankName', 'Vietcombank', 'transactionRef', 'COC-KIET-01', 'notes', 'Nạp ví đặt cọc phác đồ nội nha & bọc sứ (Trương Tuấn Kiệt)'),
 JSON_ARRAY(), 'COMPLETED', 7, 7, DATE_SUB(NOW(), INTERVAL 4 DAY)),

(10, 'TU-COC-003', 1, 'IN', 'PATIENT_DEPOSIT', 'BANK_TRANSFER', 9000000.00,
 NULL, 4, NULL, 7, NULL,
 JSON_OBJECT('bankAccountId', 1, 'bankName', 'Vietcombank', 'transactionRef', 'COC-QUAN-01', 'notes', 'Nạp ví đặt cọc gói VIP Implant & Sứ (Lê Minh Quân – đã dùng 4tr, còn 5tr)'),
 JSON_ARRAY(), 'COMPLETED', 7, 7, DATE_SUB(NOW(), INTERVAL 28 DAY)),

(11, 'TU-COC-004', 1, 'IN', 'PATIENT_DEPOSIT', 'CASH', 2000000.00,
 NULL, 6, NULL, 8, NULL,
 JSON_OBJECT('notes', 'Đặt cọc tiền mặt vào ví bệnh nhân Trần Ngọc Bích'),
 JSON_ARRAY(), 'COMPLETED', 8, 8, DATE_SUB(NOW(), INTERVAL 6 DAY)),

(12, 'TU-COC-005', 2, 'IN', 'PATIENT_DEPOSIT', 'BANK_TRANSFER', 1000000.00,
 NULL, 8, NULL, 7, NULL,
 JSON_OBJECT('bankAccountId', 3, 'bankName', 'MB Bank', 'transactionRef', 'COC-HUY-TD', 'notes', 'Đặt cọc tại Cơ sở Thủ Đức (Hoàng Gia Huy)'),
 JSON_ARRAY(), 'COMPLETED', 7, 7, DATE_SUB(NOW(), INTERVAL 3 DAY)),

-- C) HOÀN TIỀN MẪU (PATIENT_REFUND)
(13, 'HT-2026-0001', 1, 'OUT', 'PATIENT_REFUND', 'BANK_TRANSFER', 300000.00,
 NULL, 7, NULL, 7, NULL,
 JSON_OBJECT('reason', 'Hoàn trả chênh lệch đặt cọc dịch vụ chăm sóc định kỳ', 'reduceInvoiceTotal', false, 'notes', 'Đã chuyển khoản hoàn lại cho khách Vũ Đức Thịnh'),
 JSON_ARRAY(), 'COMPLETED', 7, 1, DATE_SUB(NOW(), INTERVAL 4 DAY)),

-- D) CHI PHÍ VẬN HÀNH (OPERATING_EXPENSE - Q1 & Thủ Đức, tháng trước & tháng này)
(14, 'CP-2026-0001', 1, 'OUT', 'OPERATING_EXPENSE', 'BANK_TRANSFER', 25000000.00,
 NULL, NULL, NULL, 7, NULL,
 JSON_OBJECT('expenseCategory', 'Thuê mặt bằng', 'expenseDate', DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 20 DAY), '%Y-%m-%d'), 'recipientName', 'Công ty BĐS Bến Thành', 'expenseSourceType', 'MANUAL', 'description', 'Tiền thuê mặt bằng Cơ sở Quận 1 tháng trước'),
 JSON_ARRAY(), 'COMPLETED', 7, 1, DATE_SUB(NOW(), INTERVAL 20 DAY)),

(15, 'CP-2026-0002', 1, 'OUT', 'OPERATING_EXPENSE', 'BANK_TRANSFER', 4200000.00,
 NULL, NULL, NULL, 7, NULL,
 JSON_OBJECT('expenseCategory', 'Điện nước & Tiện ích', 'expenseDate', DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 4 DAY), '%Y-%m-%d'), 'recipientName', 'EVN TP.HCM & Sawaco', 'expenseSourceType', 'MANUAL', 'description', 'Tiền điện, nước và Internet cáp quang Cơ sở Quận 1'),
 JSON_ARRAY(), 'COMPLETED', 7, 1, DATE_SUB(NOW(), INTERVAL 4 DAY)),

(16, 'CP-2026-0003', 1, 'OUT', 'OPERATING_EXPENSE', 'CASH', 1850000.00,
 NULL, NULL, NULL, 8, NULL,
 JSON_OBJECT('expenseCategory', 'Vật tư tiêu hao & Vệ sinh', 'expenseDate', DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 2 DAY), '%Y-%m-%d'), 'recipientName', 'Nhà cung cấp Khử khuẩn Y tế Sài Gòn', 'expenseSourceType', 'MANUAL', 'description', 'Dung dịch hấp tiệt trùng, găng tay, khẩu trang y tế và ly giấy'),
 JSON_ARRAY(), 'COMPLETED', 8, 7, DATE_SUB(NOW(), INTERVAL 2 DAY)),

(17, 'CP-2026-0004', 1, 'OUT', 'OPERATING_EXPENSE', 'BANK_TRANSFER', 6500000.00,
 NULL, NULL, NULL, 7, NULL,
 JSON_OBJECT('expenseCategory', 'Marketing & Quảng cáo', 'expenseDate', DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 6 DAY), '%Y-%m-%d'), 'recipientName', 'Agency Truyền thông SmileAds', 'expenseSourceType', 'MANUAL', 'description', 'Chiến dịch quảng cáo Facebook/Google Bọc răng sứ & Implant'),
 JSON_ARRAY(), 'COMPLETED', 7, 1, DATE_SUB(NOW(), INTERVAL 6 DAY)),

(18, 'CP-TD-0005', 2, 'OUT', 'OPERATING_EXPENSE', 'BANK_TRANSFER', 16000000.00,
 NULL, NULL, NULL, 7, NULL,
 JSON_OBJECT('expenseCategory', 'Thuê mặt bằng', 'expenseDate', DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 18 DAY), '%Y-%m-%d'), 'recipientName', 'Chủ nhà 245 Võ Văn Ngân', 'expenseSourceType', 'MANUAL', 'description', 'Tiền thuê mặt bằng Cơ sở Thủ Đức'),
 JSON_ARRAY(), 'COMPLETED', 7, 1, DATE_SUB(NOW(), INTERVAL 18 DAY)),

(19, 'CP-TD-0006', 2, 'OUT', 'OPERATING_EXPENSE', 'CASH', 2300000.00,
 NULL, NULL, NULL, 7, NULL,
 JSON_OBJECT('expenseCategory', 'Bảo trì thiết bị', 'expenseDate', DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 1 DAY), '%Y-%m-%d'), 'recipientName', 'Kỹ thuật Nha khoa Osstem VN', 'expenseSourceType', 'MANUAL', 'description', 'Bảo dưỡng định kỳ 2 ghế nha Osstem K3 tại Thủ Đức'),
 JSON_ARRAY(), 'COMPLETED', 7, 1, DATE_SUB(NOW(), INTERVAL 1 DAY)),

-- E) THANH TOÁN NHÀ CUNG CẤP (SUPPLIER_PAYMENT - đã trả 1 phần -> vẫn còn dư nợ để demo lập phiếu chi NCC!)
(20, 'PC-NCC-0001', 1, 'OUT', 'SUPPLIER_PAYMENT', 'BANK_TRANSFER', 4200000.00,
 NULL, NULL, 1, 7, NULL,
 JSON_OBJECT('receiptMovementId', 1, 'receiptCode', 'PN-2026-0001', 'paymentDate', DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 14 DAY), '%Y-%m-%d'), 'referenceNo', 'UNC-MK-001', 'bankName', 'ACB', 'bankAccountNumber', '889900112233', 'notes', 'Thanh toán đợt 1 phiếu nhập PN-2026-0001 Công ty Dược Minh Khang'),
 JSON_ARRAY(), 'COMPLETED', 7, 1, DATE_SUB(NOW(), INTERVAL 14 DAY)),

(21, 'PC-NCC-0002', 1, 'OUT', 'SUPPLIER_PAYMENT', 'BANK_TRANSFER', 4500000.00,
 NULL, NULL, 2, 7, NULL,
 JSON_OBJECT('receiptMovementId', 4, 'receiptCode', 'PN-2026-0003', 'paymentDate', DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 7 DAY), '%Y-%m-%d'), 'referenceNo', 'UNC-AP-001', 'bankName', 'Vietcombank', 'bankAccountNumber', '0071005544332', 'notes', 'Thanh toán một phần lô thuốc tê & Composite cho Vật tư An Phát'),
 JSON_ARRAY(), 'COMPLETED', 7, 1, DATE_SUB(NOW(), INTERVAL 7 DAY)),

-- F) TẠM ỨNG LƯƠNG (SALARY_ADVANCE: 1 SETTLED tháng trước, 1 PAID sẵn sàng cấn trừ kỳ lương này, 1 PENDING để demo duyệt!)
(22, 'TU-LUONG-001', 1, 'OUT', 'SALARY_ADVANCE', 'BANK_TRANSFER', 2000000.00,
 NULL, NULL, NULL, 2, 1,
 JSON_OBJECT('reason', 'Tạm ứng chi phí gia đình tháng trước', 'notes', 'Đã cấn trừ hết vào kỳ lương tháng trước', 'allocatedAmount', 2000000, 'remainingAmount', 0, 'approvedAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 20 DAY), '%Y-%m-%dT09:00:00'), 'paidAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 19 DAY), '%Y-%m-%dT10:00:00')),
 JSON_ARRAY(JSON_OBJECT('allocationId', 2201, 'payrollId', 1, 'status', 'SETTLED', 'amount', 2000000.00, 'notes', 'Cấn trừ vào lương tháng trước')),
 'SETTLED', 7, 1, DATE_SUB(NOW(), INTERVAL 19 DAY)),

(23, 'TU-LUONG-002', 1, 'OUT', 'SALARY_ADVANCE', 'BANK_TRANSFER', 3000000.00,
 NULL, NULL, NULL, 2, NULL,
 JSON_OBJECT('reason', 'Tạm ứng giữa tháng BS. Nguyễn Minh Khôi', 'notes', 'Đã chi tiền, chờ tự động cấn trừ vào kỳ lương tháng này', 'allocatedAmount', 0, 'remainingAmount', 3000000, 'approvedAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 3 DAY), '%Y-%m-%dT09:00:00'), 'paidAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 3 DAY), '%Y-%m-%dT14:00:00')),
 JSON_ARRAY(),
 'PAID', 7, 1, DATE_SUB(NOW(), INTERVAL 3 DAY)),

(24, 'TU-LUONG-003', 1, 'OUT', 'SALARY_ADVANCE', 'CASH', 2000000.00,
 NULL, NULL, NULL, 5, NULL,
 JSON_OBJECT('reason', 'Tạm ứng hỗ trợ học phí chuyên môn Điều dưỡng', 'notes', 'Chờ kế toán/quản trị duyệt & chi tạm ứng', 'allocatedAmount', 0, 'remainingAmount', 2000000),
 JSON_ARRAY(),
 'PENDING', 7, NULL, DATE_SUB(NOW(), INTERVAL 1 DAY)),

-- G) CHI TRẢ BẢNG LƯƠNG THÁNG TRƯỚC (PAYROLL_PAYOUT)
(25, 'CL-2026-0001', 1, 'OUT', 'PAYROLL_PAYOUT', 'BANK_TRANSFER', 27485000.00,
 NULL, NULL, NULL, 2, 1,
 JSON_OBJECT('bankName', 'Vietcombank', 'transactionRef', 'LUONG-BS001-T1', 'notes', 'Chi trả thực lĩnh lương tháng trước BS. Khôi'),
 JSON_ARRAY(), 'COMPLETED', 7, 1, DATE_SUB(NOW(), INTERVAL 7 DAY)),

(26, 'CL-2026-0002', 1, 'OUT', 'PAYROLL_PAYOUT', 'BANK_TRANSFER', 34475000.00,
 NULL, NULL, NULL, 3, 2,
 JSON_OBJECT('bankName', 'Techcombank', 'transactionRef', 'LUONG-BS002-T1', 'notes', 'Chi trả thực lĩnh lương tháng trước BS. Nam'),
 JSON_ARRAY(), 'COMPLETED', 7, 1, DATE_SUB(NOW(), INTERVAL 7 DAY)),

-- H) PHÂN CHIA LỢI NHUẬN CHỦ SỞ HỮU (OWNER_DISTRIBUTION: 1 PAID tháng trước + 1 SUBMITTED tháng này để demo Duyệt & Chi!)
(27, 'PP-2026-0001', 1, 'OUT', 'OWNER_DISTRIBUTION', 'BANK_TRANSFER', 32000000.00,
 NULL, NULL, NULL, 1, NULL,
 JSON_OBJECT(
   'companyWide', false,
   'month', MONTH(DATE_SUB(CURDATE(), INTERVAL 1 MONTH)),
   'year', YEAR(DATE_SUB(CURDATE(), INTERVAL 1 MONTH)),
   'distributableAmount', 40000000, 'retainedAmount', 8000000, 'totalDistributedAmount', 32000000,
   'basisNotes', 'Trích 20% lợi nhuận ròng giữ lại tái đầu tư thiết bị; chia 80% theo tỷ lệ góp vốn 60/40.',
   'submittedByStaffId', 7, 'submittedByStaffName', 'Phạm Khánh Linh', 'submittedAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 8 DAY), '%Y-%m-%dT10:00:00'),
   'approvedByStaffId', 1, 'approvedByStaffName', 'BS. CKII Đặng Quốc Cường', 'approvedAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 8 DAY), '%Y-%m-%dT14:00:00'),
   'paidByStaffId', 7, 'paidByStaffName', 'Phạm Khánh Linh', 'paidAt', DATE_FORMAT(DATE_SUB(NOW(), INTERVAL 7 DAY), '%Y-%m-%dT16:00:00'),
   'paymentReference', 'COTUC-Q1-T1'
 ),
 JSON_ARRAY(
   JSON_OBJECT('allocationId', 1, 'recipientStaffId', 1, 'recipientStaffCode', 'GD-001', 'recipientStaffName', 'BS. CKII Đặng Quốc Cường', 'percentage', 60.00, 'amount', 19200000.00, 'notes', 'Cổ đông sáng lập 60%'),
   JSON_OBJECT('allocationId', 2, 'recipientStaffId', 3, 'recipientStaffCode', 'BS-002', 'recipientStaffName', 'BS. CKI Lê Hoàng Nam', 'percentage', 40.00, 'amount', 12800000.00, 'notes', 'Cổ đông chuyên môn 40%')
 ),
 'PAID', 7, 1, DATE_SUB(NOW(), INTERVAL 7 DAY)),

(28, 'PP-2026-0002', 1, 'OUT', 'OWNER_DISTRIBUTION', 'BANK_TRANSFER', 24000000.00,
 NULL, NULL, NULL, 1, NULL,
 JSON_OBJECT(
   'companyWide', false,
   'month', MONTH(CURDATE()),
   'year', YEAR(CURDATE()),
   'distributableAmount', 30000000, 'retainedAmount', 6000000, 'totalDistributedAmount', 24000000,
   'basisNotes', 'Đề xuất tạm chia lợi nhuận kỳ hiện tại – giữ lại 6.000.000đ quỹ dự phòng bảo trì.',
   'submittedByStaffId', 7, 'submittedByStaffName', 'Phạm Khánh Linh', 'submittedAt', DATE_FORMAT(NOW(), '%Y-%m-%dT09:00:00')
 ),
 JSON_ARRAY(
   JSON_OBJECT('allocationId', 1, 'recipientStaffId', 1, 'recipientStaffCode', 'GD-001', 'recipientStaffName', 'BS. CKII Đặng Quốc Cường', 'percentage', 60.00, 'amount', 14400000.00, 'notes', 'Cổ đông sáng lập 60%'),
   JSON_OBJECT('allocationId', 2, 'recipientStaffId', 3, 'recipientStaffCode', 'BS-002', 'recipientStaffName', 'BS. CKI Lê Hoàng Nam', 'percentage', 40.00, 'amount', 9600000.00, 'notes', 'Cổ đông chuyên môn 40%')
 ),
 'SUBMITTED', 7, NULL, NOW()),

-- Phiếu chi tự động đồng bộ cho tạm ứng lương TU-LUONG-002 (khớp hành vi SalaryAdvanceServiceImpl.payAdvance)
(29, 'CP-TU-0002', 1, 'OUT', 'OPERATING_EXPENSE', 'BANK_TRANSFER', 3000000.00,
 NULL, NULL, NULL, 7, NULL,
 JSON_OBJECT('expenseCategory', 'Tạm ứng lương', 'expenseDate', DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 3 DAY), '%Y-%m-%d'), 'recipientName', 'BS. CKI Nguyễn Minh Khôi', 'expenseSourceType', 'SALARY_ADVANCE', 'salaryAdvanceTxId', 23, 'description', 'Chi tạm ứng lương cho BS. CKI Nguyễn Minh Khôi (TU-LUONG-002)'),
 JSON_ARRAY(), 'COMPLETED', 7, 1, DATE_SUB(NOW(), INTERVAL 3 DAY));

-- ============================================================================
-- 24. MEDICAL ATTACHMENTS, CMS POSTS, CHAT, NOTIFICATIONS, AUDIT LOGS & ROLES
-- ============================================================================
INSERT INTO `medical_attachments` (
  `attachment_id`, `patient_id`, `visit_id`, `owner_type`, `owner_id`,
  `category_tag`, `tooth_numbers`, `file_name`, `file_url`, `file_meta_json`, `uploaded_by_user_id`
) VALUES
(1, 1, 1, 'PARACLINICAL', 1, 'XRAY_PERIAPICAL', '48', 'XRAY_NP_DEMO_0001.jpg', '/uploads/nanopix/XRAY_NP_20261202_0001.jpg',
 JSON_OBJECT('mimeType', 'image/jpeg', 'byteSize', 245760, 'notes', 'Phim X-Quang cận chóp răng 48'), 3);

INSERT INTO `cms_posts` (
  `post_id`, `parent_post_id`, `post_type`, `author_user_id`, `patient_id`, `service_id`, `visit_id`,
  `slug`, `title`, `content_body`, `rating`, `like_count`, `post_meta_json`, `status`, `published_at`
) VALUES
(1, NULL, 'NEWS_ARTICLE', 1, NULL, NULL, NULL,
 'cham-soc-rang-mieng-sau-boc-su-zirconia',
 '5 lưu ý vàng giúp răng sứ Zirconia bền đẹp trên 15 năm',
 '<p>Răng toàn sứ Zirconia có độ chịu lực cao và thẩm mỹ tự nhiên. Tuy nhiên, tái khám cạo vôi định kỳ 6 tháng/lần và dùng chỉ nha khoa mỗi ngày sẽ giúp bảo vệ nướu và kéo dài tuổi thọ phục hình tối đa.</p>',
 NULL, 18, JSON_OBJECT('summary', 'Hướng dẫn chăm sóc răng sứ chuẩn nha khoa từ BS. CKI Nguyễn Minh Khôi.'), 'PUBLISHED', NOW()),
(2, NULL, 'SERVICE_REVIEW', 10, 1, 7, 1,
 NULL, 'Nhổ răng khôn rất êm, quy trình rõ ràng',
 'Bác sĩ Nam làm nhẹ tay, bảng giá minh bạch, thanh toán quét mã VietQR rất nhanh gọn.',
 5, 6, JSON_OBJECT('verifiedVisit', true), 'PUBLISHED', NOW());

INSERT INTO `chat_conversations` (
  `conversation_id`, `conversation_code`, `branch_id`, `patient_id`, `profile_id`, `customer_user_id`, `user_id`,
  `assigned_staff_id`, `channel`, `status`, `user_states_json`, `handover_logs_json`, `last_message_at`
) VALUES
(1, 'CHAT-DEMO-001', 1, 1, 1, 10, 10, 6, 'WEB_WIDGET', 'STAFF_HANDLING',
 JSON_OBJECT('10', JSON_OBJECT('pinned', false, 'muted', false), '6', JSON_OBJECT('pinned', false, 'muted', false)),
 JSON_ARRAY(), NOW());

INSERT INTO `chat_messages` (
  `message_id`, `conversation_id`, `sender_user_id`, `sender_id`, `sender_type`, `message_type`,
  `content`, `message_text`, `is_read`, `attachments_json`, `read_by_json`, `sent_at`
) VALUES
(1, 1, 10, 10, 'PATIENT', 'TEXT', 'Chào phòng khám, em muốn hỏi khi nào qua cắt chỉ răng 48 ạ?', 'Chào phòng khám, em muốn hỏi khi nào qua cắt chỉ răng 48 ạ?', 1, JSON_ARRAY(), JSON_OBJECT(), DATE_SUB(NOW(), INTERVAL 15 MINUTE)),
(2, 1, 6, 6, 'STAFF', 'TEXT', 'Chào chị Khánh Vy, phòng khám đã đặt lịch hẹn cắt chỉ sau 7 ngày lúc 09:00 với BS. Nam cho chị rồi ạ!', 'Chào chị Khánh Vy, phòng khám đã đặt lịch hẹn cắt chỉ sau 7 ngày lúc 09:00 với BS. Nam cho chị rồi ạ!', 1, JSON_ARRAY(), JSON_OBJECT(), DATE_SUB(NOW(), INTERVAL 10 MINUTE));

INSERT INTO `system_notifications` (
  `notification_id`, `user_id`, `title`, `message`, `notification_type`,
  `is_read`, `task_id`, `branch_id`, `priority_level`, `action_url`
) VALUES
(1, 2, 'Bệnh nhân Trương Tuấn Kiệt đang chờ tiếp tục Nội nha',
 'Phim X-Quang răng 36 đã hoàn tất. Mời BS. Khôi tiếp tục bước 2 quy trình điều trị tủy.',
 'LAB_RESULT', 0, NULL, 1, 'HIGH', '/doctor/daily-visits'),
(2, 7, '2 lượt khám mới chờ lập hóa đơn tại Cơ sở Quận 1',
 'Bệnh nhân Lê Minh Quân (Bọc sứ + Đơn thuốc) và Phạm Hoàng Anh đã hoàn tất thủ thuật.',
 'SYSTEM', 0, NULL, 1, 'NORMAL', '/finance/payments');

INSERT INTO `audit_logs` (
  `audit_id`, `branch_id`, `actor_user_id`, `entity_type`, `entity_id`,
  `action_code`, `ip_address`, `before_state_json`, `after_state_json`, `metadata_json`
) VALUES
(1, 1, 7, 'INVOICE', 1, 'INVOICE_CONFIRMED', '127.0.0.1',
 JSON_OBJECT('paymentStatus', 'UNPAID'), JSON_OBJECT('paymentStatus', 'PAID', 'amount', 2712000),
 JSON_OBJECT('method', 'VIETQR')),
(2, 1, 3, 'VISIT', 1, 'EMR_SIGNED_LOCKED', '127.0.0.1',
 JSON_OBJECT('emrStatus', 'DRAFT'), JSON_OBJECT('emrStatus', 'SIGNED_LOCKED', 'version', 1),
 JSON_OBJECT('visitCode', 'V-DEMO-001')),
(3, NULL, 1, 'WORKFLOW_FRAME_FIELDS', 3, 'SAVE_FRAME_FIELDS', '127.0.0.1',
 NULL,
 CAST('[{"id":"workingLengthMm","label":"Chiều dài làm việc (mm)","type":"text","placeholder":"VD: 20.5 mm (MB), 21.0 mm (D)","options":[]},{"id":"irrigantSolution","label":"Dung dịch bơm rửa","type":"text","placeholder":"NaOCl 2.5% + EDTA 17%","options":[]}]' AS JSON),
 JSON_OBJECT('frameKey', 'ENDODONTICS')),
(4, NULL, 1, 'WORKFLOW_FRAME_FIELDS', 5, 'SAVE_FRAME_FIELDS', '127.0.0.1',
 NULL,
 CAST('[{"id":"vitaShade","label":"Màu răng Vita 3D","type":"text","placeholder":"VD: A2 / 2M1","options":[]},{"id":"marginType","label":"Đường hoàn tất","type":"text","placeholder":"Bờ vai / Bờ cong","options":[]}]' AS JSON),
 JSON_OBJECT('frameKey', 'PROSTHETICS_LABO'));

-- 38. ROLES (6 vai trò chuẩn đầy đủ quyền - tự tạo bảng nếu thiếu)
CREATE TABLE IF NOT EXISTS `roles` (
  `role_id`          BIGINT       NOT NULL,
  `role_code`        VARCHAR(50)  NOT NULL,
  `primary_role`     ENUM('ADMIN','DOCTOR','RECEPTIONIST','ACCOUNTANT','INVENTORY_MANAGER','PATIENT') NOT NULL,
  `display_name`     VARCHAR(100) NOT NULL,
  `description`      VARCHAR(255) DEFAULT NULL,
  `permissions_json` JSON         NOT NULL,
  `is_system`        TINYINT(1)   NOT NULL DEFAULT 1,
  `is_active`        TINYINT(1)   NOT NULL DEFAULT 1,
  `updated_at`       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`role_id`),
  UNIQUE KEY `uk_roles_code` (`role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO `roles` (
  `role_id`, `role_code`, `primary_role`, `display_name`, `description`, `permissions_json`, `is_system`, `is_active`
) VALUES
(1, 'ADMIN', 'ADMIN', 'Quản trị hệ thống', 'Toàn quyền quản trị hệ thống, tài khoản, nhân sự và đa chi nhánh.',
 JSON_ARRAY('PATIENT_PROFILE_MANAGE','RECEPTION_MEMBERSHIPS','APPOINTMENT_MANAGE','RECEPTION_CHECKIN','APPOINTMENT_VIEW','RECEPTION_DISPATCH','CUSTOMER_CARE_MANAGE','CLINICAL_DAILY_VISITS','CLINICAL_WORKFLOWS','CLINICAL_DISPATCH','PRESCRIPTION_WRITE','TREATMENT_PLAN_MANAGE','CLINICAL_PHOTOS','CLINICAL_XRAY','MEDICAL_RECORD_VIEW','CLINICAL_LABO','LABO_SUPPLIERS','LABO_PRICING','FINANCE_DASHBOARD','INVOICE_CREATE','FINANCE_DEBT','FINANCE_DEPOSIT','REFUND_MANAGE','PAYMENT_COLLECT','FINANCE_EXPENSES','FINANCE_PAYROLL','FINANCE_PAYROLL_ADVANCES','FINANCE_COMMISSION_CONFIG','FINANCE_OWNER_DISTRIBUTIONS','INVENTORY_STOCK','INVENTORY_BATCHES','INVENTORY_RECEIPT','INVENTORY_ISSUE','INVENTORY_TRANSFER','INVENTORY_MATERIALS','INVENTORY_CATEGORIES','SUPPLIER_MANAGE','STAFF_MANAGE','SCHEDULE_MANAGE','HR_BRANCH_ATTENDANCE','HR_LEAVE_APPROVE','ACCOUNT_MANAGE','ROLE_MANAGE','SYSTEM_BANS','BRANCH_MANAGE','CATALOG_SERVICES','CATALOG_SERVICE_CATEGORIES','CATALOG_MEDICATIONS','CATALOG_ICD10','CATALOG_MEMBERSHIP_TIERS','CATALOG_PROMOTIONS','CATALOG_NEWS','NEWS_COMMENTS_MODERATE','SYSTEM_AUDIT','FINANCE_REPORTS','REPORT_FINANCIAL','REPORT_DEBTS','REPORT_OPERATIONAL'), 1, 1),
(2, 'BAC_SI', 'DOCTOR', 'Bác sĩ nha khoa', 'Khám lâm sàng, chẩn đoán ICD-10, lập phác đồ điều trị, kê đơn thuốc và xem lịch trực.',
 JSON_ARRAY('CLINICAL_DAILY_VISITS','CLINICAL_WORKFLOWS','CLINICAL_DISPATCH','PRESCRIPTION_WRITE','TREATMENT_PLAN_MANAGE','CLINICAL_PHOTOS','CLINICAL_XRAY','CLINICAL_LABO','LABO_SUPPLIERS','LABO_PRICING','MEDICAL_RECORD_VIEW','APPOINTMENT_VIEW','RECEPTION_MEMBERSHIPS','CUSTOMER_CARE_MANAGE','SCHEDULE_MY','HR_MY_ATTENDANCE','HR_LEAVE_REQUESTS'), 1, 1),
(3, 'LE_TAN', 'RECEPTIONIST', 'Lễ tân', 'Tiếp đón bệnh nhân, quản lý lịch hẹn, hồ sơ bệnh nhân, tra cứu hạng thẻ và CSKH.',
 JSON_ARRAY('PATIENT_PROFILE_MANAGE','RECEPTION_MEMBERSHIPS','APPOINTMENT_MANAGE','RECEPTION_CHECKIN','APPOINTMENT_VIEW','RECEPTION_DISPATCH','CUSTOMER_CARE_MANAGE','SCHEDULE_MY','HR_MY_ATTENDANCE'), 1, 1),
(4, 'KE_TOAN', 'ACCOUNTANT', 'Thu ngân / Kế toán', 'Quản lý hóa đơn viện phí, thu tiền, công nợ bệnh nhân, chi phí, lương và báo cáo tài chính.',
 JSON_ARRAY('FINANCE_DASHBOARD','INVOICE_CREATE','PAYMENT_COLLECT','FINANCE_DEPOSIT','FINANCE_DEBT','REFUND_MANAGE','FINANCE_EXPENSES','FINANCE_PAYROLL','FINANCE_PAYROLL_ADVANCES','FINANCE_COMMISSION_CONFIG','FINANCE_OWNER_DISTRIBUTIONS','FINANCE_REPORTS','REPORT_FINANCIAL','REPORT_DEBTS','REPORT_OPERATIONAL','SCHEDULE_MY','HR_MY_ATTENDANCE','HR_LEAVE_REQUESTS'), 1, 1),
(5, 'BENH_NHAN', 'PATIENT', 'Bệnh nhân', 'Tài khoản cổng thông tin bệnh nhân (đặt lịch hẹn trực tuyến, tra cứu hồ sơ khám cá nhân).',
 JSON_ARRAY(), 1, 1),
(6, 'QUAN_LY_KHO', 'INVENTORY_MANAGER', 'Quản lý Kho', 'Quản lý tồn kho vật tư, lô hạn dùng, phiếu nhập/xuất/điều chuyển và công nợ nhà cung cấp.',
 JSON_ARRAY('INVENTORY_STOCK','INVENTORY_BATCHES','INVENTORY_RECEIPT','INVENTORY_ISSUE','INVENTORY_TRANSFER','INVENTORY_MATERIALS','INVENTORY_CATEGORIES','SUPPLIER_MANAGE','SCHEDULE_MY','HR_MY_ATTENDANCE'), 1, 1);

SET FOREIGN_KEY_CHECKS = 1;
