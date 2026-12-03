-- ============================================================================
-- CV-DCMS (Cuong Viet Dental Clinic Management System)
-- Compact Relational Schema v2.2 (37 Tables, Max <= 18 Columns/Table)
-- Target DBMS: MySQL 8.0+ / MariaDB 10.6+ (InnoDB, utf8mb4_unicode_ci)
-- Consolidated from 127 legacy tables -> 33 clean 3NF + Value Object tables
-- ============================================================================

DROP DATABASE IF EXISTS `cv_dcms_v2_compact`;
CREATE DATABASE `cv_dcms_v2_compact`
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE `cv_dcms_v2_compact`;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ============================================================================
-- PHAN HE 1: TO CHUC, TAI NGUYEN PHONG KHAM & TAI KHOAN (3 BANG)
-- (roles & permissions tinh chuyen thanh Enum/Policy tren tang ung dung)
-- ============================================================================

-- 1. branches (12 cot)
-- Gop tu: branches, branch_bank_accounts, appointment_session_policies,
--         appointment_session_windows, branch_room_transition_rules
CREATE TABLE `branches` (
  `branch_id`                  BIGINT       NOT NULL AUTO_INCREMENT,
  `branch_code`                VARCHAR(30)  NOT NULL,
  `branch_name`                VARCHAR(150) NOT NULL,
  `address`                    VARCHAR(255) DEFAULT NULL,
  `phone`                      VARCHAR(25)  DEFAULT NULL,
  `email`                      VARCHAR(120) DEFAULT NULL,
  `tax_code`                   VARCHAR(30)  DEFAULT NULL,
  `image_url`                  VARCHAR(500) DEFAULT NULL,
  `manager_user_id`            BIGINT       DEFAULT NULL,
  `opening_time`               TIME         NOT NULL DEFAULT '08:00:00',
  `closing_time`               TIME         NOT NULL DEFAULT '20:00:00',
  `working_days`               VARCHAR(20)  NOT NULL DEFAULT '2,3,4,5,6,7,CN',
  `allowed_ip_range`           VARCHAR(255) DEFAULT NULL,
  `tv_config_json`             JSON         DEFAULT NULL,
  `bank_accounts_json`         JSON         DEFAULT NULL,
  `session_policies_json`      JSON         DEFAULT NULL,
  `room_transition_rules_json` JSON         DEFAULT NULL,
  `is_active`                  TINYINT(1)   NOT NULL DEFAULT 1,
  `resource_engine_enabled`    TINYINT(1)   NOT NULL DEFAULT 0,
  `created_at`                 DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`                 DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`branch_id`),
  UNIQUE KEY `uk_branches_code` (`branch_code`),
  INDEX `idx_branches_active` (`is_active`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. clinic_resources (13 cot)
-- Gop tu: rooms, dental_chairs, clinic_equipments
CREATE TABLE `clinic_resources` (
  `resource_id`        BIGINT       NOT NULL AUTO_INCREMENT,
  `branch_id`          BIGINT       NOT NULL,
  `parent_resource_id` BIGINT       DEFAULT NULL COMMENT 'Ghe/may thuoc phong nao (self-FK)',
  `resource_type`      ENUM('ROOM','DENTAL_CHAIR','EQUIPMENT') NOT NULL,
  `resource_code`      VARCHAR(50)  NOT NULL,
  `resource_name`      VARCHAR(150) NOT NULL,
  `room_category`      VARCHAR(60)  DEFAULT NULL,
  `is_exclusive`       TINYINT(1)   NOT NULL DEFAULT 0,
  `turnover_minutes`   INT          NOT NULL DEFAULT 10,
  `status`             VARCHAR(30)  NOT NULL DEFAULT 'ACTIVE',
  `specs_json`         JSON         DEFAULT NULL COMMENT 'Serial number, hang san xuat, ngay bao tri',
  `created_at`         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`resource_id`),
  UNIQUE KEY `uk_resources_branch_code` (`branch_id`, `resource_code`),
  INDEX `idx_resources_branch_type` (`branch_id`, `resource_type`, `status`),
  INDEX `idx_resources_parent` (`parent_resource_id`),
  CONSTRAINT `fk_resources_branch`
    FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_resources_parent`
    FOREIGN KEY (`parent_resource_id`) REFERENCES `clinic_resources` (`resource_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. users (14 cot)
-- Gop tu: users, roles, permissions, role_permissions, user_roles, token, comment_bans
CREATE TABLE `users` (
  `user_id`             BIGINT       NOT NULL AUTO_INCREMENT,
  `username`            VARCHAR(80)  NOT NULL,
  `email`               VARCHAR(150) DEFAULT NULL,
  `phone_number`        VARCHAR(25)  DEFAULT NULL,
  `password_hash`       VARCHAR(255) NOT NULL,
  `primary_role`        ENUM('ADMIN','DOCTOR','RECEPTIONIST','ACCOUNTANT','PATIENT','INVENTORY_MANAGER') NOT NULL DEFAULT 'PATIENT',
  `primary_branch_id`   BIGINT       DEFAULT NULL,
  `access_control_json` JSON         DEFAULT NULL COMMENT 'Extra roles, custom granted/revoked permissions, comment ban',
  `refresh_token_hash`  VARCHAR(255) DEFAULT NULL,
  `token_expires_at`    DATETIME     DEFAULT NULL,
  `status`              VARCHAR(30)  NOT NULL DEFAULT 'ACTIVE',
  `last_login_at`       DATETIME     DEFAULT NULL,
  `created_at`          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`user_id`),
  UNIQUE KEY `uk_users_username` (`username`),
  UNIQUE KEY `uk_users_email` (`email`),
  INDEX `idx_users_role` (`primary_role`),
  INDEX `idx_users_branch_status` (`primary_branch_id`, `status`),
  CONSTRAINT `fk_users_primary_branch`
    FOREIGN KEY (`primary_branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- ============================================================================
-- PHAN HE 2: NHAN SU, LICH TRUC, NGHI PHEP & LUONG (4 BANG)
-- ============================================================================

-- 4. staff_profiles (17 cot)
-- Gop tu: staff_profiles, staff_branch_assignments, doctor_service_permissions
CREATE TABLE `staff_profiles` (
  `staff_id`                   BIGINT        NOT NULL AUTO_INCREMENT,
  `user_id`                    BIGINT        DEFAULT NULL,
  `primary_branch_id`          BIGINT        NOT NULL,
  `staff_code`                 VARCHAR(30)   NOT NULL,
  `full_name`                  VARCHAR(150)  NOT NULL,
  `gender`                     VARCHAR(20)   DEFAULT NULL,
  `dob`                        DATE          DEFAULT NULL,
  `phone_number`               VARCHAR(25)   DEFAULT NULL,
  `email`                      VARCHAR(150)  DEFAULT NULL,
  `position_title`             VARCHAR(100)  DEFAULT NULL,
  `practice_license_no`        VARCHAR(80)   DEFAULT NULL,
  `base_salary`                DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `tax_insurance_profile_json` JSON          DEFAULT NULL COMMENT 'MST, cu tru thue, nguoi phu thuoc, luong/trang thai BHXH',
  `employment_profile_json`    JSON          DEFAULT NULL COMMENT 'CCCD, chuyen khoa, ma BYT, chi nhanh kiem nhiem, dich vu duoc phep, ngan hang',
  `status`                     VARCHAR(30)   NOT NULL DEFAULT 'ACTIVE',
  `created_at`                 DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`                 DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`staff_id`),
  UNIQUE KEY `uk_staff_user` (`user_id`),
  UNIQUE KEY `uk_staff_code` (`staff_code`),
  INDEX `idx_staff_branch_status` (`primary_branch_id`, `status`),
  CONSTRAINT `fk_staff_user`
    FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_staff_primary_branch`
    FOREIGN KEY (`primary_branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5a. work_shifts (9 cot - cau hinh ca lam viec theo chi nhanh)
CREATE TABLE `work_shifts` (
  `work_shift_id` BIGINT       NOT NULL AUTO_INCREMENT,
  `branch_id`     BIGINT       NOT NULL,
  `shift_code`    VARCHAR(30)  NOT NULL,
  `shift_name`    VARCHAR(100) NOT NULL,
  `start_time`    TIME         NOT NULL,
  `end_time`      TIME         NOT NULL,
  `is_active`     TINYINT(1)   NOT NULL DEFAULT 1,
  `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`work_shift_id`),
  UNIQUE KEY `uk_work_shifts_branch_code` (`branch_id`, `shift_code`),
  INDEX `idx_work_shifts_branch_active` (`branch_id`, `is_active`),
  CONSTRAINT `fk_work_shifts_branch`
    FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. staff_shifts (17 cot)
-- Gop tu: staff_schedules, doctor_shift_assignments,
--         doctor_room_assignments, attendance_records
CREATE TABLE `staff_shifts` (
  `shift_id`               BIGINT       NOT NULL AUTO_INCREMENT,
  `branch_id`              BIGINT       NOT NULL,
  `staff_id`               BIGINT       NOT NULL,
  `work_shift_id`          BIGINT       DEFAULT NULL,
  `room_resource_id`       BIGINT       DEFAULT NULL,
  `chair_resource_id`      BIGINT       DEFAULT NULL,
  `shift_date`             DATE         NOT NULL,
  `shift_code`             ENUM('MORNING','AFTERNOON','EVENING','FULL_DAY') NOT NULL,
  `start_time`             TIME         NOT NULL,
  `end_time`               TIME         NOT NULL,
  `replaced_from_staff_id` BIGINT       DEFAULT NULL,
  `actual_check_in`        DATETIME     DEFAULT NULL,
  `actual_check_out`       DATETIME     DEFAULT NULL,
  `attendance_status`      VARCHAR(30)  NOT NULL DEFAULT 'SCHEDULED',
  `status`                 VARCHAR(30)  NOT NULL DEFAULT 'ACTIVE',
  `notes`                  VARCHAR(255) DEFAULT NULL,
  `created_at`             DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`shift_id`),
  INDEX `idx_shifts_branch_date` (`branch_id`, `shift_date`, `shift_code`),
  INDEX `idx_shifts_staff_date` (`staff_id`, `shift_date`),
  INDEX `idx_shifts_work_shift` (`work_shift_id`),
  INDEX `idx_shifts_room` (`room_resource_id`),
  INDEX `idx_shifts_chair` (`chair_resource_id`),
  CONSTRAINT `fk_shifts_branch`
    FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_shifts_staff`
    FOREIGN KEY (`staff_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_shifts_work_shift`
    FOREIGN KEY (`work_shift_id`) REFERENCES `work_shifts` (`work_shift_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_shifts_room`
    FOREIGN KEY (`room_resource_id`) REFERENCES `clinic_resources` (`resource_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_shifts_chair`
    FOREIGN KEY (`chair_resource_id`) REFERENCES `clinic_resources` (`resource_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_shifts_replaced_staff`
    FOREIGN KEY (`replaced_from_staff_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. leave_requests (13 cot)
CREATE TABLE `leave_requests` (
  `leave_id`            BIGINT       NOT NULL AUTO_INCREMENT,
  `staff_id`            BIGINT       NOT NULL,
  `branch_id`           BIGINT       NOT NULL,
  `leave_type`          VARCHAR(40)  NOT NULL,
  `start_date`          DATE         NOT NULL,
  `end_date`            DATE         NOT NULL,
  `shift_scope`         VARCHAR(30)  NOT NULL DEFAULT 'FULL_DAY',
  `reason`              TEXT         DEFAULT NULL,
  `status`              VARCHAR(30)  NOT NULL DEFAULT 'PENDING',
  `approved_by_user_id` BIGINT       DEFAULT NULL,
  `approved_at`         DATETIME     DEFAULT NULL,
  `rejection_reason`    VARCHAR(255) DEFAULT NULL,
  `created_at`          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`leave_id`),
  INDEX `idx_leave_staff_dates` (`staff_id`, `start_date`, `end_date`),
  INDEX `idx_leave_branch_status` (`branch_id`, `status`),
  CONSTRAINT `fk_leave_staff`
    FOREIGN KEY (`staff_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_leave_branch`
    FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_leave_approved_by`
    FOREIGN KEY (`approved_by_user_id`) REFERENCES `users` (`user_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 7. payrolls (15 cot)
-- Gop tu: payroll_periods, payroll_items
CREATE TABLE `payrolls` (
  `payroll_id`                 BIGINT        NOT NULL AUTO_INCREMENT,
  `period_code`                VARCHAR(20)   NOT NULL COMMENT 'Dinh dang YYYY-MM',
  `branch_id`                  BIGINT        NOT NULL,
  `staff_id`                   BIGINT        NOT NULL,
  `period_status`              ENUM('DRAFT','CONFIRMED','LOCKED') NOT NULL DEFAULT 'DRAFT',
  `working_days`               DECIMAL(5,2)  NOT NULL DEFAULT 0.00,
  `base_salary_snapshot`       DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `commission_amount`          DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `gross_income`               DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `net_salary`                 DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `payment_status`             VARCHAR(30)   NOT NULL DEFAULT 'UNPAID',
  `approved_by_user_id`        BIGINT        DEFAULT NULL,
  `calculation_breakdown_json` JSON          DEFAULT NULL COMMENT 'Phu cap, BHXH NLD/NSD, thue TNCN tung bac, khau tru, tam ung da can tru',
  `notes`                      VARCHAR(255)  DEFAULT NULL,
  `created_at`                 DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`payroll_id`),
  UNIQUE KEY `uk_payrolls_period_staff` (`period_code`, `staff_id`),
  INDEX `idx_payrolls_branch_period` (`branch_id`, `period_code`),
  CONSTRAINT `fk_payrolls_branch`
    FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_payrolls_staff`
    FOREIGN KEY (`staff_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_payrolls_approved_by`
    FOREIGN KEY (`approved_by_user_id`) REFERENCES `users` (`user_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- ============================================================================
-- PHAN HE 3: DANH MUC DICH VU & QUY TRINH CHUAN (2 BANG)
-- (workflow_templates gop 1:1 vao services; them clinical_workflow_frame_fields
--  cho cau hinh 5 khung thao tac quy trinh lam sang)
-- ============================================================================

-- 8. services (17 cot)
-- Gop tu: service_categories, services, service_combos, service_combo_items,
--         service_resource_requirements, service_commissions, commission_policies,
--         va 7 bang clinical_workflow_*
CREATE TABLE `services` (
  `service_id`               BIGINT        NOT NULL AUTO_INCREMENT,
  `category_code`            VARCHAR(40)   NOT NULL,
  `category_name`            VARCHAR(120)  NOT NULL,
  `service_code`             VARCHAR(30)   NOT NULL,
  `service_name`             VARCHAR(200)  NOT NULL,
  `service_type`             ENUM('PROCEDURE','LAB','XRAY','CONSULTATION','PRODUCT','PARACLINICAL','COMBO') NOT NULL DEFAULT 'PROCEDURE',
  `unit`                     VARCHAR(30)   NOT NULL DEFAULT 'Lần',
  `base_price`               DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `requires_tooth`           TINYINT(1)    NOT NULL DEFAULT 0,
  `is_paraclinical`          TINYINT(1)    NOT NULL DEFAULT 0,
  `is_bookable_online`       TINYINT(1)    NOT NULL DEFAULT 0,
  `scheduling_config_json`   JSON          DEFAULT NULL COMMENT 'Thoi luong chuan bi/thu thuat/turnover, allowSameVisit, bao hanh, resource reqs',
  `commercial_policy_json`   JSON          DEFAULT NULL COMMENT 'Phu thu, VAT, combo items, chinh sach hoa hong',
  `clinical_specs_json`      JSON          DEFAULT NULL COMMENT 'Mau ket qua CLS, yeu cau ky thuat',
  `workflow_definition_json` JSON          DEFAULT NULL COMMENT 'Ma quy trinh, flowMode, version hien hanh, cay cac buoc & lich su version bat bien',
  `is_active`                TINYINT(1)    NOT NULL DEFAULT 1,
  `updated_at`               DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`service_id`),
  UNIQUE KEY `uk_services_code` (`service_code`),
  INDEX `idx_services_category_active` (`category_code`, `is_active`),
  INDEX `idx_services_type_bookable` (`service_type`, `is_bookable_online`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 8a. clinical_workflow_frame_fields (3 cot - cau hinh truong tuy bien cho 5 khung thao tac quy trinh)
CREATE TABLE `clinical_workflow_frame_fields` (
  `frame_key`          VARCHAR(40) NOT NULL,
  `custom_fields_json` TEXT        DEFAULT NULL,
  `updated_at`         TIMESTAMP   NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`frame_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- ============================================================================
-- PHAN HE 4: BENH NHAN, DAT HEN, CSKH & LOYALTY (5 BANG)
-- ============================================================================

-- 9. promotions (14 cot)
-- Gop tu: promotions, membership_tiers
CREATE TABLE `promotions` (
  `promotion_id`          BIGINT        NOT NULL AUTO_INCREMENT,
  `promo_code`            VARCHAR(40)   NOT NULL,
  `promo_name`            VARCHAR(150)  NOT NULL,
  `record_kind`           ENUM('PROMOTION','MEMBERSHIP_TIER') NOT NULL DEFAULT 'PROMOTION',
  `discount_type`         ENUM('PERCENT','FIXED') NOT NULL DEFAULT 'PERCENT',
  `discount_value`        DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `min_accumulated_spend` DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `point_earn_multiplier` DECIMAL(5,2)  NOT NULL DEFAULT 1.00,
  `start_date`            DATE          DEFAULT NULL,
  `end_date`              DATE          DEFAULT NULL,
  `used_count`            INT           NOT NULL DEFAULT 0,
  `conditions_json`       JSON          DEFAULT NULL COMMENT 'maxDiscount, minOrder, usageLimit, nhom dich vu ap dung',
  `is_active`             TINYINT(1)    NOT NULL DEFAULT 1,
  `created_at`            DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`promotion_id`),
  UNIQUE KEY `uk_promotions_code` (`promo_code`),
  INDEX `idx_promotions_kind_active` (`record_kind`, `is_active`, `start_date`, `end_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 10. patients (18 cot)
-- Gop tu: patient_profiles, account_patient_profiles, reception_patient_records,
--         patient_loyalty_wallets, patient_odontograms
CREATE TABLE `patients` (
  `patient_id`              BIGINT        NOT NULL AUTO_INCREMENT,
  `owner_user_id`           BIGINT        DEFAULT NULL,
  `preferred_branch_id`     BIGINT        DEFAULT NULL,
  `membership_tier_id`      BIGINT        DEFAULT NULL,
  `patient_code`            VARCHAR(30)   NOT NULL,
  `full_name`               VARCHAR(150)  NOT NULL,
  `dob`                     DATE          DEFAULT NULL,
  `gender`                  VARCHAR(20)   DEFAULT NULL,
  `phone_number`            VARCHAR(25)   DEFAULT NULL,
  `id_card_number`          VARCHAR(30)   DEFAULT NULL,
  `medical_history_json`    JSON          DEFAULT NULL COMMENT 'Di ung, tim mach, benh nen, trang thai hoan tat khai bao',
  `contact_guardian_json`   JSON          DEFAULT NULL COMMENT 'Dia chi, BHYT, nguoi giam ho, tai khoan lien ket, nguon khach',
  `odontogram_state_json`   JSON          DEFAULT NULL COMMENT 'Trang thai so do rang FDI tong hop hien tai',
  `loyalty_points_balance`  INT           NOT NULL DEFAULT 0,
  `total_accumulated_spend` DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `deposit_balance`         DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `status`                  VARCHAR(30)   NOT NULL DEFAULT 'ACTIVE',
  `created_at`              DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`patient_id`),
  UNIQUE KEY `uk_patients_code` (`patient_code`),
  UNIQUE KEY `uk_patients_phone` (`phone_number`),
  UNIQUE KEY `uk_patients_id_card` (`id_card_number`),
  INDEX `idx_patients_owner_user` (`owner_user_id`),
  INDEX `idx_patients_branch` (`preferred_branch_id`),
  INDEX `idx_patients_tier` (`membership_tier_id`),
  CONSTRAINT `fk_patients_owner_user`
    FOREIGN KEY (`owner_user_id`) REFERENCES `users` (`user_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_patients_branch`
    FOREIGN KEY (`preferred_branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_patients_tier`
    FOREIGN KEY (`membership_tier_id`) REFERENCES `promotions` (`promotion_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 11. appointments (18 cot)
-- Gop tu: appointments, portal_booking_requests, appointment_resource_reservations
CREATE TABLE `appointments` (
  `appointment_id`           BIGINT       NOT NULL AUTO_INCREMENT,
  `appointment_code`         VARCHAR(40)  NOT NULL,
  `booking_group_code`       VARCHAR(40)  DEFAULT NULL,
  `patient_id`               BIGINT       DEFAULT NULL,
  `branch_id`                BIGINT       NOT NULL,
  `doctor_id`                BIGINT       DEFAULT NULL,
  `service_id`               BIGINT       DEFAULT NULL,
  `room_resource_id`         BIGINT       DEFAULT NULL,
  `chair_resource_id`        BIGINT       DEFAULT NULL,
  `appointment_date`         DATE         NOT NULL,
  `expected_time`            TIME         DEFAULT NULL,
  `expected_end_time`        TIME         DEFAULT NULL,
  `source`                   VARCHAR(40)  NOT NULL DEFAULT 'RECEPTION',
  `status`                   VARCHAR(30)  NOT NULL DEFAULT 'PENDING',
  `cancelled_by_user_id`     BIGINT       DEFAULT NULL,
  `scheduling_snapshot_json` JSON         DEFAULT NULL COMMENT 'Session, prep/proc/turnover snapshot, overlap warning, cancelReason, guest info',
  `initial_symptoms`         TEXT         DEFAULT NULL,
  `created_at`               DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`appointment_id`),
  UNIQUE KEY `uk_appts_code` (`appointment_code`),
  INDEX `idx_appts_branch_date_status` (`branch_id`, `appointment_date`, `status`),
  INDEX `idx_appts_doctor_date` (`doctor_id`, `appointment_date`),
  INDEX `idx_appts_patient` (`patient_id`),
  INDEX `idx_appts_room_date` (`room_resource_id`, `appointment_date`),
  CONSTRAINT `fk_appts_patient`
    FOREIGN KEY (`patient_id`) REFERENCES `patients` (`patient_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_appts_branch`
    FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_appts_doctor`
    FOREIGN KEY (`doctor_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_appts_service`
    FOREIGN KEY (`service_id`) REFERENCES `services` (`service_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_appts_room`
    FOREIGN KEY (`room_resource_id`) REFERENCES `clinic_resources` (`resource_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_appts_chair`
    FOREIGN KEY (`chair_resource_id`) REFERENCES `clinic_resources` (`resource_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_appts_cancelled_by`
    FOREIGN KEY (`cancelled_by_user_id`) REFERENCES `users` (`user_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 12. crm_tasks (15 cot)
-- Gop tu: customer_care_tasks, customer_care_interactions, booking_consultation_requests,
--         booking_consultation_logs, patient_transfer_requests
CREATE TABLE `crm_tasks` (
  `task_id`               BIGINT       NOT NULL AUTO_INCREMENT,
  `task_code`             VARCHAR(40)  NOT NULL,
  `task_type`             ENUM('BOOKING_CONSULTATION','POST_VISIT_CARE','RECALL_REMINDER','PROFILE_TRANSFER','COMPLAINT') NOT NULL,
  `branch_id`             BIGINT       DEFAULT NULL,
  `patient_id`            BIGINT       DEFAULT NULL,
  `appointment_id`        BIGINT       DEFAULT NULL,
  `assigned_staff_id`     BIGINT       DEFAULT NULL,
  `priority`              VARCHAR(20)  NOT NULL DEFAULT 'NORMAL',
  `due_at`                DATETIME     DEFAULT NULL,
  `status`                VARCHAR(30)  NOT NULL DEFAULT 'OPEN',
  `task_payload_json`     JSON         DEFAULT NULL COMMENT 'Thong tin nguoi lien he, du lieu chuyen ho so, kenh tu van',
  `interactions_log_json` JSON         DEFAULT NULL COMMENT 'Lich su cuoc goi/cham soc khach hang',
  `outcome_notes`         TEXT         DEFAULT NULL,
  `completed_at`          DATETIME     DEFAULT NULL,
  `created_at`            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`task_id`),
  UNIQUE KEY `uk_crm_tasks_code` (`task_code`),
  INDEX `idx_crm_tasks_type_status` (`task_type`, `status`, `due_at`),
  INDEX `idx_crm_tasks_staff` (`assigned_staff_id`, `status`),
  INDEX `idx_crm_tasks_patient` (`patient_id`),
  CONSTRAINT `fk_crm_tasks_branch`
    FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_crm_tasks_patient`
    FOREIGN KEY (`patient_id`) REFERENCES `patients` (`patient_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_crm_tasks_appointment`
    FOREIGN KEY (`appointment_id`) REFERENCES `appointments` (`appointment_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_crm_tasks_staff`
    FOREIGN KEY (`assigned_staff_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 13. patient_loyalty_ledger (14 cot)
-- Gop tu: point_transactions, patient_vouchers
CREATE TABLE `patient_loyalty_ledger` (
  `ledger_id`               BIGINT        NOT NULL AUTO_INCREMENT,
  `patient_id`              BIGINT        NOT NULL,
  `promotion_id`            BIGINT        DEFAULT NULL,
  `entry_type`              ENUM('POINT_EARN','POINT_REDEEM','POINT_ADJUST','VOUCHER_ISSUED','VOUCHER_REDEEMED','VOUCHER_EXPIRED') NOT NULL,
  `voucher_code`            VARCHAR(50)   DEFAULT NULL,
  `points_delta`            INT           NOT NULL DEFAULT 0,
  `points_balance_after`    INT           NOT NULL DEFAULT 0,
  `discount_value_snapshot` DECIMAL(15,2) DEFAULT NULL,
  `expires_at`              DATETIME      DEFAULT NULL,
  `used_at`                 DATETIME      DEFAULT NULL,
  `reference_type`          VARCHAR(40)   DEFAULT NULL,
  `reference_id`            BIGINT        DEFAULT NULL,
  `notes`                   VARCHAR(255)  DEFAULT NULL,
  `created_at`              DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`ledger_id`),
  UNIQUE KEY `uk_loyalty_voucher_code` (`voucher_code`),
  INDEX `idx_loyalty_patient_created` (`patient_id`, `created_at`),
  INDEX `idx_loyalty_promo` (`promotion_id`),
  CONSTRAINT `fk_loyalty_patient`
    FOREIGN KEY (`patient_id`) REFERENCES `patients` (`patient_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_loyalty_promotion`
    FOREIGN KEY (`promotion_id`) REFERENCES `promotions` (`promotion_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- ============================================================================
-- PHAN HE 5: KHO DUOC, VAT TU & NHA CUNG CAP (4 BANG)
-- ============================================================================

-- 14. suppliers (12 cot)
CREATE TABLE `suppliers` (
  `supplier_id`    BIGINT        NOT NULL AUTO_INCREMENT,
  `supplier_code`  VARCHAR(30)   NOT NULL,
  `supplier_name`  VARCHAR(150)  NOT NULL,
  `supplier_type`  ENUM('PHARMACY','MATERIAL','LABO','MIXED') NOT NULL DEFAULT 'MIXED',
  `contact_person` VARCHAR(120)  DEFAULT NULL,
  `phone`          VARCHAR(25)   DEFAULT NULL,
  `phone_number`   VARCHAR(20)   DEFAULT NULL,
  `email`          VARCHAR(120)  DEFAULT NULL,
  `address`        VARCHAR(255)  DEFAULT NULL,
  `tax_code`       VARCHAR(30)   DEFAULT NULL,
  `bank_info_json` JSON          DEFAULT NULL,
  `debt_balance`   DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `is_active`      TINYINT(1)    NOT NULL DEFAULT 1,
  PRIMARY KEY (`supplier_id`),
  UNIQUE KEY `uk_suppliers_code` (`supplier_code`),
  INDEX `idx_suppliers_type_active` (`supplier_type`, `is_active`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 15. inventory_items (14 cot)
-- Gop tu: medications, materials
CREATE TABLE `inventory_items` (
  `item_id`              BIGINT        NOT NULL AUTO_INCREMENT,
  `item_code`            VARCHAR(40)   NOT NULL,
  `item_name`            VARCHAR(200)  NOT NULL,
  `item_type`            ENUM('MEDICATION','DENTAL_MATERIAL','CONSUMABLE') NOT NULL,
  `category_name`        VARCHAR(100)  DEFAULT NULL,
  `base_unit`            VARCHAR(30)   NOT NULL,
  `cost_price`           DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `selling_price`        DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `min_stock_threshold`  DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  `is_prescription_drug` TINYINT(1)    NOT NULL DEFAULT 0,
  `pharma_specs_json`    JSON          DEFAULT NULL COMMENT 'Hoat chat, nong do, dang bao che, duong dung, quy doi don vi, VAT, HDSD mac dinh',
  `is_active`            TINYINT(1)    NOT NULL DEFAULT 1,
  `created_at`           DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`           DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`item_id`),
  UNIQUE KEY `uk_inv_items_code` (`item_code`),
  INDEX `idx_inv_items_type_active` (`item_type`, `is_active`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 16. inventory_batches (13 cot)
-- Gop tu: branch_inventories, material_batches
CREATE TABLE `inventory_batches` (
  `batch_id`           BIGINT        NOT NULL AUTO_INCREMENT,
  `branch_id`          BIGINT        NOT NULL,
  `item_id`            BIGINT        NOT NULL,
  `supplier_id`        BIGINT        DEFAULT NULL,
  `batch_number`       VARCHAR(60)   NOT NULL,
  `manufacturing_date` DATE          DEFAULT NULL,
  `expiry_date`        DATE          DEFAULT NULL,
  `import_unit_cost`   DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `qty_imported`       DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  `qty_on_hand`        DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  `qty_reserved`       DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  `status`             VARCHAR(30)   NOT NULL DEFAULT 'AVAILABLE',
  `created_at`         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`batch_id`),
  UNIQUE KEY `uk_inv_batches_branch_item_no` (`branch_id`, `item_id`, `batch_number`),
  INDEX `idx_inv_batches_fefo` (`branch_id`, `item_id`, `expiry_date`, `qty_on_hand`),
  CONSTRAINT `fk_inv_batches_branch`
    FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_inv_batches_item`
    FOREIGN KEY (`item_id`) REFERENCES `inventory_items` (`item_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_inv_batches_supplier`
    FOREIGN KEY (`supplier_id`) REFERENCES `suppliers` (`supplier_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 17. stock_movements (15 cot)
-- Gop tu: stock_receipts, stock_receipt_items, stock_issues, stock_issue_items, material_consumptions
CREATE TABLE `stock_movements` (
  `movement_id`          BIGINT        NOT NULL AUTO_INCREMENT,
  `movement_code`        VARCHAR(40)   NOT NULL COMMENT 'Ma phieu nhap/xuat de nhom cac dong chi tiet',
  `movement_type`        ENUM('RECEIPT','ISSUE','CLINICAL_CONSUMPTION','PRESCRIPTION_DISPENSE','TRANSFER_OUT','TRANSFER_IN','ADJUSTMENT') NOT NULL,
  `branch_id`            BIGINT        NOT NULL,
  `supplier_id`          BIGINT        DEFAULT NULL,
  `item_id`              BIGINT        NOT NULL,
  `batch_id`             BIGINT        NOT NULL,
  `reference_type`       VARCHAR(40)   DEFAULT NULL COMMENT 'VISIT, PERFORMED_SERVICE, PURCHASE_ORDER',
  `reference_id`         BIGINT        DEFAULT NULL,
  `qty_change`           DECIMAL(12,2) NOT NULL COMMENT 'Duong khi nhap, am khi xuat/tieu hao',
  `qty_balance_after`    DECIMAL(12,2) NOT NULL DEFAULT 0.00,
  `unit_cost`            DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `performed_by_user_id` BIGINT        DEFAULT NULL,
  `notes`                VARCHAR(255)  DEFAULT NULL,
  `movement_at`          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`movement_id`),
  INDEX `idx_stock_mov_code` (`movement_code`),
  INDEX `idx_stock_mov_branch_time` (`branch_id`, `movement_at`),
  INDEX `idx_stock_mov_batch` (`batch_id`),
  INDEX `idx_stock_mov_ref` (`reference_type`, `reference_id`),
  CONSTRAINT `fk_stock_mov_branch`
    FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_stock_mov_supplier`
    FOREIGN KEY (`supplier_id`) REFERENCES `suppliers` (`supplier_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_stock_mov_item`
    FOREIGN KEY (`item_id`) REFERENCES `inventory_items` (`item_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_stock_mov_batch`
    FOREIGN KEY (`batch_id`) REFERENCES `inventory_batches` (`batch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_stock_mov_user`
    FOREIGN KEY (`performed_by_user_id`) REFERENCES `users` (`user_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- ============================================================================
-- PHAN HE 6: LAM SANG, DIEU TRI, LABO, DON THUOC & EMR (7 BANG)
-- (visits da gom 1:1 clinical_examinations, prescriptions & emr_records;
--  performed_services da gom paraclinical_orders & workflow executions)
-- ============================================================================

-- 18. visits (18 cot)
-- Gop tu: visits, clinical_examinations, reception_checkin_keys, doctor_cover_grants,
--         prescriptions, prescription_items, emr_records, emr_record_versions,
--         emr_documents, emr_signatures, emr_source_snapshots
CREATE TABLE `visits` (
  `visit_id`           BIGINT      NOT NULL AUTO_INCREMENT,
  `visit_code`         VARCHAR(40) NOT NULL,
  `checkin_key_token`  VARCHAR(80) DEFAULT NULL,
  `patient_id`         BIGINT      NOT NULL,
  `branch_id`          BIGINT      NOT NULL,
  `appointment_id`     BIGINT      DEFAULT NULL,
  `primary_doctor_id`  BIGINT      DEFAULT NULL,
  `room_resource_id`   BIGINT      DEFAULT NULL,
  `chair_resource_id`  BIGINT      DEFAULT NULL,
  `visit_type`         VARCHAR(30) NOT NULL DEFAULT 'WALK_IN',
  `is_emergency`       TINYINT(1)  NOT NULL DEFAULT 0,
  `check_in_at`        DATETIME    DEFAULT NULL,
  `completed_at`       DATETIME    DEFAULT NULL,
  `status`             VARCHAR(30) NOT NULL DEFAULT 'WAITING',
  `emr_status`         ENUM('DRAFT','SIGNED_LOCKED','REOPENED') NOT NULL DEFAULT 'DRAFT',
  `clinical_exam_json` JSON        DEFAULT NULL COMMENT 'Trieu chung, sinh hieu, kham lam sang, odontogram, cover grants, isBookedAndOnTime, notes',
  `prescription_json`  JSON        DEFAULT NULL COMMENT 'Ma don thuoc, danh sach thuoc/lieu dung, loi dan, tai kham, purchaseChoice, inventoryDeducted',
  `emr_record_json`    JSON        DEFAULT NULL COMMENT 'recordCode, currentVersionNo, latestSha256Hash, signedBy/At, snapshot, printableDocs, versionsChain',
  PRIMARY KEY (`visit_id`),
  UNIQUE KEY `uk_visits_code` (`visit_code`),
  UNIQUE KEY `uk_visits_checkin_key` (`checkin_key_token`),
  INDEX `idx_visits_branch_status_checkin` (`branch_id`, `status`, `check_in_at`),
  INDEX `idx_visits_doctor_status` (`primary_doctor_id`, `status`),
  INDEX `idx_visits_patient` (`patient_id`),
  INDEX `idx_visits_appointment` (`appointment_id`),
  INDEX `idx_visits_emr_status` (`emr_status`),
  CONSTRAINT `fk_visits_patient`
    FOREIGN KEY (`patient_id`) REFERENCES `patients` (`patient_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_visits_branch`
    FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_visits_appointment`
    FOREIGN KEY (`appointment_id`) REFERENCES `appointments` (`appointment_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_visits_doctor`
    FOREIGN KEY (`primary_doctor_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_visits_room`
    FOREIGN KEY (`room_resource_id`) REFERENCES `clinic_resources` (`resource_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_visits_chair`
    FOREIGN KEY (`chair_resource_id`) REFERENCES `clinic_resources` (`resource_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 19. queue_tickets (17 cot)
-- Giu bang rieng de FOR UPDATE khoa hang doi khong gay deadlock bang visits
CREATE TABLE `queue_tickets` (
  `ticket_id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `visit_id`           BIGINT       NOT NULL,
  `branch_id`          BIGINT       NOT NULL,
  `assigned_doctor_id` BIGINT       DEFAULT NULL,
  `queue_type`         ENUM('RECEPTION','EXAM','PARACLINICAL','RESULT_READING','TREATMENT','PAYMENT','PHARMACY','CASHIER') NOT NULL DEFAULT 'EXAM',
  `queue_date`         DATE         NOT NULL,
  `ticket_number`      INT          NOT NULL,
  `display_number`     VARCHAR(20)  NOT NULL,
  `is_priority`        TINYINT(1)   NOT NULL DEFAULT 0,
  `is_emergency`       TINYINT(1)   NOT NULL DEFAULT 0,
  `priority_score`     INT          NOT NULL DEFAULT 0,
  `priority_reason`    VARCHAR(150) DEFAULT NULL,
  `status`             ENUM('WAITING','CALLED','IN_SERVICE','PAUSED','DONE','CANCELLED','COMPLETED','SKIPPED','ABSENT') NOT NULL DEFAULT 'WAITING',
  `pause_reason`       VARCHAR(255) DEFAULT NULL,
  `issued_at`          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `called_at`          DATETIME     DEFAULT NULL,
  `paused_at`          DATETIME     DEFAULT NULL,
  `resumed_at`         DATETIME     DEFAULT NULL,
  `completed_at`       DATETIME     DEFAULT NULL,
  PRIMARY KEY (`ticket_id`),
  INDEX `idx_queue_branch_date_status` (`branch_id`, `queue_date`, `queue_type`, `status`),
  INDEX `idx_queue_doctor_date` (`assigned_doctor_id`, `queue_date`, `status`),
  INDEX `idx_queue_visit` (`visit_id`),
  CONSTRAINT `fk_queue_visit`
    FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_queue_branch`
    FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_queue_doctor`
    FOREIGN KEY (`assigned_doctor_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 20a. icd10_diseases (8 cot - danh muc ma benh ICD-10 Rang Ham Mat)
CREATE TABLE `icd10_diseases` (
  `icd10_id`         BIGINT       NOT NULL AUTO_INCREMENT,
  `icd10_code`       VARCHAR(20)  NOT NULL,
  `disease_name_vi`  VARCHAR(255) NOT NULL,
  `disease_name_en`  VARCHAR(255) DEFAULT NULL,
  `is_dental_common` TINYINT(1)   NOT NULL DEFAULT 0,
  `is_active`        TINYINT(1)   NOT NULL DEFAULT 1,
  `created_at`       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`icd10_id`),
  UNIQUE KEY `uk_icd10_code` (`icd10_code`),
  INDEX `idx_icd10_common_active` (`is_active`, `is_dental_common`, `icd10_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 20. visit_diagnoses (10 cot - dung icd10_code truc tiep, bo FK bac cau patient_id)
CREATE TABLE `visit_diagnoses` (
  `diagnosis_id`   BIGINT       NOT NULL AUTO_INCREMENT,
  `visit_id`       BIGINT       NOT NULL,
  `doctor_id`      BIGINT       NOT NULL,
  `icd10_code`     VARCHAR(20)  DEFAULT NULL,
  `diagnosis_text` VARCHAR(255) NOT NULL,
  `diagnosis_type` ENUM('MAIN','SECONDARY','DIFFERENTIAL') NOT NULL DEFAULT 'MAIN',
  `tooth_numbers`  VARCHAR(150) DEFAULT NULL,
  `surface_codes`  VARCHAR(50)  DEFAULT NULL,
  `notes`          TEXT         DEFAULT NULL,
  `created_at`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`diagnosis_id`),
  INDEX `idx_diag_visit` (`visit_id`),
  INDEX `idx_diag_icd10_code` (`icd10_code`),
  CONSTRAINT `fk_diag_visit`
    FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_diag_doctor`
    FOREIGN KEY (`doctor_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 21. treatment_plans (18 cot)
-- Gop tu: treatment_plans, treatment_plan_stages, treatment_plan_installments
CREATE TABLE `treatment_plans` (
  `plan_id`                    BIGINT        NOT NULL AUTO_INCREMENT,
  `plan_code`                  VARCHAR(40)   NOT NULL,
  `patient_id`                 BIGINT        NOT NULL,
  `branch_id`                  BIGINT        NOT NULL,
  `origin_visit_id`            BIGINT        DEFAULT NULL,
  `doctor_id`                  BIGINT        NOT NULL,
  `plan_name`                  VARCHAR(200)  NOT NULL,
  `diagnosis_summary`          TEXT          DEFAULT NULL,
  `stages_meta_json`           JSON          DEFAULT NULL COMMENT 'Thong tin cac giai doan & ngay du kien',
  `is_installment`             TINYINT(1)    NOT NULL DEFAULT 0,
  `installments_schedule_json` JSON          DEFAULT NULL COMMENT 'Lich chia dot thanh toan & trang thai thu tung dot',
  `final_estimated_cost`       DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `total_paid_amount`          DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `sent_to_accounting`         TINYINT(1)    NOT NULL DEFAULT 0,
  `status`                     VARCHAR(30)   NOT NULL DEFAULT 'DRAFT',
  `start_date`                 DATE          DEFAULT NULL,
  `expected_end_date`          DATE          DEFAULT NULL,
  `created_at`                 DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`plan_id`),
  UNIQUE KEY `uk_plans_code` (`plan_code`),
  INDEX `idx_plans_patient_status` (`patient_id`, `status`),
  INDEX `idx_plans_origin_visit` (`origin_visit_id`),
  INDEX `idx_plans_branch` (`branch_id`),
  CONSTRAINT `fk_plans_patient`
    FOREIGN KEY (`patient_id`) REFERENCES `patients` (`patient_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_plans_branch`
    FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_plans_origin_visit`
    FOREIGN KEY (`origin_visit_id`) REFERENCES `visits` (`visit_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_plans_doctor`
    FOREIGN KEY (`doctor_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 22. treatment_plan_items (16 cot)
CREATE TABLE `treatment_plan_items` (
  `plan_item_id`        BIGINT        NOT NULL AUTO_INCREMENT,
  `plan_id`             BIGINT        NOT NULL,
  `stage_order`         INT           NOT NULL DEFAULT 1,
  `stage_name`          VARCHAR(150)  NOT NULL,
  `stage_expected_date` DATE          DEFAULT NULL,
  `service_id`          BIGINT        DEFAULT NULL,
  `combo_group_code`    VARCHAR(50)   DEFAULT NULL,
  `step_name`           VARCHAR(200)  NOT NULL,
  `tooth_numbers`       VARCHAR(150)  DEFAULT NULL,
  `quantity`            DECIMAL(8,2)  NOT NULL DEFAULT 1.00,
  `estimated_price`     DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `discount_amount`     DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `final_price`         DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `executed_visit_id`   BIGINT        DEFAULT NULL,
  `status`              ENUM('PLANNED','IN_PROGRESS','COMPLETED','CANCELLED') NOT NULL DEFAULT 'PLANNED',
  `notes`               VARCHAR(255)  DEFAULT NULL,
  PRIMARY KEY (`plan_item_id`),
  INDEX `idx_plan_items_plan_stage` (`plan_id`, `stage_order`, `status`),
  INDEX `idx_plan_items_service` (`service_id`),
  INDEX `idx_plan_items_executed_visit` (`executed_visit_id`),
  CONSTRAINT `fk_plan_items_plan`
    FOREIGN KEY (`plan_id`) REFERENCES `treatment_plans` (`plan_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_plan_items_service`
    FOREIGN KEY (`service_id`) REFERENCES `services` (`service_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_plan_items_exec_visit`
    FOREIGN KEY (`executed_visit_id`) REFERENCES `visits` (`visit_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 23. performed_services (17 cot)
-- Gop tu: performed_services, paraclinical_orders, paraclinical_order_items,
--         workflow_executions, workflow_step_executions
CREATE TABLE `performed_services` (
  `performed_id`              BIGINT        NOT NULL AUTO_INCREMENT,
  `visit_id`                  BIGINT        NOT NULL,
  `plan_item_id`              BIGINT        DEFAULT NULL,
  `service_id`                BIGINT        NOT NULL,
  `doctor_id`                 BIGINT        NOT NULL,
  `assistant_id`              BIGINT        DEFAULT NULL,
  `step_name`                 VARCHAR(200)  DEFAULT NULL,
  `tooth_numbers`             VARCHAR(150)  DEFAULT NULL,
  `quantity`                  DECIMAL(8,2)  NOT NULL DEFAULT 1.00,
  `unit_price`                DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `discount_amount`           DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `final_price`               DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `nanopix_study_uid`         VARCHAR(120)  DEFAULT NULL,
  `execution_and_result_json` JSON          DEFAULT NULL COMMENT 'Tien do tung buoc workflow lam sang HOAC chi dinh/ket qua CLS & trang thai Nanopix',
  `status`                    VARCHAR(30)   NOT NULL DEFAULT 'IN_PROGRESS',
  `clinical_notes`            TEXT          DEFAULT NULL,
  `completed_at`              DATETIME      DEFAULT NULL,
  PRIMARY KEY (`performed_id`),
  INDEX `idx_perf_visit_status` (`visit_id`, `status`),
  INDEX `idx_perf_doctor_completed` (`doctor_id`, `completed_at`),
  INDEX `idx_perf_plan_item` (`plan_item_id`),
  INDEX `idx_perf_nanopix` (`nanopix_study_uid`),
  CONSTRAINT `fk_perf_visit`
    FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_perf_plan_item`
    FOREIGN KEY (`plan_item_id`) REFERENCES `treatment_plan_items` (`plan_item_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_perf_service`
    FOREIGN KEY (`service_id`) REFERENCES `services` (`service_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_perf_doctor`
    FOREIGN KEY (`doctor_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_perf_assistant`
    FOREIGN KEY (`assistant_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 23a. service_commissions (10 cot - hoa hong dich vu ben vung trong DB)
CREATE TABLE `service_commissions` (
  `commission_id`     BIGINT        NOT NULL AUTO_INCREMENT,
  `performed_id`      BIGINT        NOT NULL,
  `staff_id`          BIGINT        NOT NULL,
  `payroll_id`        BIGINT        DEFAULT NULL,
  `role_type`         VARCHAR(30)   NOT NULL DEFAULT 'MAIN_DOCTOR',
  `commission_amount` DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `status`            VARCHAR(30)   NOT NULL DEFAULT 'PENDING',
  `calculated_at`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `notes`             VARCHAR(255)  DEFAULT NULL,
  `created_at`        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`commission_id`),
  UNIQUE KEY `uk_sc_performed_staff_role` (`performed_id`, `staff_id`, `role_type`),
  INDEX `idx_sc_staff_status_calc` (`staff_id`, `status`, `calculated_at`),
  INDEX `idx_sc_payroll` (`payroll_id`),
  CONSTRAINT `fk_sc_performed`
    FOREIGN KEY (`performed_id`) REFERENCES `performed_services` (`performed_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_sc_staff`
    FOREIGN KEY (`staff_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_sc_payroll`
    FOREIGN KEY (`payroll_id`) REFERENCES `payrolls` (`payroll_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 24. labo_orders (16 cot)
-- Gop tu: labo_orders, lab_external_orders
CREATE TABLE `labo_orders` (
  `labo_id`         BIGINT        NOT NULL AUTO_INCREMENT,
  `labo_code`       VARCHAR(40)   NOT NULL,
  `visit_id`        BIGINT        NOT NULL,
  `doctor_id`       BIGINT        NOT NULL,
  `supplier_id`     BIGINT        DEFAULT NULL,
  `order_type`      VARCHAR(50)   NOT NULL,
  `tooth_positions` VARCHAR(150)  DEFAULT NULL,
  `quantity`        INT           NOT NULL DEFAULT 1,
  `unit_price`      DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `cost_to_clinic`  DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `expected_date`   DATE          DEFAULT NULL,
  `received_date`   DATE          DEFAULT NULL,
  `labo_specs_json` JSON          DEFAULT NULL COMMENT 'Vat lieu, mau rang, bridge/crown, bao hanh, ngay gui/thu su',
  `status`          VARCHAR(30)   NOT NULL DEFAULT 'ORDERED',
  `notes`           TEXT          DEFAULT NULL,
  `created_at`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`labo_id`),
  UNIQUE KEY `uk_labo_code` (`labo_code`),
  INDEX `idx_labo_visit_status` (`visit_id`, `status`),
  INDEX `idx_labo_supplier` (`supplier_id`),
  CONSTRAINT `fk_labo_visit`
    FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_labo_doctor`
    FOREIGN KEY (`doctor_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_labo_supplier`
    FOREIGN KEY (`supplier_id`) REFERENCES `suppliers` (`supplier_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- ============================================================================
-- PHAN HE 7: TAI CHINH & KE TOAN SO QUY (3 BANG)
-- ============================================================================

-- 25. invoices (17 cot)
CREATE TABLE `invoices` (
  `invoice_id`                BIGINT        NOT NULL AUTO_INCREMENT,
  `invoice_code`              VARCHAR(40)   NOT NULL,
  `invoice_type`              ENUM('SERVICE','MEDICINE','MIXED','INSTALLMENT') NOT NULL DEFAULT 'SERVICE',
  `visit_id`                  BIGINT        DEFAULT NULL,
  `plan_id`                   BIGINT        DEFAULT NULL,
  `patient_id`                BIGINT        NOT NULL,
  `branch_id`                 BIGINT        NOT NULL,
  `cashier_id`                BIGINT        DEFAULT NULL,
  `promotion_id`              BIGINT        DEFAULT NULL,
  `loyalty_voucher_ledger_id` BIGINT        DEFAULT NULL,
  `total_amount`              DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `paid_amount`               DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `payment_status`            VARCHAR(30)   NOT NULL DEFAULT 'UNPAID',
  `pricing_breakdown_json`    JSON          DEFAULT NULL COMMENT 'Tong dich vu/thuoc, phu thu, chiet khau, diem doi, VAT, chu ky & dieu chinh',
  `notes`                     TEXT          DEFAULT NULL,
  `issued_at`                 DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`                DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`invoice_id`),
  UNIQUE KEY `uk_invoices_code` (`invoice_code`),
  INDEX `idx_invoices_branch_status_issued` (`branch_id`, `payment_status`, `issued_at`),
  INDEX `idx_invoices_patient` (`patient_id`),
  INDEX `idx_invoices_visit` (`visit_id`),
  INDEX `idx_invoices_plan` (`plan_id`),
  CONSTRAINT `fk_invoices_visit`
    FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_invoices_plan`
    FOREIGN KEY (`plan_id`) REFERENCES `treatment_plans` (`plan_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_invoices_patient`
    FOREIGN KEY (`patient_id`) REFERENCES `patients` (`patient_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_invoices_branch`
    FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_invoices_cashier`
    FOREIGN KEY (`cashier_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_invoices_promotion`
    FOREIGN KEY (`promotion_id`) REFERENCES `promotions` (`promotion_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_invoices_voucher`
    FOREIGN KEY (`loyalty_voucher_ledger_id`) REFERENCES `patient_loyalty_ledger` (`ledger_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 26. invoice_items (16 cot)
CREATE TABLE `invoice_items` (
  `invoice_item_id`   BIGINT        NOT NULL AUTO_INCREMENT,
  `invoice_id`        BIGINT        NOT NULL,
  `item_type`         ENUM('SERVICE','MEDICINE','SURCHARGE','INSTALLMENT') NOT NULL DEFAULT 'SERVICE',
  `performed_id`      BIGINT        DEFAULT NULL,
  `service_id`        BIGINT        DEFAULT NULL,
  `inventory_item_id` BIGINT        DEFAULT NULL,
  `batch_id`          BIGINT        DEFAULT NULL,
  `item_name`         VARCHAR(200)  NOT NULL,
  `line_order`        INT           NOT NULL DEFAULT 1,
  `quantity`          DECIMAL(8,2)  NOT NULL DEFAULT 1.00,
  `unit`              VARCHAR(30)   DEFAULT NULL,
  `unit_price`        DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `discount_amount`   DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `payable_amount`    DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `paid_amount`       DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `payment_status`    VARCHAR(30)   NOT NULL DEFAULT 'UNPAID',
  PRIMARY KEY (`invoice_item_id`),
  INDEX `idx_inv_items_invoice` (`invoice_id`, `line_order`),
  INDEX `idx_inv_items_performed` (`performed_id`),
  INDEX `idx_inv_items_service` (`service_id`),
  CONSTRAINT `fk_inv_items_invoice`
    FOREIGN KEY (`invoice_id`) REFERENCES `invoices` (`invoice_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_inv_items_performed`
    FOREIGN KEY (`performed_id`) REFERENCES `performed_services` (`performed_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_inv_items_service`
    FOREIGN KEY (`service_id`) REFERENCES `services` (`service_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_inv_items_inventory_item`
    FOREIGN KEY (`inventory_item_id`) REFERENCES `inventory_items` (`item_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_inv_items_batch`
    FOREIGN KEY (`batch_id`) REFERENCES `inventory_batches` (`batch_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 27. financial_transactions (18 cot)
-- Gop tu: payments, payment_allocations, refunds, operating_expenses,
--         supplier_payments, salary_advances, salary_advance_allocations,
--         owner_distributions, owner_distribution_items
CREATE TABLE `financial_transactions` (
  `tx_id`               BIGINT        NOT NULL AUTO_INCREMENT,
  `tx_code`             VARCHAR(40)   NOT NULL,
  `branch_id`           BIGINT        NOT NULL,
  `direction`           ENUM('IN','OUT') NOT NULL,
  `tx_category`         ENUM('PATIENT_PAYMENT','PATIENT_DEPOSIT','PATIENT_REFUND','OPERATING_EXPENSE','SUPPLIER_PAYMENT','SALARY_ADVANCE','PAYROLL_PAYOUT','OWNER_DISTRIBUTION') NOT NULL,
  `payment_method`      ENUM('CASH','BANK_TRANSFER','CARD','VIETQR','WALLET_DEPOSIT') NOT NULL DEFAULT 'CASH',
  `amount`              DECIMAL(15,2) NOT NULL,
  `invoice_id`          BIGINT        DEFAULT NULL,
  `patient_id`          BIGINT        DEFAULT NULL,
  `supplier_id`         BIGINT        DEFAULT NULL,
  `staff_id`            BIGINT        DEFAULT NULL,
  `payroll_id`          BIGINT        DEFAULT NULL,
  `bank_snapshot_json`  JSON          DEFAULT NULL COMMENT 'Thong tin ngan hang, ma giao dich VietQR/chuyen khoan & chu ky',
  `allocations_json`    JSON          DEFAULT NULL COMMENT 'Phan bo tien theo dong hoa don, dot tra gop hoac ty le co dong',
  `status`              VARCHAR(30)   NOT NULL DEFAULT 'COMPLETED',
  `created_by_user_id`  BIGINT        DEFAULT NULL,
  `approved_by_user_id` BIGINT        DEFAULT NULL,
  `transacted_at`       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`tx_id`),
  UNIQUE KEY `uk_fin_tx_code` (`tx_code`),
  INDEX `idx_fin_tx_branch_time` (`branch_id`, `direction`, `transacted_at`),
  INDEX `idx_fin_tx_invoice` (`invoice_id`),
  INDEX `idx_fin_tx_patient` (`patient_id`),
  INDEX `idx_fin_tx_supplier` (`supplier_id`),
  INDEX `idx_fin_tx_payroll` (`payroll_id`),
  CONSTRAINT `fk_fin_tx_branch`
    FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_fin_tx_invoice`
    FOREIGN KEY (`invoice_id`) REFERENCES `invoices` (`invoice_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_fin_tx_patient`
    FOREIGN KEY (`patient_id`) REFERENCES `patients` (`patient_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_fin_tx_supplier`
    FOREIGN KEY (`supplier_id`) REFERENCES `suppliers` (`supplier_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_fin_tx_staff`
    FOREIGN KEY (`staff_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_fin_tx_payroll`
    FOREIGN KEY (`payroll_id`) REFERENCES `payrolls` (`payroll_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_fin_tx_created_by`
    FOREIGN KEY (`created_by_user_id`) REFERENCES `users` (`user_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_fin_tx_approved_by`
    FOREIGN KEY (`approved_by_user_id`) REFERENCES `users` (`user_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- ============================================================================
-- PHAN HE 8: FILE Y TE, CONG THONG TIN, CHAT & KIEM TOAN HE THONG (6 BANG)
-- ============================================================================

-- 28. medical_attachments (12 cot)
-- Gop tu: clinical_photos, paraclinical_result_attachments, emr_attachments, patient_documents
CREATE TABLE `medical_attachments` (
  `attachment_id`       BIGINT       NOT NULL AUTO_INCREMENT,
  `patient_id`          BIGINT       NOT NULL,
  `visit_id`            BIGINT       DEFAULT NULL,
  `owner_type`          ENUM('CLINICAL_PHOTO','PARACLINICAL','EMR','LABO','PATIENT_DOCUMENT') NOT NULL,
  `owner_id`            BIGINT       NOT NULL,
  `category_tag`        VARCHAR(60)  DEFAULT NULL,
  `tooth_numbers`       VARCHAR(100) DEFAULT NULL,
  `file_name`           VARCHAR(255) NOT NULL,
  `file_url`            VARCHAR(500) NOT NULL,
  `file_meta_json`      JSON         DEFAULT NULL COMMENT 'mimeType, sizeBytes, sha256Checksum, ghi chu',
  `uploaded_by_user_id` BIGINT       DEFAULT NULL,
  `created_at`          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`attachment_id`),
  INDEX `idx_med_att_owner` (`owner_type`, `owner_id`),
  INDEX `idx_med_att_patient_visit` (`patient_id`, `visit_id`),
  CONSTRAINT `fk_med_att_patient`
    FOREIGN KEY (`patient_id`) REFERENCES `patients` (`patient_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_med_att_visit`
    FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_med_att_uploader`
    FOREIGN KEY (`uploaded_by_user_id`) REFERENCES `users` (`user_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 29. cms_posts (16 cot)
-- Gop tu: news_articles, news_article_likes, comments, comment_likes, service_reviews
CREATE TABLE `cms_posts` (
  `post_id`        BIGINT       NOT NULL AUTO_INCREMENT,
  `parent_post_id` BIGINT       DEFAULT NULL,
  `post_type`      ENUM('NEWS_ARTICLE','COMMENT','SERVICE_REVIEW') NOT NULL,
  `author_user_id` BIGINT       DEFAULT NULL,
  `patient_id`     BIGINT       DEFAULT NULL,
  `service_id`     BIGINT       DEFAULT NULL,
  `visit_id`       BIGINT       DEFAULT NULL,
  `slug`           VARCHAR(180) DEFAULT NULL,
  `title`          VARCHAR(255) DEFAULT NULL,
  `content_body`   LONGTEXT     NOT NULL,
  `rating`         TINYINT      DEFAULT NULL,
  `like_count`     INT          NOT NULL DEFAULT 0,
  `post_meta_json` JSON         DEFAULT NULL COMMENT 'Summary, thumbnailUrl, danh sach userId da like',
  `status`         VARCHAR(30)  NOT NULL DEFAULT 'PUBLISHED',
  `published_at`   DATETIME     DEFAULT NULL,
  `created_at`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`post_id`),
  UNIQUE KEY `uk_cms_posts_slug` (`slug`),
  INDEX `idx_cms_posts_type_status` (`post_type`, `status`, `published_at`),
  INDEX `idx_cms_posts_parent` (`parent_post_id`),
  INDEX `idx_cms_posts_service` (`service_id`),
  CONSTRAINT `fk_cms_posts_parent`
    FOREIGN KEY (`parent_post_id`) REFERENCES `cms_posts` (`post_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_cms_posts_author`
    FOREIGN KEY (`author_user_id`) REFERENCES `users` (`user_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_cms_posts_patient`
    FOREIGN KEY (`patient_id`) REFERENCES `patients` (`patient_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_cms_posts_service`
    FOREIGN KEY (`service_id`) REFERENCES `services` (`service_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_cms_posts_visit`
    FOREIGN KEY (`visit_id`) REFERENCES `visits` (`visit_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 30. chat_conversations (12 cot)
-- Gop tu: chat_conversations, chat_conversation_user_states, chat_handover_logs
CREATE TABLE `chat_conversations` (
  `conversation_id`    BIGINT      NOT NULL AUTO_INCREMENT,
  `conversation_code`  VARCHAR(40) NOT NULL,
  `branch_id`          BIGINT      DEFAULT NULL,
  `patient_id`         BIGINT      DEFAULT NULL,
  `profile_id`         BIGINT      DEFAULT NULL,
  `customer_user_id`   BIGINT      DEFAULT NULL,
  `user_id`            BIGINT      DEFAULT NULL,
  `recipient_user_id`  BIGINT      DEFAULT NULL,
  `assigned_staff_id`  BIGINT      DEFAULT NULL,
  `channel`            VARCHAR(30) NOT NULL DEFAULT 'WEB_PORTAL',
  `status`             VARCHAR(30) NOT NULL DEFAULT 'OPEN',
  `user_states_json`   JSON        DEFAULT NULL COMMENT 'Trang thai da doc / ghim / tat thong bao theo user',
  `handover_logs_json` JSON        DEFAULT NULL COMMENT 'Lich su chuyen tiep cuoc hoi thoai giua CSKH/le tan',
  `last_message_at`    DATETIME    DEFAULT NULL,
  `created_at`         DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`conversation_id`),
  UNIQUE KEY `uk_chat_conv_code` (`conversation_code`),
  INDEX `idx_chat_conv_branch_status` (`branch_id`, `status`, `last_message_at`),
  INDEX `idx_chat_conv_staff` (`assigned_staff_id`),
  CONSTRAINT `fk_chat_conv_branch`
    FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_chat_conv_patient`
    FOREIGN KEY (`patient_id`) REFERENCES `patients` (`patient_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_chat_conv_customer`
    FOREIGN KEY (`customer_user_id`) REFERENCES `users` (`user_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_chat_conv_staff`
    FOREIGN KEY (`assigned_staff_id`) REFERENCES `staff_profiles` (`staff_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 31. chat_messages (9 cot)
-- Gop tu: chat_messages, chat_message_user_states
CREATE TABLE `chat_messages` (
  `message_id`       BIGINT   NOT NULL AUTO_INCREMENT,
  `conversation_id`  BIGINT   NOT NULL,
  `sender_user_id`   BIGINT   DEFAULT NULL,
  `sender_id`        BIGINT   DEFAULT NULL,
  `sender_type`      ENUM('PATIENT','STAFF','BOT','SYSTEM') NOT NULL,
  `message_type`     ENUM('TEXT','IMAGE','FILE','SYSTEM_EVENT') NOT NULL DEFAULT 'TEXT',
  `content`          TEXT     DEFAULT NULL,
  `message_text`     TEXT     DEFAULT NULL,
  `is_read`          TINYINT(1) NOT NULL DEFAULT 0,
  `is_edited`        TINYINT(1) DEFAULT 0,
  `edited_at`        DATETIME DEFAULT NULL,
  `is_recalled`      TINYINT(1) DEFAULT 0,
  `recalled_at`      DATETIME DEFAULT NULL,
  `attachments_json` JSON     DEFAULT NULL,
  `read_by_json`     JSON     DEFAULT NULL,
  `sent_at`          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`message_id`),
  INDEX `idx_chat_msg_conv_sent` (`conversation_id`, `sent_at`),
  CONSTRAINT `fk_chat_msg_conv`
    FOREIGN KEY (`conversation_id`) REFERENCES `chat_conversations` (`conversation_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_chat_msg_sender`
    FOREIGN KEY (`sender_user_id`) REFERENCES `users` (`user_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 32. notifications (12 cot)
CREATE TABLE `notifications` (
  `notification_id`   BIGINT       NOT NULL AUTO_INCREMENT,
  `recipient_user_id` BIGINT       NOT NULL,
  `branch_id`         BIGINT       DEFAULT NULL,
  `notification_type` VARCHAR(50)  NOT NULL,
  `title`             VARCHAR(200) NOT NULL,
  `message`           TEXT         NOT NULL,
  `target_url`        VARCHAR(255) DEFAULT NULL,
  `reference_type`    VARCHAR(40)  DEFAULT NULL,
  `reference_id`      BIGINT       DEFAULT NULL,
  `is_read`           TINYINT(1)   NOT NULL DEFAULT 0,
  `read_at`           DATETIME     DEFAULT NULL,
  `created_at`        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`notification_id`),
  INDEX `idx_notif_recipient_read` (`recipient_user_id`, `is_read`, `created_at`),
  INDEX `idx_notif_branch` (`branch_id`),
  CONSTRAINT `fk_notif_recipient`
    FOREIGN KEY (`recipient_user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_notif_branch`
    FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 32a. system_notifications (12 cot - thong bao he thong cho Admin, Bac si, Le tan, CSKH)
CREATE TABLE IF NOT EXISTS `system_notifications` (
  `notification_id`   BIGINT       NOT NULL AUTO_INCREMENT,
  `user_id`           BIGINT       NOT NULL,
  `title`             VARCHAR(200) NOT NULL,
  `message`           TEXT         NOT NULL,
  `notification_type` VARCHAR(30)  NOT NULL,
  `is_read`           TINYINT(1)   NOT NULL DEFAULT 0,
  `task_id`           BIGINT       DEFAULT NULL,
  `branch_id`         BIGINT       DEFAULT NULL,
  `read_at`           DATETIME     DEFAULT NULL,
  `priority_level`    VARCHAR(20)  DEFAULT NULL,
  `action_url`        VARCHAR(255) DEFAULT NULL,
  `created_at`        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`notification_id`),
  INDEX `idx_sys_notif_user_read` (`user_id`, `is_read`, `created_at`),
  CONSTRAINT `fk_sys_notif_user`
    FOREIGN KEY (`user_id`) REFERENCES `users` (`user_id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 33. audit_logs (11 cot)
-- Gop tu 7 bang log: system_audit_logs, emr_audit_events, invoice_audit_logs,
--                    appointment_histories, doctor_shift_replacement_logs,
--                    equipment_transfer_logs, nanopix_xray_sync_logs
CREATE TABLE `audit_logs` (
  `audit_id`          BIGINT      NOT NULL AUTO_INCREMENT,
  `branch_id`         BIGINT      DEFAULT NULL,
  `actor_user_id`     BIGINT      DEFAULT NULL,
  `entity_type`       VARCHAR(60) NOT NULL,
  `entity_id`         BIGINT      NOT NULL,
  `action_code`       VARCHAR(60) NOT NULL,
  `ip_address`        VARCHAR(45) DEFAULT NULL,
  `before_state_json` JSON        DEFAULT NULL,
  `after_state_json`  JSON        DEFAULT NULL,
  `metadata_json`     JSON        DEFAULT NULL,
  `created_at`        DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`audit_id`),
  INDEX `idx_audit_entity` (`entity_type`, `entity_id`, `created_at`),
  INDEX `idx_audit_actor_time` (`actor_user_id`, `created_at`),
  INDEX `idx_audit_branch_time` (`branch_id`, `created_at`),
  CONSTRAINT `fk_audit_branch`
    FOREIGN KEY (`branch_id`) REFERENCES `branches` (`branch_id`) ON DELETE SET NULL,
  CONSTRAINT `fk_audit_actor`
    FOREIGN KEY (`actor_user_id`) REFERENCES `users` (`user_id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 38. roles (9 cot - luu tru ben vung 6 vai tro chuan + tap quyen permissions_json)
CREATE TABLE `roles` (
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

SET FOREIGN_KEY_CHECKS = 1;
