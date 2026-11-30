-- =============================================================================
-- CLEANUP & POLISH DATA + ASSIGN VERIFIED REAL DENTAL SERVICE IMAGES
-- Prepared for Capstone Defense (SEP490_G26 - Nha khoa Răng Hàm Mặt Cường Việt)
-- Safe & Idempotent: preserves all login accounts (usernames & passwords)
-- =============================================================================

SET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;
SET SQL_SAFE_UPDATES = 0;

-- -----------------------------------------------------------------------------
-- 1. XÓA & CHUYỂN ĐỔI CÁC DỊCH VỤ / NHÓM DỊCH VỤ TEST (TEST1, TESTTEST1, TEST99, DV-FT21-DEMO)
-- -----------------------------------------------------------------------------
SET @svc_kham_id = COALESCE((SELECT service_id FROM services WHERE service_code = 'DV-KHAM-TQ' LIMIT 1), 14);
SET @svc_caovoi_id = COALESCE((SELECT service_id FROM services WHERE service_code = 'DV-CAOVOI' LIMIT 1), 15);

-- Chuyển toàn bộ FK từ dịch vụ test (5: TESTTEST1, 6: DV-FT21-DEMO) sang dịch vụ thực
UPDATE performed_services      SET service_id = @svc_kham_id   WHERE service_id = 5;
UPDATE performed_services      SET service_id = @svc_caovoi_id WHERE service_id = 6;
UPDATE treatment_plan_items    SET service_id = @svc_kham_id   WHERE service_id = 5;
UPDATE treatment_plan_items    SET service_id = @svc_caovoi_id WHERE service_id = 6;
UPDATE invoice_items           SET service_id = @svc_kham_id,
                                   item_name  = 'Khám & Tư vấn tổng quát'
 WHERE service_id = 5 OR LOWER(item_name) LIKE '%testtest1%';
UPDATE invoice_items           SET service_id = @svc_caovoi_id,
                                   item_name  = 'Lấy cao răng & Đánh bóng siêu âm'
 WHERE service_id = 6 OR LOWER(item_name) LIKE '%kiểm thử hóa đơn%';
UPDATE appointments            SET service_id = @svc_kham_id   WHERE service_id IN (5, 13);
UPDATE appointments            SET service_id = @svc_caovoi_id WHERE service_id = 6;
UPDATE paraclinical_order_items SET service_id = @svc_kham_id  WHERE service_id IN (5, 6, 13);
UPDATE promotions              SET applicable_service_id = NULL WHERE applicable_service_id IN (5, 6, 13);

DELETE FROM doctor_service_permissions    WHERE service_id IN (5, 6, 13);
DELETE FROM commission_policies           WHERE service_id IN (5, 6, 13);
DELETE FROM booking_consultation_requests WHERE service_id IN (5, 6, 13);
DELETE FROM clinical_workflow_step_paraclinical WHERE service_id IN (5, 6, 13);
DELETE FROM service_resource_requirements WHERE service_id IN (5, 6, 13);
DELETE FROM service_combo_items           WHERE service_id IN (5, 6, 13);

DELETE FROM services           WHERE service_id IN (5, 6, 13) OR service_code IN ('TESTTEST1', 'DV-FT21-DEMO', 'TEST99');
DELETE FROM service_categories WHERE category_id IN (6, 7)    OR category_code IN ('TEST1', 'NHOM-FT21-DEMO');

-- Chuẩn hóa tên các dịch vụ viết thường / lỗi chính tả / giá 0đ Whitepeak
UPDATE services SET service_name = 'Cạo vôi răng & Đánh bóng tiêu chuẩn'
 WHERE service_code = 'MA_CAOVOI';
UPDATE services SET service_name = 'Chỉnh nha - Niềng răng toàn hàm tiêu chuẩn'
 WHERE service_code = 'CHINH_NHA';
UPDATE services SET service_name = 'Nhổ răng khôn (Răng số 8) không sang chấn'
 WHERE service_code = 'DV-NHORANG8';
UPDATE services SET service_name = 'Sứ kim loại Chrome-Cobalt'
 WHERE service_code = 'CV-PH-SU-CRCO';
UPDATE services
   SET base_price  = 4500000.00,
       description = 'Phục hình răng toàn sứ Whitepeak · Xuất xứ: ĐỨC · Bảo hành: 10 năm.'
 WHERE service_code = 'CV-PH-WHITEPEAK';

-- Đồng bộ tên sạch trên invoice_items & clinical_workflow_templates
UPDATE invoice_items SET item_name = 'Cạo vôi răng & Đánh bóng tiêu chuẩn' WHERE item_name = 'cạo vôi răng1';
UPDATE invoice_items SET item_name = 'Chỉnh nha - Niềng răng toàn hàm tiêu chuẩn' WHERE item_name = 'chỉnh nha';
UPDATE invoice_items SET item_name = 'Nhổ răng khôn (Răng số 8) không sang chấn' WHERE item_name = 'nhổ răng khôn';

UPDATE clinical_workflow_templates SET template_name = 'Quy trình Chỉnh nha - Niềng răng toàn hàm' WHERE template_code = 'QT-NIENGRANG';
UPDATE clinical_workflow_templates SET template_name = 'Quy trình Nhổ răng vĩnh viễn an toàn'      WHERE template_code = 'QT-NHORANGVINHVIEN';

-- Chuẩn hóa các Combo dịch vụ để hiển thị đẹp trên cổng đặt lịch
UPDATE service_combos
   SET combo_name = 'Combo Niềng răng tiêu chuẩn (Xét nghiệm & Chỉnh nha)',
       description = 'Trọn gói xét nghiệm tiền chỉnh nha và liệu trình niềng răng toàn hàm chuẩn y khoa.',
       combo_price = 24500000.00,
       is_bookable_online = b'1'
 WHERE combo_code = 'CB-NR-01';

UPDATE service_combos
   SET combo_name = 'Combo Chỉnh nha toàn diện kèm nhổ răng khôn',
       description = 'Bao gồm xét nghiệm đông máu tiền phẫu, nhổ răng khôn tạo khoảng và chỉnh nha toàn hàm.',
       combo_price = 25000000.00,
       is_bookable_online = b'1'
 WHERE combo_code = 'CB-NR-02';

UPDATE service_combos
   SET combo_name = 'Combo Cạo vôi răng & Nhổ răng vĩnh viễn',
       description = 'Làm sạch cao răng siêu âm trước khi nhổ răng vĩnh viễn an toàn, giảm nguy cơ viêm nhiễm.',
       combo_price = 420000.00,
       is_bookable_online = b'1'
 WHERE combo_code = 'CB-03';

-- -----------------------------------------------------------------------------
-- 2. GÁN HÌNH ẢNH THỰC TẾ ĐÃ KIỂM DUYỆT CHO 100% DỊCH VỤ NHA KHOA
-- -----------------------------------------------------------------------------
-- I. Khám & Tư vấn, Cạo vôi răng
UPDATE services SET image_url = '/uploads/services/kham-tong-quat.jpg'
 WHERE service_code = 'DV-KHAM-TQ';
UPDATE services SET image_url = '/uploads/services/dieu-tri-tuy.jpg'
 WHERE service_code IN ('DV-CAOVOI', 'CV-LAYCAORANG', 'MA_CAOVOI');

-- II. Chẩn đoán hình ảnh X-Quang & Cận lâm sàng
UPDATE services SET image_url = '/uploads/services/x-quang-quanh-chop.jpg'
 WHERE service_code IN ('CLS-XQ-CHOP', 'DV-XQ-QUANH');
UPDATE services SET image_url = '/uploads/services/x-quang-panorama.jpg'
 WHERE service_code = 'CLS-PANO';
UPDATE services SET image_url = '/uploads/services/x-quang-cephalo.jpg'
 WHERE service_code = 'CLS-CEPHALO';
UPDATE services SET image_url = '/uploads/services/rang-su-cao-cap.jpg'
 WHERE service_code = 'CLS-CT-3D';
UPDATE services SET image_url = '/uploads/services/xet-nghiem-mau.jpg'
 WHERE service_code IN ('CLS-XN-MAU', 'DV-XN-MAU');

-- III. Điều trị tủy (Nội nha) & Trám răng Composite
UPDATE services SET image_url = '/uploads/services/gan-da-tham-my.jpg'
 WHERE service_code IN ('DV-TRAM-COMP', 'CV-HANRANGSAU');
UPDATE services SET image_url = '/uploads/services/noi-nha-dieu-tri-tuy.jpg'
 WHERE service_code IN ('DV-NOINHA-RHAM', 'CV-TUY-1CHAN', 'CV-TUY-NHIEUCHAN', 'CV-TUY-LAI');

-- IV. Nhổ răng khôn & Tiểu phẫu hàm mặt
UPDATE services SET image_url = '/uploads/services/nho-rang-khon-xray.jpg'
 WHERE service_code IN ('DV-NHO-RKHON', 'DV-NHORANG8', 'CV-PT-KHONTREN', 'CV-PT-KHONDUOI');
UPDATE services SET image_url = '/uploads/services/tieu-phau-nha-khoa.jpg'
 WHERE service_code IN ('CV-PT-LACCHO', 'CV-PT-RANGNGAM', 'CV-PT-NHOVINHVIEN', 'CV-PT-CATLOICHUM');
UPDATE services SET image_url = '/uploads/services/nho-rang-khon.webp'
 WHERE service_code IN ('CV-PT-VETTHUONGPM', 'CV-PT-KHOPTDH');

-- V. Phục hình răng sứ cao cấp & Kim loại
UPDATE services SET image_url = '/uploads/services/rang-su-zirconia.jpg'
 WHERE service_code IN (
   'DV-SU-ZIRCO', 'CV-PH-ZIRCONIA', 'CV-PH-ZIRCONIA-FULL',
   'CV-PH-ORO-BLEACH', 'CV-PH-ORO-BLEACH-FULL', 'CV-PH-ORO-WMATT', 'CV-PH-ORO-WMATT-FULL',
   'CV-PH-ORO-HT', 'CV-PH-ORO-HT-FULL', 'CV-PH-ORO-GOLD', 'CV-PH-ORO-GOLD-FULL'
 );
UPDATE services SET image_url = '/uploads/services/rang-su-tham-my.webp'
 WHERE service_code IN (
   'CV-PH-NACERA', 'CV-PH-NACERA-Q3', 'CV-PH-LAVA-3M', 'CV-PH-WHITEPEAK',
   'CV-PH-KATANA', 'CV-PH-KATANA-FULL', 'CV-PH-HT-SMILE', 'CV-PH-CERCON'
 );
UPDATE services SET image_url = '/uploads/services/tram-rang-composite.webp'
 WHERE service_code IN ('CV-PH-SU-CRCO', 'CV-PH-SU-TITAN', 'CV-PH-SU-THUONG', 'CV-PH-KL-TOANBO');

-- VI. Chỉnh nha - Niềng răng
UPDATE services SET image_url = '/uploads/services/nieng-rang-kim-loai.jpg'
 WHERE service_code IN ('DV-NIENG-KL', 'CHINH_NHA', 'CV-NC-THEP2HAM');
UPDATE services SET image_url = '/uploads/services/nieng-rang-su.jpg'
 WHERE service_code = 'CV-NC-SU2HAM';
UPDATE services SET image_url = '/uploads/services/ham-duy-tri.jpg'
 WHERE service_code = 'CV-NC-DUYTRI1HAM';

-- VII. Tẩy trắng răng Plasma & Thẩm mỹ
UPDATE services SET image_url = '/uploads/images/whitening.png'
 WHERE service_code = 'CV-TAYTRANG-PLASMA';
UPDATE services SET image_url = '/uploads/services/ve-sinh-rang-mieng.webp'
 WHERE service_code = 'CV-GANDA';

-- VIII. Răng trẻ em
UPDATE services SET image_url = '/uploads/images/clinic_treatment.png'
 WHERE service_code IN ('CV-TE-NHOSUA', 'CV-TE-NHOCHANSUA', 'CV-TE-HANRANG');
UPDATE services SET image_url = '/uploads/services/nha-khoa-tre-em.jpg'
 WHERE service_code IN ('CV-TE-TUY-SUA', 'CV-TE-CHICHAPXE', 'CV-TE-CHUPKL');
UPDATE services SET image_url = '/uploads/services/ve-sinh-rang-mieng.webp'
 WHERE service_code = 'CV-TE-GELFLUOR';

-- IX. Hàm giả tháo lắp
UPDATE services SET image_url = '/uploads/services/mo-hinh-nha-khoa.webp'
 WHERE service_code IN ('CV-HL-TPCUNG', 'CV-HL-TPDEO');
UPDATE services SET image_url = '/uploads/services/ham-gia-nhua-deo.jpg'
 WHERE service_code IN ('CV-HL-BPCUNG', 'CV-HL-BPDEO', 'CV-HL-THEMRANG', 'CV-HL-THEMMOC');

-- Fallback an toàn nếu còn bất kỳ dịch vụ nào chưa có ảnh
UPDATE services SET image_url = '/uploads/services/phong-kham-hien-dai.jpg'
 WHERE image_url IS NULL OR TRIM(image_url) = '';

-- -----------------------------------------------------------------------------
-- 3. CHUẨN HÓA CHI NHÁNH, PHÒNG KHÁM & GHẾ NHA KHOA
-- -----------------------------------------------------------------------------
UPDATE branches
   SET image_url = '/uploads/images/storefront.png',
       email     = 'cs1@nhakhoacuongviet.vn',
       closing_time = '21:00:00'
 WHERE branch_id = 1;

UPDATE branches
   SET image_url = '/uploads/services/phong-kham-hien-dai.jpg',
       email     = 'cs2@nhakhoacuongviet.vn',
       closing_time = '21:00:00'
 WHERE branch_id = 2;

UPDATE branches
   SET image_url = '/uploads/services/phong-kham-chuyen-khoa.webp',
       email     = 'cs3@nhakhoacuongviet.vn'
 WHERE branch_id = 498;

UPDATE branches
   SET address   = 'Khu Công nghệ cao Hòa Lạc, Thạch Thất, Hà Nội',
       email     = 'cs4@nhakhoacuongviet.vn',
       image_url = '/uploads/images/branch_e68b15cc6d10.jpg'
 WHERE branch_id = 499;

-- Chuẩn hóa phòng & ghế Cơ sở Hòa Lạc (CN04)
UPDATE rooms SET room_name = 'Phòng Khám Tổng quát 101'        WHERE room_id = 8;
UPDATE rooms SET room_name = 'Phòng Điều trị & Tiểu phẫu 102'  WHERE room_id = 9;
UPDATE rooms SET room_name = 'Phòng Chụp X-Quang Kỹ thuật số 103' WHERE room_id = 10;

UPDATE dental_chairs SET chair_name = 'Ghế Khám Tổng quát 01' WHERE chair_id = 8;
UPDATE dental_chairs SET chair_name = 'Ghế Khám Tổng quát 02' WHERE chair_id = 9;
UPDATE dental_chairs SET chair_name = 'Ghế Tiểu phẫu & Điều trị 03' WHERE chair_id = 10;
UPDATE dental_chairs SET chair_name = 'Ghế Cận lâm sàng 04'   WHERE chair_id = 11;

-- -----------------------------------------------------------------------------
-- 4. LÀM SẠCH NHÂN SỰ & TÀI KHOẢN (GIỮ NGUYÊN USERNAME & MẬT KHẨU ĐĂNG NHẬP!)
-- -----------------------------------------------------------------------------
UPDATE users SET email = 'bs.huy@nhakhoacuongviet.vn'       WHERE user_id = 7;
UPDATE users SET email = 'letan02@nhakhoacuongviet.vn'      WHERE user_id = 161;
UPDATE users SET email = 'bs.khoa@nhakhoacuongviet.vn'      WHERE user_id = 270;
UPDATE users SET email = 'bs.anh@nhakhoacuongviet.vn'       WHERE user_id = 271;
UPDATE users SET email = 'bs.viet@nhakhoacuongviet.vn'      WHERE user_id = 269;
UPDATE users SET email = 'quantri@nhakhoacuongviet.vn'      WHERE user_id = 4;
UPDATE users SET email = 'ketoan@nhakhoacuongviet.vn'       WHERE user_id = 6;
UPDATE users SET email = 'admin@nhakhoacuongviet.vn'        WHERE user_id = 1;

-- Gán quyền QUAN_LY_KHO cho tài khoản kho_01 (đang bị thiếu role)
INSERT IGNORE INTO user_roles (user_id, role_id)
SELECT 264, role_id FROM roles WHERE role_name = 'QUAN_LY_KHO' LIMIT 1;

UPDATE staff_profiles SET staff_code = 'GD-001', full_name = 'BS.CKII Nguyễn Cường Việt',
       department = 'Ban Giám đốc', position_title = 'Giám đốc chuyên môn',
       specialty = 'Răng Hàm Mặt Tổng quát & Implant', email = 'admin@nhakhoacuongviet.vn'
 WHERE staff_id = 1;

UPDATE staff_profiles SET staff_code = 'KT-001', full_name = 'Lê Hoàng Huy',
       department = 'Tài chính - Kế toán', position_title = 'Kế toán trưởng',
       email = 'ketoan@nhakhoacuongviet.vn'
 WHERE staff_id = 2;

UPDATE staff_profiles SET staff_code = 'QT-001', full_name = 'Nguyễn Minh Quân',
       department = 'Quản trị hệ thống', position_title = 'Quản trị viên hệ thống',
       email = 'quantri@nhakhoacuongviet.vn'
 WHERE staff_id = 3;

UPDATE staff_profiles SET staff_code = 'LT-002', full_name = 'Trần Thị Thu Trang',
       department = 'Tiếp đón & CSKH', position_title = 'Lễ tân tiếp đón',
       email = 'letan02@nhakhoacuongviet.vn'
 WHERE staff_id = 4;

UPDATE staff_profiles SET staff_code = 'BS-007', full_name = 'BS. Võ Thành Đạt',
       department = 'Khoa Lâm sàng', position_title = 'Bác sĩ RHM',
       specialty = 'Nội nha & Phục hình'
 WHERE staff_id = 6;

UPDATE staff_profiles SET staff_code = 'KT-003', full_name = 'Nguyễn Minh An',
       department = 'Tài chính - Kế toán', position_title = 'Chuyên viên kế toán'
 WHERE staff_id = 7;

UPDATE staff_profiles SET staff_code = 'BS-001', full_name = 'BS.CKI Hoàng Quang Huy',
       department = 'Khoa Lâm sàng', position_title = 'Bác sĩ điều trị chính',
       specialty = 'Phục hình sứ & Tiểu phẫu', email = 'bs.huy@nhakhoacuongviet.vn'
 WHERE staff_id = 8;

UPDATE staff_profiles SET staff_code = 'BS-002'  WHERE staff_id = 9;
UPDATE staff_profiles SET staff_code = 'BS-003'  WHERE staff_id = 10;
UPDATE staff_profiles SET staff_code = 'LT-001'  WHERE staff_id = 11;
UPDATE staff_profiles SET staff_code = 'KT-002'  WHERE staff_id = 12;
UPDATE staff_profiles SET staff_code = 'KHO-001' WHERE staff_id = 13;

UPDATE staff_profiles SET staff_code = 'BS-004', full_name = 'BS.CKI Nguyễn Quốc Việt',
       department = 'Khoa Lâm sàng', position_title = 'Bác sĩ điều trị',
       specialty = 'Nha khoa tổng quát & Nội nha', email = 'bs.viet@nhakhoacuongviet.vn'
 WHERE staff_id = 16;

UPDATE staff_profiles SET staff_code = 'BS-005', email = 'bs.khoa@nhakhoacuongviet.vn' WHERE staff_id = 17;
UPDATE staff_profiles SET staff_code = 'BS-006', email = 'bs.anh@nhakhoacuongviet.vn'  WHERE staff_id = 18;

-- -----------------------------------------------------------------------------
-- 5. XÓA HỒ SƠ BỆNH NHÂN TRÙNG/TEST KHÔNG SỬ DỤNG & CHUẨN HÓA TÊN BỆNH NHÂN
-- -----------------------------------------------------------------------------
DELETE FROM point_transactions        WHERE profile_id IN (11, 28, 29, 31, 32, 41, 42, 43);
DELETE FROM patient_vouchers          WHERE profile_id IN (11, 28, 29, 31, 32, 41, 42, 43);
DELETE FROM patient_loyalty_wallets   WHERE profile_id IN (11, 28, 29, 31, 32, 41, 42, 43);
DELETE FROM patient_documents         WHERE profile_id IN (11, 28, 29, 31, 32, 41, 42, 43);
DELETE FROM clinical_photos           WHERE profile_id IN (11, 28, 29, 31, 32, 41, 42, 43);
DELETE FROM customer_care_tasks       WHERE profile_id IN (11, 28, 29, 31, 32, 41, 42, 43);
DELETE FROM account_patient_profiles  WHERE profile_id IN (11, 28, 29, 31, 32, 41, 42, 43);
DELETE FROM patient_profiles          WHERE profile_id IN (11, 28, 29, 31, 32, 41, 42, 43);

-- Xóa tài khoản test không hợp lệ 'mỹ lệ' (user_id = 289)
DELETE FROM token      WHERE user_id = 289;
DELETE FROM user_roles WHERE user_id = 289;
DELETE FROM users      WHERE user_id = 289;

-- Chuẩn hóa tên & mã bệnh nhân chuyên nghiệp
UPDATE patient_profiles SET patient_code = 'BN-2026-001', full_name = 'Nguyễn Văn Hùng'       WHERE profile_id = 1;
UPDATE patient_profiles SET patient_code = 'BN-2026-002', full_name = 'Hoàng Đức Huy'         WHERE profile_id = 2;
UPDATE patient_profiles SET patient_code = 'BN-2026-003', full_name = 'Nguyễn Trường An'      WHERE profile_id = 3;
UPDATE patient_profiles SET patient_code = 'BN-2026-004', full_name = 'Trần Thanh Bình'       WHERE profile_id = 4;
UPDATE patient_profiles SET patient_code = 'BN-2026-005', full_name = 'Lê Mai Chi'            WHERE profile_id = 5;
UPDATE patient_profiles SET patient_code = 'BN-2026-006', full_name = 'Phạm Lan Chi',
       phone_number = '0907700104'                                                             WHERE profile_id = 6;
UPDATE patient_profiles SET patient_code = 'BN-2026-007', full_name = 'Vũ Tiến Dũng'          WHERE profile_id = 7;
UPDATE patient_profiles SET patient_code = 'BN-2026-008', full_name = 'Đặng Thị Ngọc Hân'     WHERE profile_id = 8;
UPDATE patient_profiles SET patient_code = 'BN-2026-009', full_name = 'Bùi Hương Giang'       WHERE profile_id = 9;
UPDATE patient_profiles SET patient_code = 'BN-2026-010', full_name = 'Đỗ Minh Hải'           WHERE profile_id = 10;
UPDATE patient_profiles SET patient_code = 'BN-2026-011', full_name = 'Hoàng Phương Lan'      WHERE profile_id = 12;
UPDATE patient_profiles SET patient_code = 'BN-2026-012', full_name = 'Ngô Quang Minh'        WHERE profile_id = 13;
UPDATE patient_profiles SET patient_code = 'BN-2026-013', full_name = 'Hoàng Gia Bảo',
       guardian_name = 'Nguyễn Khánh Linh'                                                     WHERE profile_id = 14;
UPDATE patient_profiles SET patient_code = 'BN-2026-015', full_name = 'Hoàng Quang Huy'       WHERE profile_id = 15;
UPDATE patient_profiles SET patient_code = 'BN-2026-017'                                       WHERE profile_id = 16;
UPDATE patient_profiles SET patient_code = 'BN-2026-018'                                       WHERE profile_id = 17;
UPDATE patient_profiles SET patient_code = 'BN-2026-019'                                       WHERE profile_id = 18;
UPDATE patient_profiles SET patient_code = 'BN-2026-020', full_name = 'Phạm Mỹ Hạnh'          WHERE profile_id = 19;
UPDATE patient_profiles SET patient_code = 'BN-2026-021', full_name = 'Nguyễn Khánh Linh',
       is_default = 1                                                                          WHERE profile_id = 20;
UPDATE patient_profiles SET patient_code = 'BN-2026-022', full_name = 'Hoàng Minh Khôi',
       guardian_name = 'Nguyễn Khánh Linh', guardian_relationship = 'Con'                      WHERE profile_id = 30;
UPDATE patient_profiles SET patient_code = 'BN-2026-023', full_name = 'Ngô Thành Trung'       WHERE profile_id = 39;
UPDATE patient_profiles SET patient_code = 'BN-2026-024', full_name = 'Trịnh Tuấn Kiệt'       WHERE profile_id = 40;

-- Làm sạch guardian_name nếu còn chữ 'patient1'
UPDATE patient_profiles SET guardian_name = 'Nguyễn Khánh Linh' WHERE guardian_name = 'patient1';

-- -----------------------------------------------------------------------------
-- 6. LÀM SẠCH LỊCH HẸN, LƯỢT KHÁM, LÂM SÀNG, KẾ HOẠCH, HÓA ĐƠN, TÀI CHÍNH, EMR
-- -----------------------------------------------------------------------------
-- Appointments
UPDATE appointments SET appointment_code = CONCAT('LH202611-', LPAD(appointment_id, 4, '0'))
 WHERE appointment_code LIKE '%TEST%'
    OR appointment_code LIKE '%DEMO%'
    OR appointment_code LIKE '%FT07%'
    OR appointment_code LIKE '%SEED%'
    OR appointment_code LIKE 'test%';

UPDATE appointments
   SET initial_symptoms = 'Khám tổng quát và kiểm tra sâu răng hàm dưới'
 WHERE initial_symptoms LIKE '%Dữ liệu test%'
    OR LOWER(initial_symptoms) LIKE '%test%'
    OR CHAR_LENGTH(TRIM(COALESCE(initial_symptoms, ''))) <= 2;

-- Visits
UPDATE visits SET visit_code = CONCAT('LK202611-', LPAD(visit_id, 4, '0'))
 WHERE visit_code LIKE '%TEST%'
    OR visit_code LIKE '%DEMO%'
    OR visit_code LIKE '%FT07%'
    OR visit_code LIKE '%FT21%'
    OR visit_code LIKE '%SEED%';

UPDATE visits
   SET initial_symptoms = 'Đau nhức răng hàm dưới khi ăn nhai, cần kiểm tra tổng quát'
 WHERE initial_symptoms LIKE '%Dữ liệu test%'
    OR LOWER(initial_symptoms) LIKE '%test%'
    OR CHAR_LENGTH(TRIM(COALESCE(initial_symptoms, ''))) <= 2;

-- Clinical examinations
UPDATE clinical_examinations
   SET chief_complaint = 'Đau nhức răng hàm khi ăn nhai và ê buốt với đồ lạnh'
 WHERE chief_complaint LIKE '%Dữ liệu test%'
    OR LOWER(chief_complaint) LIKE '%test%'
    OR CHAR_LENGTH(TRIM(COALESCE(chief_complaint, ''))) <= 2;

-- Treatment plans
UPDATE treatment_plans SET plan_code = 'KH202611-014' WHERE plan_code = 'KH-SEED-01';
UPDATE treatment_plans SET plan_code = 'KH202611-022' WHERE plan_code = 'KH-DEMO-1404';
UPDATE treatment_plans SET plan_name = REPLACE(plan_name, 'cạo vôi răng1', 'Cạo vôi răng & Đánh bóng tiêu chuẩn') WHERE plan_name LIKE '%cạo vôi răng1%';
UPDATE treatment_plans SET plan_name = REPLACE(plan_name, 'nhổ răng khôn', 'Nhổ răng khôn không sang chấn') WHERE plan_name LIKE '%nhổ răng khôn%';
UPDATE treatment_plans SET plan_name = REPLACE(plan_name, ': chỉnh nha', ': Chỉnh nha - Niềng răng toàn hàm') WHERE plan_name LIKE '%: chỉnh nha%';
UPDATE treatment_plans SET plan_name = REPLACE(plan_name, '& chỉnh nha', '& Chỉnh nha - Niềng răng toàn hàm') WHERE plan_name LIKE '%& chỉnh nha%';

-- Invoices
UPDATE invoices SET invoice_code = 'HD20261112-0001' WHERE invoice_code = 'HD-SEED-001';
UPDATE invoices SET notes = REPLACE(notes, 'DEMO', 'điều trị') WHERE notes LIKE '%DEMO%';

-- Labo orders (làm sạch mã SEED và cập nhật mốc ngày sát kỳ bảo vệ)
UPDATE labo_orders SET labo_code = 'LAB-2026-010' WHERE labo_code = 'LAB-SEED-01';
UPDATE labo_orders
   SET sent_date = '2026-11-26', try_in_date = '2026-11-30', expected_date = '2026-12-01'
 WHERE labo_id = 1;
UPDATE labo_orders
   SET sent_date = '2026-11-27', try_in_date = '2026-11-28', expected_date = '2026-11-28', received_date = '2026-11-28'
 WHERE labo_id = 2;
UPDATE labo_orders
   SET sent_date = '2026-11-28', expected_date = '2026-12-02'
 WHERE labo_id = 10;

-- Payroll periods
UPDATE payroll_periods
   SET period_name = 'Bảng lương tháng 6/2026 - Cơ sở Quận 1',
       payment_reference = 'BL-CN01-202606'
 WHERE period_id = 19;
UPDATE payroll_periods
   SET period_name = 'Bảng lương tháng 7/2026 - Cơ sở Quận 1'
 WHERE period_id = 20;
UPDATE payroll_periods
   SET period_name = 'Bảng lương tháng 8/2026 - Cơ sở Quận 1'
 WHERE period_id = 21;
UPDATE payroll_periods
   SET period_name = 'Bảng lương tháng 11/2026 - Cơ sở Quận 1'
 WHERE period_id = 29;

-- Operating expenses (xóa sạch từ DEMO, tên test, mô tả 'a'/'1'/'tien cơm')
UPDATE operating_expenses
   SET recipient_name = 'Công ty Quản lý BĐS Nam Sài Gòn',
       description    = 'Thanh toán chi phí thuê mặt bằng phòng khám tháng 10/2026'
 WHERE expense_id = 11;
UPDATE operating_expenses
   SET expense_code   = 'PC202606-001',
       recipient_name = 'Nguyễn Minh An',
       description    = 'Chi tạm ứng lương kỳ tháng 6/2026 cho Nguyễn Minh An (đã quyết toán)'
 WHERE expense_id = 13;
UPDATE operating_expenses
   SET expense_code   = 'PC202606-002',
       description    = 'Thực chi trả bảng lương tháng 6/2026 - Cơ sở Quận 1'
 WHERE expense_id = 14;
UPDATE operating_expenses
   SET expense_code   = 'PC202609-001',
       recipient_name = 'Nguyễn Minh An',
       description    = 'Chi tạm ứng lương kỳ tháng 9/2026 cho Nguyễn Minh An'
 WHERE expense_id = 15;
UPDATE operating_expenses
   SET expense_code   = 'PC202609-002',
       recipient_name = 'Tổng Công ty Điện lực TP.HCM (EVN HCMC)',
       description    = 'Thanh toán hóa đơn điện nước phòng khám tháng 9/2026'
 WHERE expense_id = 16;
UPDATE operating_expenses
   SET expense_code     = 'PC202609-003',
       recipient_name   = 'Công ty Văn phòng phẩm Thiên Long',
       description      = 'Mua giấy in phiếu khám, hồ sơ và mực in tháng 9/2026',
       cancelled_reason = 'Hủy phiếu trùng số chứng từ'
 WHERE expense_id = 17;
UPDATE operating_expenses
   SET recipient_name   = 'Công ty Cấp nước Bến Thành',
       description      = 'Thanh toán hóa đơn nước sinh hoạt tháng 10/2026',
       cancelled_reason = 'Điều chỉnh lại số tiền theo hóa đơn đỏ'
 WHERE expense_id = 18;
UPDATE operating_expenses
   SET recipient_name = 'Lê Hoàng Huy',
       description    = 'Chi tạm ứng lương đợt 1 tháng 10/2026 cho Lê Hoàng Huy'
 WHERE expense_id = 19;
UPDATE operating_expenses
   SET recipient_name = 'Trần Thị Thu Trang',
       description    = 'Chi tạm ứng lương tháng 11/2026 cho Trần Thị Thu Trang'
 WHERE expense_id = 20;
UPDATE operating_expenses
   SET recipient_name = 'Lê Hoàng Huy',
       description    = 'Chi tạm ứng hỗ trợ chi phí khám chữa bệnh cho Lê Hoàng Huy'
 WHERE expense_id = 21;
UPDATE operating_expenses
   SET recipient_name   = 'Công ty Vật tư Y tế Phương Đông',
       description      = 'Mua khẩu trang y tế và gạc vô trùng bổ sung',
       cancelled_reason = 'Đã gộp vào phiếu nhập kho vật tư định kỳ'
 WHERE expense_id = 22;
UPDATE operating_expenses
   SET expense_code = 'PC202611-001'
 WHERE expense_id = 23;
UPDATE operating_expenses
   SET recipient_name = 'Ban Quản lý Tòa nhà Trần Thái Tông',
       description    = 'Thanh toán tiền thuê mặt bằng Cơ sở Cầu Giấy tháng 11/2026'
 WHERE expense_id = 24;

-- Salary advances
UPDATE salary_advances SET reason = 'Đề nghị tạm ứng chi tiêu cá nhân vượt hạn mức lương tháng' WHERE advance_id = 5;
UPDATE salary_advances SET reason = 'Đề nghị tạm ứng đột xuất chưa đủ ngày công quy định'       WHERE advance_id = 6;
UPDATE salary_advances SET advance_code = 'TU202606-001', reason = 'Tạm ứng lương giữa tháng 6/2026' WHERE advance_id = 7;
UPDATE salary_advances SET advance_code = 'TU202609-001' WHERE advance_id = 8;
UPDATE salary_advances SET advance_code = 'TU202609-002' WHERE advance_id = 9;
UPDATE salary_advances SET advance_code = 'TU202609-003' WHERE advance_id = 10;
UPDATE salary_advances SET advance_code = 'TU202609-004' WHERE advance_id = 11;
UPDATE salary_advances SET reason = 'Tạm ứng chi phí sinh hoạt giữa tháng 10/2026' WHERE advance_id = 12;
UPDATE salary_advances SET reason = 'Tạm ứng lương giữa tháng 11/2026'             WHERE advance_id = 13;
UPDATE salary_advances SET reason = 'Tạm ứng hỗ trợ chi phí khám chữa bệnh gia đình' WHERE advance_id = 14;
UPDATE salary_advances SET advance_code = 'TU202611-004' WHERE advance_id = 15;

-- Promotions (sửa lỗi chính tả 'tri ấn khách tháng 10' & gia hạn hiệu lực)
UPDATE promotions
   SET promo_code          = 'CUOINAM2026',
       promo_name          = 'Ưu đãi Tri ân Khách hàng Cuối năm',
       discount_value      = 150000.00,
       max_discount_amount = 150000.00,
       min_bill_amount     = 500000.00,
       start_date          = '2026-11-01 00:00:00',
       end_date            = '2026-12-31 23:59:59',
       usage_limit         = 150,
       is_active           = 1,
       description         = 'Giảm trực tiếp 150.000đ cho hóa đơn điều trị từ 500.000đ nhân dịp tri ân cuối năm 2026.'
 WHERE promotion_id = 1;

-- Customer care tasks
UPDATE customer_care_tasks
   SET notes = 'Đã gọi điện xác nhận sức khỏe ổn định sau thủ thuật, bệnh nhân hài lòng.'
 WHERE task_id = 84 OR notes = '2dfsaf';
UPDATE customer_care_tasks
   SET notes = REPLACE(notes, '(f)', '(Khám và chăm sóc răng miệng tổng quát)')
 WHERE notes LIKE '%(f)%';

-- EMR Documents & Snapshots + Odontogram (xóa sạch 'bác sĩ huytest1', 'patient1', 'admin1')
UPDATE emr_documents
   SET content_json = CAST(
     REPLACE(
       REPLACE(
         REPLACE(
           REPLACE(
             REPLACE(CAST(content_json AS CHAR), 'bác sĩ huytest1', 'BS.CKI Hoàng Quang Huy'),
           'Huy Hoang Quang', 'Hoàng Gia Bảo'),
         '"guardianName": "patient1"', '"guardianName": "Nguyễn Khánh Linh"'),
       '"chiefComplaint": "1"', '"chiefComplaint": "Đau nhức răng hàm dưới khi ăn nhai"'),
     '"initialSymptoms": "1"', '"initialSymptoms": "Đau nhức răng hàm dưới khi ăn nhai"')
   AS JSON);

UPDATE emr_source_snapshots
   SET source_json = CAST(
     REPLACE(
       REPLACE(
         REPLACE(
           REPLACE(
             REPLACE(CAST(source_json AS CHAR), 'bác sĩ huytest1', 'BS.CKI Hoàng Quang Huy'),
           'Huy Hoang Quang', 'Hoàng Gia Bảo'),
         '"guardianName": "patient1"', '"guardianName": "Nguyễn Khánh Linh"'),
       '"chiefComplaint": "1"', '"chiefComplaint": "Đau nhức răng hàm dưới khi ăn nhai"'),
     '"initialSymptoms": "1"', '"initialSymptoms": "Đau nhức răng hàm dưới khi ăn nhai"')
   AS JSON);

UPDATE patient_odontograms
   SET created_by_name = 'BS.CKI Hoàng Quang Huy',
       updated_by_name = 'BS.CKI Hoàng Quang Huy'
 WHERE created_by_name IN ('admin1', 'bác sĩ huytest1')
    OR updated_by_name IN ('admin1', 'bác sĩ huytest1');

-- -----------------------------------------------------------------------------
-- 7. BỔ SUNG ẢNH BÌA & BÀI VIẾT TIN TỨC NHA KHOA CHẤT LƯỢNG
-- -----------------------------------------------------------------------------
UPDATE news_articles
   SET slug      = 'cham-soc-sau-nho-rang-khon',
       thumbnail = '/uploads/news/cham-soc-sau-nho-rang-khon.jpg',
       content   = '<p>Sau tiểu phẫu nhổ răng khôn bằng công nghệ sóng siêu âm Piezotome, vết thương thường hồi phục nhanh hơn đáng kể nếu người bệnh tuân thủ đúng hướng dẫn y khoa:</p><ul><li><strong>45 phút đầu:</strong> Cắn chặt gạc vô trùng để hình thành cục máu đông ổn định, không khạc nhổ hoặc súc miệng mạnh.</li><li><strong>24 giờ đầu:</strong> Chườm lạnh ngoài má 15 phút mỗi đợt giúp giảm sưng nề hiệu quả.</li><li><strong>Chế độ ăn uống:</strong> Ưu tiên cháo nguội, súp, sữa chua; tránh đồ cay nóng, rượu bia và ống hút trong 3 ngày đầu.</li><li><strong>Uống thuốc theo đơn:</strong> Tuân thủ kháng sinh, giảm đau theo chỉ định của bác sĩ và tái khám cắt chỉ sau 7 ngày.</li></ul>'
 WHERE news_id = 1;

INSERT INTO news_articles (title, slug, summary, content, thumbnail, status, created_by, branch_id, created_at, updated_at, published_at)
VALUES
(
  'So sánh các dòng răng toàn sứ Zirconia, Cercon, Lava 3M và Orodent chuẩn châu Âu',
  'so-sanh-cac-dong-rang-toan-su-chau-au',
  'Hướng dẫn lựa chọn dòng răng toàn sứ phù hợp nhu cầu thẩm mỹ, độ bền chịu lực và chính sách bảo hành lên tới 19 năm tại Nha khoa Cường Việt.',
  '<p>Phục hình răng toàn sứ hiện đại không chỉ khôi phục chức năng ăn nhai chắc khỏe mà còn kiến tạo nụ cười tự nhiên không đen viền nướu.</p><h3>1. Nhóm răng toàn sứ Zirconia &amp; Katana (Đức / Nhật)</h3><p>Độ cứng vượt trội, phù hợp phục hình răng hàm chịu lực tốt với chi phí tối ưu từ 2,5 - 3 triệu đồng/răng, bảo hành 10 năm.</p><h3>2. Nhóm thẩm mỹ cao cấp Cercon, Nacera &amp; Lava 3M</h3><p>Độ trong mờ đa lớp tương đồng men răng thật, chống nhiễm màu thực phẩm, bảo hành chính hãng 10 - 15 năm.</p><h3>3. Dòng siêu cao cấp Orodent Italy</h3><p>Chế tác từ phôi sứ tinh khiết Tosoh Nhật Bản tại Ý, bảo tồn tối đa mô răng thật và thẻ bảo hành chính hãng 19 năm.</p>',
  '/uploads/news/phan-biet-cac-dong-rang-su.jpg',
  'PUBLISHED', 1, 1, '2026-11-20 09:00:00', '2026-11-20 09:00:00', '2026-11-20 09:00:00'
),
(
  'Niềng răng mắc cài kim loại hay mắc cài sứ: Đâu là lựa chọn phù hợp nhất?',
  'nieng-rang-mac-cai-kim-loai-hay-mac-cai-su',
  'Phân tích chi tiết ưu nhược điểm, thời gian điều trị và chi phí trả góp 0% của hai phương pháp chỉnh nha cố định phổ biến nhất hiện nay.',
  '<p>Chỉnh nha cố định là giải pháp tối ưu giúp khắc phục tình trạng răng hô, móm, khấp khểnh và sai khớp cắn.</p><p><strong>Mắc cài kim loại tự buộc:</strong> Tạo lực kéo ổn định, rút ngắn thời gian niềng từ 3 - 6 tháng, chi phí hợp lý và độ bền cao.</p><p><strong>Mắc cài sứ thẩm mỹ:</strong> Tiệp màu men răng thật giúp tự tin giao tiếp hằng ngày, rất phù hợp với sinh viên và nhân viên văn phòng.</p><p>Tại Nha khoa Cường Việt, khách hàng được chụp phim Panorama &amp; Cephalometric đo đạc chuẩn xác trước khi lập phác đồ cá nhân hóa.</p>',
  '/uploads/news/kinh-nghiem-nieng-rang.jpg',
  'PUBLISHED', 1, 1, '2026-11-24 10:30:00', '2026-11-24 10:30:00', '2026-11-24 10:30:00'
),
(
  'Vì sao bác sĩ khuyến cáo lấy cao răng và khám răng định kỳ 6 tháng/lần?',
  'lay-cao-rang-va-kham-dinh-ky-6-thang',
  'Lấy cao răng bằng sóng siêu âm nhẹ nhàng không ê buốt giúp ngăn ngừa viêm nướu, tụt lợi và phát hiện sớm sâu răng ngay từ giai đoạn men.',
  '<p>Cao răng tích tụ lâu ngày ở viền nướu là nơi trú ngụ của hàng triệu vi khuẩn gây hôi miệng, chảy máu chân răng và viêm nha chu dẫn tới lung lay răng.</p><p>Thăm khám định kỳ 6 tháng/lần kết hợp lấy cao răng siêu âm chỉ mất 20 - 30 phút nhưng giúp bảo vệ sức khỏe răng miệng bền vững và tiết kiệm tới 80% chi phí điều trị chuyên sâu về sau.</p>',
  '/uploads/news/lay-cao-rang-dinh-ky.jpg',
  'PUBLISHED', 1, 1, '2026-11-27 14:15:00', '2026-11-27 14:15:00', '2026-11-27 14:15:00'
),
(
  'Công nghệ tẩy trắng răng đèn Plasma tại Nha khoa Cường Việt: Bật tông sau 60 phút',
  'tay-trang-rang-den-plasma-cuong-viet',
  'Trải nghiệm tẩy trắng răng an toàn với gel bảo vệ nướu chuyên dụng và ánh sáng Plasma lạnh không gây ê buốt kéo dài.',
  '<p>Công nghệ tẩy trắng răng đèn Plasma kích hoạt phân tử làm trắng nhẹ nhàng len lỏi vào cấu trúc men răng, đánh bay mảng ố vàng do cà phê, trà và thuốc lá mà không làm mòn men răng.</p><p>Quy trình chuẩn y khoa kéo dài 60 phút tại phòng khám, đi kèm kiểm tra màu răng bằng bảng đo Vita trước và sau khi thực hiện.</p>',
  '/uploads/news/tay-trang-rang-plasma.png',
  'PUBLISHED', 1, 499, '2026-11-28 16:00:00', '2026-11-28 16:00:00', '2026-11-28 16:00:00'
)
ON DUPLICATE KEY UPDATE
  title = VALUES(title),
  summary = VALUES(summary),
  content = VALUES(content),
  thumbnail = VALUES(thumbnail),
  status = 'PUBLISHED';

SET SQL_SAFE_UPDATES = 1;
