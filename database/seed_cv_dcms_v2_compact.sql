-- ============================================================================
-- CV-DCMS (Cuong Viet Dental Clinic Management System)
-- Seed Data for Compact Relational Schema v2.1 (33 Tables)
-- Compatible 100% with database/cv_dcms_v2_compact.sql (MySQL 8.0+ / InnoDB)
-- Default password for all demo accounts: "12345678" (BCrypt cost 10)
-- ============================================================================

USE `cv_dcms_v2_compact`;
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ============================================================================
-- 1. branches
-- ============================================================================
INSERT INTO `branches` (
  `branch_id`, `branch_code`, `branch_name`, `address`, `phone`, `email`, `tax_code`,
  `bank_accounts_json`, `session_policies_json`, `room_transition_rules_json`, `is_active`
) VALUES
(
  1, 'CN-Q1', 'Cơ sở Quận 1 – Nguyễn Trãi', '128 Nguyễn Trãi, Phường Bến Thành, Quận 1, TP.HCM',
  '02839251234', 'q1@cuongvietdental.vn', '0316889901',
  JSON_ARRAY(
    JSON_OBJECT('accountId', 1, 'bankBin', '970436', 'bankName', 'Vietcombank', 'bankShortName', 'VCB', 'accountNumber', '0071001234567', 'accountHolderName', 'PHONG KHAM RHM CUONG VIET', 'isDefault', true, 'isActive', true)
  ),
  JSON_OBJECT(
    'windows', JSON_ARRAY(
      JSON_OBJECT('windowId', 1, 'preferredSession', 'MORNING', 'startTime', '08:00:00', 'endTime', '12:00:00', 'isActive', true),
      JSON_OBJECT('windowId', 2, 'preferredSession', 'AFTERNOON', 'startTime', '13:30:00', 'endTime', '17:30:00', 'isActive', true),
      JSON_OBJECT('windowId', 3, 'preferredSession', 'EVENING', 'startTime', '18:00:00', 'endTime', '21:30:00', 'isActive', true)
    ),
    'datePolicies', JSON_ARRAY()
  ),
  JSON_ARRAY(),
  1
),
(
  2, 'CN-TD', 'Cơ sở Thủ Đức – Võ Văn Ngân', '245 Võ Văn Ngân, Phường Linh Chiểu, TP. Thủ Đức, TP.HCM',
  '02838965566', 'thuduc@cuongvietdental.vn', '0316889902',
  JSON_ARRAY(
    JSON_OBJECT('accountId', 2, 'bankBin', '970422', 'bankName', 'MB Bank', 'bankShortName', 'MB', 'accountNumber', '0909888777666', 'accountHolderName', 'PHONG KHAM RHM CUONG VIET TD', 'isDefault', true, 'isActive', true)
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
-- 2. clinic_resources (Rooms, Dental Chairs, Equipments)
-- ============================================================================
INSERT INTO `clinic_resources` (
  `resource_id`, `branch_id`, `parent_resource_id`, `resource_type`, `resource_code`,
  `resource_name`, `room_category`, `is_exclusive`, `turnover_minutes`, `status`, `specs_json`
) VALUES
-- Rooms
(1, 1, NULL, 'ROOM', 'P101', 'Phòng Khám Tổng Quát 101', 'GENERAL', 0, 10, 'ACTIVE', JSON_OBJECT('floor', 1, 'areaM2', 28)),
(2, 1, NULL, 'ROOM', 'P102', 'Phòng Tiểu Phẫu & Implant 102', 'SURGERY', 1, 15, 'ACTIVE', JSON_OBJECT('floor', 1, 'areaM2', 32, 'uvSterilizer', true)),
(3, 1, NULL, 'ROOM', 'P103', 'Phòng Chụp Phim X-Quang 103', 'IMAGING', 1, 5, 'ACTIVE', JSON_OBJECT('floor', 1, 'leadShielded', true)),
(4, 2, NULL, 'ROOM', 'P201', 'Phòng Khám Tổng Quát 201', 'GENERAL', 0, 10, 'ACTIVE', JSON_OBJECT('floor', 1, 'areaM2', 26)),
-- Dental Chairs
(5, 1, 1, 'DENTAL_CHAIR', 'G101-01', 'Ghế điều trị 01 (P101)', 'GENERAL', 0, 5, 'AVAILABLE', JSON_OBJECT('brand', 'Osstem K3', 'serial', 'OSM-K3-001', 'lastMaintenance', '2026-10-15')),
(6, 1, 1, 'DENTAL_CHAIR', 'G101-02', 'Ghế điều trị 02 (P101)', 'GENERAL', 0, 5, 'AVAILABLE', JSON_OBJECT('brand', 'Osstem K3', 'serial', 'OSM-K3-002', 'lastMaintenance', '2026-10-15')),
(7, 1, 2, 'DENTAL_CHAIR', 'G102-01', 'Ghế Phẫu Thuật 01 (P102)', 'SURGERY', 1, 10, 'AVAILABLE', JSON_OBJECT('brand', 'Sirona Intego', 'serial', 'SIR-INT-01', 'lastMaintenance', '2026-11-01')),
(8, 2, 4, 'DENTAL_CHAIR', 'G201-01', 'Ghế điều trị 01 (P201)', 'GENERAL', 0, 5, 'AVAILABLE', JSON_OBJECT('brand', 'Osstem K3', 'serial', 'OSM-K3-003', 'lastMaintenance', '2026-11-05')),
-- Equipments
(9, 1, 3, 'EQUIPMENT', 'EQ-NANO-01', 'Cảm biến X-Quang NanoPix 1', 'IMAGING', 1, 5, 'ACTIVE', JSON_OBJECT('brand', 'Eighteeth', 'model', 'NanoPix 1', 'serial', 'NPX-2026-001')),
(10, 1, 2, 'EQUIPMENT', 'EQ-PIEZO-01', 'Máy nhổ răng siêu âm Piezotome', 'SURGERY', 1, 10, 'ACTIVE', JSON_OBJECT('brand', 'Acteon', 'model', 'Piezotome Cube', 'serial', 'PZT-2026-009'));

-- ============================================================================
-- 3. users (All 6 standard roles: ADMIN, DOCTOR, RECEPTIONIST, ACCOUNTANT, PATIENT, INVENTORY_MANAGER)
-- ============================================================================
INSERT INTO `users` (
  `user_id`, `username`, `email`, `phone_number`, `password_hash`, `primary_role`,
  `primary_branch_id`, `access_control_json`, `status`
) VALUES
(1, 'admin', 'admin@cuongvietdental.vn', '0901000001', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'ADMIN', NULL, JSON_OBJECT('extraRoles', JSON_ARRAY(), 'permissions', JSON_ARRAY('ALL')), 'ACTIVE'),
(2, 'kho_q1', 'kho.q1@cuongvietdental.vn', '0901000002', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'INVENTORY_MANAGER', 1, JSON_OBJECT('branchIds', JSON_ARRAY(1, 2)), 'ACTIVE'),
(3, 'bs_khoi', 'bs.khoi@cuongvietdental.vn', '0901000003', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'DOCTOR', 1, JSON_OBJECT('specialty', 'Răng Hàm Mặt – Phục hình'), 'ACTIVE'),
(4, 'bs_nam', 'bs.nam@cuongvietdental.vn', '0901000004', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'DOCTOR', 1, JSON_OBJECT('specialty', 'Tiểu phẫu & Implant'), 'ACTIVE'),
(5, 'bs_lan', 'bs.lan@cuongvietdental.vn', '0901000005', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'DOCTOR', 1, JSON_OBJECT('chairSupport', true), 'ACTIVE'),
(6, 'letan_phuong', 'letan.phuong@cuongvietdental.vn', '0901000006', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'RECEPTIONIST', 1, JSON_OBJECT('desk', 'Q1-DESK-01'), 'ACTIVE'),
(7, 'ketoan_linh', 'ketoan.linh@cuongvietdental.vn', '0901000007', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'ACCOUNTANT', 1, JSON_OBJECT('canApprovePayroll', true), 'ACTIVE'),
(8, 'letan_trang', 'letan.trang@cuongvietdental.vn', '0901000008', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'RECEPTIONIST', 1, JSON_OBJECT('channels', JSON_ARRAY('WEB_PORTAL', 'HOTLINE')), 'ACTIVE'),
(9, 'bn_khanhvy', 'khanhvy@gmail.com', '0909002001', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'PATIENT', 1, JSON_OBJECT('verified', true), 'ACTIVE'),
(10, 'bn_tuankiet', 'tuankiet@gmail.com', '0981110006', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'PATIENT', 1, JSON_OBJECT('verified', true), 'ACTIVE');

-- ============================================================================
-- 4. staff_profiles
-- ============================================================================
INSERT INTO `staff_profiles` (
  `staff_id`, `user_id`, `primary_branch_id`, `staff_code`, `full_name`, `gender`, `dob`,
  `phone_number`, `email`, `position_title`, `practice_license_no`, `base_salary`,
  `tax_insurance_profile_json`, `employment_profile_json`, `status`
) VALUES
(1, 2, 1, 'NV-MGR-01', 'Trần Quốc Bảo', 'MALE', '1986-04-12', '0901000002', 'manager.q1@cuongvietdental.vn', 'Quản lý chi nhánh', NULL, 22000000.00,
 JSON_OBJECT('taxCode', '8012345678', 'dependents', 1, 'socialInsurance', true),
 JSON_OBJECT('branches', JSON_ARRAY(1, 2), 'bankName', 'Vietcombank', 'accountNo', '0071009990001'), 'ACTIVE'),
(2, 3, 1, 'BS-001', 'BS. CKI Nguyễn Minh Khôi', 'MALE', '1988-08-20', '0901000003', 'bs.khoi@cuongvietdental.vn', 'Bác sĩ Chuyên khoa I', 'CCHN-HCM-019882', 30000000.00,
 JSON_OBJECT('taxCode', '8022345678', 'dependents', 2, 'socialInsurance', true),
 JSON_OBJECT('specialty', 'Phục hình & Tổng quát', 'branches', JSON_ARRAY(1), 'allowedServiceCodes', JSON_ARRAY('DV-KHAM', 'DV-CAOVOI', 'DV-BOCSU', 'DV-XQUANG')), 'ACTIVE'),
(3, 4, 1, 'BS-002', 'BS. CKI Lê Hoàng Nam', 'MALE', '1990-02-14', '0901000004', 'bs.nam@cuongvietdental.vn', 'Bác sĩ Tiểu phẫu – Implant', 'CCHN-HCM-024519', 32000000.00,
 JSON_OBJECT('taxCode', '8032345678', 'dependents', 1, 'socialInsurance', true),
 JSON_OBJECT('specialty', 'Tiểu phẫu & Implant', 'branches', JSON_ARRAY(1, 2), 'allowedServiceCodes', JSON_ARRAY('DV-KHAM', 'DV-NHORANG', 'DV-IMPLANT', 'DV-XQUANG')), 'ACTIVE'),
(4, 5, 1, 'DD-001', 'Nguyễn Thị Ngọc Lan', 'FEMALE', '1997-06-18', '0901000005', 'dd.lan@cuongvietdental.vn', 'Điều dưỡng nha khoa', 'CCHN-DD-098211', 11000000.00,
 JSON_OBJECT('taxCode', '8042345678', 'dependents', 0, 'socialInsurance', true),
 JSON_OBJECT('branches', JSON_ARRAY(1)), 'ACTIVE'),
(5, 6, 1, 'LT-001', 'Lê Phương Thảo', 'FEMALE', '1998-11-05', '0901000006', 'letan.phuong@cuongvietdental.vn', 'Lễ tân tiếp đón', NULL, 10500000.00,
 JSON_OBJECT('taxCode', '8052345678', 'dependents', 0, 'socialInsurance', true),
 JSON_OBJECT('branches', JSON_ARRAY(1)), 'ACTIVE'),
(6, 7, 1, 'KT-001', 'Phạm Khánh Linh', 'FEMALE', '1993-09-22', '0901000007', 'ketoan.linh@cuongvietdental.vn', 'Kế toán tổng hợp', NULL, 15000000.00,
 JSON_OBJECT('taxCode', '8062345678', 'dependents', 1, 'socialInsurance', true),
 JSON_OBJECT('branches', JSON_ARRAY(1, 2)), 'ACTIVE'),
(7, 8, 1, 'CS-001', 'Võ Thu Trang', 'FEMALE', '1999-03-10', '0901000008', 'cskh.trang@cuongvietdental.vn', 'Chuyên viên CSKH', NULL, 10000000.00,
 JSON_OBJECT('taxCode', '8072345678', 'dependents', 0, 'socialInsurance', true),
 JSON_OBJECT('branches', JSON_ARRAY(1)), 'ACTIVE');

-- ============================================================================
-- 5a. work_shifts
-- ============================================================================
INSERT INTO `work_shifts` (
  `work_shift_id`, `branch_id`, `shift_code`, `shift_name`, `start_time`, `end_time`, `is_active`
) VALUES
(1, 1, 'MORNING', 'Ca Sáng (08:00 - 12:00)', '08:00:00', '12:00:00', 1),
(2, 1, 'AFTERNOON', 'Ca Chiều (13:30 - 17:30)', '13:30:00', '17:30:00', 1),
(3, 1, 'EVENING', 'Ca Tối (18:00 - 20:30)', '18:00:00', '20:30:00', 1),
(4, 2, 'MORNING', 'Ca Sáng (08:00 - 12:00)', '08:00:00', '12:00:00', 1),
(5, 2, 'AFTERNOON', 'Ca Chiều (13:30 - 17:30)', '13:30:00', '17:30:00', 1),
(6, 2, 'EVENING', 'Ca Tối (18:00 - 20:30)', '18:00:00', '20:30:00', 1);

-- ============================================================================
-- 5. staff_shifts
-- ============================================================================
INSERT INTO `staff_shifts` (
  `shift_id`, `branch_id`, `staff_id`, `work_shift_id`, `room_resource_id`, `chair_resource_id`,
  `shift_date`, `shift_code`, `start_time`, `end_time`, `actual_check_in`,
  `attendance_status`, `status`, `notes`
) VALUES
(1, 1, 2, 1, 1, 5, CURDATE(), 'MORNING', '00:00:00', '12:00:00', CONCAT(CURDATE(), ' 07:52:00'), 'CHECKED_IN', 'ACTIVE', 'Ca sáng BS Khôi – P101 Ghế 01'),
(2, 1, 2, 2, 1, 5, CURDATE(), 'AFTERNOON', '12:00:00', '18:00:00', CONCAT(CURDATE(), ' 12:00:00'), 'CHECKED_IN', 'ACTIVE', 'Ca chiều BS Khôi – P101 Ghế 01'),
(8, 1, 2, 3, 1, 5, CURDATE(), 'EVENING', '18:00:00', '23:59:59', CONCAT(CURDATE(), ' 18:00:00'), 'CHECKED_IN', 'ACTIVE', 'Ca tối BS Khôi – P101 Ghế 01'),
(3, 1, 3, 1, 2, 7, CURDATE(), 'MORNING', '00:00:00', '12:00:00', CONCAT(CURDATE(), ' 07:55:00'), 'CHECKED_IN', 'ACTIVE', 'Ca sáng BS Nam – P102 Ghế Phẫu Thuật'),
(6, 1, 3, 2, 2, 7, CURDATE(), 'AFTERNOON', '12:00:00', '18:00:00', CONCAT(CURDATE(), ' 12:00:00'), 'CHECKED_IN', 'ACTIVE', 'Ca chiều BS Nam – P102 Ghế Phẫu Thuật'),
(7, 1, 3, 3, 2, 7, CURDATE(), 'EVENING', '18:00:00', '23:59:59', CONCAT(CURDATE(), ' 18:00:00'), 'CHECKED_IN', 'ACTIVE', 'Ca tối BS Nam – P102 Ghế Phẫu Thuật'),
(4, 1, 4, NULL, 1, 5, CURDATE(), 'FULL_DAY', '08:00:00', '17:30:00', CONCAT(CURDATE(), ' 07:45:00'), 'CHECKED_IN', 'ACTIVE', 'Điều dưỡng hỗ trợ P101'),
(5, 1, 5, NULL, NULL, NULL, CURDATE(), 'FULL_DAY', '08:00:00', '17:30:00', CONCAT(CURDATE(), ' 07:40:00'), 'CHECKED_IN', 'ACTIVE', 'Lễ tân quầy Q1');

-- ============================================================================
-- 6. leave_requests
-- ============================================================================
INSERT INTO `leave_requests` (
  `leave_id`, `staff_id`, `branch_id`, `leave_type`, `start_date`, `end_date`,
  `shift_scope`, `reason`, `status`, `approved_by_user_id`, `approved_at`
) VALUES
(1, 3, 1, 'ANNUAL', DATE_ADD(CURDATE(), INTERVAL 5 DAY), DATE_ADD(CURDATE(), INTERVAL 6 DAY),
 'FULL_DAY', 'Tham dự hội thảo Implant chuyên sâu tại Hà Nội', 'APPROVED', 2, NOW());

-- ============================================================================
-- 7. payrolls
-- ============================================================================
INSERT INTO `payrolls` (
  `payroll_id`, `period_code`, `branch_id`, `staff_id`, `period_status`, `working_days`,
  `base_salary_snapshot`, `commission_amount`, `gross_income`, `net_salary`,
  `payment_status`, `approved_by_user_id`, `calculation_breakdown_json`, `notes`
) VALUES
(1, DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 1 MONTH), '%Y-%m'), 1, 2, 'CONFIRMED', 26.00,
 30000000.00, 8500000.00, 38500000.00, 34250000.00, 'PAID', 1,
 JSON_OBJECT('allowance', 1500000, 'bhxhEmployee', 3150000, 'pitTax', 1100000, 'salaryAdvanceDeducted', 0),
 'Bảng lương tháng trước đã chi trả đầy đủ'),
(2, DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 1 MONTH), '%Y-%m'), 1, 5, 'CONFIRMED', 26.00,
 10500000.00, 1200000.00, 11700000.00, 10597500.00, 'PAID', 1,
 JSON_OBJECT('allowance', 500000, 'bhxhEmployee', 1102500, 'pitTax', 0, 'salaryAdvanceDeducted', 0),
 'Lễ tân đạt KPI chăm sóc lịch hẹn');

-- ============================================================================
-- 8. services (including workflow_definition_json)
-- ============================================================================
INSERT INTO `services` (
  `service_id`, `category_code`, `category_name`, `service_code`, `service_name`,
  `service_type`, `unit`, `base_price`, `requires_tooth`, `is_paraclinical`, `is_bookable_online`,
  `scheduling_config_json`, `commercial_policy_json`, `clinical_specs_json`, `workflow_definition_json`, `is_active`
) VALUES
(1, 'GENERAL', 'Khám & Tư vấn', 'DV-KHAM', 'Khám & tư vấn răng hàm mặt tổng quát', 'CONSULTATION', 'Lần', 100000.00, 0, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 30, 'preparationDurationMinutes', 5, 'procedureDurationMinutes', 20, 'turnoverDurationMinutes', 5, 'allowSameVisit', true, 'isDefaultConsultation', true),
 JSON_OBJECT('vatRate', 0),
 JSON_OBJECT('description', 'Khám tổng quát và lập sơ đồ răng FDI'),
 JSON_OBJECT(
   'templateId', 1, 'templateCode', 'WF-KHAM-01', 'templateName', 'Quy trình Khám & Tư vấn tổng quát', 'status', 'ACTIVE',
   'versions', JSON_ARRAY(
     JSON_OBJECT('versionId', 1, 'versionNumber', 1, 'status', 'PUBLISHED', 'flowMode', 'CONTINUOUS',
       'steps', JSON_ARRAY(
         JSON_OBJECT('stepId', 101, 'stepCode', 'KHAM-B1', 'stepName', 'Khai thác bệnh sử & sinh hiệu', 'stepType', 'CLINICAL', 'sequenceOrder', 1, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 102, 'stepCode', 'KHAM-B2', 'stepName', 'Khám lâm sàng & lập sơ đồ răng FDI', 'stepType', 'CLINICAL', 'sequenceOrder', 2, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 103, 'stepCode', 'KHAM-B3', 'stepName', 'Tư vấn kế hoạch điều trị', 'stepType', 'CLINICAL', 'sequenceOrder', 3, 'status', 'ACTIVE')
       )
     )
   )
 ), 1),
(2, 'GENERAL', 'Nha khoa Tổng quát', 'DV-CAOVOI', 'Cạo vôi răng & đánh bóng siêu âm', 'PROCEDURE', 'Lần', 300000.00, 0, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 35, 'preparationDurationMinutes', 5, 'procedureDurationMinutes', 25, 'turnoverDurationMinutes', 5, 'allowSameVisit', true),
 JSON_OBJECT('vatRate', 0),
 NULL,
 JSON_OBJECT(
   'templateId', 2, 'templateCode', 'WF-CAOVOI-01', 'templateName', 'Quy trình Cạo vôi & Đánh bóng', 'status', 'ACTIVE',
   'versions', JSON_ARRAY(
     JSON_OBJECT('versionId', 2, 'versionNumber', 1, 'status', 'PUBLISHED', 'flowMode', 'CONTINUOUS',
       'steps', JSON_ARRAY(
         JSON_OBJECT('stepId', 201, 'stepCode', 'CV-B1', 'stepName', 'Sát khuẩn khoang miệng', 'stepType', 'CLINICAL', 'sequenceOrder', 1, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 202, 'stepCode', 'CV-B2', 'stepName', 'Lấy cao răng siêu âm 2 hàm', 'stepType', 'CLINICAL', 'sequenceOrder', 2, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 203, 'stepCode', 'CV-B3', 'stepName', 'Đánh bóng men răng', 'stepType', 'CLINICAL', 'sequenceOrder', 3, 'status', 'ACTIVE')
       )
     )
   )
 ), 1),
(3, 'PROSTHO', 'Phục hình Sứ', 'DV-BOCSU', 'Bọc răng sứ toàn sứ Zirconia', 'PROCEDURE', 'Răng', 4500000.00, 1, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 80, 'preparationDurationMinutes', 10, 'procedureDurationMinutes', 60, 'turnoverDurationMinutes', 10, 'warrantyMonths', 60),
 JSON_OBJECT('vatRate', 0),
 JSON_OBJECT('technicalRequirements', 'Yêu cầu lấy dấu gửi Labo chế tác sứ Zirconia'),
 JSON_OBJECT(
   'templateId', 3, 'templateCode', 'WF-BOCSU-01', 'templateName', 'Quy trình Bọc răng sứ Zirconia', 'status', 'ACTIVE',
   'versions', JSON_ARRAY(
     JSON_OBJECT('versionId', 3, 'versionNumber', 1, 'status', 'PUBLISHED', 'flowMode', 'INTERRUPTIBLE',
       'steps', JSON_ARRAY(
         JSON_OBJECT('stepId', 301, 'stepCode', 'BS-B1', 'stepName', 'Mài cùi răng & lấy dấu gửi Labo', 'stepType', 'CLINICAL', 'sequenceOrder', 1, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 302, 'stepCode', 'BS-B2', 'stepName', 'Gắn răng tạm', 'stepType', 'CLINICAL', 'sequenceOrder', 2, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 303, 'stepCode', 'BS-B3', 'stepName', 'Thử sứ & gắn cố định hoàn tất', 'stepType', 'CLINICAL', 'sequenceOrder', 3, 'status', 'ACTIVE')
       )
     )
   )
 ), 1),
(4, 'SURGERY', 'Tiểu phẫu Nha khoa', 'DV-NHORANG', 'Nhổ răng khôn hàm dưới lệch ngầm (Piezotome)', 'PROCEDURE', 'Răng', 2500000.00, 1, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 70, 'preparationDurationMinutes', 10, 'procedureDurationMinutes', 45, 'turnoverDurationMinutes', 15),
 JSON_OBJECT('vatRate', 0),
 JSON_OBJECT('technicalRequirements', 'Cần phim X-Quang cận chóp trước tiểu phẫu'),
 JSON_OBJECT(
   'templateId', 4, 'templateCode', 'WF-NHORANG-01', 'templateName', 'Quy trình Nhổ răng khôn Piezotome', 'status', 'ACTIVE',
   'versions', JSON_ARRAY(
     JSON_OBJECT('versionId', 4, 'versionNumber', 1, 'status', 'PUBLISHED', 'flowMode', 'CONTINUOUS',
       'steps', JSON_ARRAY(
         JSON_OBJECT('stepId', 401, 'stepCode', 'NR-B1', 'stepName', 'Đọc phim X-Quang & gây tê', 'stepType', 'CLINICAL', 'sequenceOrder', 1, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 402, 'stepCode', 'NR-B2', 'stepName', 'Tách nướu & nhổ răng bằng Piezotome', 'stepType', 'CLINICAL', 'sequenceOrder', 2, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 403, 'stepCode', 'NR-B3', 'stepName', 'Khâu đóng vết thương & kê đơn', 'stepType', 'CLINICAL', 'sequenceOrder', 3, 'status', 'ACTIVE')
       )
     )
   )
 ), 1),
(5, 'IMAGING', 'Cận lâm sàng – X-Quang', 'DV-XQUANG', 'Chụp phim X-Quang cận chóp (NanoPix)', 'XRAY', 'Phim', 150000.00, 1, 1, 0,
 JSON_OBJECT('estimatedDurationMinutes', 15, 'preparationDurationMinutes', 2, 'procedureDurationMinutes', 8, 'turnoverDurationMinutes', 5),
 JSON_OBJECT('vatRate', 0),
 JSON_OBJECT('technicalRequirements', 'Cảm biến NanoPix 1 - Chụp X-Quang cận chóp'),
 NULL, 1);

-- ============================================================================
-- 9. promotions (Promotions & Membership Tiers)
-- ============================================================================
INSERT INTO `promotions` (
  `promotion_id`, `promo_code`, `promo_name`, `record_kind`, `discount_type`, `discount_value`,
  `min_accumulated_spend`, `point_earn_multiplier`, `start_date`, `end_date`, `used_count`, `conditions_json`, `is_active`
) VALUES
(1, 'TIER-SILVER', 'Thành viên Bạc', 'MEMBERSHIP_TIER', 'PERCENT', 5.00, 5000000.00, 1.20, NULL, NULL, 0, JSON_OBJECT('displayOrder', 1, 'description', 'Hạng thành viên Bạc'), 1),
(2, 'TIER-GOLD', 'Thành viên Vàng', 'MEMBERSHIP_TIER', 'PERCENT', 10.00, 20000000.00, 1.50, NULL, NULL, 0, JSON_OBJECT('displayOrder', 2, 'description', 'Hạng thành viên Vàng'), 1),
(3, 'PROMO-TET2026', 'Ưu đãi Chăm sóc Nụ cười 10%', 'PROMOTION', 'PERCENT', 10.00, 0.00, 1.00, DATE_SUB(CURDATE(), INTERVAL 15 DAY), DATE_ADD(CURDATE(), INTERVAL 60 DAY), 1,
 JSON_OBJECT('maxDiscountAmount', 1000000, 'minBillAmount', 500000, 'usageLimit', 200), 1);

-- ============================================================================
-- 10. patients
-- ============================================================================
INSERT INTO `patients` (
  `patient_id`, `owner_user_id`, `preferred_branch_id`, `membership_tier_id`, `patient_code`,
  `full_name`, `dob`, `gender`, `phone_number`, `id_card_number`,
  `medical_history_json`, `contact_guardian_json`, `odontogram_state_json`,
  `loyalty_points_balance`, `total_accumulated_spend`, `deposit_balance`, `status`
) VALUES
(1, 9, 1, 1, 'BN-2026-0001', 'Đỗ Khánh Vy', '1996-05-14', 'FEMALE', '0909002001', '079196001234',
 JSON_OBJECT('hasAllergies', false, 'allergyDetails', '', 'hasCardiovascularDisease', false, 'hasUnderlyingDisease', false, 'medicalHistoryCompleted', true),
 JSON_OBJECT('address', '42 Lê Lai, Quận 1, TP.HCM', 'customerSource', 'WEB_PORTAL', 'isDefault', true),
 JSON_OBJECT('nextSequenceId', 2, 'entries', JSON_ARRAY(
   JSON_OBJECT('odontogramId', 1, 'visitId', 1, 'visitCode', 'V-20261202-001', 'chartDate', CURDATE(), 'chartType', 'ADULT', 'note', 'Răng 48 mọc lệch 45 độ; Răng 16 sâu mặt nhai', 'payloadJson', '{"48":{"status":"IMPACTED","note":"Răng khôn mọc lệch 45 độ"},"16":{"status":"CARIES","note":"Sâu mặt nhai"}}', 'statusCount', 2, 'planCount', 2, 'affectedTeethCount', 2, 'isDeleted', false)
 )),
 450, 6200000.00, 500000.00, 'ACTIVE'),
(2, 10, 1, NULL, 'BN-2026-0002', 'Trương Tuấn Kiệt', '1992-10-08', 'MALE', '0981110006', '079092004567',
 JSON_OBJECT('hasAllergies', true, 'allergyDetails', 'Dị ứng Penicillin', 'hasCardiovascularDisease', false, 'hasUnderlyingDisease', false, 'medicalHistoryCompleted', true),
 JSON_OBJECT('address', '89 Nguyễn Đình Chiểu, Quận 3, TP.HCM', 'customerSource', 'RECEPTION', 'isDefault', true),
 JSON_OBJECT('nextSequenceId', 1, 'entries', JSON_ARRAY()),
 120, 1800000.00, 0.00, 'ACTIVE'),
(3, 9, 1, NULL, 'BN-2026-0003', 'Đỗ Minh Khang', '2018-03-20', 'MALE', NULL, NULL,
 JSON_OBJECT('hasAllergies', false, 'hasCardiovascularDisease', false, 'hasUnderlyingDisease', false, 'medicalHistoryCompleted', true),
 JSON_OBJECT('guardianName', 'Đỗ Khánh Vy', 'guardianPhone', '0909002001', 'guardianRelationship', 'CON', 'isDefault', false),
 JSON_OBJECT('nextSequenceId', 1, 'entries', JSON_ARRAY()),
 0, 300000.00, 0.00, 'ACTIVE');

-- ============================================================================
-- 11. appointments
-- ============================================================================
INSERT INTO `appointments` (
  `appointment_id`, `appointment_code`, `booking_group_code`, `patient_id`, `branch_id`,
  `doctor_id`, `service_id`, `room_resource_id`, `chair_resource_id`,
  `appointment_date`, `expected_time`, `expected_end_time`, `source`, `status`,
  `scheduling_snapshot_json`, `initial_symptoms`
) VALUES
(1, 'BK-20261202-001', NULL, 1, 1, 3, 4, 2, 7, CURDATE(), '09:00:00', '09:45:00', 'ONLINE', 'CHECKED_IN',
 JSON_OBJECT('session', 'MORNING', 'durationMinutes', 70, 'prepMinutes', 10, 'procMinutes', 45, 'turnoverMinutes', 15),
 'Đau âm ỉ góc hàm dưới phải, sưng lợi trùm răng 48'),
(2, 'BK-20261202-002', NULL, 2, 1, 2, 3, 1, 5, CURDATE(), '14:00:00', '15:00:00', 'RECEPTIONIST', 'CONFIRMED',
 JSON_OBJECT('session', 'AFTERNOON', 'durationMinutes', 80, 'prepMinutes', 10, 'procMinutes', 60, 'turnoverMinutes', 10),
 'Tư vấn bọc sứ răng cửa 11 bị mẻ'),
(3, 'BK-20261209-003', NULL, 1, 1, 3, 1, 2, 7, DATE_ADD(CURDATE(), INTERVAL 7 DAY), '09:30:00', '09:50:00', 'RECEPTIONIST', 'CONFIRMED',
 JSON_OBJECT('session', 'MORNING', 'durationMinutes', 30, 'prepMinutes', 5, 'procMinutes', 20, 'turnoverMinutes', 5),
 'Tái khám cắt chỉ sau nhổ răng khôn 48'),
(4, 'BK-TEST-NAM-01', NULL, 2, 1, 3, 2, 2, 7, CURDATE(), '09:30:00', '10:05:00', 'RECEPTIONIST', 'CHECKED_IN',
 JSON_OBJECT('session', 'MORNING', 'durationMinutes', 35, 'prepMinutes', 5, 'procMinutes', 25, 'turnoverMinutes', 5, 'isDoctorRequested', true),
 'Đặt lịch đích danh BS. CKI Lê Hoàng Nam kiểm tra cao vôi & sâu răng 16');

-- ============================================================================
-- 12. crm_tasks
-- ============================================================================
INSERT INTO `crm_tasks` (
  `task_id`, `task_code`, `task_type`, `branch_id`, `patient_id`, `appointment_id`,
  `assigned_staff_id`, `priority`, `due_at`, `status`, `task_payload_json`, `interactions_log_json`, `outcome_notes`
) VALUES
(1, 'CRM-2026-0001', 'RECALL_REMINDER', 1, 1, 3, 7, 'HIGH', DATE_ADD(NOW(), INTERVAL 6 DAY), 'OPEN',
 JSON_OBJECT('channel', 'PHONE', 'patientPhone', '0909002001', 'remindBeforeHours', 24),
 JSON_ARRAY(JSON_OBJECT('at', NOW(), 'by', 'Võ Thu Trang', 'note', 'Đã lên lịch nhắc cắt chỉ trước 1 ngày')),
 'Nhắc lịch tái khám cắt chỉ răng 48'),
(2, 'CRM-2026-0002', 'POST_VISIT_CARE', 1, 1, 1, 7, 'NORMAL', DATE_ADD(NOW(), INTERVAL 1 DAY), 'OPEN',
 JSON_OBJECT('channel', 'ZALO', 'checkSymptoms', JSON_ARRAY('Sưng đau', 'Chảy máu')),
 JSON_ARRAY(),
 'Hỏi thăm tình trạng sau nhổ răng khôn 24h');

-- ============================================================================
-- 13. patient_loyalty_ledger
-- ============================================================================
INSERT INTO `patient_loyalty_ledger` (
  `ledger_id`, `patient_id`, `promotion_id`, `entry_type`, `voucher_code`,
  `points_delta`, `points_balance_after`, `discount_value_snapshot`, `expires_at`,
  `reference_type`, `reference_id`, `notes`
) VALUES
(1, 1, 3, 'VOUCHER_ISSUED', 'VCH-VY-202601', 0, 450, 250000.00, DATE_ADD(NOW(), INTERVAL 30 DAY),
 'PROMOTION', 3, 'Cấp mã ưu đãi chăm sóc nụ cười 10% cho thành viên Bạc'),
(2, 1, NULL, 'POINT_EARN', NULL, 250, 450, NULL, NULL,
 'INVOICE', 1, 'Tích điểm tự động từ hóa đơn khám & tiểu phẫu');

-- ============================================================================
-- 14. suppliers
-- ============================================================================
INSERT INTO `suppliers` (
  `supplier_id`, `supplier_code`, `supplier_name`, `supplier_type`, `contact_person`,
  `phone`, `phone_number`, `email`, `address`, `tax_code`, `bank_info_json`, `debt_balance`, `is_active`
) VALUES
(1, 'NCC-DUOC-01', 'Công ty CP Dược phẩm Minh Khang', 'PHARMACY', 'Nguyễn Văn Hải',
 '0903456789', '0903456789', 'sales@minhkhangpharma.vn', '15 Cộng Hòa, Tân Bình, TP.HCM', '0311223344',
 JSON_OBJECT('bankName', 'ACB', 'accountNo', '889900112233'), 0.00, 1),
(2, 'NCC-LABO-01', 'Labo Phục Hình Răng Sứ Việt Đức', 'LABO', 'Trần Minh Tâm',
 '0908777666', '0908777666', 'order@labovietduc.vn', '210 Sư Vạn Hạnh, Quận 10, TP.HCM', '0315566778',
 JSON_OBJECT('bankName', 'Techcombank', 'accountNo', '19035566778899'), 1200000.00, 1);

-- ============================================================================
-- 15. inventory_items
-- ============================================================================
INSERT INTO `inventory_items` (
  `item_id`, `item_code`, `item_name`, `item_type`, `category_name`, `base_unit`,
  `cost_price`, `selling_price`, `min_stock_threshold`, `is_prescription_drug`, `pharma_specs_json`, `is_active`
) VALUES
(1, 'TH-AMOX-500', 'Augmentin 625mg (Amoxicillin + Clavulanic)', 'MEDICATION', 'Kháng sinh', 'Viên',
 12000.00, 18000.00, 50.00, 1,
 JSON_OBJECT('activeIngredient', 'Amoxicillin 500mg + Clavulanic 125mg', 'route', 'Uống sau ăn', 'usageInstruction', 'Ngày 2 lần, mỗi lần 1 viên'), 1),
(2, 'TH-EFF-500', 'Efferalgan 500mg (Paracetamol)', 'MEDICATION', 'Giảm đau hạ sốt', 'Viên',
 3500.00, 6000.00, 100.00, 0,
 JSON_OBJECT('activeIngredient', 'Paracetamol 500mg', 'route', 'Uống hòa tan', 'usageInstruction', 'Uống 1 viên khi đau, cách nhau 6 giờ'), 1),
(3, 'VT-TE-LIDO', 'Thuốc tê nha khoa Lidocain 2% (Ống)', 'DENTAL_MATERIAL', 'Vật tư tiểu phẫu', 'Ống',
 15000.00, 0.00, 30.00, 0,
 JSON_OBJECT('concentration', '2%', 'dosageForm', 'Ống 1.8ml vô khuẩn'), 1);

-- ============================================================================
-- 16. inventory_batches (FEFO)
-- ============================================================================
INSERT INTO `inventory_batches` (
  `batch_id`, `branch_id`, `item_id`, `supplier_id`, `batch_number`,
  `manufacturing_date`, `expiry_date`, `import_unit_cost`, `qty_imported`, `qty_on_hand`, `qty_reserved`, `status`
) VALUES
(1, 1, 1, 1, 'LOT-AUG-2026A', '2026-01-15', '2027-07-15', 12000.00, 200.00, 186.00, 0.00, 'AVAILABLE'),
(2, 1, 2, 1, 'LOT-EFF-2026B', '2026-02-01', '2027-08-01', 3500.00, 300.00, 290.00, 0.00, 'AVAILABLE'),
(3, 1, 3, 1, 'LOT-LID-2026C', '2026-03-10', '2027-03-10', 15000.00, 100.00, 98.00, 0.00, 'AVAILABLE');

-- ============================================================================
-- 17. stock_movements
-- ============================================================================
INSERT INTO `stock_movements` (
  `movement_id`, `movement_code`, `movement_type`, `branch_id`, `supplier_id`,
  `item_id`, `batch_id`, `reference_type`, `reference_id`, `qty_change`,
  `qty_balance_after`, `unit_cost`, `performed_by_user_id`, `notes`
) VALUES
(1, 'PN-2026-0001', 'RECEIPT', 1, 1, 1, 1, 'PURCHASE_ORDER', 1, 200.00, 200.00, 12000.00, 2, 'Nhập kho lô Augmentin 625mg'),
(2, 'PX-2026-0001', 'PRESCRIPTION_DISPENSE', 1, NULL, 1, 1, 'VISIT', 1, -14.00, 186.00, 12000.00, 7, 'Xuất thuốc theo đơn lượt khám V-20261202-001'),
(3, 'PX-2026-0002', 'CLINICAL_CONSUMPTION', 1, NULL, 3, 3, 'PERFORMED_SERVICE', 1, -2.00, 98.00, 15000.00, 5, 'Tiêu hao 2 ống thuốc tê ca nhổ răng khôn 48');

-- ============================================================================
-- 18. visits (with clinical_exam_json, prescription_json, emr_record_json)
-- ============================================================================
INSERT INTO `visits` (
  `visit_id`, `visit_code`, `checkin_key_token`, `patient_id`, `branch_id`, `appointment_id`,
  `primary_doctor_id`, `room_resource_id`, `chair_resource_id`, `visit_type`, `is_emergency`,
  `check_in_at`, `completed_at`, `status`, `emr_status`,
  `clinical_exam_json`, `prescription_json`, `emr_record_json`
) VALUES
(1, 'V-20261202-001', 'chk-20261202-001', 1, 1, 1, 3, 2, 7, 'APPOINTMENT', 0,
 CONCAT(CURDATE(), ' 08:55:00'), CONCAT(CURDATE(), ' 09:50:00'), 'COMPLETED', 'SIGNED_LOCKED',
 JSON_OBJECT(
   'initialSymptoms', 'Đau âm ỉ góc hàm dưới phải, sưng lợi trùm răng 48',
   'isBookedAndOnTime', true,
   'examInitialized', true,
   'examDoctorId', 3,
   'chiefComplaint', 'Đau âm ỉ góc hàm dưới phải, sưng lợi trùm răng 48',
   'vitalSignsJson', '{"bloodPressure":"115/75","heartRate":76,"temperature":36.7}',
   'summaryAssessment', 'Răng 48 mọc lệch gần 45 độ, lợi trùm viêm nhẹ, đã chụp phim cận chóp xác định chân răng tách rời ống thần kinh.',
   'notes', 'Tiểu phẫu nhổ răng 48 an toàn bằng Piezotome'
 ),
 JSON_OBJECT(
   'prescriptions', JSON_ARRAY(
     JSON_OBJECT(
       'prescriptionId', 1,
       'prescriptionCode', 'RX-20261202-001',
       'doctorId', 3,
       'doctorName', 'BS. CKI Lê Hoàng Nam',
       'diagnosisText', 'Răng khôn hàm dưới mọc lệch ngầm (Răng 48)',
       'adviceNotes', 'Cắn gạc 30 phút, chườm lạnh ngày đầu, ăn thức ăn mềm nguội, tái khám cắt chỉ sau 7 ngày.',
       'followupDate', DATE_ADD(CURDATE(), INTERVAL 7 DAY),
       'status', 'CLINIC_PURCHASE_COMPLETED',
       'purchaseChoice', 'CLINIC',
       'inventoryDeducted', true,
       'items', JSON_ARRAY(
         JSON_OBJECT('itemId', 1, 'medicationId', 1, 'drugName', 'Augmentin 625mg (Amoxicillin + Clavulanic)', 'dosage', 'Sáng 1 viên, Tối 1 viên sau ăn', 'durationDays', 7, 'quantity', 14, 'boughtQuantity', 14, 'unit', 'Viên', 'usageInstruction', 'Uống sau ăn', 'unitPrice', 18000),
         JSON_OBJECT('itemId', 2, 'medicationId', 2, 'drugName', 'Efferalgan 500mg (Paracetamol)', 'dosage', 'Uống 1 viên khi đau, cách nhau 6 giờ', 'durationDays', 5, 'quantity', 10, 'boughtQuantity', 10, 'unit', 'Viên', 'usageInstruction', 'Hòa tan trong nước', 'unitPrice', 6000)
       )
     )
   )
 ),
 JSON_OBJECT(
   'recordCode', 'EMR-20261202-001',
   'status', 'SIGNED',
   'currentVersionNumber', 1,
   'versions', JSON_ARRAY(
     JSON_OBJECT(
       'versionId', 1,
       'versionNumber', 1,
       'status', 'SIGNED',
       'contentHash', 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855',
       'signedAt', CONCAT(CURDATE(), 'T09:50:00')
     )
   )
 )),
(2, 'V-TEST-NAM-01', 'chk-test-nam-01', 2, 1, 4, 3, 2, 7, 'APPOINTMENT', 0,
 CONCAT(CURDATE(), ' 09:30:00'), NULL, 'WAITING', 'DRAFT',
 JSON_OBJECT('chiefComplaint', 'Kiểm tra cao vôi & sâu răng 16', 'examDoctorId', 3, 'examInitialized', true),
 JSON_OBJECT('prescriptions', JSON_ARRAY()),
 JSON_OBJECT()),
(3, 'V-TEST-NAM-02', 'chk-test-nam-02', 3, 1, NULL, 3, 2, 7, 'WALK_IN', 0,
 CONCAT(CURDATE(), ' 10:00:00'), NULL, 'IN_EXAM', 'DRAFT',
 JSON_OBJECT('chiefComplaint', 'Đau răng hàm dưới trái 36', 'examDoctorId', 3, 'examInitialized', true),
 JSON_OBJECT('prescriptions', JSON_ARRAY()),
 JSON_OBJECT());

-- ============================================================================
-- 19. queue_tickets
-- ============================================================================
INSERT INTO `queue_tickets` (
  `ticket_id`, `visit_id`, `branch_id`, `assigned_doctor_id`, `queue_type`, `queue_date`,
  `ticket_number`, `display_number`, `is_priority`, `is_emergency`, `priority_score`,
  `priority_reason`, `status`, `issued_at`, `called_at`, `completed_at`
) VALUES
(1, 1, 1, 3, 'EXAM', CURDATE(), 1, 'P-01', 1, 0, 75,
 'ON_TIME: Bệnh nhân đặt lịch hẹn check-in đúng giờ', 'DONE',
 CONCAT(CURDATE(), ' 08:55:00'), CONCAT(CURDATE(), ' 09:00:00'), CONCAT(CURDATE(), ' 09:50:00')),
(2, 2, 1, 3, 'EXAM', CURDATE(), 2, '02', 0, 0, 10,
 'ON_TIME: Bệnh nhân đặt lịch đích danh BS. CKI Lê Hoàng Nam', 'WAITING',
 CONCAT(CURDATE(), ' 09:30:00'), NULL, NULL),
(3, 3, 1, 3, 'EXAM', CURDATE(), 3, '03', 0, 0, 15,
 'WALK_IN: Bệnh nhân đang trong phòng khám', 'IN_SERVICE',
 CONCAT(CURDATE(), ' 10:00:00'), CONCAT(CURDATE(), ' 10:02:00'), NULL);

-- ============================================================================
-- 20a. icd10_diseases
-- ============================================================================
INSERT INTO `icd10_diseases` (
  `icd10_code`, `disease_name_vi`, `disease_name_en`, `is_dental_common`, `is_active`
) VALUES
('K01.0', 'Răng ngầm', 'Embedded teeth', 1, 1),
('K01.1', 'Răng mọc kẹt / Răng khôn mọc lệch ngầm', 'Impacted teeth', 1, 1),
('K02.0', 'Sâu men răng', 'Caries limited to enamel', 1, 1),
('K02.1', 'Sâu ngà răng', 'Caries of dentine', 1, 1),
('K02.9', 'Sâu răng không đặc hiệu', 'Dental caries, unspecified', 1, 1),
('K03.6', 'Cao răng và mảng bám trên răng', 'Deposits [accretions] on teeth', 1, 1),
('K04.0', 'Viêm tủy răng', 'Pulpitis', 1, 1),
('K04.1', 'Hoại tử tủy răng', 'Necrosis of pulp', 1, 1),
('K04.5', 'Viêm quanh chóp mạn tính', 'Chronic apical periodontitis', 1, 1),
('K05.0', 'Viêm nướu cấp tính', 'Acute gingivitis', 1, 1),
('K05.1', 'Viêm nướu mạn tính', 'Chronic gingivitis', 1, 1),
('K05.2', 'Viêm nha chu cấp tính', 'Acute periodontitis', 1, 1),
('K05.3', 'Viêm nha chu mạn tính', 'Chronic periodontitis', 1, 1),
('K07.2', 'Bất thường tương quan cung răng (sai khớp cắn)', 'Anomalies of dental arch relationship', 1, 1),
('K07.3', 'Bất thường vị trí răng (răng chen chúc, lệch lạc)', 'Anomalies of tooth position', 1, 1);

-- ============================================================================
-- 20. visit_diagnoses
-- ============================================================================
INSERT INTO `visit_diagnoses` (
  `diagnosis_id`, `visit_id`, `doctor_id`, `icd10_code`, `diagnosis_text`,
  `diagnosis_type`, `tooth_numbers`, `surface_codes`, `notes`
) VALUES
(1, 1, 3, 'K01.1', 'Răng khôn hàm dưới mọc lệch ngầm (Răng 48)', 'MAIN', '48', NULL, 'Chỉ định nhổ tiểu phẫu bằng máy Piezotome'),
(2, 1, 3, 'K05.2', 'Viêm quanh thân răng cấp tính nhẹ', 'SECONDARY', '48', NULL, 'Kê kháng sinh dự phòng sau nhổ');

-- ============================================================================
-- 21. treatment_plans
-- ============================================================================
INSERT INTO `treatment_plans` (
  `plan_id`, `plan_code`, `patient_id`, `branch_id`, `origin_visit_id`, `doctor_id`,
  `plan_name`, `diagnosis_summary`, `stages_meta_json`, `is_installment`,
  `installments_schedule_json`, `final_estimated_cost`, `total_paid_amount`,
  `sent_to_accounting`, `status`, `start_date`, `expected_end_date`
) VALUES
(1, 'TP-20261202-001', 1, 1, 1, 3,
 'Phác đồ Nhổ răng khôn 48 & Phục hình bảo tồn',
 'Răng 48 mọc lệch gây viêm lợi trùm; răng 16 sâu mặt nhai cần phục hình',
 JSON_ARRAY(
   JSON_OBJECT('stageId', 1, 'stageOrder', 1, 'stageName', 'Giai đoạn 1: Chụp phim & Nhổ răng khôn 48', 'status', 'COMPLETED'),
   JSON_OBJECT('stageId', 2, 'stageOrder', 2, 'stageName', 'Giai đoạn 2: Tái khám cắt chỉ & Bọc sứ răng 16', 'status', 'PENDING')
 ),
 1,
 JSON_ARRAY(
   JSON_OBJECT('installmentId', 1, 'stageId', 1, 'installmentOrder', 1, 'phaseName', 'Đợt 1', 'expectedDate', CURDATE(), 'expectedAmount', 2650000, 'paidAmount', 2650000, 'status', 'PAID'),
   JSON_OBJECT('installmentId', 2, 'stageId', 2, 'installmentOrder', 2, 'phaseName', 'Đợt 2', 'expectedDate', DATE_ADD(CURDATE(), INTERVAL 14 DAY), 'expectedAmount', 4500000, 'paidAmount', 0, 'status', 'PENDING')
 ),
 7150000.00, 2650000.00, 1, 'IN_PROGRESS', CURDATE(), DATE_ADD(CURDATE(), INTERVAL 21 DAY)),
(2, 'TP-TEST-NAM-01', 2, 1, 2, 3,
 'Kế hoạch Cạo vôi & Bọc sứ răng 16',
 '[K02.1] Sâu ngà răng 16',
 JSON_ARRAY(
   JSON_OBJECT('stageId', 201, 'stageOrder', 1, 'stageName', '[SV #1] Giai đoạn 1: Cạo vôi răng', 'status', 'PENDING', 'description', 'Dịch vụ: Cạo vôi răng & đánh bóng siêu âm', 'expectedEndDate', CURDATE()),
   JSON_OBJECT('stageId', 202, 'stageOrder', 2, 'stageName', '[SV #2] Giai đoạn 2: Bọc răng sứ Zirconia', 'status', 'PENDING', 'description', 'Dịch vụ: Bọc răng sứ toàn sứ Zirconia', 'expectedEndDate', DATE_ADD(CURDATE(), INTERVAL 14 DAY))
 ),
 0, JSON_ARRAY(), 4800000.00, 0.00, 0, 'ACCEPTED', CURDATE(), DATE_ADD(CURDATE(), INTERVAL 14 DAY)),
(3, 'TP-TEST-NAM-02', 3, 1, 3, 3,
 'Kế hoạch điều trị tủy & Bọc sứ răng 36',
 '[K04.0] Viêm tủy răng 36',
 JSON_ARRAY(
   JSON_OBJECT('stageId', 301, 'stageOrder', 1, 'stageName', '[SV #1] Giai đoạn 1: Cạo vôi & mở tủy', 'status', 'COMPLETED', 'completedAt', CONCAT(CURDATE(), 'T10:15:00'), 'description', 'Dịch vụ: Cạo vôi răng & đánh bóng siêu âm', 'expectedEndDate', CURDATE()),
   JSON_OBJECT('stageId', 302, 'stageOrder', 2, 'stageName', '[SV #2] Giai đoạn 2: Bọc răng sứ Zirconia', 'status', 'PENDING', 'description', 'Dịch vụ: Bọc răng sứ toàn sứ Zirconia', 'expectedEndDate', DATE_ADD(CURDATE(), INTERVAL 14 DAY))
 ),
 0, JSON_ARRAY(), 4800000.00, 0.00, 0, 'IN_PROGRESS', CURDATE(), DATE_ADD(CURDATE(), INTERVAL 14 DAY)),
(4, 'TP-TEST-NAM-03', 3, 1, 3, 3,
 'Kế hoạch test chặn hủy (Đã lập hóa đơn chưa thu tiền)',
 '[K04.0] Viêm tủy răng 36',
 JSON_ARRAY(
   JSON_OBJECT('stageId', 401, 'stageOrder', 1, 'stageName', '[SV #1] Giai đoạn 1: Vệ sinh & chụp phim kiểm tra', 'status', 'COMPLETED', 'completedAt', CONCAT(CURDATE(), 'T10:20:00'), 'description', 'Đã thực hiện và xuất hóa đơn chờ thu', 'expectedEndDate', CURDATE()),
   JSON_OBJECT('stageId', 402, 'stageOrder', 2, 'stageName', '[SV #2] Giai đoạn 2: Điều trị phục hồi răng 36', 'status', 'PENDING', 'description', 'Chờ thực hiện ở lần hẹn kế tiếp', 'expectedEndDate', DATE_ADD(CURDATE(), INTERVAL 14 DAY))
 ),
 0, JSON_ARRAY(), 1800000.00, 0.00, 0, 'IN_PROGRESS', CURDATE(), DATE_ADD(CURDATE(), INTERVAL 14 DAY));

-- ============================================================================
-- 22. treatment_plan_items
-- ============================================================================
INSERT INTO `treatment_plan_items` (
  `plan_item_id`, `plan_id`, `stage_order`, `stage_name`, `stage_expected_date`,
  `service_id`, `step_name`, `tooth_numbers`, `quantity`, `estimated_price`,
  `discount_amount`, `final_price`, `executed_visit_id`, `status`, `notes`
) VALUES
(1, 1, 1, 'Giai đoạn 1: Chụp phim & Nhổ răng khôn 48', CURDATE(), 5, 'Chụp phim X-Quang cận chóp răng 48', '48', 1.00, 150000.00, 0.00, 150000.00, 1, 'COMPLETED', 'Đã đồng bộ phim NanoPix'),
(2, 1, 1, 'Giai đoạn 1: Chụp phim & Nhổ răng khôn 48', CURDATE(), 4, 'Nhổ răng khôn hàm dưới lệch ngầm (Piezotome)', '48', 1.00, 2500000.00, 0.00, 2500000.00, 1, 'COMPLETED', 'Nhổ trọn vẹn, không biến chứng'),
(3, 1, 2, 'Giai đoạn 2: Tái khám cắt chỉ & Bọc sứ răng 16', DATE_ADD(CURDATE(), INTERVAL 14 DAY), 3, 'Bọc răng sứ toàn sứ Zirconia răng 16', '16', 1.00, 4500000.00, 0.00, 4500000.00, NULL, 'PLANNED', 'Thực hiện sau khi lành thương hoàn toàn'),
(4, 2, 1, '[SV #1] Giai đoạn 1: Cạo vôi răng', CURDATE(), 2, 'Cạo vôi răng & đánh bóng siêu âm', '16', 1.00, 300000.00, 0.00, 300000.00, NULL, 'PLANNED', NULL),
(5, 2, 2, '[SV #2] Giai đoạn 2: Bọc răng sứ Zirconia', DATE_ADD(CURDATE(), INTERVAL 14 DAY), 3, 'Bọc răng sứ toàn sứ Zirconia', '16', 1.00, 4500000.00, 0.00, 4500000.00, NULL, 'PLANNED', NULL),
(6, 3, 1, '[SV #1] Giai đoạn 1: Cạo vôi & mở tủy', CURDATE(), 2, 'Cạo vôi răng & đánh bóng siêu âm', '36', 1.00, 300000.00, 0.00, 300000.00, 3, 'COMPLETED', NULL),
(7, 3, 2, '[SV #2] Giai đoạn 2: Bọc răng sứ Zirconia', DATE_ADD(CURDATE(), INTERVAL 14 DAY), 3, 'Bọc răng sứ toàn sứ Zirconia', '36', 1.00, 4500000.00, 0.00, 4500000.00, NULL, 'PLANNED', NULL),
(8, 4, 1, '[SV #1] Giai đoạn 1: Vệ sinh & chụp phim kiểm tra', CURDATE(), 2, 'Cạo vôi răng & đánh bóng siêu âm', '36', 1.00, 300000.00, 0.00, 300000.00, 3, 'COMPLETED', NULL),
(9, 4, 2, '[SV #2] Giai đoạn 2: Điều trị phục hồi răng 36', DATE_ADD(CURDATE(), INTERVAL 14 DAY), 3, 'Bọc răng sứ toàn sứ Zirconia', '36', 1.00, 1500000.00, 0.00, 1500000.00, NULL, 'PLANNED', NULL);

-- ============================================================================
-- 23. performed_services
-- ============================================================================
INSERT INTO `performed_services` (
  `performed_id`, `visit_id`, `plan_item_id`, `service_id`, `doctor_id`, `assistant_id`,
  `step_name`, `tooth_numbers`, `quantity`, `unit_price`, `discount_amount`, `final_price`,
  `nanopix_study_uid`, `execution_and_result_json`, `status`, `clinical_notes`, `completed_at`
) VALUES
(1, 1, 1, 5, 3, 4, 'Chụp phim X-Quang cận chóp răng 48', '48', 1.00, 150000.00, 0.00, 150000.00,
 'NP_20261202_0001',
 JSON_OBJECT(
   'recordType', 'PARACLINICAL',
   'paraclinical', JSON_OBJECT(
     'orderId', 1, 'orderCode', 'CLS-20261202-001', 'orderStatus', 'COMPLETED', 'itemStatus', 'COMPLETED',
     'technicianId', 4, 'technicianName', 'Nguyễn Thị Ngọc Lan',
     'resultSummary', 'Răng 48 lệch 45 độ, 2 chân hội tụ, cách ống răng dưới 2mm',
     'syncedToBilling', true
   )
 ),
 'COMPLETED', 'Phim rõ nét, đủ điều kiện tiểu phẫu', CONCAT(CURDATE(), ' 09:10:00')),
(2, 1, 2, 4, 3, 4, 'Nhổ răng khôn hàm dưới lệch ngầm (Piezotome)', '48', 1.00, 2500000.00, 0.00, 2500000.00,
 NULL,
 JSON_OBJECT(
   'recordType', 'WORKFLOW',
   'workflow', JSON_OBJECT(
     'versionId', 4, 'versionNumber', 1, 'status', 'COMPLETED',
     'steps', JSON_ARRAY(
       JSON_OBJECT('stepExecutionId', 1, 'stepId', 401, 'stepCode', 'NR-B1', 'stepName', 'Đọc phim X-Quang & gây tê', 'stepType', 'CLINICAL', 'sequenceOrder', 1, 'stepOrder', 1, 'status', 'COMPLETED'),
       JSON_OBJECT('stepExecutionId', 2, 'stepId', 402, 'stepCode', 'NR-B2', 'stepName', 'Tách nướu & nhổ răng bằng Piezotome', 'stepType', 'CLINICAL', 'sequenceOrder', 2, 'stepOrder', 2, 'status', 'COMPLETED'),
       JSON_OBJECT('stepExecutionId', 3, 'stepId', 403, 'stepCode', 'NR-B3', 'stepName', 'Khâu đóng vết thương & kê đơn', 'stepType', 'CLINICAL', 'sequenceOrder', 3, 'stepOrder', 3, 'status', 'COMPLETED')
     )
   )
 ),
 'COMPLETED', 'Khâu 2 mũi chỉ tự tiêu, cầm máu tốt', CONCAT(CURDATE(), ' 09:45:00')),
(3, 3, 6, 2, 3, NULL, 'Cạo vôi răng & đánh bóng siêu âm', '36', 1.00, 300000.00, 0.00, 300000.00,
 NULL,
 JSON_OBJECT(
   'recordType', 'WORKFLOW',
   'workflow', JSON_OBJECT(
     'versionId', 2, 'versionNumber', 1, 'planStageId', 301, 'currentStepId', 203, 'currentStepName', 'Đánh bóng men răng', 'status', 'COMPLETED',
     'startedAt', CONCAT(CURDATE(), 'T10:05:00'), 'completedAt', CONCAT(CURDATE(), 'T10:15:00'),
     'steps', JSON_ARRAY(
       JSON_OBJECT('stepExecutionId', 301, 'stepId', 201, 'stepCode', 'CV-B1', 'stepName', 'Sát khuẩn khoang miệng', 'stepType', 'CLINICAL', 'sequenceOrder', 1, 'stepOrder', 1, 'status', 'COMPLETED', 'assignedStaffId', 3, 'assignedStaffName', 'BS. CKI Lê Hoàng Nam'),
       JSON_OBJECT('stepExecutionId', 302, 'stepId', 202, 'stepCode', 'CV-B2', 'stepName', 'Lấy cao răng siêu âm 2 hàm', 'stepType', 'CLINICAL', 'sequenceOrder', 2, 'stepOrder', 2, 'status', 'COMPLETED', 'assignedStaffId', 3, 'assignedStaffName', 'BS. CKI Lê Hoàng Nam'),
       JSON_OBJECT('stepExecutionId', 303, 'stepId', 203, 'stepCode', 'CV-B3', 'stepName', 'Đánh bóng men răng', 'stepType', 'CLINICAL', 'sequenceOrder', 3, 'stepOrder', 3, 'status', 'COMPLETED', 'assignedStaffId', 3, 'assignedStaffName', 'BS. CKI Lê Hoàng Nam')
     )
   )
 ),
 'COMPLETED', 'Đã vệ sinh cao răng sạch sẽ', CONCAT(CURDATE(), ' 10:15:00')),
(4, 3, 8, 2, 3, NULL, 'Cạo vôi răng & đánh bóng siêu âm', '36', 1.00, 300000.00, 0.00, 300000.00,
 NULL,
 JSON_OBJECT(
   'recordType', 'WORKFLOW',
   'workflow', JSON_OBJECT(
     'versionId', 2, 'versionNumber', 1, 'planStageId', 401, 'currentStepId', 203, 'currentStepName', 'Đánh bóng men răng', 'status', 'COMPLETED',
     'startedAt', CONCAT(CURDATE(), 'T10:16:00'), 'completedAt', CONCAT(CURDATE(), 'T10:20:00'),
     'steps', JSON_ARRAY(
       JSON_OBJECT('stepExecutionId', 401, 'stepId', 201, 'stepCode', 'CV-B1', 'stepName', 'Sát khuẩn khoang miệng', 'stepType', 'CLINICAL', 'sequenceOrder', 1, 'stepOrder', 1, 'status', 'COMPLETED', 'assignedStaffId', 3, 'assignedStaffName', 'BS. CKI Lê Hoàng Nam'),
       JSON_OBJECT('stepExecutionId', 402, 'stepId', 202, 'stepCode', 'CV-B2', 'stepName', 'Lấy cao răng siêu âm 2 hàm', 'stepType', 'CLINICAL', 'sequenceOrder', 2, 'stepOrder', 2, 'status', 'COMPLETED', 'assignedStaffId', 3, 'assignedStaffName', 'BS. CKI Lê Hoàng Nam'),
       JSON_OBJECT('stepExecutionId', 403, 'stepId', 203, 'stepCode', 'CV-B3', 'stepName', 'Đánh bóng men răng', 'stepType', 'CLINICAL', 'sequenceOrder', 3, 'stepOrder', 3, 'status', 'COMPLETED', 'assignedStaffId', 3, 'assignedStaffName', 'BS. CKI Lê Hoàng Nam')
     )
   )
 ),
 'COMPLETED', 'Đã lập hóa đơn chờ thu', CONCAT(CURDATE(), ' 10:20:00'));

-- ============================================================================
-- 23a. service_commissions
-- ============================================================================
INSERT INTO `service_commissions` (
  `commission_id`, `performed_id`, `staff_id`, `payroll_id`, `role_type`,
  `commission_amount`, `status`, `calculated_at`, `notes`
) VALUES
(1, 1, 3, NULL, 'MAIN_DOCTOR', 7500.00, 'PENDING', CONCAT(CURDATE(), ' 09:10:00'), 'Hoa hồng chụp phim X-Quang răng 48'),
(2, 2, 3, NULL, 'MAIN_DOCTOR', 250000.00, 'PENDING', CONCAT(CURDATE(), ' 09:45:00'), 'Hoa hồng tiểu phẫu nhổ răng khôn 48');

-- ============================================================================
-- 24. labo_orders
-- ============================================================================
INSERT INTO `labo_orders` (
  `labo_id`, `labo_code`, `visit_id`, `doctor_id`, `supplier_id`, `order_type`,
  `tooth_positions`, `quantity`, `unit_price`, `cost_to_clinic`, `expected_date`,
  `labo_specs_json`, `status`, `notes`
) VALUES
(1, 'LAB-20261202-001', 1, 2, 2, 'NEW', '16', 1, 4500000.00, 1200000.00,
 DATE_ADD(CURDATE(), INTERVAL 10 DAY),
 JSON_OBJECT('materialType', 'Zirconia HT', 'shadeColor', 'A2', 'labStatus', 'SENT'),
 'SENT', 'Đặt trước phôi sứ Zirconia màu A2 cho giai đoạn 2');

-- ============================================================================
-- 25. invoices
-- ============================================================================
INSERT INTO `invoices` (
  `invoice_id`, `invoice_code`, `invoice_type`, `visit_id`, `plan_id`, `patient_id`,
  `branch_id`, `cashier_id`, `promotion_id`, `loyalty_voucher_ledger_id`,
  `total_amount`, `paid_amount`, `payment_status`, `pricing_breakdown_json`, `notes`
) VALUES
(1, 'INV-20261202-001', 'MIXED', 1, 1, 1, 1, 6, 3, 1,
 2712000.00, 2712000.00, 'PAID',
 JSON_OBJECT('totalServiceAmount', 2650000, 'totalMedicineAmount', 312000, 'discountAmount', 250000, 'promotionDiscount', 250000, 'totalVatAmount', 0, 'invoiceStatus', 'ISSUED'),
 'Thanh toán đợt 1: X-Quang + Nhổ răng khôn 48 + Đơn thuốc sau nhổ'),
(2, 'INV-TEST-NAM-03', 'SERVICE', 3, 4, 3, 1, 6, NULL, NULL,
 300000.00, 0.00, 'UNPAID',
 JSON_OBJECT('totalServiceAmount', 300000, 'totalMedicineAmount', 0, 'discountAmount', 0, 'totalVatAmount', 0, 'invoiceStatus', 'ISSUED'),
 'Hóa đơn chờ thanh toán cho bước 1 phác đồ TP-TEST-NAM-03');

-- ============================================================================
-- 26. invoice_items
-- ============================================================================
INSERT INTO `invoice_items` (
  `invoice_item_id`, `invoice_id`, `item_type`, `performed_id`, `service_id`,
  `inventory_item_id`, `batch_id`, `item_name`, `line_order`, `quantity`, `unit`,
  `unit_price`, `discount_amount`, `payable_amount`, `paid_amount`, `payment_status`
) VALUES
(1, 1, 'SERVICE', 1, 5, NULL, NULL, 'Chụp phim X-Quang cận chóp (NanoPix)', 1, 1.00, 'Phim', 150000.00, 0.00, 150000.00, 150000.00, 'PAID'),
(2, 1, 'SERVICE', 2, 4, NULL, NULL, 'Nhổ răng khôn hàm dưới lệch ngầm (Piezotome)', 2, 1.00, 'Răng', 2500000.00, 250000.00, 2250000.00, 2250000.00, 'PAID'),
(3, 1, 'MEDICINE', NULL, NULL, 1, 1, 'Augmentin 625mg (Amoxicillin + Clavulanic)', 3, 14.00, 'Viên', 18000.00, 0.00, 252000.00, 252000.00, 'PAID'),
(4, 1, 'MEDICINE', NULL, NULL, 2, 2, 'Efferalgan 500mg (Paracetamol)', 4, 10.00, 'Viên', 6000.00, 0.00, 60000.00, 60000.00, 'PAID'),
(5, 2, 'SERVICE', 4, 2, NULL, NULL, 'Cạo vôi răng & đánh bóng siêu âm', 1, 1.00, 'Lần', 300000.00, 0.00, 300000.00, 0.00, 'UNPAID');

-- ============================================================================
-- 27. financial_transactions
-- ============================================================================
INSERT INTO `financial_transactions` (
  `tx_id`, `tx_code`, `branch_id`, `direction`, `tx_category`, `payment_method`, `amount`,
  `invoice_id`, `patient_id`, `supplier_id`, `staff_id`, `payroll_id`,
  `bank_snapshot_json`, `allocations_json`, `status`, `created_by_user_id`, `approved_by_user_id`
) VALUES
(1, 'TX-IN-20261202-001', 1, 'IN', 'PATIENT_PAYMENT', 'BANK_TRANSFER', 2712000.00,
 1, 1, NULL, 6, NULL,
 JSON_OBJECT('bankAccountId', 1, 'bankBin', '970436', 'bankName', 'Vietcombank', 'bankAccountNumber', '0071001234567', 'transactionRef', 'VQR20261202001'),
 JSON_ARRAY(JSON_OBJECT('invoiceId', 1, 'amount', 2712000, 'status', 'COMPLETED')),
 'COMPLETED', 7, 7),
(2, 'TX-OUT-20261201-001', 1, 'OUT', 'PAYROLL_PAYOUT', 'BANK_TRANSFER', 34250000.00,
 NULL, NULL, NULL, 2, 1,
 JSON_OBJECT('bankName', 'Vietcombank', 'transactionRef', 'PAY-BS-001'),
 JSON_ARRAY(JSON_OBJECT('payrollId', 1, 'recipientStaffId', 2, 'amount', 34250000, 'status', 'COMPLETED')),
 'COMPLETED', 7, 1);

-- ============================================================================
-- 28. medical_attachments
-- ============================================================================
INSERT INTO `medical_attachments` (
  `attachment_id`, `patient_id`, `visit_id`, `owner_type`, `owner_id`,
  `category_tag`, `tooth_numbers`, `file_name`, `file_url`, `file_meta_json`, `uploaded_by_user_id`
) VALUES
(1, 1, 1, 'PARACLINICAL', 1, 'XRAY_PERIAPICAL', '48', 'XRAY_NP_20261202_0001.jpg',
 '/uploads/nanopix/XRAY_NP_20261202_0001.jpg',
 JSON_OBJECT('mimeType', 'image/jpeg', 'byteSize', 245760, 'notes', 'Đồng bộ từ cảm biến NanoPix 1'), 4);

-- ============================================================================
-- 29. cms_posts
-- ============================================================================
INSERT INTO `cms_posts` (
  `post_id`, `parent_post_id`, `post_type`, `author_user_id`, `patient_id`, `service_id`, `visit_id`,
  `slug`, `title`, `content_body`, `rating`, `like_count`, `post_meta_json`, `status`, `published_at`
) VALUES
(1, NULL, 'NEWS_ARTICLE', 1, NULL, NULL, NULL,
 'cham-soc-sau-nho-rang-khon-piezotome',
 'Hướng dẫn chăm sóc đúng cách sau nhổ răng khôn bằng công nghệ Piezotome',
 '<p>Nhổ răng khôn bằng sóng siêu âm Piezotome giúp giảm sưng đau tối đa. Trong 24 giờ đầu, bệnh nhân nên cắn gạc chặt 30 phút, chườm lạnh bên ngoài và tránh khạc nhổ mạnh.</p>',
 NULL, 12, JSON_OBJECT('summary', '5 lưu ý quan trọng giúp vết nhổ răng khôn nhanh lành trong 7 ngày.'), 'PUBLISHED', NOW()),
(2, NULL, 'SERVICE_REVIEW', 9, 1, 4, 1,
 NULL, 'Nhổ răng khôn rất nhẹ nhàng',
 'Bác sĩ Nam làm rất êm, chụp phim X-Quang ngay tại phòng khám và giải thích rõ ràng.',
 5, 3, JSON_OBJECT('verifiedVisit', true), 'PUBLISHED', NOW());

-- ============================================================================
-- 30. chat_conversations
-- ============================================================================
INSERT INTO `chat_conversations` (
  `conversation_id`, `conversation_code`, `branch_id`, `patient_id`, `profile_id`, `customer_user_id`, `user_id`,
  `assigned_staff_id`, `channel`, `status`, `user_states_json`, `handover_logs_json`, `last_message_at`
) VALUES
(1, 'CHAT-20261202-001', 1, 1, 1, 9, 9, 7, 'WEB_WIDGET', 'STAFF_HANDLING',
 JSON_OBJECT('9', JSON_OBJECT('pinned', false, 'muted', false), '8', JSON_OBJECT('pinned', false, 'muted', false)),
 JSON_ARRAY(), NOW());

-- ============================================================================
-- 31. chat_messages
-- ============================================================================
INSERT INTO `chat_messages` (
  `message_id`, `conversation_id`, `sender_user_id`, `sender_id`, `sender_type`, `message_type`,
  `content`, `message_text`, `is_read`, `attachments_json`, `read_by_json`, `sent_at`
) VALUES
(1, 1, 9, 9, 'PATIENT', 'TEXT', 'Chào phòng khám, sau khi nhổ răng 48 bao lâu thì em ăn uống bình thường được ạ?', 'Chào phòng khám, sau khi nhổ răng 48 bao lâu thì em ăn uống bình thường được ạ?', 1, JSON_ARRAY(), JSON_OBJECT(), DATE_SUB(NOW(), INTERVAL 10 MINUTE)),
(2, 1, 8, 8, 'STAFF', 'TEXT', 'Chào chị Khánh Vy, sau 2–3 giờ hết thuốc tê chị có thể ăn cháo/đồ mềm nguội; tránh nhai bên hàm vừa nhổ trong 3 ngày đầu nhé!', 'Chào chị Khánh Vy, sau 2–3 giờ hết thuốc tê chị có thể ăn cháo/đồ mềm nguội; tránh nhai bên hàm vừa nhổ trong 3 ngày đầu nhé!', 1, JSON_ARRAY(), JSON_OBJECT(), DATE_SUB(NOW(), INTERVAL 8 MINUTE));

-- ============================================================================
-- 32. system_notifications
-- ============================================================================
INSERT INTO `system_notifications` (
  `notification_id`, `user_id`, `title`, `message`, `notification_type`,
  `is_read`, `task_id`, `branch_id`, `priority_level`, `action_url`
) VALUES
(1, 4, 'Đã có phim X-Quang: Đỗ Khánh Vy',
 'Phim X-Quang cận chóp răng 48 (NP_20261202_0001) đã đồng bộ từ NanoPix và sẵn sàng đọc phim.',
 'LAB_RESULT', 1, NULL, 1, 'NORMAL', '/doctor/daily-visits'),
(2, 9, 'Lịch tái khám cắt chỉ răng 48',
 'Chị Đỗ Khánh Vy có lịch tái khám cắt chỉ sau 7 ngày lúc 09:30 tại Cơ sở Quận 1.',
 'REEXAM_REMINDER', 0, 1, 1, 'HIGH', '/portal/appointments');

-- ============================================================================
-- 33. audit_logs
-- ============================================================================
INSERT INTO `audit_logs` (
  `audit_id`, `branch_id`, `actor_user_id`, `entity_type`, `entity_id`,
  `action_code`, `ip_address`, `before_state_json`, `after_state_json`, `metadata_json`
) VALUES
(1, 1, 6, 'APPOINTMENT', 1, 'CHECK_IN', '127.0.0.1',
 JSON_OBJECT('status', 'CONFIRMED'), JSON_OBJECT('status', 'CHECKED_IN', 'visitId', 1),
 JSON_OBJECT('source', 'RECEPTION_DESK')),
(2, 1, 4, 'VISIT', 1, 'EMR_SIGNED_LOCKED', '127.0.0.1',
 JSON_OBJECT('emrStatus', 'DRAFT'), JSON_OBJECT('emrStatus', 'SIGNED_LOCKED', 'version', 1),
 JSON_OBJECT('sha256', 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855'));

-- ============================================================================
-- 38. roles (6 vai tro chuan luu ben vung cung tap quyen permissions_json)
-- ============================================================================
INSERT INTO `roles` (
  `role_id`, `role_code`, `primary_role`, `display_name`, `description`, `permissions_json`, `is_system`, `is_active`
) VALUES
(1, 'ADMIN', 'ADMIN', 'Quản trị hệ thống', 'Toàn quyền quản trị hệ thống, tài khoản, nhân sự và đa chi nhánh.',
 JSON_ARRAY('PATIENT_PROFILE_MANAGE','RECEPTION_MEMBERSHIPS','APPOINTMENT_MANAGE','RECEPTION_CHECKIN','APPOINTMENT_VIEW','RECEPTION_DISPATCH','CUSTOMER_CARE_MANAGE','CLINICAL_DAILY_VISITS','CLINICAL_WORKFLOWS','CLINICAL_DISPATCH','PRESCRIPTION_WRITE','TREATMENT_PLAN_MANAGE','CLINICAL_PHOTOS','CLINICAL_XRAY','MEDICAL_RECORD_VIEW','CLINICAL_LABO','LABO_SUPPLIERS','LABO_PRICING','FINANCE_DASHBOARD','INVOICE_CREATE','FINANCE_DEBT','FINANCE_DEPOSIT','REFUND_MANAGE','PAYMENT_COLLECT','FINANCE_EXPENSES','FINANCE_PAYROLL','FINANCE_PAYROLL_ADVANCES','FINANCE_COMMISSION_CONFIG','FINANCE_OWNER_DISTRIBUTIONS','INVENTORY_STOCK','INVENTORY_BATCHES','INVENTORY_RECEIPT','INVENTORY_ISSUE','INVENTORY_TRANSFER','INVENTORY_MATERIALS','INVENTORY_CATEGORIES','SUPPLIER_MANAGE','STAFF_MANAGE','SCHEDULE_MANAGE','HR_BRANCH_ATTENDANCE','HR_LEAVE_APPROVE','ACCOUNT_MANAGE','ROLE_MANAGE','SYSTEM_BANS','BRANCH_MANAGE','CATALOG_SERVICES','CATALOG_SERVICE_CATEGORIES','CATALOG_MEDICATIONS','CATALOG_ICD10','CATALOG_MEMBERSHIP_TIERS','CATALOG_PROMOTIONS','CATALOG_NEWS','NEWS_COMMENTS_MODERATE','SYSTEM_AUDIT','FINANCE_REPORTS','REPORT_FINANCIAL','REPORT_DEBTS','REPORT_OPERATIONAL'), 1, 1),
(2, 'BAC_SI', 'DOCTOR', 'Bác sĩ nha khoa', 'Khám lâm sàng, chẩn đoán ICD-10, lập phác đồ điều trị, kê đơn thuốc và xem lịch trực.',
 JSON_ARRAY('CLINICAL_DAILY_VISITS','CLINICAL_WORKFLOWS','CLINICAL_DISPATCH','PRESCRIPTION_WRITE','TREATMENT_PLAN_MANAGE','CLINICAL_PHOTOS','CLINICAL_XRAY','CLINICAL_LABO','LABO_SUPPLIERS','LABO_PRICING','MEDICAL_RECORD_VIEW','APPOINTMENT_VIEW','RECEPTION_MEMBERSHIPS','CUSTOMER_CARE_MANAGE','SCHEDULE_MY','HR_MY_ATTENDANCE','HR_LEAVE_REQUESTS'), 1, 1),
(3, 'LE_TAN', 'RECEPTIONIST', 'Lễ tân', 'Tiếp đón bệnh nhân, quản lý lịch hẹn, hồ sơ bệnh nhân, tra cứu hạng thẻ và CSKH.',
 JSON_ARRAY('PATIENT_PROFILE_MANAGE','RECEPTION_MEMBERSHIPS','APPOINTMENT_MANAGE','RECEPTION_CHECKIN','APPOINTMENT_VIEW','RECEPTION_DISPATCH','CUSTOMER_CARE_MANAGE','SCHEDULE_MY','HR_MY_ATTENDANCE'), 1, 1),
(4, 'KE_TOAN', 'ACCOUNTANT', 'Thu ngân / Kế toán', 'Quản lý hóa đơn viện phí, thu tiền, công nợ bệnh nhân và xử lý hoàn tiền tại chi nhánh.',
 JSON_ARRAY('FINANCE_DASHBOARD','INVOICE_CREATE','PAYMENT_COLLECT','FINANCE_DEPOSIT','FINANCE_DEBT','REFUND_MANAGE','FINANCE_EXPENSES','FINANCE_PAYROLL','FINANCE_PAYROLL_ADVANCES','FINANCE_COMMISSION_CONFIG','FINANCE_OWNER_DISTRIBUTIONS','FINANCE_REPORTS','REPORT_FINANCIAL','REPORT_DEBTS','REPORT_OPERATIONAL','SCHEDULE_MY','HR_MY_ATTENDANCE','HR_LEAVE_REQUESTS'), 1, 1),
(5, 'BENH_NHAN', 'PATIENT', 'Bệnh nhân', 'Tài khoản cổng thông tin bệnh nhân (đặt lịch hẹn trực tuyến, tra cứu hồ sơ khám cá nhân).',
 JSON_ARRAY(), 1, 1),
(6, 'QUAN_LY_KHO', 'INVENTORY_MANAGER', 'Quản lý Kho', 'Quản lý tồn kho vật tư, lô hạn dùng, phiếu nhập/xuất/điều chuyển và công nợ nhà cung cấp.',
 JSON_ARRAY('INVENTORY_STOCK','INVENTORY_BATCHES','INVENTORY_RECEIPT','INVENTORY_ISSUE','INVENTORY_TRANSFER','INVENTORY_MATERIALS','INVENTORY_CATEGORIES','SUPPLIER_MANAGE','SCHEDULE_MY','HR_MY_ATTENDANCE'), 1, 1);

SET FOREIGN_KEY_CHECKS = 1;

-- ============================================================================
-- CV-DCMS (Cuong Viet Dental Clinic Management System)
-- Seed Data for Compact Relational Schema v2.1 (33 Tables)
-- Compatible 100% with database/cv_dcms_v2_compact.sql (MySQL 8.0+ / InnoDB)
-- Default password for all demo accounts: "12345678" (BCrypt cost 10)
-- ============================================================================

USE `cv_dcms_v2_compact`;
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ============================================================================
-- 1. branches
-- ============================================================================
INSERT INTO `branches` (
  `branch_id`, `branch_code`, `branch_name`, `address`, `phone`, `email`, `tax_code`,
  `bank_accounts_json`, `session_policies_json`, `room_transition_rules_json`, `is_active`
) VALUES
(
  1, 'CN-Q1', 'Cơ sở Quận 1 – Nguyễn Trãi', '128 Nguyễn Trãi, Phường Bến Thành, Quận 1, TP.HCM',
  '02839251234', 'q1@cuongvietdental.vn', '0316889901',
  JSON_ARRAY(
    JSON_OBJECT('accountId', 1, 'bankBin', '970436', 'bankName', 'Vietcombank', 'bankShortName', 'VCB', 'accountNumber', '0071001234567', 'accountHolderName', 'PHONG KHAM RHM CUONG VIET', 'isDefault', true, 'isActive', true)
  ),
  JSON_OBJECT(
    'windows', JSON_ARRAY(
      JSON_OBJECT('windowId', 1, 'preferredSession', 'MORNING', 'startTime', '08:00:00', 'endTime', '12:00:00', 'isActive', true),
      JSON_OBJECT('windowId', 2, 'preferredSession', 'AFTERNOON', 'startTime', '13:30:00', 'endTime', '17:30:00', 'isActive', true),
      JSON_OBJECT('windowId', 3, 'preferredSession', 'EVENING', 'startTime', '18:00:00', 'endTime', '21:30:00', 'isActive', true)
    ),
    'datePolicies', JSON_ARRAY()
  ),
  JSON_ARRAY(),
  1
),
(
  2, 'CN-TD', 'Cơ sở Thủ Đức – Võ Văn Ngân', '245 Võ Văn Ngân, Phường Linh Chiểu, TP. Thủ Đức, TP.HCM',
  '02838965566', 'thuduc@cuongvietdental.vn', '0316889902',
  JSON_ARRAY(
    JSON_OBJECT('accountId', 2, 'bankBin', '970422', 'bankName', 'MB Bank', 'bankShortName', 'MB', 'accountNumber', '0909888777666', 'accountHolderName', 'PHONG KHAM RHM CUONG VIET TD', 'isDefault', true, 'isActive', true)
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
-- 2. clinic_resources (Rooms, Dental Chairs, Equipments)
-- ============================================================================
INSERT INTO `clinic_resources` (
  `resource_id`, `branch_id`, `parent_resource_id`, `resource_type`, `resource_code`,
  `resource_name`, `room_category`, `is_exclusive`, `turnover_minutes`, `status`, `specs_json`
) VALUES
-- Rooms
(1, 1, NULL, 'ROOM', 'P101', 'Phòng Khám Tổng Quát 101', 'GENERAL', 0, 10, 'ACTIVE', JSON_OBJECT('floor', 1, 'areaM2', 28)),
(2, 1, NULL, 'ROOM', 'P102', 'Phòng Tiểu Phẫu & Implant 102', 'SURGERY', 1, 15, 'ACTIVE', JSON_OBJECT('floor', 1, 'areaM2', 32, 'uvSterilizer', true)),
(3, 1, NULL, 'ROOM', 'P103', 'Phòng Chụp Phim X-Quang 103', 'IMAGING', 1, 5, 'ACTIVE', JSON_OBJECT('floor', 1, 'leadShielded', true)),
(4, 2, NULL, 'ROOM', 'P201', 'Phòng Khám Tổng Quát 201', 'GENERAL', 0, 10, 'ACTIVE', JSON_OBJECT('floor', 1, 'areaM2', 26)),
-- Dental Chairs
(5, 1, 1, 'DENTAL_CHAIR', 'G101-01', 'Ghế điều trị 01 (P101)', 'GENERAL', 0, 5, 'AVAILABLE', JSON_OBJECT('brand', 'Osstem K3', 'serial', 'OSM-K3-001', 'lastMaintenance', '2026-10-15')),
(6, 1, 1, 'DENTAL_CHAIR', 'G101-02', 'Ghế điều trị 02 (P101)', 'GENERAL', 0, 5, 'AVAILABLE', JSON_OBJECT('brand', 'Osstem K3', 'serial', 'OSM-K3-002', 'lastMaintenance', '2026-10-15')),
(7, 1, 2, 'DENTAL_CHAIR', 'G102-01', 'Ghế Phẫu Thuật 01 (P102)', 'SURGERY', 1, 10, 'AVAILABLE', JSON_OBJECT('brand', 'Sirona Intego', 'serial', 'SIR-INT-01', 'lastMaintenance', '2026-11-01')),
(8, 2, 4, 'DENTAL_CHAIR', 'G201-01', 'Ghế điều trị 01 (P201)', 'GENERAL', 0, 5, 'AVAILABLE', JSON_OBJECT('brand', 'Osstem K3', 'serial', 'OSM-K3-003', 'lastMaintenance', '2026-11-05')),
-- Equipments
(9, 1, 3, 'EQUIPMENT', 'EQ-NANO-01', 'Cảm biến X-Quang NanoPix 1', 'IMAGING', 1, 5, 'ACTIVE', JSON_OBJECT('brand', 'Eighteeth', 'model', 'NanoPix 1', 'serial', 'NPX-2026-001')),
(10, 1, 2, 'EQUIPMENT', 'EQ-PIEZO-01', 'Máy nhổ răng siêu âm Piezotome', 'SURGERY', 1, 10, 'ACTIVE', JSON_OBJECT('brand', 'Acteon', 'model', 'Piezotome Cube', 'serial', 'PZT-2026-009'));

-- ============================================================================
-- 3. users (All 6 standard roles: ADMIN, DOCTOR, RECEPTIONIST, ACCOUNTANT, PATIENT, INVENTORY_MANAGER)
-- ============================================================================
INSERT INTO `users` (
  `user_id`, `username`, `email`, `phone_number`, `password_hash`, `primary_role`,
  `primary_branch_id`, `access_control_json`, `status`
) VALUES
(1, 'admin', 'admin@cuongvietdental.vn', '0901000001', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'ADMIN', NULL, JSON_OBJECT('extraRoles', JSON_ARRAY(), 'permissions', JSON_ARRAY('ALL')), 'ACTIVE'),
(2, 'kho_q1', 'kho.q1@cuongvietdental.vn', '0901000002', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'INVENTORY_MANAGER', 1, JSON_OBJECT('branchIds', JSON_ARRAY(1, 2)), 'ACTIVE'),
(3, 'bs_khoi', 'bs.khoi@cuongvietdental.vn', '0901000003', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'DOCTOR', 1, JSON_OBJECT('specialty', 'Răng Hàm Mặt – Phục hình'), 'ACTIVE'),
(4, 'bs_nam', 'bs.nam@cuongvietdental.vn', '0901000004', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'DOCTOR', 1, JSON_OBJECT('specialty', 'Tiểu phẫu & Implant'), 'ACTIVE'),
(5, 'bs_lan', 'bs.lan@cuongvietdental.vn', '0901000005', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'DOCTOR', 1, JSON_OBJECT('chairSupport', true), 'ACTIVE'),
(6, 'letan_phuong', 'letan.phuong@cuongvietdental.vn', '0901000006', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'RECEPTIONIST', 1, JSON_OBJECT('desk', 'Q1-DESK-01'), 'ACTIVE'),
(7, 'ketoan_linh', 'ketoan.linh@cuongvietdental.vn', '0901000007', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'ACCOUNTANT', 1, JSON_OBJECT('canApprovePayroll', true), 'ACTIVE'),
(8, 'letan_trang', 'letan.trang@cuongvietdental.vn', '0901000008', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'RECEPTIONIST', 1, JSON_OBJECT('channels', JSON_ARRAY('WEB_PORTAL', 'HOTLINE')), 'ACTIVE'),
(9, 'bn_khanhvy', 'khanhvy@gmail.com', '0909002001', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'PATIENT', 1, JSON_OBJECT('verified', true), 'ACTIVE'),
(10, 'bn_tuankiet', 'tuankiet@gmail.com', '0981110006', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'PATIENT', 1, JSON_OBJECT('verified', true), 'ACTIVE');

-- ============================================================================
-- 4. staff_profiles
-- ============================================================================
INSERT INTO `staff_profiles` (
  `staff_id`, `user_id`, `primary_branch_id`, `staff_code`, `full_name`, `gender`, `dob`,
  `phone_number`, `email`, `position_title`, `practice_license_no`, `base_salary`,
  `tax_insurance_profile_json`, `employment_profile_json`, `status`
) VALUES
(1, 2, 1, 'NV-MGR-01', 'Trần Quốc Bảo', 'MALE', '1986-04-12', '0901000002', 'manager.q1@cuongvietdental.vn', 'Quản lý chi nhánh', NULL, 22000000.00,
 JSON_OBJECT('taxCode', '8012345678', 'dependents', 1, 'socialInsurance', true),
 JSON_OBJECT('branches', JSON_ARRAY(1, 2), 'bankName', 'Vietcombank', 'accountNo', '0071009990001'), 'ACTIVE'),
(2, 3, 1, 'BS-001', 'BS. CKI Nguyễn Minh Khôi', 'MALE', '1988-08-20', '0901000003', 'bs.khoi@cuongvietdental.vn', 'Bác sĩ Chuyên khoa I', 'CCHN-HCM-019882', 30000000.00,
 JSON_OBJECT('taxCode', '8022345678', 'dependents', 2, 'socialInsurance', true),
 JSON_OBJECT('specialty', 'Phục hình & Tổng quát', 'branches', JSON_ARRAY(1), 'allowedServiceCodes', JSON_ARRAY('DV-KHAM', 'DV-CAOVOI', 'DV-BOCSU', 'DV-XQUANG')), 'ACTIVE'),
(3, 4, 1, 'BS-002', 'BS. CKI Lê Hoàng Nam', 'MALE', '1990-02-14', '0901000004', 'bs.nam@cuongvietdental.vn', 'Bác sĩ Tiểu phẫu – Implant', 'CCHN-HCM-024519', 32000000.00,
 JSON_OBJECT('taxCode', '8032345678', 'dependents', 1, 'socialInsurance', true),
 JSON_OBJECT('specialty', 'Tiểu phẫu & Implant', 'branches', JSON_ARRAY(1, 2), 'allowedServiceCodes', JSON_ARRAY('DV-KHAM', 'DV-NHORANG', 'DV-IMPLANT', 'DV-XQUANG')), 'ACTIVE'),
(4, 5, 1, 'DD-001', 'Nguyễn Thị Ngọc Lan', 'FEMALE', '1997-06-18', '0901000005', 'dd.lan@cuongvietdental.vn', 'Điều dưỡng nha khoa', 'CCHN-DD-098211', 11000000.00,
 JSON_OBJECT('taxCode', '8042345678', 'dependents', 0, 'socialInsurance', true),
 JSON_OBJECT('branches', JSON_ARRAY(1)), 'ACTIVE'),
(5, 6, 1, 'LT-001', 'Lê Phương Thảo', 'FEMALE', '1998-11-05', '0901000006', 'letan.phuong@cuongvietdental.vn', 'Lễ tân tiếp đón', NULL, 10500000.00,
 JSON_OBJECT('taxCode', '8052345678', 'dependents', 0, 'socialInsurance', true),
 JSON_OBJECT('branches', JSON_ARRAY(1)), 'ACTIVE'),
(6, 7, 1, 'KT-001', 'Phạm Khánh Linh', 'FEMALE', '1993-09-22', '0901000007', 'ketoan.linh@cuongvietdental.vn', 'Kế toán tổng hợp', NULL, 15000000.00,
 JSON_OBJECT('taxCode', '8062345678', 'dependents', 1, 'socialInsurance', true),
 JSON_OBJECT('branches', JSON_ARRAY(1, 2)), 'ACTIVE'),
(7, 8, 1, 'CS-001', 'Võ Thu Trang', 'FEMALE', '1999-03-10', '0901000008', 'cskh.trang@cuongvietdental.vn', 'Chuyên viên CSKH', NULL, 10000000.00,
 JSON_OBJECT('taxCode', '8072345678', 'dependents', 0, 'socialInsurance', true),
 JSON_OBJECT('branches', JSON_ARRAY(1)), 'ACTIVE');

-- ============================================================================
-- 5a. work_shifts
-- ============================================================================
INSERT INTO `work_shifts` (
  `work_shift_id`, `branch_id`, `shift_code`, `shift_name`, `start_time`, `end_time`, `is_active`
) VALUES
(1, 1, 'MORNING', 'Ca Sáng (08:00 - 12:00)', '08:00:00', '12:00:00', 1),
(2, 1, 'AFTERNOON', 'Ca Chiều (13:30 - 17:30)', '13:30:00', '17:30:00', 1),
(3, 1, 'EVENING', 'Ca Tối (18:00 - 20:30)', '18:00:00', '20:30:00', 1),
(4, 2, 'MORNING', 'Ca Sáng (08:00 - 12:00)', '08:00:00', '12:00:00', 1),
(5, 2, 'AFTERNOON', 'Ca Chiều (13:30 - 17:30)', '13:30:00', '17:30:00', 1),
(6, 2, 'EVENING', 'Ca Tối (18:00 - 20:30)', '18:00:00', '20:30:00', 1);

-- ============================================================================
-- 5. staff_shifts
-- ============================================================================
INSERT INTO `staff_shifts` (
  `shift_id`, `branch_id`, `staff_id`, `work_shift_id`, `room_resource_id`, `chair_resource_id`,
  `shift_date`, `shift_code`, `start_time`, `end_time`, `actual_check_in`,
  `attendance_status`, `status`, `notes`
) VALUES
(1, 1, 2, 1, 1, 5, CURDATE(), 'MORNING', '08:00:00', '12:00:00', CONCAT(CURDATE(), ' 07:52:00'), 'CHECKED_IN', 'ACTIVE', 'Ca sáng BS Khôi – P101 Ghế 01'),
(2, 1, 2, 2, 1, 5, CURDATE(), 'AFTERNOON', '13:30:00', '17:30:00', NULL, 'SCHEDULED', 'ACTIVE', 'Ca chiều BS Khôi – P101 Ghế 01'),
(3, 1, 3, 1, 2, 7, CURDATE(), 'MORNING', '08:00:00', '12:00:00', CONCAT(CURDATE(), ' 07:55:00'), 'CHECKED_IN', 'ACTIVE', 'Ca sáng BS Nam – P102 Ghế Phẫu Thuật'),
(4, 1, 4, NULL, 1, 5, CURDATE(), 'FULL_DAY', '08:00:00', '17:30:00', CONCAT(CURDATE(), ' 07:45:00'), 'CHECKED_IN', 'ACTIVE', 'Điều dưỡng hỗ trợ P101'),
(5, 1, 5, NULL, NULL, NULL, CURDATE(), 'FULL_DAY', '08:00:00', '17:30:00', CONCAT(CURDATE(), ' 07:40:00'), 'CHECKED_IN', 'ACTIVE', 'Lễ tân quầy Q1');

-- ============================================================================
-- 6. leave_requests
-- ============================================================================
INSERT INTO `leave_requests` (
  `leave_id`, `staff_id`, `branch_id`, `leave_type`, `start_date`, `end_date`,
  `shift_scope`, `reason`, `status`, `approved_by_user_id`, `approved_at`
) VALUES
(1, 3, 1, 'ANNUAL', DATE_ADD(CURDATE(), INTERVAL 5 DAY), DATE_ADD(CURDATE(), INTERVAL 6 DAY),
 'FULL_DAY', 'Tham dự hội thảo Implant chuyên sâu tại Hà Nội', 'APPROVED', 2, NOW());

-- ============================================================================
-- 7. payrolls
-- ============================================================================
INSERT INTO `payrolls` (
  `payroll_id`, `period_code`, `branch_id`, `staff_id`, `period_status`, `working_days`,
  `base_salary_snapshot`, `commission_amount`, `gross_income`, `net_salary`,
  `payment_status`, `approved_by_user_id`, `calculation_breakdown_json`, `notes`
) VALUES
(1, DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 1 MONTH), '%Y-%m'), 1, 2, 'CONFIRMED', 26.00,
 30000000.00, 8500000.00, 38500000.00, 34250000.00, 'PAID', 1,
 JSON_OBJECT('allowance', 1500000, 'bhxhEmployee', 3150000, 'pitTax', 1100000, 'salaryAdvanceDeducted', 0),
 'Bảng lương tháng trước đã chi trả đầy đủ'),
(2, DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL 1 MONTH), '%Y-%m'), 1, 5, 'CONFIRMED', 26.00,
 10500000.00, 1200000.00, 11700000.00, 10597500.00, 'PAID', 1,
 JSON_OBJECT('allowance', 500000, 'bhxhEmployee', 1102500, 'pitTax', 0, 'salaryAdvanceDeducted', 0),
 'Lễ tân đạt KPI chăm sóc lịch hẹn');

-- ============================================================================
-- 8. services (including workflow_definition_json)
-- ============================================================================
INSERT INTO `services` (
  `service_id`, `category_code`, `category_name`, `service_code`, `service_name`,
  `service_type`, `unit`, `base_price`, `requires_tooth`, `is_paraclinical`, `is_bookable_online`,
  `scheduling_config_json`, `commercial_policy_json`, `clinical_specs_json`, `workflow_definition_json`, `is_active`
) VALUES
(1, 'GENERAL', 'Khám & Tư vấn', 'DV-KHAM', 'Khám & tư vấn răng hàm mặt tổng quát', 'CONSULTATION', 'Lần', 100000.00, 0, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 30, 'preparationDurationMinutes', 5, 'procedureDurationMinutes', 20, 'turnoverDurationMinutes', 5, 'allowSameVisit', true, 'isDefaultConsultation', true),
 JSON_OBJECT('vatRate', 0),
 JSON_OBJECT('description', 'Khám tổng quát và lập sơ đồ răng FDI'),
 JSON_OBJECT(
   'templateId', 1, 'templateCode', 'WF-KHAM-01', 'templateName', 'Quy trình Khám & Tư vấn tổng quát', 'status', 'ACTIVE',
   'versions', JSON_ARRAY(
     JSON_OBJECT('versionId', 1, 'versionNumber', 1, 'status', 'PUBLISHED', 'flowMode', 'CONTINUOUS',
       'steps', JSON_ARRAY(
         JSON_OBJECT('stepId', 101, 'stepCode', 'KHAM-B1', 'stepName', 'Khai thác bệnh sử & sinh hiệu', 'stepType', 'CLINICAL', 'sequenceOrder', 1, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 102, 'stepCode', 'KHAM-B2', 'stepName', 'Khám lâm sàng & lập sơ đồ răng FDI', 'stepType', 'CLINICAL', 'sequenceOrder', 2, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 103, 'stepCode', 'KHAM-B3', 'stepName', 'Tư vấn kế hoạch điều trị', 'stepType', 'CLINICAL', 'sequenceOrder', 3, 'status', 'ACTIVE')
       )
     )
   )
 ), 1),
(2, 'GENERAL', 'Nha khoa Tổng quát', 'DV-CAOVOI', 'Cạo vôi răng & đánh bóng siêu âm', 'PROCEDURE', 'Lần', 300000.00, 0, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 35, 'preparationDurationMinutes', 5, 'procedureDurationMinutes', 25, 'turnoverDurationMinutes', 5, 'allowSameVisit', true),
 JSON_OBJECT('vatRate', 0),
 NULL,
 JSON_OBJECT(
   'templateId', 2, 'templateCode', 'WF-CAOVOI-01', 'templateName', 'Quy trình Cạo vôi & Đánh bóng', 'status', 'ACTIVE',
   'versions', JSON_ARRAY(
     JSON_OBJECT('versionId', 2, 'versionNumber', 1, 'status', 'PUBLISHED', 'flowMode', 'CONTINUOUS',
       'steps', JSON_ARRAY(
         JSON_OBJECT('stepId', 201, 'stepCode', 'CV-B1', 'stepName', 'Sát khuẩn khoang miệng', 'stepType', 'CLINICAL', 'sequenceOrder', 1, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 202, 'stepCode', 'CV-B2', 'stepName', 'Lấy cao răng siêu âm 2 hàm', 'stepType', 'CLINICAL', 'sequenceOrder', 2, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 203, 'stepCode', 'CV-B3', 'stepName', 'Đánh bóng men răng', 'stepType', 'CLINICAL', 'sequenceOrder', 3, 'status', 'ACTIVE')
       )
     )
   )
 ), 1),
(3, 'PROSTHO', 'Phục hình Sứ', 'DV-BOCSU', 'Bọc răng sứ toàn sứ Zirconia', 'PROCEDURE', 'Răng', 4500000.00, 1, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 80, 'preparationDurationMinutes', 10, 'procedureDurationMinutes', 60, 'turnoverDurationMinutes', 10, 'warrantyMonths', 60),
 JSON_OBJECT('vatRate', 0),
 JSON_OBJECT('technicalRequirements', 'Yêu cầu lấy dấu gửi Labo chế tác sứ Zirconia'),
 JSON_OBJECT(
   'templateId', 3, 'templateCode', 'WF-BOCSU-01', 'templateName', 'Quy trình Bọc răng sứ Zirconia', 'status', 'ACTIVE',
   'versions', JSON_ARRAY(
     JSON_OBJECT('versionId', 3, 'versionNumber', 1, 'status', 'PUBLISHED', 'flowMode', 'INTERRUPTIBLE',
       'steps', JSON_ARRAY(
         JSON_OBJECT('stepId', 301, 'stepCode', 'BS-B1', 'stepName', 'Mài cùi răng & lấy dấu gửi Labo', 'stepType', 'CLINICAL', 'sequenceOrder', 1, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 302, 'stepCode', 'BS-B2', 'stepName', 'Gắn răng tạm', 'stepType', 'CLINICAL', 'sequenceOrder', 2, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 303, 'stepCode', 'BS-B3', 'stepName', 'Thử sứ & gắn cố định hoàn tất', 'stepType', 'CLINICAL', 'sequenceOrder', 3, 'status', 'ACTIVE')
       )
     )
   )
 ), 1),
(4, 'SURGERY', 'Tiểu phẫu Nha khoa', 'DV-NHORANG', 'Nhổ răng khôn hàm dưới lệch ngầm (Piezotome)', 'PROCEDURE', 'Răng', 2500000.00, 1, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 70, 'preparationDurationMinutes', 10, 'procedureDurationMinutes', 45, 'turnoverDurationMinutes', 15),
 JSON_OBJECT('vatRate', 0),
 JSON_OBJECT('technicalRequirements', 'Cần phim X-Quang cận chóp trước tiểu phẫu'),
 JSON_OBJECT(
   'templateId', 4, 'templateCode', 'WF-NHORANG-01', 'templateName', 'Quy trình Nhổ răng khôn Piezotome', 'status', 'ACTIVE',
   'versions', JSON_ARRAY(
     JSON_OBJECT('versionId', 4, 'versionNumber', 1, 'status', 'PUBLISHED', 'flowMode', 'CONTINUOUS',
       'steps', JSON_ARRAY(
         JSON_OBJECT('stepId', 401, 'stepCode', 'NR-B1', 'stepName', 'Đọc phim X-Quang & gây tê', 'stepType', 'CLINICAL', 'sequenceOrder', 1, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 402, 'stepCode', 'NR-B2', 'stepName', 'Tách nướu & nhổ răng bằng Piezotome', 'stepType', 'CLINICAL', 'sequenceOrder', 2, 'status', 'ACTIVE'),
         JSON_OBJECT('stepId', 403, 'stepCode', 'NR-B3', 'stepName', 'Khâu đóng vết thương & kê đơn', 'stepType', 'CLINICAL', 'sequenceOrder', 3, 'status', 'ACTIVE')
       )
     )
   )
 ), 1),
(5, 'IMAGING', 'Cận lâm sàng – X-Quang', 'DV-XQUANG', 'Chụp phim X-Quang cận chóp (NanoPix)', 'XRAY', 'Phim', 150000.00, 1, 1, 0,
 JSON_OBJECT('estimatedDurationMinutes', 15, 'preparationDurationMinutes', 2, 'procedureDurationMinutes', 8, 'turnoverDurationMinutes', 5),
 JSON_OBJECT('vatRate', 0),
 JSON_OBJECT('technicalRequirements', 'Cảm biến NanoPix 1 - Chụp X-Quang cận chóp'),
 NULL, 1);

-- ============================================================================
-- 9. promotions (Promotions & Membership Tiers)
-- ============================================================================
INSERT INTO `promotions` (
  `promotion_id`, `promo_code`, `promo_name`, `record_kind`, `discount_type`, `discount_value`,
  `min_accumulated_spend`, `point_earn_multiplier`, `start_date`, `end_date`, `used_count`, `conditions_json`, `is_active`
) VALUES
(1, 'TIER-SILVER', 'Thành viên Bạc', 'MEMBERSHIP_TIER', 'PERCENT', 5.00, 5000000.00, 1.20, NULL, NULL, 0, JSON_OBJECT('displayOrder', 1, 'description', 'Hạng thành viên Bạc'), 1),
(2, 'TIER-GOLD', 'Thành viên Vàng', 'MEMBERSHIP_TIER', 'PERCENT', 10.00, 20000000.00, 1.50, NULL, NULL, 0, JSON_OBJECT('displayOrder', 2, 'description', 'Hạng thành viên Vàng'), 1),
(3, 'PROMO-TET2026', 'Ưu đãi Chăm sóc Nụ cười 10%', 'PROMOTION', 'PERCENT', 10.00, 0.00, 1.00, DATE_SUB(CURDATE(), INTERVAL 15 DAY), DATE_ADD(CURDATE(), INTERVAL 60 DAY), 1,
 JSON_OBJECT('maxDiscountAmount', 1000000, 'minBillAmount', 500000, 'usageLimit', 200), 1);

-- ============================================================================
-- 10. patients
-- ============================================================================
INSERT INTO `patients` (
  `patient_id`, `owner_user_id`, `preferred_branch_id`, `membership_tier_id`, `patient_code`,
  `full_name`, `dob`, `gender`, `phone_number`, `id_card_number`,
  `medical_history_json`, `contact_guardian_json`, `odontogram_state_json`,
  `loyalty_points_balance`, `total_accumulated_spend`, `deposit_balance`, `status`
) VALUES
(1, 9, 1, 1, 'BN-2026-0001', 'Đỗ Khánh Vy', '1996-05-14', 'FEMALE', '0909002001', '079196001234',
 JSON_OBJECT('hasAllergies', false, 'allergyDetails', '', 'hasCardiovascularDisease', false, 'hasUnderlyingDisease', false, 'medicalHistoryCompleted', true),
 JSON_OBJECT('address', '42 Lê Lai, Quận 1, TP.HCM', 'customerSource', 'WEB_PORTAL', 'isDefault', true),
 JSON_OBJECT('nextSequenceId', 2, 'entries', JSON_ARRAY(
   JSON_OBJECT('odontogramId', 1, 'visitId', 1, 'visitCode', 'V-20261202-001', 'chartDate', CURDATE(), 'chartType', 'ADULT', 'note', 'Răng 48 mọc lệch 45 độ; Răng 16 sâu mặt nhai', 'payloadJson', '{"48":{"status":"IMPACTED","note":"Răng khôn mọc lệch 45 độ"},"16":{"status":"CARIES","note":"Sâu mặt nhai"}}', 'statusCount', 2, 'planCount', 2, 'affectedTeethCount', 2, 'isDeleted', false)
 )),
 450, 6200000.00, 500000.00, 'ACTIVE'),
(2, 10, 1, NULL, 'BN-2026-0002', 'Trương Tuấn Kiệt', '1992-10-08', 'MALE', '0981110006', '079092004567',
 JSON_OBJECT('hasAllergies', true, 'allergyDetails', 'Dị ứng Penicillin', 'hasCardiovascularDisease', false, 'hasUnderlyingDisease', false, 'medicalHistoryCompleted', true),
 JSON_OBJECT('address', '89 Nguyễn Đình Chiểu, Quận 3, TP.HCM', 'customerSource', 'RECEPTION', 'isDefault', true),
 JSON_OBJECT('nextSequenceId', 1, 'entries', JSON_ARRAY()),
 120, 1800000.00, 0.00, 'ACTIVE'),
(3, 9, 1, NULL, 'BN-2026-0003', 'Đỗ Minh Khang', '2018-03-20', 'MALE', NULL, NULL,
 JSON_OBJECT('hasAllergies', false, 'hasCardiovascularDisease', false, 'hasUnderlyingDisease', false, 'medicalHistoryCompleted', true),
 JSON_OBJECT('guardianName', 'Đỗ Khánh Vy', 'guardianPhone', '0909002001', 'guardianRelationship', 'CON', 'isDefault', false),
 JSON_OBJECT('nextSequenceId', 1, 'entries', JSON_ARRAY()),
 0, 300000.00, 0.00, 'ACTIVE');

-- ============================================================================
-- 11. appointments
-- ============================================================================
INSERT INTO `appointments` (
  `appointment_id`, `appointment_code`, `booking_group_code`, `patient_id`, `branch_id`,
  `doctor_id`, `service_id`, `room_resource_id`, `chair_resource_id`,
  `appointment_date`, `expected_time`, `expected_end_time`, `source`, `status`,
  `scheduling_snapshot_json`, `initial_symptoms`
) VALUES
(1, 'BK-20261202-001', NULL, 1, 1, 3, 4, 2, 7, CURDATE(), '09:00:00', '09:45:00', 'ONLINE', 'CHECKED_IN',
 JSON_OBJECT('session', 'MORNING', 'durationMinutes', 70, 'prepMinutes', 10, 'procMinutes', 45, 'turnoverMinutes', 15),
 'Đau âm ỉ góc hàm dưới phải, sưng lợi trùm răng 48'),
(2, 'BK-20261202-002', NULL, 2, 1, 2, 3, 1, 5, CURDATE(), '14:00:00', '15:00:00', 'RECEPTIONIST', 'CONFIRMED',
 JSON_OBJECT('session', 'AFTERNOON', 'durationMinutes', 80, 'prepMinutes', 10, 'procMinutes', 60, 'turnoverMinutes', 10),
 'Tư vấn bọc sứ răng cửa 11 bị mẻ'),
(3, 'BK-20261209-003', NULL, 1, 1, 3, 1, 2, 7, DATE_ADD(CURDATE(), INTERVAL 7 DAY), '09:30:00', '09:50:00', 'RECEPTIONIST', 'CONFIRMED',
 JSON_OBJECT('session', 'MORNING', 'durationMinutes', 30, 'prepMinutes', 5, 'procMinutes', 20, 'turnoverMinutes', 5),
 'Tái khám cắt chỉ sau nhổ răng khôn 48');

-- ============================================================================
-- 12. crm_tasks
-- ============================================================================
INSERT INTO `crm_tasks` (
  `task_id`, `task_code`, `task_type`, `branch_id`, `patient_id`, `appointment_id`,
  `assigned_staff_id`, `priority`, `due_at`, `status`, `task_payload_json`, `interactions_log_json`, `outcome_notes`
) VALUES
(1, 'CRM-2026-0001', 'RECALL_REMINDER', 1, 1, 3, 7, 'HIGH', DATE_ADD(NOW(), INTERVAL 6 DAY), 'OPEN',
 JSON_OBJECT('channel', 'PHONE', 'patientPhone', '0909002001', 'remindBeforeHours', 24),
 JSON_ARRAY(JSON_OBJECT('at', NOW(), 'by', 'Võ Thu Trang', 'note', 'Đã lên lịch nhắc cắt chỉ trước 1 ngày')),
 'Nhắc lịch tái khám cắt chỉ răng 48'),
(2, 'CRM-2026-0002', 'POST_VISIT_CARE', 1, 1, 1, 7, 'NORMAL', DATE_ADD(NOW(), INTERVAL 1 DAY), 'OPEN',
 JSON_OBJECT('channel', 'ZALO', 'checkSymptoms', JSON_ARRAY('Sưng đau', 'Chảy máu')),
 JSON_ARRAY(),
 'Hỏi thăm tình trạng sau nhổ răng khôn 24h');

-- ============================================================================
-- 13. patient_loyalty_ledger
-- ============================================================================
INSERT INTO `patient_loyalty_ledger` (
  `ledger_id`, `patient_id`, `promotion_id`, `entry_type`, `voucher_code`,
  `points_delta`, `points_balance_after`, `discount_value_snapshot`, `expires_at`,
  `reference_type`, `reference_id`, `notes`
) VALUES
(1, 1, 3, 'VOUCHER_ISSUED', 'VCH-VY-202601', 0, 450, 250000.00, DATE_ADD(NOW(), INTERVAL 30 DAY),
 'PROMOTION', 3, 'Cấp mã ưu đãi chăm sóc nụ cười 10% cho thành viên Bạc'),
(2, 1, NULL, 'POINT_EARN', NULL, 250, 450, NULL, NULL,
 'INVOICE', 1, 'Tích điểm tự động từ hóa đơn khám & tiểu phẫu');

-- ============================================================================
-- 14. suppliers
-- ============================================================================
INSERT INTO `suppliers` (
  `supplier_id`, `supplier_code`, `supplier_name`, `supplier_type`, `contact_person`,
  `phone`, `phone_number`, `email`, `address`, `tax_code`, `bank_info_json`, `debt_balance`, `is_active`
) VALUES
(1, 'NCC-DUOC-01', 'Công ty CP Dược phẩm Minh Khang', 'PHARMACY', 'Nguyễn Văn Hải',
 '0903456789', '0903456789', 'sales@minhkhangpharma.vn', '15 Cộng Hòa, Tân Bình, TP.HCM', '0311223344',
 JSON_OBJECT('bankName', 'ACB', 'accountNo', '889900112233'), 0.00, 1),
(2, 'NCC-LABO-01', 'Labo Phục Hình Răng Sứ Việt Đức', 'LABO', 'Trần Minh Tâm',
 '0908777666', '0908777666', 'order@labovietduc.vn', '210 Sư Vạn Hạnh, Quận 10, TP.HCM', '0315566778',
 JSON_OBJECT('bankName', 'Techcombank', 'accountNo', '19035566778899'), 1200000.00, 1);

-- ============================================================================
-- 15. inventory_items
-- ============================================================================
INSERT INTO `inventory_items` (
  `item_id`, `item_code`, `item_name`, `item_type`, `category_name`, `base_unit`,
  `cost_price`, `selling_price`, `min_stock_threshold`, `is_prescription_drug`, `pharma_specs_json`, `is_active`
) VALUES
(1, 'TH-AMOX-500', 'Augmentin 625mg (Amoxicillin + Clavulanic)', 'MEDICATION', 'Kháng sinh', 'Viên',
 12000.00, 18000.00, 50.00, 1,
 JSON_OBJECT('activeIngredient', 'Amoxicillin 500mg + Clavulanic 125mg', 'route', 'Uống sau ăn', 'usageInstruction', 'Ngày 2 lần, mỗi lần 1 viên'), 1),
(2, 'TH-EFF-500', 'Efferalgan 500mg (Paracetamol)', 'MEDICATION', 'Giảm đau hạ sốt', 'Viên',
 3500.00, 6000.00, 100.00, 0,
 JSON_OBJECT('activeIngredient', 'Paracetamol 500mg', 'route', 'Uống hòa tan', 'usageInstruction', 'Uống 1 viên khi đau, cách nhau 6 giờ'), 1),
(3, 'VT-TE-LIDO', 'Thuốc tê nha khoa Lidocain 2% (Ống)', 'DENTAL_MATERIAL', 'Vật tư tiểu phẫu', 'Ống',
 15000.00, 0.00, 30.00, 0,
 JSON_OBJECT('concentration', '2%', 'dosageForm', 'Ống 1.8ml vô khuẩn'), 1);

-- ============================================================================
-- 16. inventory_batches (FEFO)
-- ============================================================================
INSERT INTO `inventory_batches` (
  `batch_id`, `branch_id`, `item_id`, `supplier_id`, `batch_number`,
  `manufacturing_date`, `expiry_date`, `import_unit_cost`, `qty_imported`, `qty_on_hand`, `qty_reserved`, `status`
) VALUES
(1, 1, 1, 1, 'LOT-AUG-2026A', '2026-01-15', '2027-07-15', 12000.00, 200.00, 186.00, 0.00, 'AVAILABLE'),
(2, 1, 2, 1, 'LOT-EFF-2026B', '2026-02-01', '2027-08-01', 3500.00, 300.00, 290.00, 0.00, 'AVAILABLE'),
(3, 1, 3, 1, 'LOT-LID-2026C', '2026-03-10', '2027-03-10', 15000.00, 100.00, 98.00, 0.00, 'AVAILABLE');

-- ============================================================================
-- 17. stock_movements
-- ============================================================================
INSERT INTO `stock_movements` (
  `movement_id`, `movement_code`, `movement_type`, `branch_id`, `supplier_id`,
  `item_id`, `batch_id`, `reference_type`, `reference_id`, `qty_change`,
  `qty_balance_after`, `unit_cost`, `performed_by_user_id`, `notes`
) VALUES
(1, 'PN-2026-0001', 'RECEIPT', 1, 1, 1, 1, 'PURCHASE_ORDER', 1, 200.00, 200.00, 12000.00, 2, 'Nhập kho lô Augmentin 625mg'),
(2, 'PX-2026-0001', 'PRESCRIPTION_DISPENSE', 1, NULL, 1, 1, 'VISIT', 1, -14.00, 186.00, 12000.00, 7, 'Xuất thuốc theo đơn lượt khám V-20261202-001'),
(3, 'PX-2026-0002', 'CLINICAL_CONSUMPTION', 1, NULL, 3, 3, 'PERFORMED_SERVICE', 1, -2.00, 98.00, 15000.00, 5, 'Tiêu hao 2 ống thuốc tê ca nhổ răng khôn 48');

-- ============================================================================
-- 18. visits (with clinical_exam_json, prescription_json, emr_record_json)
-- ============================================================================
INSERT INTO `visits` (
  `visit_id`, `visit_code`, `checkin_key_token`, `patient_id`, `branch_id`, `appointment_id`,
  `primary_doctor_id`, `room_resource_id`, `chair_resource_id`, `visit_type`, `is_emergency`,
  `check_in_at`, `completed_at`, `status`, `emr_status`,
  `clinical_exam_json`, `prescription_json`, `emr_record_json`
) VALUES
(1, 'V-20261202-001', 'chk-20261202-001', 1, 1, 1, 3, 2, 7, 'APPOINTMENT', 0,
 CONCAT(CURDATE(), ' 08:55:00'), CONCAT(CURDATE(), ' 09:50:00'), 'COMPLETED', 'SIGNED_LOCKED',
 JSON_OBJECT(
   'initialSymptoms', 'Đau âm ỉ góc hàm dưới phải, sưng lợi trùm răng 48',
   'isBookedAndOnTime', true,
   'examInitialized', true,
   'examDoctorId', 3,
   'chiefComplaint', 'Đau âm ỉ góc hàm dưới phải, sưng lợi trùm răng 48',
   'vitalSignsJson', '{"bloodPressure":"115/75","heartRate":76,"temperature":36.7}',
   'summaryAssessment', 'Răng 48 mọc lệch gần 45 độ, lợi trùm viêm nhẹ, đã chụp phim cận chóp xác định chân răng tách rời ống thần kinh.',
   'notes', 'Tiểu phẫu nhổ răng 48 an toàn bằng Piezotome'
 ),
 JSON_OBJECT(
   'prescriptions', JSON_ARRAY(
     JSON_OBJECT(
       'prescriptionId', 1,
       'prescriptionCode', 'RX-20261202-001',
       'doctorId', 3,
       'doctorName', 'BS. CKI Lê Hoàng Nam',
       'diagnosisText', 'Răng khôn hàm dưới mọc lệch ngầm (Răng 48)',
       'adviceNotes', 'Cắn gạc 30 phút, chườm lạnh ngày đầu, ăn thức ăn mềm nguội, tái khám cắt chỉ sau 7 ngày.',
       'followupDate', DATE_ADD(CURDATE(), INTERVAL 7 DAY),
       'status', 'CLINIC_PURCHASE_COMPLETED',
       'purchaseChoice', 'CLINIC',
       'inventoryDeducted', true,
       'items', JSON_ARRAY(
         JSON_OBJECT('itemId', 1, 'medicationId', 1, 'drugName', 'Augmentin 625mg (Amoxicillin + Clavulanic)', 'dosage', 'Sáng 1 viên, Tối 1 viên sau ăn', 'durationDays', 7, 'quantity', 14, 'boughtQuantity', 14, 'unit', 'Viên', 'usageInstruction', 'Uống sau ăn', 'unitPrice', 18000),
         JSON_OBJECT('itemId', 2, 'medicationId', 2, 'drugName', 'Efferalgan 500mg (Paracetamol)', 'dosage', 'Uống 1 viên khi đau, cách nhau 6 giờ', 'durationDays', 5, 'quantity', 10, 'boughtQuantity', 10, 'unit', 'Viên', 'usageInstruction', 'Hòa tan trong nước', 'unitPrice', 6000)
       )
     )
   )
 ),
 JSON_OBJECT(
   'recordCode', 'EMR-20261202-001',
   'status', 'SIGNED',
   'currentVersionNumber', 1,
   'versions', JSON_ARRAY(
     JSON_OBJECT(
       'versionId', 1,
       'versionNumber', 1,
       'status', 'SIGNED',
       'contentHash', 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855',
       'signedAt', CONCAT(CURDATE(), 'T09:50:00')
     )
   )
 )),
(2, 'V-TEST-NAM-01', 'chk-test-nam-01', 2, 1, NULL, 3, 2, 7, 'WALK_IN', 0,
 CONCAT(CURDATE(), ' 09:30:00'), NULL, 'WAITING', 'DRAFT',
 JSON_OBJECT('chiefComplaint', 'Kiểm tra cao vôi & sâu răng 16', 'examDoctorId', 3, 'examInitialized', true),
 JSON_OBJECT('prescriptions', JSON_ARRAY()),
 JSON_OBJECT()),
(3, 'V-TEST-NAM-02', 'chk-test-nam-02', 3, 1, NULL, 3, 2, 7, 'WALK_IN', 0,
 CONCAT(CURDATE(), ' 10:00:00'), NULL, 'IN_EXAM', 'DRAFT',
 JSON_OBJECT('chiefComplaint', 'Đau răng hàm dưới trái 36', 'examDoctorId', 3, 'examInitialized', true),
 JSON_OBJECT('prescriptions', JSON_ARRAY()),
 JSON_OBJECT());

-- ============================================================================
-- 19. queue_tickets
-- ============================================================================
INSERT INTO `queue_tickets` (
  `ticket_id`, `visit_id`, `branch_id`, `assigned_doctor_id`, `queue_type`, `queue_date`,
  `ticket_number`, `display_number`, `is_priority`, `is_emergency`, `priority_score`,
  `priority_reason`, `status`, `issued_at`, `called_at`, `completed_at`
) VALUES
(1, 1, 1, 3, 'EXAM', CURDATE(), 1, 'P-01', 1, 0, 75,
 'ON_TIME: Bệnh nhân đặt lịch hẹn check-in đúng giờ', 'DONE',
 CONCAT(CURDATE(), ' 08:55:00'), CONCAT(CURDATE(), ' 09:00:00'), CONCAT(CURDATE(), ' 09:50:00')),
(2, 2, 1, 3, 'EXAM', CURDATE(), 2, '02', 0, 0, 10,
 'WALK_IN: Bệnh nhân chờ khám tổng quát', 'WAITING',
 CONCAT(CURDATE(), ' 09:30:00'), NULL, NULL),
(3, 3, 1, 3, 'EXAM', CURDATE(), 3, '03', 0, 0, 15,
 'WALK_IN: Bệnh nhân đang trong phòng khám', 'IN_SERVICE',
 CONCAT(CURDATE(), ' 10:00:00'), CONCAT(CURDATE(), ' 10:02:00'), NULL);

-- ============================================================================
-- 20a. icd10_diseases
-- ============================================================================
INSERT INTO `icd10_diseases` (
  `icd10_code`, `disease_name_vi`, `disease_name_en`, `is_dental_common`, `is_active`
) VALUES
('K01.0', 'Răng ngầm', 'Embedded teeth', 1, 1),
('K01.1', 'Răng mọc kẹt / Răng khôn mọc lệch ngầm', 'Impacted teeth', 1, 1),
('K02.0', 'Sâu men răng', 'Caries limited to enamel', 1, 1),
('K02.1', 'Sâu ngà răng', 'Caries of dentine', 1, 1),
('K02.9', 'Sâu răng không đặc hiệu', 'Dental caries, unspecified', 1, 1),
('K03.6', 'Cao răng và mảng bám trên răng', 'Deposits [accretions] on teeth', 1, 1),
('K04.0', 'Viêm tủy răng', 'Pulpitis', 1, 1),
('K04.1', 'Hoại tử tủy răng', 'Necrosis of pulp', 1, 1),
('K04.5', 'Viêm quanh chóp mạn tính', 'Chronic apical periodontitis', 1, 1),
('K05.0', 'Viêm nướu cấp tính', 'Acute gingivitis', 1, 1),
('K05.1', 'Viêm nướu mạn tính', 'Chronic gingivitis', 1, 1),
('K05.2', 'Viêm nha chu cấp tính', 'Acute periodontitis', 1, 1),
('K05.3', 'Viêm nha chu mạn tính', 'Chronic periodontitis', 1, 1),
('K07.2', 'Bất thường tương quan cung răng (sai khớp cắn)', 'Anomalies of dental arch relationship', 1, 1),
('K07.3', 'Bất thường vị trí răng (răng chen chúc, lệch lạc)', 'Anomalies of tooth position', 1, 1);

-- ============================================================================
-- 20. visit_diagnoses
-- ============================================================================
INSERT INTO `visit_diagnoses` (
  `diagnosis_id`, `visit_id`, `doctor_id`, `icd10_code`, `diagnosis_text`,
  `diagnosis_type`, `tooth_numbers`, `surface_codes`, `notes`
) VALUES
(1, 1, 3, 'K01.1', 'Răng khôn hàm dưới mọc lệch ngầm (Răng 48)', 'MAIN', '48', NULL, 'Chỉ định nhổ tiểu phẫu bằng máy Piezotome'),
(2, 1, 3, 'K05.2', 'Viêm quanh thân răng cấp tính nhẹ', 'SECONDARY', '48', NULL, 'Kê kháng sinh dự phòng sau nhổ');

-- ============================================================================
-- 21. treatment_plans
-- ============================================================================
INSERT INTO `treatment_plans` (
  `plan_id`, `plan_code`, `patient_id`, `branch_id`, `origin_visit_id`, `doctor_id`,
  `plan_name`, `diagnosis_summary`, `stages_meta_json`, `is_installment`,
  `installments_schedule_json`, `final_estimated_cost`, `total_paid_amount`,
  `sent_to_accounting`, `status`, `start_date`, `expected_end_date`
) VALUES
(1, 'TP-20261202-001', 1, 1, 1, 3,
 'Phác đồ Nhổ răng khôn 48 & Phục hình bảo tồn',
 'Răng 48 mọc lệch gây viêm lợi trùm; răng 16 sâu mặt nhai cần phục hình',
 JSON_ARRAY(
   JSON_OBJECT('stageId', 1, 'stageOrder', 1, 'stageName', 'Giai đoạn 1: Chụp phim & Nhổ răng khôn 48', 'status', 'COMPLETED'),
   JSON_OBJECT('stageId', 2, 'stageOrder', 2, 'stageName', 'Giai đoạn 2: Tái khám cắt chỉ & Bọc sứ răng 16', 'status', 'PENDING')
 ),
 1,
 JSON_ARRAY(
   JSON_OBJECT('installmentId', 1, 'stageId', 1, 'installmentOrder', 1, 'phaseName', 'Đợt 1', 'expectedDate', CURDATE(), 'expectedAmount', 2650000, 'paidAmount', 2650000, 'status', 'PAID'),
   JSON_OBJECT('installmentId', 2, 'stageId', 2, 'installmentOrder', 2, 'phaseName', 'Đợt 2', 'expectedDate', DATE_ADD(CURDATE(), INTERVAL 14 DAY), 'expectedAmount', 4500000, 'paidAmount', 0, 'status', 'PENDING')
 ),
 7150000.00, 2650000.00, 1, 'IN_PROGRESS', CURDATE(), DATE_ADD(CURDATE(), INTERVAL 21 DAY)),
(2, 'TP-TEST-NAM-01', 2, 1, 2, 3,
 'Kế hoạch Cạo vôi & Bọc sứ răng 16',
 '[K02.1] Sâu ngà răng 16',
 JSON_ARRAY(
   JSON_OBJECT('stageId', 201, 'stageOrder', 1, 'stageName', '[SV #1] Giai đoạn 1: Cạo vôi răng', 'status', 'PENDING', 'description', 'Dịch vụ: Cạo vôi răng & đánh bóng siêu âm', 'expectedEndDate', CURDATE()),
   JSON_OBJECT('stageId', 202, 'stageOrder', 2, 'stageName', '[SV #2] Giai đoạn 2: Bọc răng sứ Zirconia', 'status', 'PENDING', 'description', 'Dịch vụ: Bọc răng sứ toàn sứ Zirconia', 'expectedEndDate', DATE_ADD(CURDATE(), INTERVAL 14 DAY))
 ),
 0, JSON_ARRAY(), 4800000.00, 0.00, 0, 'ACCEPTED', CURDATE(), DATE_ADD(CURDATE(), INTERVAL 14 DAY)),
(3, 'TP-TEST-NAM-02', 3, 1, 3, 3,
 'Kế hoạch điều trị tủy & Bọc sứ răng 36',
 '[K04.0] Viêm tủy răng 36',
 JSON_ARRAY(
   JSON_OBJECT('stageId', 301, 'stageOrder', 1, 'stageName', '[SV #1] Giai đoạn 1: Cạo vôi & mở tủy', 'status', 'COMPLETED', 'completedAt', CONCAT(CURDATE(), 'T10:15:00'), 'description', 'Dịch vụ: Cạo vôi răng & đánh bóng siêu âm', 'expectedEndDate', CURDATE()),
   JSON_OBJECT('stageId', 302, 'stageOrder', 2, 'stageName', '[SV #2] Giai đoạn 2: Bọc răng sứ Zirconia', 'status', 'PENDING', 'description', 'Dịch vụ: Bọc răng sứ toàn sứ Zirconia', 'expectedEndDate', DATE_ADD(CURDATE(), INTERVAL 14 DAY))
 ),
 0, JSON_ARRAY(), 4800000.00, 0.00, 0, 'IN_PROGRESS', CURDATE(), DATE_ADD(CURDATE(), INTERVAL 14 DAY)),
(4, 'TP-TEST-NAM-03', 3, 1, 3, 3,
 'Kế hoạch test chặn hủy (Đã lập hóa đơn chưa thu tiền)',
 '[K04.0] Viêm tủy răng 36',
 JSON_ARRAY(
   JSON_OBJECT('stageId', 401, 'stageOrder', 1, 'stageName', '[SV #1] Giai đoạn 1: Vệ sinh & chụp phim kiểm tra', 'status', 'COMPLETED', 'completedAt', CONCAT(CURDATE(), 'T10:20:00'), 'description', 'Đã thực hiện và xuất hóa đơn chờ thu', 'expectedEndDate', CURDATE()),
   JSON_OBJECT('stageId', 402, 'stageOrder', 2, 'stageName', '[SV #2] Giai đoạn 2: Điều trị phục hồi răng 36', 'status', 'PENDING', 'description', 'Chờ thực hiện ở lần hẹn kế tiếp', 'expectedEndDate', DATE_ADD(CURDATE(), INTERVAL 14 DAY))
 ),
 0, JSON_ARRAY(), 1800000.00, 0.00, 0, 'IN_PROGRESS', CURDATE(), DATE_ADD(CURDATE(), INTERVAL 14 DAY));

-- ============================================================================
-- 22. treatment_plan_items
-- ============================================================================
INSERT INTO `treatment_plan_items` (
  `plan_item_id`, `plan_id`, `stage_order`, `stage_name`, `stage_expected_date`,
  `service_id`, `step_name`, `tooth_numbers`, `quantity`, `estimated_price`,
  `discount_amount`, `final_price`, `executed_visit_id`, `status`, `notes`
) VALUES
(1, 1, 1, 'Giai đoạn 1: Chụp phim & Nhổ răng khôn 48', CURDATE(), 5, 'Chụp phim X-Quang cận chóp răng 48', '48', 1.00, 150000.00, 0.00, 150000.00, 1, 'COMPLETED', 'Đã đồng bộ phim NanoPix'),
(2, 1, 1, 'Giai đoạn 1: Chụp phim & Nhổ răng khôn 48', CURDATE(), 4, 'Nhổ răng khôn hàm dưới lệch ngầm (Piezotome)', '48', 1.00, 2500000.00, 0.00, 2500000.00, 1, 'COMPLETED', 'Nhổ trọn vẹn, không biến chứng'),
(3, 1, 2, 'Giai đoạn 2: Tái khám cắt chỉ & Bọc sứ răng 16', DATE_ADD(CURDATE(), INTERVAL 14 DAY), 3, 'Bọc răng sứ toàn sứ Zirconia răng 16', '16', 1.00, 4500000.00, 0.00, 4500000.00, NULL, 'PLANNED', 'Thực hiện sau khi lành thương hoàn toàn'),
(4, 2, 1, '[SV #1] Giai đoạn 1: Cạo vôi răng', CURDATE(), 2, 'Cạo vôi răng & đánh bóng siêu âm', '16', 1.00, 300000.00, 0.00, 300000.00, NULL, 'PLANNED', NULL),
(5, 2, 2, '[SV #2] Giai đoạn 2: Bọc răng sứ Zirconia', DATE_ADD(CURDATE(), INTERVAL 14 DAY), 3, 'Bọc răng sứ toàn sứ Zirconia', '16', 1.00, 4500000.00, 0.00, 4500000.00, NULL, 'PLANNED', NULL),
(6, 3, 1, '[SV #1] Giai đoạn 1: Cạo vôi & mở tủy', CURDATE(), 2, 'Cạo vôi răng & đánh bóng siêu âm', '36', 1.00, 300000.00, 0.00, 300000.00, 3, 'COMPLETED', NULL),
(7, 3, 2, '[SV #2] Giai đoạn 2: Bọc răng sứ Zirconia', DATE_ADD(CURDATE(), INTERVAL 14 DAY), 3, 'Bọc răng sứ toàn sứ Zirconia', '36', 1.00, 4500000.00, 0.00, 4500000.00, NULL, 'PLANNED', NULL),
(8, 4, 1, '[SV #1] Giai đoạn 1: Vệ sinh & chụp phim kiểm tra', CURDATE(), 2, 'Cạo vôi răng & đánh bóng siêu âm', '36', 1.00, 300000.00, 0.00, 300000.00, 3, 'COMPLETED', NULL),
(9, 4, 2, '[SV #2] Giai đoạn 2: Điều trị phục hồi răng 36', DATE_ADD(CURDATE(), INTERVAL 14 DAY), 3, 'Bọc răng sứ toàn sứ Zirconia', '36', 1.00, 1500000.00, 0.00, 1500000.00, NULL, 'PLANNED', NULL);

-- ============================================================================
-- 23. performed_services
-- ============================================================================
INSERT INTO `performed_services` (
  `performed_id`, `visit_id`, `plan_item_id`, `service_id`, `doctor_id`, `assistant_id`,
  `step_name`, `tooth_numbers`, `quantity`, `unit_price`, `discount_amount`, `final_price`,
  `nanopix_study_uid`, `execution_and_result_json`, `status`, `clinical_notes`, `completed_at`
) VALUES
(1, 1, 1, 5, 3, 4, 'Chụp phim X-Quang cận chóp răng 48', '48', 1.00, 150000.00, 0.00, 150000.00,
 'NP_20261202_0001',
 JSON_OBJECT(
   'recordType', 'PARACLINICAL',
   'paraclinical', JSON_OBJECT(
     'orderId', 1, 'orderCode', 'CLS-20261202-001', 'orderStatus', 'COMPLETED', 'itemStatus', 'COMPLETED',
     'technicianId', 4, 'technicianName', 'Nguyễn Thị Ngọc Lan',
     'resultSummary', 'Răng 48 lệch 45 độ, 2 chân hội tụ, cách ống răng dưới 2mm',
     'syncedToBilling', true
   )
 ),
 'COMPLETED', 'Phim rõ nét, đủ điều kiện tiểu phẫu', CONCAT(CURDATE(), ' 09:10:00')),
(2, 1, 2, 4, 3, 4, 'Nhổ răng khôn hàm dưới lệch ngầm (Piezotome)', '48', 1.00, 2500000.00, 0.00, 2500000.00,
 NULL,
 JSON_OBJECT(
   'recordType', 'WORKFLOW',
   'workflow', JSON_OBJECT(
     'versionId', 4, 'versionNumber', 1, 'status', 'COMPLETED',
     'steps', JSON_ARRAY(
       JSON_OBJECT('stepExecutionId', 1, 'stepId', 401, 'stepCode', 'NR-B1', 'stepName', 'Đọc phim X-Quang & gây tê', 'stepType', 'CLINICAL', 'sequenceOrder', 1, 'stepOrder', 1, 'status', 'COMPLETED'),
       JSON_OBJECT('stepExecutionId', 2, 'stepId', 402, 'stepCode', 'NR-B2', 'stepName', 'Tách nướu & nhổ răng bằng Piezotome', 'stepType', 'CLINICAL', 'sequenceOrder', 2, 'stepOrder', 2, 'status', 'COMPLETED'),
       JSON_OBJECT('stepExecutionId', 3, 'stepId', 403, 'stepCode', 'NR-B3', 'stepName', 'Khâu đóng vết thương & kê đơn', 'stepType', 'CLINICAL', 'sequenceOrder', 3, 'stepOrder', 3, 'status', 'COMPLETED')
     )
   )
 ),
 'COMPLETED', 'Khâu 2 mũi chỉ tự tiêu, cầm máu tốt', CONCAT(CURDATE(), ' 09:45:00')),
(3, 3, 6, 2, 3, NULL, 'Cạo vôi răng & đánh bóng siêu âm', '36', 1.00, 300000.00, 0.00, 300000.00,
 NULL,
 JSON_OBJECT(
   'recordType', 'WORKFLOW',
   'workflow', JSON_OBJECT(
     'versionId', 2, 'versionNumber', 1, 'planStageId', 301, 'currentStepId', 203, 'currentStepName', 'Đánh bóng men răng', 'status', 'COMPLETED',
     'startedAt', CONCAT(CURDATE(), 'T10:05:00'), 'completedAt', CONCAT(CURDATE(), 'T10:15:00'),
     'steps', JSON_ARRAY(
       JSON_OBJECT('stepExecutionId', 301, 'stepId', 201, 'stepCode', 'CV-B1', 'stepName', 'Sát khuẩn khoang miệng', 'stepType', 'CLINICAL', 'sequenceOrder', 1, 'stepOrder', 1, 'status', 'COMPLETED', 'assignedStaffId', 3, 'assignedStaffName', 'BS. CKI Lê Hoàng Nam'),
       JSON_OBJECT('stepExecutionId', 302, 'stepId', 202, 'stepCode', 'CV-B2', 'stepName', 'Lấy cao răng siêu âm 2 hàm', 'stepType', 'CLINICAL', 'sequenceOrder', 2, 'stepOrder', 2, 'status', 'COMPLETED', 'assignedStaffId', 3, 'assignedStaffName', 'BS. CKI Lê Hoàng Nam'),
       JSON_OBJECT('stepExecutionId', 303, 'stepId', 203, 'stepCode', 'CV-B3', 'stepName', 'Đánh bóng men răng', 'stepType', 'CLINICAL', 'sequenceOrder', 3, 'stepOrder', 3, 'status', 'COMPLETED', 'assignedStaffId', 3, 'assignedStaffName', 'BS. CKI Lê Hoàng Nam')
     )
   )
 ),
 'COMPLETED', 'Đã vệ sinh cao răng sạch sẽ', CONCAT(CURDATE(), ' 10:15:00')),
(4, 3, 8, 2, 3, NULL, 'Cạo vôi răng & đánh bóng siêu âm', '36', 1.00, 300000.00, 0.00, 300000.00,
 NULL,
 JSON_OBJECT(
   'recordType', 'WORKFLOW',
   'workflow', JSON_OBJECT(
     'versionId', 2, 'versionNumber', 1, 'planStageId', 401, 'currentStepId', 203, 'currentStepName', 'Đánh bóng men răng', 'status', 'COMPLETED',
     'startedAt', CONCAT(CURDATE(), 'T10:16:00'), 'completedAt', CONCAT(CURDATE(), 'T10:20:00'),
     'steps', JSON_ARRAY(
       JSON_OBJECT('stepExecutionId', 401, 'stepId', 201, 'stepCode', 'CV-B1', 'stepName', 'Sát khuẩn khoang miệng', 'stepType', 'CLINICAL', 'sequenceOrder', 1, 'stepOrder', 1, 'status', 'COMPLETED', 'assignedStaffId', 3, 'assignedStaffName', 'BS. CKI Lê Hoàng Nam'),
       JSON_OBJECT('stepExecutionId', 402, 'stepId', 202, 'stepCode', 'CV-B2', 'stepName', 'Lấy cao răng siêu âm 2 hàm', 'stepType', 'CLINICAL', 'sequenceOrder', 2, 'stepOrder', 2, 'status', 'COMPLETED', 'assignedStaffId', 3, 'assignedStaffName', 'BS. CKI Lê Hoàng Nam'),
       JSON_OBJECT('stepExecutionId', 403, 'stepId', 203, 'stepCode', 'CV-B3', 'stepName', 'Đánh bóng men răng', 'stepType', 'CLINICAL', 'sequenceOrder', 3, 'stepOrder', 3, 'status', 'COMPLETED', 'assignedStaffId', 3, 'assignedStaffName', 'BS. CKI Lê Hoàng Nam')
     )
   )
 ),
 'COMPLETED', 'Đã lập hóa đơn chờ thu', CONCAT(CURDATE(), ' 10:20:00'));

-- ============================================================================
-- 23a. service_commissions
-- ============================================================================
INSERT INTO `service_commissions` (
  `commission_id`, `performed_id`, `staff_id`, `payroll_id`, `role_type`,
  `commission_amount`, `status`, `calculated_at`, `notes`
) VALUES
(1, 1, 3, NULL, 'MAIN_DOCTOR', 7500.00, 'PENDING', CONCAT(CURDATE(), ' 09:10:00'), 'Hoa hồng chụp phim X-Quang răng 48'),
(2, 2, 3, NULL, 'MAIN_DOCTOR', 250000.00, 'PENDING', CONCAT(CURDATE(), ' 09:45:00'), 'Hoa hồng tiểu phẫu nhổ răng khôn 48');

-- ============================================================================
-- 24. labo_orders
-- ============================================================================
INSERT INTO `labo_orders` (
  `labo_id`, `labo_code`, `visit_id`, `doctor_id`, `supplier_id`, `order_type`,
  `tooth_positions`, `quantity`, `unit_price`, `cost_to_clinic`, `expected_date`,
  `labo_specs_json`, `status`, `notes`
) VALUES
(1, 'LAB-20261202-001', 1, 2, 2, 'NEW', '16', 1, 4500000.00, 1200000.00,
 DATE_ADD(CURDATE(), INTERVAL 10 DAY),
 JSON_OBJECT('materialType', 'Zirconia HT', 'shadeColor', 'A2', 'labStatus', 'SENT'),
 'SENT', 'Đặt trước phôi sứ Zirconia màu A2 cho giai đoạn 2');

-- ============================================================================
-- 25. invoices
-- ============================================================================
INSERT INTO `invoices` (
  `invoice_id`, `invoice_code`, `invoice_type`, `visit_id`, `plan_id`, `patient_id`,
  `branch_id`, `cashier_id`, `promotion_id`, `loyalty_voucher_ledger_id`,
  `total_amount`, `paid_amount`, `payment_status`, `pricing_breakdown_json`, `notes`
) VALUES
(1, 'INV-20261202-001', 'MIXED', 1, 1, 1, 1, 6, 3, 1,
 2712000.00, 2712000.00, 'PAID',
 JSON_OBJECT('totalServiceAmount', 2650000, 'totalMedicineAmount', 312000, 'discountAmount', 250000, 'promotionDiscount', 250000, 'totalVatAmount', 0, 'invoiceStatus', 'ISSUED'),
 'Thanh toán đợt 1: X-Quang + Nhổ răng khôn 48 + Đơn thuốc sau nhổ'),
(2, 'INV-TEST-NAM-03', 'SERVICE', 3, 4, 3, 1, 6, NULL, NULL,
 300000.00, 0.00, 'UNPAID',
 JSON_OBJECT('totalServiceAmount', 300000, 'totalMedicineAmount', 0, 'discountAmount', 0, 'totalVatAmount', 0, 'invoiceStatus', 'ISSUED'),
 'Hóa đơn chờ thanh toán cho bước 1 phác đồ TP-TEST-NAM-03');

-- ============================================================================
-- 26. invoice_items
-- ============================================================================
INSERT INTO `invoice_items` (
  `invoice_item_id`, `invoice_id`, `item_type`, `performed_id`, `service_id`,
  `inventory_item_id`, `batch_id`, `item_name`, `line_order`, `quantity`, `unit`,
  `unit_price`, `discount_amount`, `payable_amount`, `paid_amount`, `payment_status`
) VALUES
(1, 1, 'SERVICE', 1, 5, NULL, NULL, 'Chụp phim X-Quang cận chóp (NanoPix)', 1, 1.00, 'Phim', 150000.00, 0.00, 150000.00, 150000.00, 'PAID'),
(2, 1, 'SERVICE', 2, 4, NULL, NULL, 'Nhổ răng khôn hàm dưới lệch ngầm (Piezotome)', 2, 1.00, 'Răng', 2500000.00, 250000.00, 2250000.00, 2250000.00, 'PAID'),
(3, 1, 'MEDICINE', NULL, NULL, 1, 1, 'Augmentin 625mg (Amoxicillin + Clavulanic)', 3, 14.00, 'Viên', 18000.00, 0.00, 252000.00, 252000.00, 'PAID'),
(4, 1, 'MEDICINE', NULL, NULL, 2, 2, 'Efferalgan 500mg (Paracetamol)', 4, 10.00, 'Viên', 6000.00, 0.00, 60000.00, 60000.00, 'PAID'),
(5, 2, 'SERVICE', 4, 2, NULL, NULL, 'Cạo vôi răng & đánh bóng siêu âm', 1, 1.00, 'Lần', 300000.00, 0.00, 300000.00, 0.00, 'UNPAID');

-- ============================================================================
-- 27. financial_transactions
-- ============================================================================
INSERT INTO `financial_transactions` (
  `tx_id`, `tx_code`, `branch_id`, `direction`, `tx_category`, `payment_method`, `amount`,
  `invoice_id`, `patient_id`, `supplier_id`, `staff_id`, `payroll_id`,
  `bank_snapshot_json`, `allocations_json`, `status`, `created_by_user_id`, `approved_by_user_id`
) VALUES
(1, 'TX-IN-20261202-001', 1, 'IN', 'PATIENT_PAYMENT', 'BANK_TRANSFER', 2712000.00,
 1, 1, NULL, 6, NULL,
 JSON_OBJECT('bankAccountId', 1, 'bankBin', '970436', 'bankName', 'Vietcombank', 'bankAccountNumber', '0071001234567', 'transactionRef', 'VQR20261202001'),
 JSON_ARRAY(JSON_OBJECT('invoiceId', 1, 'amount', 2712000, 'status', 'COMPLETED')),
 'COMPLETED', 7, 7),
(2, 'TX-OUT-20261201-001', 1, 'OUT', 'PAYROLL_PAYOUT', 'BANK_TRANSFER', 34250000.00,
 NULL, NULL, NULL, 2, 1,
 JSON_OBJECT('bankName', 'Vietcombank', 'transactionRef', 'PAY-BS-001'),
 JSON_ARRAY(JSON_OBJECT('payrollId', 1, 'recipientStaffId', 2, 'amount', 34250000, 'status', 'COMPLETED')),
 'COMPLETED', 7, 1);

-- ============================================================================
-- 28. medical_attachments
-- ============================================================================
INSERT INTO `medical_attachments` (
  `attachment_id`, `patient_id`, `visit_id`, `owner_type`, `owner_id`,
  `category_tag`, `tooth_numbers`, `file_name`, `file_url`, `file_meta_json`, `uploaded_by_user_id`
) VALUES
(1, 1, 1, 'PARACLINICAL', 1, 'XRAY_PERIAPICAL', '48', 'XRAY_NP_20261202_0001.jpg',
 '/uploads/nanopix/XRAY_NP_20261202_0001.jpg',
 JSON_OBJECT('mimeType', 'image/jpeg', 'byteSize', 245760, 'notes', 'Đồng bộ từ cảm biến NanoPix 1'), 4);

-- ============================================================================
-- 29. cms_posts
-- ============================================================================
INSERT INTO `cms_posts` (
  `post_id`, `parent_post_id`, `post_type`, `author_user_id`, `patient_id`, `service_id`, `visit_id`,
  `slug`, `title`, `content_body`, `rating`, `like_count`, `post_meta_json`, `status`, `published_at`
) VALUES
(1, NULL, 'NEWS_ARTICLE', 1, NULL, NULL, NULL,
 'cham-soc-sau-nho-rang-khon-piezotome',
 'Hướng dẫn chăm sóc đúng cách sau nhổ răng khôn bằng công nghệ Piezotome',
 '<p>Nhổ răng khôn bằng sóng siêu âm Piezotome giúp giảm sưng đau tối đa. Trong 24 giờ đầu, bệnh nhân nên cắn gạc chặt 30 phút, chườm lạnh bên ngoài và tránh khạc nhổ mạnh.</p>',
 NULL, 12, JSON_OBJECT('summary', '5 lưu ý quan trọng giúp vết nhổ răng khôn nhanh lành trong 7 ngày.'), 'PUBLISHED', NOW()),
(2, NULL, 'SERVICE_REVIEW', 9, 1, 4, 1,
 NULL, 'Nhổ răng khôn rất nhẹ nhàng',
 'Bác sĩ Nam làm rất êm, chụp phim X-Quang ngay tại phòng khám và giải thích rõ ràng.',
 5, 3, JSON_OBJECT('verifiedVisit', true), 'PUBLISHED', NOW());

-- ============================================================================
-- 30. chat_conversations
-- ============================================================================
INSERT INTO `chat_conversations` (
  `conversation_id`, `conversation_code`, `branch_id`, `patient_id`, `profile_id`, `customer_user_id`, `user_id`,
  `assigned_staff_id`, `channel`, `status`, `user_states_json`, `handover_logs_json`, `last_message_at`
) VALUES
(1, 'CHAT-20261202-001', 1, 1, 1, 9, 9, 7, 'WEB_WIDGET', 'STAFF_HANDLING',
 JSON_OBJECT('9', JSON_OBJECT('pinned', false, 'muted', false), '8', JSON_OBJECT('pinned', false, 'muted', false)),
 JSON_ARRAY(), NOW());

-- ============================================================================
-- 31. chat_messages
-- ============================================================================
INSERT INTO `chat_messages` (
  `message_id`, `conversation_id`, `sender_user_id`, `sender_id`, `sender_type`, `message_type`,
  `content`, `message_text`, `is_read`, `attachments_json`, `read_by_json`, `sent_at`
) VALUES
(1, 1, 9, 9, 'PATIENT', 'TEXT', 'Chào phòng khám, sau khi nhổ răng 48 bao lâu thì em ăn uống bình thường được ạ?', 'Chào phòng khám, sau khi nhổ răng 48 bao lâu thì em ăn uống bình thường được ạ?', 1, JSON_ARRAY(), JSON_OBJECT(), DATE_SUB(NOW(), INTERVAL 10 MINUTE)),
(2, 1, 8, 8, 'STAFF', 'TEXT', 'Chào chị Khánh Vy, sau 2–3 giờ hết thuốc tê chị có thể ăn cháo/đồ mềm nguội; tránh nhai bên hàm vừa nhổ trong 3 ngày đầu nhé!', 'Chào chị Khánh Vy, sau 2–3 giờ hết thuốc tê chị có thể ăn cháo/đồ mềm nguội; tránh nhai bên hàm vừa nhổ trong 3 ngày đầu nhé!', 1, JSON_ARRAY(), JSON_OBJECT(), DATE_SUB(NOW(), INTERVAL 8 MINUTE));

-- ============================================================================
-- 32. system_notifications
-- ============================================================================
INSERT INTO `system_notifications` (
  `notification_id`, `user_id`, `title`, `message`, `notification_type`,
  `is_read`, `task_id`, `branch_id`, `priority_level`, `action_url`
) VALUES
(1, 4, 'Đã có phim X-Quang: Đỗ Khánh Vy',
 'Phim X-Quang cận chóp răng 48 (NP_20261202_0001) đã đồng bộ từ NanoPix và sẵn sàng đọc phim.',
 'LAB_RESULT', 1, NULL, 1, 'NORMAL', '/doctor/daily-visits'),
(2, 9, 'Lịch tái khám cắt chỉ răng 48',
 'Chị Đỗ Khánh Vy có lịch tái khám cắt chỉ sau 7 ngày lúc 09:30 tại Cơ sở Quận 1.',
 'REEXAM_REMINDER', 0, 1, 1, 'HIGH', '/portal/appointments');

-- ============================================================================
-- 33. audit_logs
-- ============================================================================
INSERT INTO `audit_logs` (
  `audit_id`, `branch_id`, `actor_user_id`, `entity_type`, `entity_id`,
  `action_code`, `ip_address`, `before_state_json`, `after_state_json`, `metadata_json`
) VALUES
(1, 1, 6, 'APPOINTMENT', 1, 'CHECK_IN', '127.0.0.1',
 JSON_OBJECT('status', 'CONFIRMED'), JSON_OBJECT('status', 'CHECKED_IN', 'visitId', 1),
 JSON_OBJECT('source', 'RECEPTION_DESK')),
(2, 1, 4, 'VISIT', 1, 'EMR_SIGNED_LOCKED', '127.0.0.1',
 JSON_OBJECT('emrStatus', 'DRAFT'), JSON_OBJECT('emrStatus', 'SIGNED_LOCKED', 'version', 1),
 JSON_OBJECT('sha256', 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855'));

-- ============================================================================
-- 38. roles (6 vai tro chuan luu ben vung cung tap quyen permissions_json)
-- ============================================================================
INSERT INTO `roles` (
  `role_id`, `role_code`, `primary_role`, `display_name`, `description`, `permissions_json`, `is_system`, `is_active`
) VALUES
(1, 'ADMIN', 'ADMIN', 'Quản trị hệ thống', 'Toàn quyền quản trị hệ thống, tài khoản, nhân sự và đa chi nhánh.',
 JSON_ARRAY('PATIENT_PROFILE_MANAGE','RECEPTION_MEMBERSHIPS','APPOINTMENT_MANAGE','RECEPTION_CHECKIN','APPOINTMENT_VIEW','RECEPTION_DISPATCH','CUSTOMER_CARE_MANAGE','CLINICAL_DAILY_VISITS','CLINICAL_WORKFLOWS','CLINICAL_DISPATCH','PRESCRIPTION_WRITE','TREATMENT_PLAN_MANAGE','CLINICAL_PHOTOS','CLINICAL_XRAY','MEDICAL_RECORD_VIEW','CLINICAL_LABO','LABO_SUPPLIERS','LABO_PRICING','FINANCE_DASHBOARD','INVOICE_CREATE','FINANCE_DEBT','FINANCE_DEPOSIT','REFUND_MANAGE','PAYMENT_COLLECT','FINANCE_EXPENSES','FINANCE_PAYROLL','FINANCE_PAYROLL_ADVANCES','FINANCE_COMMISSION_CONFIG','FINANCE_OWNER_DISTRIBUTIONS','INVENTORY_STOCK','INVENTORY_BATCHES','INVENTORY_RECEIPT','INVENTORY_ISSUE','INVENTORY_TRANSFER','INVENTORY_MATERIALS','INVENTORY_CATEGORIES','SUPPLIER_MANAGE','STAFF_MANAGE','SCHEDULE_MANAGE','HR_BRANCH_ATTENDANCE','HR_LEAVE_APPROVE','ACCOUNT_MANAGE','ROLE_MANAGE','SYSTEM_BANS','BRANCH_MANAGE','CATALOG_SERVICES','CATALOG_SERVICE_CATEGORIES','CATALOG_MEDICATIONS','CATALOG_ICD10','CATALOG_MEMBERSHIP_TIERS','CATALOG_PROMOTIONS','CATALOG_NEWS','NEWS_COMMENTS_MODERATE','SYSTEM_AUDIT','FINANCE_REPORTS','REPORT_FINANCIAL','REPORT_DEBTS','REPORT_OPERATIONAL'), 1, 1),
(2, 'BAC_SI', 'DOCTOR', 'Bác sĩ nha khoa', 'Khám lâm sàng, chẩn đoán ICD-10, lập phác đồ điều trị, kê đơn thuốc và xem lịch trực.',
 JSON_ARRAY('CLINICAL_DAILY_VISITS','CLINICAL_WORKFLOWS','CLINICAL_DISPATCH','PRESCRIPTION_WRITE','TREATMENT_PLAN_MANAGE','CLINICAL_PHOTOS','CLINICAL_XRAY','CLINICAL_LABO','LABO_SUPPLIERS','LABO_PRICING','MEDICAL_RECORD_VIEW','APPOINTMENT_VIEW','RECEPTION_MEMBERSHIPS','CUSTOMER_CARE_MANAGE','SCHEDULE_MY','HR_MY_ATTENDANCE','HR_LEAVE_REQUESTS'), 1, 1),
(3, 'LE_TAN', 'RECEPTIONIST', 'Lễ tân', 'Tiếp đón bệnh nhân, quản lý lịch hẹn, hồ sơ bệnh nhân, tra cứu hạng thẻ và CSKH.',
 JSON_ARRAY('PATIENT_PROFILE_MANAGE','RECEPTION_MEMBERSHIPS','APPOINTMENT_MANAGE','RECEPTION_CHECKIN','APPOINTMENT_VIEW','RECEPTION_DISPATCH','CUSTOMER_CARE_MANAGE','SCHEDULE_MY','HR_MY_ATTENDANCE'), 1, 1),
(4, 'KE_TOAN', 'ACCOUNTANT', 'Thu ngân / Kế toán', 'Quản lý hóa đơn viện phí, thu tiền, công nợ bệnh nhân và xử lý hoàn tiền tại chi nhánh.',
 JSON_ARRAY('FINANCE_DASHBOARD','INVOICE_CREATE','PAYMENT_COLLECT','FINANCE_DEPOSIT','FINANCE_DEBT','REFUND_MANAGE','FINANCE_EXPENSES','FINANCE_PAYROLL','FINANCE_PAYROLL_ADVANCES','FINANCE_COMMISSION_CONFIG','FINANCE_OWNER_DISTRIBUTIONS','FINANCE_REPORTS','REPORT_FINANCIAL','REPORT_DEBTS','REPORT_OPERATIONAL','SCHEDULE_MY','HR_MY_ATTENDANCE','HR_LEAVE_REQUESTS'), 1, 1),
(5, 'BENH_NHAN', 'PATIENT', 'Bệnh nhân', 'Tài khoản cổng thông tin bệnh nhân (đặt lịch hẹn trực tuyến, tra cứu hồ sơ khám cá nhân).',
 JSON_ARRAY(), 1, 1),
(6, 'QUAN_LY_KHO', 'INVENTORY_MANAGER', 'Quản lý Kho', 'Quản lý tồn kho vật tư, lô hạn dùng, phiếu nhập/xuất/điều chuyển và công nợ nhà cung cấp.',
 JSON_ARRAY('INVENTORY_STOCK','INVENTORY_BATCHES','INVENTORY_RECEIPT','INVENTORY_ISSUE','INVENTORY_TRANSFER','INVENTORY_MATERIALS','INVENTORY_CATEGORIES','SUPPLIER_MANAGE','SCHEDULE_MY','HR_MY_ATTENDANCE'), 1, 1);

SET FOREIGN_KEY_CHECKS = 1;
