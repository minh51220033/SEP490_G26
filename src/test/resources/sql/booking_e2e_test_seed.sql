-- ============================================================================
-- CV-DCMS Booking -> Scheduling -> Reception -> Check-In -> Queue E2E Test Seed
-- Target ONLY: cv_dcms_booking_e2e_test (isolated MySQL 8.0 container, port 3307)
-- Strict FK integrity: SET FOREIGN_KEY_CHECKS = 1 (ZERO constraint bypasses)
-- Password for all test accounts: "12345678" (BCrypt cost 10)
-- ============================================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 1;

-- ============================================================================
-- LEVEL 0: branches, roles, services, icd10_diseases
-- ============================================================================
-- Note DB-CRIT-03: populate BOTH physical columns AND session_policies_json!
INSERT INTO `branches` (
  `branch_id`, `branch_code`, `branch_name`, `address`, `phone`, `email`, `tax_code`,
  `opening_time`, `closing_time`, `working_days`, `resource_engine_enabled`,
  `bank_accounts_json`, `session_policies_json`, `room_transition_rules_json`, `is_active`
) VALUES
(
  1, 'BK-HN', 'Cơ sở Hà Nội (Legacy Mode)', '100 Cầu Giấy, Hà Nội', '02439110001', 'bkhn@cvdcms.test', '0109000001',
  '08:00:00', '20:00:00', '2,3,4,5,6,7,CN', 0,
  JSON_ARRAY(),
  JSON_OBJECT(
    'openingTime', '08:00:00', 'closingTime', '20:00:00', 'workingDays', '2,3,4,5,6,7,CN', 'resourceEngineEnabled', false,
    'windows', JSON_ARRAY(
      JSON_OBJECT('windowId', 1, 'preferredSession', 'MORNING', 'startTime', '08:00:00', 'endTime', '12:00:00', 'isActive', true),
      JSON_OBJECT('windowId', 2, 'preferredSession', 'AFTERNOON', 'startTime', '13:30:00', 'endTime', '17:30:00', 'isActive', true),
      JSON_OBJECT('windowId', 3, 'preferredSession', 'EVENING', 'startTime', '18:00:00', 'endTime', '20:00:00', 'isActive', true)
    ),
    'datePolicies', JSON_ARRAY()
  ),
  JSON_ARRAY(),
  1
),
(
  2, 'BK-HCM', 'Cơ sở TP.HCM (Resource Engine)', '200 Nguyễn Trãi, Quận 1, TP.HCM', '02839110002', 'bkhcm@cvdcms.test', '0109000002',
  '08:00:00', '20:00:00', '2,3,4,5,6,7,CN', 1,
  JSON_ARRAY(),
  JSON_OBJECT(
    'openingTime', '08:00:00', 'closingTime', '20:00:00', 'workingDays', '2,3,4,5,6,7,CN', 'resourceEngineEnabled', true,
    'windows', JSON_ARRAY(
      JSON_OBJECT('windowId', 4, 'preferredSession', 'MORNING', 'startTime', '08:00:00', 'endTime', '12:00:00', 'isActive', true),
      JSON_OBJECT('windowId', 5, 'preferredSession', 'AFTERNOON', 'startTime', '13:30:00', 'endTime', '17:30:00', 'isActive', true),
      JSON_OBJECT('windowId', 6, 'preferredSession', 'EVENING', 'startTime', '18:00:00', 'endTime', '20:00:00', 'isActive', true)
    ),
    'datePolicies', JSON_ARRAY()
  ),
  JSON_ARRAY(),
  1
),
(
  3, 'BK-INACT', 'Cơ sở Ngừng Hoạt Động', '99 Đường Cũ', '02439110003', 'bkinact@cvdcms.test', '0109000003',
  '08:00:00', '17:00:00', '2,3,4,5,6', 0,
  JSON_ARRAY(),
  JSON_OBJECT('openingTime', '08:00:00', 'closingTime', '17:00:00', 'workingDays', '2,3,4,5,6', 'resourceEngineEnabled', false, 'windows', JSON_ARRAY(), 'datePolicies', JSON_ARRAY()),
  JSON_ARRAY(),
  0
);

INSERT INTO `roles` (`role_id`, `role_code`, `primary_role`, `display_name`, `description`, `permissions_json`, `is_system`, `is_active`) VALUES
(1, 'ADMIN', 'ADMIN', 'Quản trị hệ thống', 'Toàn quyền hệ thống',
 JSON_ARRAY('PATIENT_PROFILE_MANAGE','RECEPTION_MEMBERSHIPS','APPOINTMENT_MANAGE','RECEPTION_CHECKIN','APPOINTMENT_VIEW','RECEPTION_DISPATCH','CUSTOMER_CARE_MANAGE','CLINICAL_DAILY_VISITS','CLINICAL_WORKFLOWS','CLINICAL_DISPATCH','PRESCRIPTION_WRITE','TREATMENT_PLAN_MANAGE','CLINICAL_PHOTOS','CLINICAL_XRAY','MEDICAL_RECORD_VIEW','CLINICAL_LABO','LABO_SUPPLIERS','LABO_PRICING','FINANCE_DASHBOARD','INVOICE_CREATE','FINANCE_DEBT','FINANCE_DEPOSIT','REFUND_MANAGE','PAYMENT_COLLECT','FINANCE_EXPENSES','FINANCE_PAYROLL','FINANCE_PAYROLL_ADVANCES','FINANCE_COMMISSION_CONFIG','FINANCE_OWNER_DISTRIBUTIONS','INVENTORY_STOCK','INVENTORY_BATCHES','INVENTORY_RECEIPT','INVENTORY_ISSUE','INVENTORY_TRANSFER','INVENTORY_MATERIALS','INVENTORY_CATEGORIES','SUPPLIER_MANAGE','STAFF_MANAGE','SCHEDULE_MANAGE','HR_BRANCH_ATTENDANCE','HR_LEAVE_APPROVE','ACCOUNT_MANAGE','ROLE_MANAGE','SYSTEM_BANS','BRANCH_MANAGE','CATALOG_SERVICES','CATALOG_SERVICE_CATEGORIES','CATALOG_MEDICATIONS','CATALOG_ICD10','CATALOG_MEMBERSHIP_TIERS','CATALOG_PROMOTIONS','CATALOG_NEWS','NEWS_COMMENTS_MODERATE','SYSTEM_AUDIT','FINANCE_REPORTS','REPORT_FINANCIAL','REPORT_DEBTS','REPORT_OPERATIONAL'), 1, 1),
(2, 'BAC_SI', 'DOCTOR', 'Bác sĩ nha khoa', 'Khám, chẩn đoán, điều trị',
 JSON_ARRAY('CLINICAL_DAILY_VISITS','CLINICAL_WORKFLOWS','CLINICAL_DISPATCH','PRESCRIPTION_WRITE','TREATMENT_PLAN_MANAGE','CLINICAL_PHOTOS','CLINICAL_XRAY','CLINICAL_LABO','LABO_SUPPLIERS','LABO_PRICING','MEDICAL_RECORD_VIEW','APPOINTMENT_VIEW','RECEPTION_MEMBERSHIPS','CUSTOMER_CARE_MANAGE','SCHEDULE_MY','HR_MY_ATTENDANCE','HR_LEAVE_REQUESTS'), 1, 1),
(3, 'LE_TAN', 'RECEPTIONIST', 'Lễ tân', 'Tiếp đón, lịch hẹn, hàng đợi',
 JSON_ARRAY('PATIENT_PROFILE_MANAGE','RECEPTION_MEMBERSHIPS','APPOINTMENT_MANAGE','RECEPTION_CHECKIN','APPOINTMENT_VIEW','RECEPTION_DISPATCH','CUSTOMER_CARE_MANAGE','SCHEDULE_MY','HR_MY_ATTENDANCE'), 1, 1),
(4, 'KE_TOAN', 'ACCOUNTANT', 'Kế toán', 'Tài chính',
 JSON_ARRAY('FINANCE_DASHBOARD','INVOICE_CREATE','PAYMENT_COLLECT','FINANCE_DEPOSIT','FINANCE_DEBT','REFUND_MANAGE','FINANCE_EXPENSES','SCHEDULE_MY','HR_MY_ATTENDANCE'), 1, 1),
(5, 'BENH_NHAN', 'PATIENT', 'Bệnh nhân', 'Cổng bệnh nhân',
 JSON_ARRAY(), 1, 1),
(6, 'QUAN_LY_KHO', 'INVENTORY_MANAGER', 'Quản lý Kho', 'Kho vật tư',
 JSON_ARRAY('INVENTORY_STOCK','INVENTORY_BATCHES','INVENTORY_RECEIPT','INVENTORY_ISSUE','INVENTORY_TRANSFER','INVENTORY_MATERIALS','INVENTORY_CATEGORIES','SUPPLIER_MANAGE'), 1, 1);

-- Services: 30-min, 60-min (explicit), 60-min (estimatedOnly -> probes SCHED-H1), XRAY, INACTIVE, PRODUCT
INSERT INTO `services` (
  `service_id`, `category_code`, `category_name`, `service_code`, `service_name`, `service_type`,
  `unit`, `base_price`, `requires_tooth`, `is_paraclinical`, `is_bookable_online`,
  `scheduling_config_json`, `commercial_policy_json`, `is_active`
) VALUES
(1, 'GENERAL', 'Khám tổng quát', 'SVC-30', 'Khám & cạo vôi răng (30 phút)', 'CONSULTATION', 'Lần', 200000.00, 0, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 30, 'preparationDurationMinutes', 0, 'procedureDurationMinutes', 30, 'turnoverDurationMinutes', 0, 'requiresChair', true, 'isRoomExclusive', false, 'isDefaultConsultation', true, 'allowSameVisit', true, 'resourceRequirements', JSON_ARRAY()),
 JSON_OBJECT('vatPercent', 0), 1),
(2, 'RESTORATIVE', 'Điều trị phục hồi', 'SVC-60', 'Điều trị tủy & Trám thẩm mỹ (60 phút)', 'PROCEDURE', 'Răng', 1200000.00, 1, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 60, 'preparationDurationMinutes', 0, 'procedureDurationMinutes', 60, 'turnoverDurationMinutes', 0, 'requiresChair', true, 'isRoomExclusive', false, 'allowSameVisit', true, 'resourceRequirements', JSON_ARRAY()),
 JSON_OBJECT('vatPercent', 0), 1),
-- Service with estimatedDurationMinutes=60 but procedureDurationMinutes omitted (tests SCHED-H1!)
(3, 'SURGERY', 'Tiểu phẫu', 'SVC-60-EST', 'Nhổ răng khôn (60 phút - est only)', 'PROCEDURE', 'Răng', 2000000.00, 1, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 60, 'preparationDurationMinutes', 0, 'turnoverDurationMinutes', 0, 'requiresChair', true, 'isRoomExclusive', false, 'allowSameVisit', true, 'resourceRequirements', JSON_ARRAY()),
 JSON_OBJECT('vatPercent', 0), 1),
(4, 'IMAGING', 'Chẩn đoán hình ảnh', 'SVC-XRAY', 'Chụp phim X-Quang Toàn Cảnh', 'XRAY', 'Phim', 250000.00, 0, 1, 0,
 JSON_OBJECT('estimatedDurationMinutes', 15, 'preparationDurationMinutes', 0, 'procedureDurationMinutes', 15, 'turnoverDurationMinutes', 0, 'requiresChair', false, 'isRoomExclusive', true, 'allowSameVisit', true, 'resourceRequirements', JSON_ARRAY()),
 JSON_OBJECT('vatPercent', 0), 1),
(5, 'GENERAL', 'Khám tổng quát', 'SVC-INACT', 'Dịch vụ ngừng hoạt động', 'PROCEDURE', 'Lần', 100000.00, 0, 0, 1,
 JSON_OBJECT('estimatedDurationMinutes', 30, 'procedureDurationMinutes', 30, 'requiresChair', true, 'resourceRequirements', JSON_ARRAY()),
 JSON_OBJECT('vatPercent', 0), 0),
(6, 'RETAIL', 'Sản phẩm', 'SVC-PROD', 'Bàn chải điện (PRODUCT không đặt lịch)', 'PRODUCT', 'Cái', 500000.00, 0, 0, 0,
 JSON_OBJECT('estimatedDurationMinutes', 10, 'procedureDurationMinutes', 10, 'requiresChair', false, 'resourceRequirements', JSON_ARRAY()),
 JSON_OBJECT('vatPercent', 0), 1);

-- ============================================================================
-- LEVEL 1: clinic_resources (ROOM before CHAIR/EQUIPMENT), users, work_shifts
-- ============================================================================
INSERT INTO `clinic_resources` (`resource_id`, `branch_id`, `parent_resource_id`, `resource_type`, `resource_code`, `resource_name`, `room_category`, `is_exclusive`, `turnover_minutes`, `status`, `specs_json`) VALUES
-- Branch 1 Rooms & Chairs (Active + Inactive + Maintenance)
(1, 1, NULL, 'ROOM', 'P101', 'Phòng Khám 101 HN', 'GENERAL', 0, 0, 'ACTIVE', JSON_OBJECT('floor', 1)),
(2, 1, NULL, 'ROOM', 'P102', 'Phòng Điều Trị 102 HN', 'GENERAL', 0, 0, 'ACTIVE', JSON_OBJECT('floor', 1)),
(3, 1, NULL, 'ROOM', 'P199', 'Phòng Bảo Trì 199 HN', 'GENERAL', 0, 0, 'INACTIVE', JSON_OBJECT('floor', 2)),
(4, 1, 1, 'DENTAL_CHAIR', 'G101-01', 'Ghế 01 (P101)', 'GENERAL', 0, 0, 'AVAILABLE', JSON_OBJECT('brand', 'Osstem')),
(5, 1, 2, 'DENTAL_CHAIR', 'G102-01', 'Ghế 01 (P102)', 'GENERAL', 0, 0, 'AVAILABLE', JSON_OBJECT('brand', 'Osstem')),
(6, 1, 3, 'DENTAL_CHAIR', 'G199-01', 'Ghế Bảo Trì (P199)', 'GENERAL', 0, 0, 'MAINTENANCE', JSON_OBJECT('brand', 'Osstem')),
-- Branch 2 Rooms, Chairs & Equipment (Resource Engine Active!)
(7, 2, NULL, 'ROOM', 'P201', 'Phòng Khám 201 HCM', 'GENERAL', 0, 0, 'ACTIVE', JSON_OBJECT('floor', 1)),
(8, 2, NULL, 'ROOM', 'P202', 'Phòng Tiểu Phẫu 202 HCM', 'SURGERY', 1, 0, 'ACTIVE', JSON_OBJECT('floor', 1)),
(9, 2, 7, 'DENTAL_CHAIR', 'G201-01', 'Ghế 01 (P201)', 'GENERAL', 0, 0, 'AVAILABLE', JSON_OBJECT('brand', 'Sirona')),
(10, 2, 8, 'DENTAL_CHAIR', 'G202-01', 'Ghế 01 (P202)', 'SURGERY', 1, 0, 'AVAILABLE', JSON_OBJECT('brand', 'Sirona')),
(11, 2, 7, 'EQUIPMENT', 'EQ-XRAY-B2', 'Máy X-Quang HCM', 'IMAGING', 1, 0, 'ACTIVE', JSON_OBJECT('equipmentType', 'XRAY_MACHINE'));

INSERT INTO `users` (
  `user_id`, `username`, `email`, `phone_number`, `password_hash`, `primary_role`,
  `primary_branch_id`, `access_control_json`, `status`
) VALUES
(1, 'bk_admin', 'bk_admin@cvdcms.test', '0930000001', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'ADMIN', NULL, JSON_OBJECT(), 'ACTIVE'),
(2, 'bk_recep_b1_a', 'bk_recep_b1_a@cvdcms.test', '0930000002', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'RECEPTIONIST', 1, JSON_OBJECT(), 'ACTIVE'),
(3, 'bk_recep_b1_b', 'bk_recep_b1_b@cvdcms.test', '0930000003', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'RECEPTIONIST', 1, JSON_OBJECT(), 'ACTIVE'),
(4, 'bk_recep_b2', 'bk_recep_b2@cvdcms.test', '0930000004', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'RECEPTIONIST', 2, JSON_OBJECT(), 'ACTIVE'),
(5, 'bk_doc_b1_avail', 'bk_doc_b1_avail@cvdcms.test', '0930000005', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'DOCTOR', 1, JSON_OBJECT(), 'ACTIVE'),
(6, 'bk_doc_b1_leave', 'bk_doc_b1_leave@cvdcms.test', '0930000006', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'DOCTOR', 1, JSON_OBJECT(), 'ACTIVE'),
(7, 'bk_doc_b1_busy', 'bk_doc_b1_busy@cvdcms.test', '0930000007', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'DOCTOR', 1, JSON_OBJECT(), 'ACTIVE'),
(8, 'bk_doc_b1_unassigned', 'bk_doc_b1_un@cvdcms.test', '0930000008', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'DOCTOR', 1, JSON_OBJECT(), 'ACTIVE'),
(9, 'bk_doc_b2_res', 'bk_doc_b2_res@cvdcms.test', '0930000009', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'DOCTOR', 2, JSON_OBJECT(), 'ACTIVE'),
-- Read-only staff (only APPOINTMENT_VIEW, NO APPOINTMENT_MANAGE / RECEPTION_CHECKIN) to test CRITICAL-03 RBAC!
(10, 'bk_readonly_b1', 'bk_ro_b1@cvdcms.test', '0930000010', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'RECEPTIONIST', 1,
 JSON_OBJECT('customPermissionsEnabled', true, 'grantedPermissions', JSON_ARRAY('APPOINTMENT_VIEW')), 'ACTIVE'),
(11, 'bk_patient_a', 'bk_pat_a@cvdcms.test', '0940000001', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'PATIENT', 1, JSON_OBJECT(), 'ACTIVE'),
(12, 'bk_patient_b', 'bk_pat_b@cvdcms.test', '0940000002', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'PATIENT', 1, JSON_OBJECT(), 'ACTIVE'),
(13, 'bk_patient_incomp', 'bk_pat_inc@cvdcms.test', '0940000003', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'PATIENT', 1, JSON_OBJECT(), 'ACTIVE'),
(14, 'bk_patient_b2', 'bk_pat_b2@cvdcms.test', '0940000004', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'PATIENT', 2, JSON_OBJECT(), 'ACTIVE'),
(15, 'bk_pat_conc1', 'bk_conc1@cvdcms.test', '0940000011', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'PATIENT', 1, JSON_OBJECT(), 'ACTIVE'),
(16, 'bk_pat_conc2', 'bk_conc2@cvdcms.test', '0940000012', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'PATIENT', 1, JSON_OBJECT(), 'ACTIVE'),
(17, 'bk_pat_conc3', 'bk_conc3@cvdcms.test', '0940000013', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'PATIENT', 1, JSON_OBJECT(), 'ACTIVE'),
(18, 'bk_pat_conc4', 'bk_conc4@cvdcms.test', '0940000014', '$2a$10$yDBkY01w6Rd2BUxqfSN.dOPC20XsmPfdWGDIjjq0hz.pmP34V/sse', 'PATIENT', 1, JSON_OBJECT(), 'ACTIVE');

INSERT INTO `work_shifts` (`work_shift_id`, `branch_id`, `shift_code`, `shift_name`, `start_time`, `end_time`, `is_active`) VALUES
(1, 1, 'MORNING', 'Ca Sáng HN', '08:00:00', '12:00:00', 1),
(2, 1, 'AFTERNOON', 'Ca Chiều HN', '13:30:00', '17:30:00', 1),
(3, 1, 'EVENING', 'Ca Tối HN', '18:00:00', '20:00:00', 1),
(4, 1, 'DISABLED_SHIFT', 'Ca Ngừng Hoạt Động', '20:00:00', '22:00:00', 0),
(5, 2, 'MORNING', 'Ca Sáng HCM', '08:00:00', '12:00:00', 1),
(6, 2, 'AFTERNOON', 'Ca Chiều HCM', '13:30:00', '17:30:00', 1);

-- ============================================================================
-- LEVEL 2: staff_profiles, patients
-- ============================================================================
INSERT INTO `staff_profiles` (
  `staff_id`, `user_id`, `primary_branch_id`, `staff_code`, `full_name`, `gender`, `dob`,
  `phone_number`, `email`, `position_title`, `practice_license_no`, `base_salary`, `employment_profile_json`, `status`
) VALUES
(1, 2, 1, 'BK-LT-1A', 'Lễ Tân Hà Nội A', 'FEMALE', '1997-01-01', '0930000002', 'bk_recep_b1_a@cvdcms.test', 'Lễ tân', NULL, 10000000.00, JSON_OBJECT('branches', JSON_ARRAY(1)), 'ACTIVE'),
(2, 3, 1, 'BK-LT-1B', 'Lễ Tân Hà Nội B', 'FEMALE', '1997-02-02', '0930000003', 'bk_recep_b1_b@cvdcms.test', 'Lễ tân', NULL, 10000000.00, JSON_OBJECT('branches', JSON_ARRAY(1)), 'ACTIVE'),
(3, 4, 2, 'BK-LT-2', 'Lễ Tân HCM', 'FEMALE', '1997-03-03', '0930000004', 'bk_recep_b2@cvdcms.test', 'Lễ tân', NULL, 10000000.00, JSON_OBJECT('branches', JSON_ARRAY(2)), 'ACTIVE'),
(4, 5, 1, 'BK-BS-AVAIL', 'BS. Nguyễn Sẵn Sàng', 'MALE', '1986-05-05', '0930000005', 'bk_doc_b1_avail@cvdcms.test', 'Bác sĩ RHM', 'CCHN-BK-01', 30000000.00,
 JSON_OBJECT('branches', JSON_ARRAY(1), 'allowedServiceIds', JSON_ARRAY(1, 2, 3), 'defaultRoomId', 1, 'defaultChairId', 4), 'ACTIVE'),
(5, 6, 1, 'BK-BS-LEAVE', 'BS. Trần Nghỉ Phép', 'MALE', '1987-06-06', '0930000006', 'bk_doc_b1_leave@cvdcms.test', 'Bác sĩ RHM', 'CCHN-BK-02', 30000000.00,
 JSON_OBJECT('branches', JSON_ARRAY(1), 'allowedServiceIds', JSON_ARRAY(1, 2, 3)), 'ACTIVE'),
(6, 7, 1, 'BK-BS-BUSY', 'BS. Lê Kín Lịch', 'FEMALE', '1988-07-07', '0930000007', 'bk_doc_b1_busy@cvdcms.test', 'Bác sĩ RHM', 'CCHN-BK-03', 30000000.00,
 JSON_OBJECT('branches', JSON_ARRAY(1), 'allowedServiceIds', JSON_ARRAY(1, 2, 3), 'defaultRoomId', 2, 'defaultChairId', 5), 'ACTIVE'),
(7, 8, 1, 'BK-BS-UNASS', 'BS. Phạm Chưa Phân Ca', 'MALE', '1989-08-08', '0930000008', 'bk_doc_b1_un@cvdcms.test', 'Bác sĩ RHM', 'CCHN-BK-04', 28000000.00,
 JSON_OBJECT('branches', JSON_ARRAY(1)), 'ACTIVE'),
(8, 9, 2, 'BK-BS-HCM', 'BS. Võ Tài Nguyên HCM', 'FEMALE', '1988-09-09', '0930000009', 'bk_doc_b2_res@cvdcms.test', 'Bác sĩ RHM HCM', 'CCHN-BK-05', 32000000.00,
 JSON_OBJECT('branches', JSON_ARRAY(2), 'allowedServiceIds', JSON_ARRAY(1, 2, 3), 'defaultRoomId', 7, 'defaultChairId', 9), 'ACTIVE'),
(9, 10, 1, 'BK-RO-B1', 'Nhân Viên Chỉ Xem', 'MALE', '1995-10-10', '0930000010', 'bk_ro_b1@cvdcms.test', 'Hỗ trợ xem lịch', NULL, 9000000.00,
 JSON_OBJECT('branches', JSON_ARRAY(1)), 'ACTIVE');

INSERT INTO `patients` (
  `patient_id`, `owner_user_id`, `preferred_branch_id`, `patient_code`, `full_name`,
  `dob`, `gender`, `phone_number`, `id_card_number`, `status`
) VALUES
(1, 11, 1, 'BK-BN-001', 'Bệnh Nhân Đầy Đủ A', '1994-04-10', 'FEMALE', '0940000001', '001194000101', 'ACTIVE'),
(2, 12, 1, 'BK-BN-002', 'Bệnh Nhân Đã Check-In B', '1992-05-15', 'MALE', '0940000002', '001192000102', 'ACTIVE'),
-- Patient missing dob & id_card_number (incomplete profile test)
(3, 13, 1, 'BK-BN-003', 'Bệnh Nhân Thiếu Thông Tin', NULL, NULL, '0940000003', NULL, 'ACTIVE'),
(4, 14, 2, 'BK-BN-004', 'Bệnh Nhân Chi Nhánh HCM', '1991-08-20', 'FEMALE', '0940000004', '079191000104', 'ACTIVE'),
(5, 15, 1, 'BK-BN-C01', 'Bệnh Nhân Đồng Thời 1', '1995-01-01', 'MALE', '0940000011', '001195000201', 'ACTIVE'),
(6, 16, 1, 'BK-BN-C02', 'Bệnh Nhân Đồng Thời 2', '1995-01-02', 'FEMALE', '0940000012', '001195000202', 'ACTIVE'),
(7, 17, 1, 'BK-BN-C03', 'Bệnh Nhân Đồng Thời 3', '1995-01-03', 'MALE', '0940000013', '001195000203', 'ACTIVE'),
(8, 18, 1, 'BK-BN-C04', 'Bệnh Nhân Đồng Thời 4', '1995-01-04', 'FEMALE', '0940000014', '001195000204', 'ACTIVE');

-- ============================================================================
-- LEVEL 3: staff_shifts, leave_requests, appointments
-- ============================================================================
-- Shifts for TODAY, TODAY+1, TODAY+2, TODAY+3 (doc_b1_unassigned intentionally has 0 shifts!)
INSERT INTO `staff_shifts` (
  `shift_id`, `branch_id`, `staff_id`, `work_shift_id`, `room_resource_id`, `chair_resource_id`,
  `shift_date`, `shift_code`, `start_time`, `end_time`, `attendance_status`, `status`
) VALUES
-- TODAY (for reception/check-in/walk-in/queue tests)
(1, 1, 4, 1, 1, 4, CURDATE(), 'MORNING', '08:00:00', '12:00:00', 'SCHEDULED', 'ACTIVE'),
(2, 1, 4, 2, 1, 4, CURDATE(), 'AFTERNOON', '13:30:00', '17:30:00', 'SCHEDULED', 'ACTIVE'),
(3, 1, 4, 3, 1, 4, CURDATE(), 'EVENING', '18:00:00', '20:00:00', 'SCHEDULED', 'ACTIVE'),
(4, 1, 6, 1, 2, 5, CURDATE(), 'MORNING', '08:00:00', '12:00:00', 'SCHEDULED', 'ACTIVE'),
(5, 1, 6, 2, 2, 5, CURDATE(), 'AFTERNOON', '13:30:00', '17:30:00', 'SCHEDULED', 'ACTIVE'),
(6, 2, 8, 5, 7, 9, CURDATE(), 'MORNING', '08:00:00', '12:00:00', 'SCHEDULED', 'ACTIVE'),
(7, 2, 8, 6, 7, 9, CURDATE(), 'AFTERNOON', '13:30:00', '17:30:00', 'SCHEDULED', 'ACTIVE'),
-- TODAY + 1 (for booking, overlap, auto-assign, leave tests)
(8, 1, 4, 1, 1, 4, DATE_ADD(CURDATE(), INTERVAL 1 DAY), 'MORNING', '08:00:00', '12:00:00', 'SCHEDULED', 'ACTIVE'),
(9, 1, 4, 2, 1, 4, DATE_ADD(CURDATE(), INTERVAL 1 DAY), 'AFTERNOON', '13:30:00', '17:30:00', 'SCHEDULED', 'ACTIVE'),
(10, 1, 5, 1, 2, 5, DATE_ADD(CURDATE(), INTERVAL 1 DAY), 'MORNING', '08:00:00', '12:00:00', 'SCHEDULED', 'ON_LEAVE'),
(11, 1, 6, 1, 2, 5, DATE_ADD(CURDATE(), INTERVAL 1 DAY), 'MORNING', '08:00:00', '12:00:00', 'SCHEDULED', 'ACTIVE'),
-- Disabled/CANCELLED shift (must NOT be used for booking!)
(12, 1, 6, 2, 2, 5, DATE_ADD(CURDATE(), INTERVAL 1 DAY), 'AFTERNOON', '13:30:00', '17:30:00', 'SCHEDULED', 'CANCELLED'),
(13, 2, 8, 5, 7, 9, DATE_ADD(CURDATE(), INTERVAL 1 DAY), 'MORNING', '08:00:00', '12:00:00', 'SCHEDULED', 'ACTIVE'),
(14, 2, 8, 6, 7, 9, DATE_ADD(CURDATE(), INTERVAL 1 DAY), 'AFTERNOON', '13:30:00', '17:30:00', 'SCHEDULED', 'ACTIVE'),
-- TODAY + 2 (for concurrency, reschedule, duration tests)
(15, 1, 4, 1, 1, 4, DATE_ADD(CURDATE(), INTERVAL 2 DAY), 'MORNING', '08:00:00', '12:00:00', 'SCHEDULED', 'ACTIVE'),
(16, 1, 4, 2, 1, 4, DATE_ADD(CURDATE(), INTERVAL 2 DAY), 'AFTERNOON', '13:30:00', '17:30:00', 'SCHEDULED', 'ACTIVE'),
(17, 1, 5, 1, 2, 5, DATE_ADD(CURDATE(), INTERVAL 2 DAY), 'MORNING', '08:00:00', '12:00:00', 'SCHEDULED', 'ACTIVE'),
(18, 1, 6, 1, 2, 5, DATE_ADD(CURDATE(), INTERVAL 2 DAY), 'MORNING', '08:00:00', '12:00:00', 'SCHEDULED', 'ACTIVE'),
(19, 2, 8, 5, 7, 9, DATE_ADD(CURDATE(), INTERVAL 2 DAY), 'MORNING', '08:00:00', '12:00:00', 'SCHEDULED', 'ACTIVE'),
(20, 2, 8, 6, 7, 9, DATE_ADD(CURDATE(), INTERVAL 2 DAY), 'AFTERNOON', '13:30:00', '17:30:00', 'SCHEDULED', 'ACTIVE');

-- Approved leave for doc_b1_leave (staff 5) on TODAY+1 (FULL_DAY) and TODAY+2 (MORNING)
INSERT INTO `leave_requests` (
  `leave_id`, `staff_id`, `branch_id`, `leave_type`, `start_date`, `end_date`, `shift_scope`, `reason`, `status`, `approved_by_user_id`, `approved_at`
) VALUES
(1, 5, 1, 'ANNUAL', DATE_ADD(CURDATE(), INTERVAL 1 DAY), DATE_ADD(CURDATE(), INTERVAL 1 DAY), 'FULL_DAY', 'Nghỉ phép đã duyệt cả ngày', 'APPROVED', 1, NOW()),
(2, 5, 1, 'PERSONAL', DATE_ADD(CURDATE(), INTERVAL 2 DAY), DATE_ADD(CURDATE(), INTERVAL 2 DAY), 'MORNING', 'Nghỉ phép sáng đã duyệt', 'APPROVED', 1, NOW()),
(3, 4, 1, 'ANNUAL', DATE_ADD(CURDATE(), INTERVAL 5 DAY), DATE_ADD(CURDATE(), INTERVAL 5 DAY), 'FULL_DAY', 'Đơn chờ duyệt', 'PENDING', NULL, NULL);

-- Seeded Appointments covering ALL real statuses: PENDING, CONFIRMED, CANCELLED, CHECKED_IN, COMPLETED, NO_SHOW
-- CRITICAL: source MUST be valid AppointmentSource ('ONLINE','RECEPTIONIST','PHONE','CHATBOT')
INSERT INTO `appointments` (
  `appointment_id`, `appointment_code`, `patient_id`, `branch_id`, `doctor_id`, `service_id`,
  `room_resource_id`, `chair_resource_id`, `appointment_date`, `expected_time`, `expected_end_time`,
  `source`, `status`, `scheduling_snapshot_json`, `initial_symptoms`
) VALUES
-- 1: CANCELLED appointment (Patient A, today)
(1, 'LH-BK-CANCEL', 1, 1, 4, 1, NULL, NULL, CURDATE(), '08:30:00', '09:00:00', 'ONLINE', 'CANCELLED',
 JSON_OBJECT('preferredSession', 'MORNING', 'durationMinutes', 30, 'resourceStatus', 'OK', 'cancelReason', 'Bệnh nhân đổi lịch'), 'Lịch đã hủy'),
-- 2: COMPLETED appointment (Patient A, today — tests DEFECT-R2 & SCHED-C2!)
(2, 'LH-BK-COMP', 1, 1, 4, 1, 1, 4, CURDATE(), '09:00:00', '09:30:00', 'RECEPTIONIST', 'COMPLETED',
 JSON_OBJECT('preferredSession', 'MORNING', 'durationMinutes', 30, 'resourceStatus', 'OK'), 'Lịch đã hoàn thành'),
-- 3: CHECKED_IN appointment (Patient B, today — tests duplicate check-in!)
(3, 'LH-BK-CHKIN', 2, 1, 4, 1, 1, 4, CURDATE(), '09:30:00', '10:00:00', 'ONLINE', 'CHECKED_IN',
 JSON_OBJECT('preferredSession', 'MORNING', 'durationMinutes', 30, 'resourceStatus', 'OK'), 'Lịch đã check-in'),
-- 4: NO_SHOW appointment (Patient C01, today)
(4, 'LH-BK-NOSHOW', 5, 1, 6, 1, NULL, NULL, CURDATE(), '08:00:00', '08:30:00', 'PHONE', 'NO_SHOW',
 JSON_OBJECT('preferredSession', 'MORNING', 'durationMinutes', 30, 'resourceStatus', 'OK'), 'Không đến khám'),
-- 5: CONFIRMED appointment at Branch 2 (Patient B2, today — tests cross-branch check-in rejection!)
(5, 'LH-BK-B2-CONF', 4, 2, 8, 1, 7, 9, CURDATE(), '10:00:00', '10:30:00', 'ONLINE', 'CONFIRMED',
 JSON_OBJECT('preferredSession', 'MORNING', 'durationMinutes', 30, 'resourceStatus', 'OK'), 'Lịch chi nhánh HCM'),
-- 6: PENDING appointment for future day (Patient A, TODAY+3)
(6, 'LH-BK-PEND', 1, 1, 4, 1, NULL, NULL, DATE_ADD(CURDATE(), INTERVAL 3 DAY), '10:00:00', '10:30:00', 'ONLINE', 'PENDING',
 JSON_OBJECT('preferredSession', 'MORNING', 'durationMinutes', 30, 'resourceStatus', 'OK'), 'Lịch chờ xác nhận');

-- ============================================================================
-- LEVEL 4 & 5: visits, queue_tickets (reconciling COMPLETED #2 and CHECKED_IN #3)
-- ============================================================================
INSERT INTO `visits` (
  `visit_id`, `visit_code`, `checkin_key_token`, `patient_id`, `branch_id`, `appointment_id`,
  `primary_doctor_id`, `room_resource_id`, `chair_resource_id`, `visit_type`, `is_emergency`,
  `check_in_at`, `completed_at`, `status`, `emr_status`
) VALUES
(1, 'VIS-BK-COMP', 'SEED-KEY-COMP', 1, 1, 2, 4, 1, 4, 'APPOINTMENT', 0, DATE_SUB(NOW(), INTERVAL 3 HOUR), DATE_SUB(NOW(), INTERVAL 2 HOUR), 'COMPLETED', 'DRAFT'),
(2, 'VIS-BK-CHKIN', 'SEED-KEY-CHKIN', 2, 1, 3, 4, NULL, NULL, 'APPOINTMENT', 0, DATE_SUB(NOW(), INTERVAL 20 MINUTE), NULL, 'WAITING', 'DRAFT');

INSERT INTO `queue_tickets` (
  `ticket_id`, `visit_id`, `branch_id`, `assigned_doctor_id`, `queue_type`, `queue_date`,
  `ticket_number`, `display_number`, `is_priority`, `is_emergency`, `priority_score`, `status`, `issued_at`
) VALUES
(1, 1, 1, 4, 'EXAM', CURDATE(), 1, 'A001', 0, 0, 100, 'COMPLETED', DATE_SUB(NOW(), INTERVAL 3 HOUR)),
(2, 2, 1, 4, 'EXAM', CURDATE(), 2, 'A002', 0, 0, 100, 'WAITING', DATE_SUB(NOW(), INTERVAL 20 MINUTE));
