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
    JSON_OBJECT('bankCode', 'VCB', 'bankName', 'Vietcombank', 'accountNo', '0071001234567', 'accountHolder', 'PHONG KHAM RHM CUONG VIET', 'isDefault', true, 'vietQrEnabled', true)
  ),
  JSON_OBJECT(
    'gracePeriodMinutes', 15,
    'noShowCutoffMinutes', 45,
    'sessions', JSON_ARRAY(
      JSON_OBJECT('code', 'MORNING', 'start', '08:00', 'end', '12:00', 'branchCapacity', 20, 'doctorCapacity', 10),
      JSON_OBJECT('code', 'AFTERNOON', 'start', '13:30', 'end', '17:30', 'branchCapacity', 20, 'doctorCapacity', 10),
      JSON_OBJECT('code', 'EVENING', 'start', '18:00', 'end', '21:30', 'branchCapacity', 12, 'doctorCapacity', 6)
    )
  ),
  JSON_ARRAY(),
  1
),
(
  2, 'CN-TD', 'Cơ sở Thủ Đức – Võ Văn Ngân', '245 Võ Văn Ngân, Phường Linh Chiểu, TP. Thủ Đức, TP.HCM',
  '02838965566', 'thuduc@cuongvietdental.vn', '0316889902',
  JSON_ARRAY(
    JSON_OBJECT('bankCode', 'MB', 'bankName', 'MB Bank', 'accountNo', '0909888777666', 'accountHolder', 'PHONG KHAM RHM CUONG VIET TD', 'isDefault', true, 'vietQrEnabled', true)
  ),
  JSON_OBJECT(
    'gracePeriodMinutes', 15,
    'noShowCutoffMinutes', 45,
    'sessions', JSON_ARRAY(
      JSON_OBJECT('code', 'MORNING', 'start', '08:00', 'end', '12:00', 'branchCapacity', 16, 'doctorCapacity', 8),
      JSON_OBJECT('code', 'AFTERNOON', 'start', '13:30', 'end', '17:30', 'branchCapacity', 16, 'doctorCapacity', 8)
    )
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
(1, 'GENERAL', 'Khám & Tư vấn', 'DV-KHAM', 'Khám & tư vấn răng hàm mặt tổng quát', 'PROCEDURE', 'Lần', 100000.00, 0, 0, 1,
 JSON_OBJECT('prepMinutes', 5, 'procedureMinutes', 20, 'turnoverMinutes', 5, 'allowSameVisit', true),
 JSON_OBJECT('vatRate', 0, 'doctorCommissionRate', 0.10),
 JSON_OBJECT('requiresFdiChart', true),
 JSON_OBJECT('workflowCode', 'WF-KHAM-01', 'version', 1, 'flowMode', 'SINGLE_VISIT',
   'steps', JSON_ARRAY(
     JSON_OBJECT('order', 1, 'name', 'Khai thác bệnh sử & sinh hiệu'),
     JSON_OBJECT('order', 2, 'name', 'Khám lâm sàng & lập sơ đồ răng FDI'),
     JSON_OBJECT('order', 3, 'name', 'Tư vấn kế hoạch điều trị')
   )
 ), 1),
(2, 'GENERAL', 'Nha khoa Tổng quát', 'DV-CAOVOI', 'Cạo vôi răng & đánh bóng siêu âm', 'PROCEDURE', 'Lần', 300000.00, 0, 0, 1,
 JSON_OBJECT('prepMinutes', 5, 'procedureMinutes', 25, 'turnoverMinutes', 5, 'allowSameVisit', true),
 JSON_OBJECT('vatRate', 0, 'doctorCommissionRate', 0.15),
 NULL,
 JSON_OBJECT('workflowCode', 'WF-CAOVOI-01', 'version', 1, 'flowMode', 'SINGLE_VISIT',
   'steps', JSON_ARRAY(
     JSON_OBJECT('order', 1, 'name', 'Sát khuẩn khoang miệng'),
     JSON_OBJECT('order', 2, 'name', 'Lấy cao răng siêu âm 2 hàm'),
     JSON_OBJECT('order', 3, 'name', 'Đánh bóng men răng')
   )
 ), 1),
(3, 'PROSTHO', 'Phục hình Sứ', 'DV-BOCSU', 'Bọc răng sứ toàn sứ Zirconia', 'PROCEDURE', 'Răng', 4500000.00, 1, 0, 1,
 JSON_OBJECT('prepMinutes', 10, 'procedureMinutes', 60, 'turnoverMinutes', 10, 'warrantyMonths', 60),
 JSON_OBJECT('vatRate', 0, 'doctorCommissionRate', 0.20, 'allowInstallment', true),
 JSON_OBJECT('requiresLabo', true),
 JSON_OBJECT('workflowCode', 'WF-BOCSU-01', 'version', 1, 'flowMode', 'MULTI_STAGE',
   'steps', JSON_ARRAY(
     JSON_OBJECT('order', 1, 'name', 'Mài cùi răng & lấy dấu gửi Labo'),
     JSON_OBJECT('order', 2, 'name', 'Gắn răng tạm'),
     JSON_OBJECT('order', 3, 'name', 'Thử sứ & gắn cố định hoàn tất')
   )
 ), 1),
(4, 'SURGERY', 'Tiểu phẫu Nha khoa', 'DV-NHORANG', 'Nhổ răng khôn hàm dưới lệch ngầm (Piezotome)', 'PROCEDURE', 'Răng', 2500000.00, 1, 0, 1,
 JSON_OBJECT('prepMinutes', 10, 'procedureMinutes', 45, 'turnoverMinutes', 15, 'requiredEquipmentType', 'SURGERY'),
 JSON_OBJECT('vatRate', 0, 'doctorCommissionRate', 0.25),
 JSON_OBJECT('requiresXray', true),
 JSON_OBJECT('workflowCode', 'WF-NHORANG-01', 'version', 1, 'flowMode', 'SINGLE_VISIT',
   'steps', JSON_ARRAY(
     JSON_OBJECT('order', 1, 'name', 'Đọc phim X-Quang & gây tê'),
     JSON_OBJECT('order', 2, 'name', 'Tách nướu & nhổ răng bằng Piezotome'),
     JSON_OBJECT('order', 3, 'name', 'Khâu đóng vết thương & kê đơn')
   )
 ), 1),
(5, 'IMAGING', 'Cận lâm sàng – X-Quang', 'DV-XQUANG', 'Chụp phim X-Quang cận chóp (NanoPix)', 'PARACLINICAL', 'Phim', 150000.00, 1, 1, 0,
 JSON_OBJECT('prepMinutes', 2, 'procedureMinutes', 8, 'turnoverMinutes', 5, 'requiredEquipmentType', 'IMAGING'),
 JSON_OBJECT('vatRate', 0, 'doctorCommissionRate', 0.05),
 JSON_OBJECT('modality', 'INTRAORAL_XRAY', 'sensor', 'NanoPix 1'),
 NULL, 1);

-- ============================================================================
-- 9. promotions (Promotions & Membership Tiers)
-- ============================================================================
INSERT INTO `promotions` (
  `promotion_id`, `promo_code`, `promo_name`, `record_kind`, `discount_type`, `discount_value`,
  `min_accumulated_spend`, `point_earn_multiplier`, `start_date`, `end_date`, `used_count`, `conditions_json`, `is_active`
) VALUES
(1, 'TIER-SILVER', 'Thành viên Bạc', 'MEMBERSHIP_TIER', 'PERCENT', 5.00, 5000000.00, 1.20, NULL, NULL, 0, JSON_OBJECT('badgeColor', '#64748b'), 1),
(2, 'TIER-GOLD', 'Thành viên Vàng', 'MEMBERSHIP_TIER', 'PERCENT', 10.00, 20000000.00, 1.50, NULL, NULL, 0, JSON_OBJECT('badgeColor', '#f59e0b'), 1),
(3, 'PROMO-TET2026', 'Ưu đãi Chăm sóc Nụ cười 10%', 'PROMOTION', 'PERCENT', 10.00, 0.00, 1.00, DATE_SUB(CURDATE(), INTERVAL 15 DAY), DATE_ADD(CURDATE(), INTERVAL 60 DAY), 1,
 JSON_OBJECT('maxDiscount', 1000000, 'minOrder', 500000, 'usageLimit', 200), 1);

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
 JSON_OBJECT('allergies', false, 'allergyDetails', '', 'underlyingDisease', false, 'declarationCompleted', true),
 JSON_OBJECT('address', '42 Lê Lai, Quận 1, TP.HCM', 'source', 'WEB_PORTAL'),
 JSON_OBJECT('teeth', JSON_OBJECT('48', JSON_OBJECT('status', 'IMPACTED', 'note', 'Răng khôn mọc lệch 45 độ'), '16', JSON_OBJECT('status', 'CARIES', 'note', 'Sâu mặt nhai'))),
 450, 6200000.00, 500000.00, 'ACTIVE'),
(2, 10, 1, NULL, 'BN-2026-0002', 'Trương Tuấn Kiệt', '1992-10-08', 'MALE', '0981110006', '079092004567',
 JSON_OBJECT('allergies', true, 'allergyDetails', 'Dị ứng Penicillin', 'underlyingDisease', false, 'declarationCompleted', true),
 JSON_OBJECT('address', '89 Nguyễn Đình Chiểu, Quận 3, TP.HCM', 'source', 'RECEPTION'),
 JSON_OBJECT('teeth', JSON_OBJECT('11', JSON_OBJECT('status', 'FRACTURED', 'note', 'Mẻ cạnh cắn 1/3'))),
 120, 1800000.00, 0.00, 'ACTIVE'),
(3, 9, 1, NULL, 'BN-2026-0003', 'Đỗ Minh Khang', '2018-03-20', 'MALE', NULL, NULL,
 JSON_OBJECT('allergies', false, 'underlyingDisease', false, 'declarationCompleted', true),
 JSON_OBJECT('guardianName', 'Đỗ Khánh Vy', 'guardianPhone', '0909002001', 'relationship', 'CON'),
 JSON_OBJECT('teeth', JSON_OBJECT()),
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
 JSON_OBJECT('session', 'MORNING', 'prepMinutes', 10, 'procedureMinutes', 45, 'turnoverMinutes', 15),
 'Đau âm ỉ góc hàm dưới phải, sưng lợi trùm răng 48'),
(2, 'BK-20261202-002', NULL, 2, 1, 2, 3, 1, 5, CURDATE(), '14:00:00', '15:00:00', 'RECEPTIONIST', 'CONFIRMED',
 JSON_OBJECT('session', 'AFTERNOON', 'prepMinutes', 10, 'procedureMinutes', 60, 'turnoverMinutes', 10),
 'Tư vấn bọc sứ răng cửa 11 bị mẻ'),
(3, 'BK-20261209-003', NULL, 1, 1, 3, 1, 2, 7, DATE_ADD(CURDATE(), INTERVAL 7 DAY), '09:30:00', '09:50:00', 'RECEPTIONIST', 'CONFIRMED',
 JSON_OBJECT('session', 'MORNING', 'reExamination', true),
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
  `phone`, `email`, `address`, `tax_code`, `bank_info_json`, `debt_balance`, `is_active`
) VALUES
(1, 'NCC-DUOC-01', 'Công ty CP Dược phẩm Minh Khang', 'PHARMACY', 'Nguyễn Văn Hải',
 '0903456789', 'sales@minhkhangpharma.vn', '15 Cộng Hòa, Tân Bình, TP.HCM', '0311223344',
 JSON_OBJECT('bankName', 'ACB', 'accountNo', '889900112233'), 0.00, 1),
(2, 'NCC-LABO-01', 'Labo Phục Hình Răng Sứ Việt Đức', 'LABO', 'Trần Minh Tâm',
 '0908777666', 'order@labovietduc.vn', '210 Sư Vạn Hạnh, Quận 10, TP.HCM', '0315566778',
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
 JSON_OBJECT('activeIngredient', 'Amoxicillin 500mg + Clavulanic 125mg', 'route', 'Uống sau ăn', 'defaultUsage', 'Ngày 2 lần, mỗi lần 1 viên'), 1),
(2, 'TH-EFF-500', 'Efferalgan 500mg (Paracetamol)', 'MEDICATION', 'Giảm đau hạ sốt', 'Viên',
 3500.00, 6000.00, 100.00, 0,
 JSON_OBJECT('activeIngredient', 'Paracetamol 500mg', 'route', 'Uống hòa tan', 'defaultUsage', 'Uống 1 viên khi đau, cách nhau 6 giờ'), 1),
(3, 'VT-TE-LIDO', 'Thuốc tê nha khoa Lidocain 2% (Ống)', 'DENTAL_MATERIAL', 'Vật tư tiểu phẫu', 'Ống',
 15000.00, 0.00, 30.00, 0,
 JSON_OBJECT('volumeMl', 1.8, 'sterile', true), 1);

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
   'vitals', JSON_OBJECT('bloodPressure', '115/75', 'heartRate', 76, 'temperature', 36.7),
   'clinicalNotes', 'Răng 48 mọc lệch gần 45 độ, lợi trùm viêm nhẹ, đã chụp phim cận chóp xác định chân răng tách rời ống thần kinh.'
 ),
 JSON_OBJECT(
   'prescriptionCode', 'RX-20261202-001',
   'purchaseChoice', 'CLINIC_PHARMACY',
   'inventoryDeducted', true,
   'advice', 'Cắn gạc 30 phút, chườm lạnh ngày đầu, ăn thức ăn mềm nguội, tái khám cắt chỉ sau 7 ngày.',
   'items', JSON_ARRAY(
     JSON_OBJECT('itemId', 1, 'name', 'Augmentin 625mg', 'qty', 14, 'unit', 'Viên', 'dosage', 'Sáng 1 viên, Tối 1 viên sau ăn (7 ngày)'),
     JSON_OBJECT('itemId', 2, 'name', 'Efferalgan 500mg', 'qty', 10, 'unit', 'Viên', 'dosage', 'Uống 1 viên khi đau, cách nhau 6 giờ')
   )
 ),
 JSON_OBJECT(
   'recordCode', 'EMR-20261202-001',
   'currentVersionNo', 1,
   'signedByDoctorId', 3,
   'signedAt', CONCAT(CURDATE(), 'T09:50:00'),
   'latestSha256Hash', 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855'
 ));

-- ============================================================================
-- 19. queue_tickets
-- ============================================================================
INSERT INTO `queue_tickets` (
  `ticket_id`, `visit_id`, `branch_id`, `assigned_doctor_id`, `queue_type`, `queue_date`,
  `ticket_number`, `display_number`, `is_priority`, `is_emergency`, `priority_score`,
  `priority_reason`, `status`, `issued_at`, `called_at`, `completed_at`
) VALUES
(1, 1, 1, 3, 'EXAM', CURDATE(), 1, 'P-01', 1, 0, 75,
 'ON_TIME: Bệnh nhân đặt lịch hẹn check-in đúng giờ', 'COMPLETED',
 CONCAT(CURDATE(), ' 08:55:00'), CONCAT(CURDATE(), ' 09:00:00'), CONCAT(CURDATE(), ' 09:50:00'));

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
 7150000.00, 2650000.00, 1, 'IN_PROGRESS', CURDATE(), DATE_ADD(CURDATE(), INTERVAL 21 DAY));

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
(3, 1, 2, 'Giai đoạn 2: Tái khám cắt chỉ & Bọc sứ răng 16', DATE_ADD(CURDATE(), INTERVAL 14 DAY), 3, 'Bọc răng sứ toàn sứ Zirconia răng 16', '16', 1.00, 4500000.00, 0.00, 4500000.00, NULL, 'PLANNED', 'Thực hiện sau khi lành thương hoàn toàn');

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
 JSON_OBJECT('modality', 'XRAY', 'finding', 'Răng 48 lệch 45 độ, 2 chân hội tụ, cách ống răng dưới 2mm', 'synced', true),
 'COMPLETED', 'Phim rõ nét, đủ điều kiện tiểu phẫu', CONCAT(CURDATE(), ' 09:10:00')),
(2, 1, 2, 4, 3, 4, 'Nhổ răng khôn hàm dưới lệch ngầm (Piezotome)', '48', 1.00, 2500000.00, 0.00, 2500000.00,
 NULL,
 JSON_OBJECT('workflowCode', 'WF-NHORANG-01', 'completedSteps', JSON_ARRAY(1, 2, 3), 'bleedingControl', 'GOOD'),
 'COMPLETED', 'Khâu 2 mũi chỉ tự tiêu, cầm máu tốt', CONCAT(CURDATE(), ' 09:45:00'));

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
 JSON_OBJECT('material', 'Zirconia HT', 'shade', 'A2', 'warrantyYears', 5),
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
 JSON_OBJECT('servicesSubtotal', 2650000, 'medicinesSubtotal', 312000, 'voucherDiscount', 250000, 'vat', 0, 'finalPayable', 2712000),
 'Thanh toán đợt 1: X-Quang + Nhổ răng khôn 48 + Đơn thuốc sau nhổ');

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
(4, 1, 'MEDICINE', NULL, NULL, 2, 2, 'Efferalgan 500mg (Paracetamol)', 4, 10.00, 'Viên', 6000.00, 0.00, 60000.00, 60000.00, 'PAID');

-- ============================================================================
-- 27. financial_transactions
-- ============================================================================
INSERT INTO `financial_transactions` (
  `tx_id`, `tx_code`, `branch_id`, `direction`, `tx_category`, `payment_method`, `amount`,
  `invoice_id`, `patient_id`, `supplier_id`, `staff_id`, `payroll_id`,
  `bank_snapshot_json`, `allocations_json`, `status`, `created_by_user_id`, `approved_by_user_id`
) VALUES
(1, 'TX-IN-20261202-001', 1, 'IN', 'PATIENT_PAYMENT', 'BANK_TRANSFER', 2712000.00,
 1, 1, NULL, NULL, NULL,
 JSON_OBJECT('bankCode', 'VCB', 'accountNo', '0071001234567', 'vietQrRef', 'VQR20261202001'),
 JSON_ARRAY(JSON_OBJECT('invoiceId', 1, 'allocatedAmount', 2712000)),
 'COMPLETED', 7, 7),
(2, 'TX-OUT-20261201-001', 1, 'OUT', 'PAYROLL_PAYOUT', 'BANK_TRANSFER', 34250000.00,
 NULL, NULL, NULL, 2, 1,
 JSON_OBJECT('bankName', 'Vietcombank', 'ref', 'PAY-BS-001'),
 JSON_ARRAY(JSON_OBJECT('payrollId', 1, 'staffId', 2, 'netSalary', 34250000)),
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
 JSON_OBJECT('mimeType', 'image/jpeg', 'sizeBytes', 245760, 'source', 'NanoPix 1'), 4);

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
  `conversation_id`, `conversation_code`, `branch_id`, `patient_id`, `customer_user_id`,
  `assigned_staff_id`, `channel`, `status`, `user_states_json`, `handover_logs_json`, `last_message_at`
) VALUES
(1, 'CHAT-20261202-001', 1, 1, 9, 7, 'WEB_WIDGET', 'STAFF_HANDLING',
 JSON_OBJECT('9', JSON_OBJECT('unreadCount', 0), '8', JSON_OBJECT('unreadCount', 0)),
 JSON_ARRAY(), NOW());

-- ============================================================================
-- 31. chat_messages
-- ============================================================================
INSERT INTO `chat_messages` (
  `message_id`, `conversation_id`, `sender_user_id`, `sender_type`, `message_type`,
  `content`, `attachments_json`, `read_by_json`, `sent_at`
) VALUES
(1, 1, 9, 'PATIENT', 'TEXT', 'Chào phòng khám, sau khi nhổ răng 48 bao lâu thì em ăn uống bình thường được ạ?', NULL, JSON_OBJECT(), DATE_SUB(NOW(), INTERVAL 10 MINUTE)),
(2, 1, 8, 'STAFF', 'TEXT', 'Chào chị Khánh Vy, sau 2–3 giờ hết thuốc tê chị có thể ăn cháo/đồ mềm nguội; tránh nhai bên hàm vừa nhổ trong 3 ngày đầu nhé!', NULL, JSON_OBJECT(), DATE_SUB(NOW(), INTERVAL 8 MINUTE));

-- ============================================================================
-- 32. notifications
-- ============================================================================
INSERT INTO `notifications` (
  `notification_id`, `recipient_user_id`, `branch_id`, `notification_type`, `title`,
  `message`, `target_url`, `reference_type`, `reference_id`, `is_read`
) VALUES
(1, 4, 1, 'LAB_RESULT', 'Đã có phim X-Quang: Đỗ Khánh Vy',
 'Phim X-Quang cận chóp răng 48 (NP_20261202_0001) đã đồng bộ từ NanoPix và sẵn sàng đọc phim.',
 '/doctor/daily-visits', 'PERFORMED_SERVICE', 1, 1),
(2, 9, 1, 'REEXAM_REMINDER', 'Lịch tái khám cắt chỉ răng 48',
 'Chị Đỗ Khánh Vy có lịch tái khám cắt chỉ sau 7 ngày lúc 09:30 tại Cơ sở Quận 1.',
 '/portal/appointments', 'APPOINTMENT', 3, 0);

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
