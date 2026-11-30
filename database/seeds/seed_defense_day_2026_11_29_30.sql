-- =============================================================================
-- DEFENSE PRESENTATION SEED DATA (2026-11-29 & 2026-11-30 - NGÀY BẢO VỆ ĐỒ ÁN)
-- Hệ thống quản lý chuỗi Phòng khám Răng Hàm Mặt Cường Việt (SEP490_G26)
-- Idempotent 100%: có thể chạy lại bất cứ lúc nào mà không tạo trùng bản ghi.
-- =============================================================================

SET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;
SET SQL_SAFE_UPDATES = 0;

-- -----------------------------------------------------------------------------
-- 1. LÀM SẠCH NỐT ICD-10, THUỐC & VẬT TƯ KHO
-- -----------------------------------------------------------------------------
UPDATE icd10_diseases
   SET disease_name_vi = 'Phì đại nướu / Lợi trùm răng khôn',
       disease_name_en = 'Gingival enlargement'
 WHERE icd10_id = 13 OR icd10_code = 'K06.1';

UPDATE icd10_diseases
   SET icd10_code      = 'K07.0',
       disease_name_vi = 'Bất thường kích thước xương hàm (Hô / Móm)',
       disease_name_en = 'Major anomalies of jaw size'
 WHERE icd10_id = 15 OR icd10_code = 'KO7.0';

-- Chuẩn hóa danh mục thuốc & vật tư kho (không còn 'giảm đau1', 'Thuốc mô phỏng', 'DEMO-MED', giá 0đ)
UPDATE medications SET drug_code = 'TH-IBUP400', drug_name = 'Ibuprofen 400mg', active_ingredient = 'Ibuprofen 400mg', sale_price = 8000.00, usage_instruction = 'Uống 1 viên/lần sau ăn khi đau nhức, ngày 2-3 lần' WHERE medication_id = 4;
UPDATE medications SET drug_code = 'TH-RODOGYL', drug_name = 'Rodogyl (Spiramycin + Metronidazole)', active_ingredient = 'Spiramycin 750.000 UI + Metronidazole 125mg', sale_price = 12000.00, usage_instruction = 'Uống 2 viên/lần, ngày 2 lần trong bữa ăn' WHERE medication_id = 5;
UPDATE medications SET drug_code = 'TH-HAPACOL', drug_name = 'Hapacol Extra 500mg', active_ingredient = 'Paracetamol 500mg + Caffeine 65mg', sale_price = 4000.00, usage_instruction = 'Uống 1 viên sau ăn khi đau, cách nhau 4-6 giờ' WHERE medication_id = 6;
UPDATE medications SET drug_code = 'TH-PARA500', sale_price = 3000.00, usage_instruction = 'Uống 1-2 viên sau ăn khi đau hoặc sốt, tối đa 4g/ngày' WHERE medication_id = 10;
UPDATE medications SET drug_code = 'TH-IBUP200', sale_price = 4000.00, usage_instruction = 'Uống 1 viên sau ăn sáng và tối giúp kháng viêm, giảm đau' WHERE medication_id = 11;
UPDATE medications SET drug_code = 'TH-AMOX500', sale_price = 5000.00, usage_instruction = 'Uống 1 viên/lần, ngày 3 lần sau ăn, đủ liệu trình 5-7 ngày' WHERE medication_id = 12;
UPDATE medications SET drug_code = 'TH-METRO250', sale_price = 4500.00, usage_instruction = 'Uống 2 viên/lần, ngày 2 lần trong bữa ăn' WHERE medication_id = 13;
UPDATE medications SET drug_code = 'TH-CEPHA500', sale_price = 6000.00, usage_instruction = 'Uống 1 viên/lần, ngày 2-3 lần sau bữa ăn' WHERE medication_id = 14;
UPDATE medications SET drug_code = 'TH-CETIR10', sale_price = 3500.00, usage_instruction = 'Uống 1 viên vào buổi tối nếu có dị ứng nhẹ' WHERE medication_id = 15;
UPDATE medications SET drug_code = 'TH-LORAT10', sale_price = 4000.00, usage_instruction = 'Uống 1 viên/ngày sau bữa sáng' WHERE medication_id = 16;
UPDATE medications SET drug_code = 'TH-VITC500', sale_price = 3000.00, usage_instruction = 'Uống 1 viên vào buổi sáng giúp tăng đề kháng, nhanh lành lợi' WHERE medication_id = 17;
UPDATE medications SET drug_code = 'TH-NACL09',  sale_price = 15000.00, usage_instruction = 'Súc miệng nhẹ nhàng ngày 3-4 lần sau khi ăn' WHERE medication_id = 18;
UPDATE medications SET drug_code = 'TH-CHX012',  sale_price = 125000.00, usage_instruction = 'Súc miệng 15ml trong 30 giây, ngày 2 lần sau đánh răng' WHERE medication_id = 19;

UPDATE materials SET material_code = 'TH-RODOGYL', material_name = 'Rodogyl (Spiramycin + Metronidazole)' WHERE material_id = 1023;
UPDATE materials SET material_code = 'TH-HAPACOL', material_name = 'Hapacol Extra 500mg' WHERE material_id = 1784;
UPDATE materials SET material_code = 'TH-IBUP400', material_name = 'Ibuprofen 400mg' WHERE material_id = 1798;
UPDATE materials SET material_code = 'TH-PARA500'  WHERE material_id = 1787;
UPDATE materials SET material_code = 'TH-IBUP200'  WHERE material_id = 1788;
UPDATE materials SET material_code = 'TH-AMOX500'  WHERE material_id = 1789;
UPDATE materials SET material_code = 'TH-METRO250' WHERE material_id = 1790;
UPDATE materials SET material_code = 'TH-CEPHA500' WHERE material_id = 1791;
UPDATE materials SET material_code = 'TH-CETIR10'  WHERE material_id = 1792;
UPDATE materials SET material_code = 'TH-LORAT10'  WHERE material_id = 1793;
UPDATE materials SET material_code = 'TH-VITC500'  WHERE material_id = 1794;
UPDATE materials SET material_code = 'TH-NACL09'   WHERE material_id = 1795;
UPDATE materials SET material_code = 'TH-CHX012'   WHERE material_id = 1796;

-- -----------------------------------------------------------------------------
-- 2. ĐẢM BẢO LỊCH TRỰC BÁC SĨ ĐẦY ĐỦ TỪ 2026-11-29 ĐẾN 2026-12-05 (CN01, CN02, CN04)
-- -----------------------------------------------------------------------------
-- Mở lại các ca sáng 29/11 bị CANCELLED tại CN01 để đặt lịch & điều phối mượt
UPDATE doctor_shift_assignments
   SET status = 'ACTIVE'
 WHERE work_date IN ('2026-11-29', '2026-11-30') AND branch_id = 1 AND status = 'CANCELLED';

-- Bổ sung lịch trực cho Cơ sở Quận 1 (CN01: 2026-12-02 -> 2026-12-05) và Cơ sở Hòa Lạc (CN04: 2026-11-29 -> 2026-12-05)
INSERT INTO staff_schedules (staff_id, branch_id, shift_id, work_date, status, note, created_at)
SELECT x.staff_id, x.branch_id, x.shift_id, d.wdate, 'SCHEDULED', 'Lịch trực định kỳ phòng khám', NOW()
FROM (
    SELECT '2026-11-29' wdate UNION ALL SELECT '2026-11-30' UNION ALL
    SELECT '2026-12-01' UNION ALL SELECT '2026-12-02' UNION ALL
    SELECT '2026-12-03' UNION ALL SELECT '2026-12-04' UNION ALL SELECT '2026-12-05'
) d
CROSS JOIN (
    -- CN01: BS Hoàng Quang Huy (8), BS Trần Minh Hoàng (9), BS Nguyễn Quốc Việt (16), BS Trần Minh Khoa (17), BS Lê Ngọc Anh (18)
    SELECT 8 staff_id, 1 branch_id, 4 shift_id UNION ALL SELECT 8, 1, 5 UNION ALL SELECT 8, 1, 6
    UNION ALL SELECT 9, 1, 4 UNION ALL SELECT 9, 1, 5
    UNION ALL SELECT 16, 1, 4 UNION ALL SELECT 16, 1, 5 UNION ALL SELECT 16, 1, 6
    UNION ALL SELECT 17, 1, 4 UNION ALL SELECT 17, 1, 5
    UNION ALL SELECT 18, 1, 5 UNION ALL SELECT 18, 1, 6
    -- CN02: BS Đỗ Lan Hương (10)
    UNION ALL SELECT 10, 2, 1 UNION ALL SELECT 10, 2, 2
    -- CN04 (Hòa Lạc): BS Khang (24), BS Vy (25), BS Dũng (26), BS Linh (27)
    UNION ALL SELECT 24, 499, 16 UNION ALL SELECT 24, 499, 17 UNION ALL SELECT 24, 499, 18
    UNION ALL SELECT 25, 499, 16 UNION ALL SELECT 25, 499, 17
    UNION ALL SELECT 26, 499, 16 UNION ALL SELECT 26, 499, 17
    UNION ALL SELECT 27, 499, 17 UNION ALL SELECT 27, 499, 18
) x
WHERE NOT EXISTS (
    SELECT 1 FROM staff_schedules ss
    WHERE ss.staff_id = x.staff_id AND ss.branch_id = x.branch_id
      AND ss.shift_id = x.shift_id AND ss.work_date = d.wdate
);

-- Đồng bộ doctor_shift_assignments từ staff_schedules cho CN01 (2/12-5/12) & CN04 (29/11-5/12) & CN02 (29/11-5/12)
INSERT IGNORE INTO doctor_shift_assignments (
    active_slot_key, assignment_role, created_at, note, room_permission_overridden,
    status, updated_at, work_date, branch_id, created_by, room_id, shift_id, staff_id, staff_schedule_id, chair_id
)
SELECT
    CONCAT(ss.staff_id, '#', ss.work_date, '#', ss.shift_id) AS active_slot_key,
    'PRIMARY', NOW(), 'Phân công ca trực bác sĩ', b'0',
    'ACTIVE', NOW(), ss.work_date, ss.branch_id, 1,
    CASE
        WHEN ss.branch_id = 1 AND ss.staff_id IN (8, 17) THEN 1
        WHEN ss.branch_id = 1 AND ss.staff_id IN (9, 16) THEN 2
        WHEN ss.branch_id = 1 AND ss.staff_id = 18       THEN 3
        WHEN ss.branch_id = 2                            THEN 5
        WHEN ss.branch_id = 499 AND ss.staff_id IN (24, 25) THEN 8
        ELSE 9
    END AS room_id,
    ss.shift_id, ss.staff_id, ss.schedule_id,
    CASE
        WHEN ss.branch_id = 1 AND ss.staff_id IN (8, 17) THEN 1
        WHEN ss.branch_id = 1 AND ss.staff_id IN (9, 16) THEN 2
        WHEN ss.branch_id = 1 AND ss.staff_id = 18       THEN 3
        WHEN ss.branch_id = 2                            THEN 4
        WHEN ss.branch_id = 499 AND ss.staff_id = 24     THEN 8
        WHEN ss.branch_id = 499 AND ss.staff_id = 25     THEN 9
        ELSE 10
    END AS chair_id
FROM staff_schedules ss
WHERE ss.work_date BETWEEN '2026-11-29' AND '2026-12-05'
  AND ss.status = 'SCHEDULED'
  AND NOT EXISTS (
      SELECT 1 FROM doctor_shift_assignments dsa
      WHERE dsa.active_slot_key = CONCAT(ss.staff_id, '#', ss.work_date, '#', ss.shift_id)
  );

-- -----------------------------------------------------------------------------
-- 3. DỌN DỮ LIỆU THUYẾT TRÌNH CŨ (NẾU CHẠY LẠI SCRIPT) ĐỂ ĐẢM BẢO IDEMPOTENT
-- -----------------------------------------------------------------------------
DELETE FROM service_reviews WHERE visit_id IN (SELECT visit_id FROM visits WHERE visit_code LIKE 'LK-BV%');
DELETE FROM payment_allocations WHERE payment_id IN (SELECT payment_id FROM payments WHERE payment_code LIKE 'TT-BV%');
DELETE FROM payments WHERE payment_code LIKE 'TT-BV%';
DELETE FROM invoice_audit_logs WHERE invoice_id IN (SELECT invoice_id FROM invoices WHERE invoice_code LIKE 'HD-BV%');
DELETE FROM invoice_items WHERE invoice_id IN (SELECT invoice_id FROM invoices WHERE invoice_code LIKE 'HD-BV%');
DELETE FROM invoices WHERE invoice_code LIKE 'HD-BV%';
DELETE FROM prescription_items WHERE prescription_id IN (SELECT prescription_id FROM prescriptions WHERE prescription_code LIKE 'DT-BV%');
DELETE FROM prescriptions WHERE prescription_code LIKE 'DT-BV%';
DELETE FROM performed_services WHERE visit_id IN (SELECT visit_id FROM visits WHERE visit_code LIKE 'LK-BV%');
DELETE FROM paraclinical_order_items WHERE order_id IN (SELECT order_id FROM paraclinical_orders WHERE order_code LIKE 'CLS-BV%');
DELETE FROM paraclinical_orders WHERE order_code LIKE 'CLS-BV%';
DELETE FROM examination_diagnoses WHERE visit_id IN (SELECT visit_id FROM visits WHERE visit_code LIKE 'LK-BV%');
DELETE FROM clinical_examinations WHERE visit_id IN (SELECT visit_id FROM visits WHERE visit_code LIKE 'LK-BV%');
DELETE FROM patient_odontograms WHERE visit_id IN (SELECT visit_id FROM visits WHERE visit_code LIKE 'LK-BV%');
DELETE FROM treatment_plan_items WHERE plan_id IN (SELECT plan_id FROM treatment_plans WHERE plan_code LIKE 'KH-BV%');
DELETE FROM treatment_plan_stages WHERE plan_id IN (SELECT plan_id FROM treatment_plans WHERE plan_code LIKE 'KH-BV%');
DELETE FROM treatment_plans WHERE plan_code LIKE 'KH-BV%';
DELETE FROM queue_tickets WHERE visit_id IN (SELECT visit_id FROM visits WHERE visit_code LIKE 'LK-BV%');
DELETE FROM customer_care_tasks WHERE task_code LIKE 'CSKH-BV%';
DELETE FROM visits WHERE visit_code LIKE 'LK-BV%';
DELETE FROM appointment_resource_reservations WHERE appointment_id IN (SELECT appointment_id FROM appointments WHERE appointment_code LIKE 'LH-BV%');
DELETE FROM appointment_histories WHERE appointment_id IN (SELECT appointment_id FROM appointments WHERE appointment_code LIKE 'LH-BV%');
DELETE FROM appointments WHERE appointment_code LIKE 'LH-BV%';
DELETE FROM booking_consultation_requests WHERE request_code LIKE 'TV-BV%';

-- -----------------------------------------------------------------------------
-- 4. TẠO LỊCH HẸN THUYẾT TRÌNH CHO HÔM NAY (2026-11-29) & NGÀY MAI BẢO VỆ (2026-11-30)
-- -----------------------------------------------------------------------------
-- Biến dịch vụ chuẩn
SET @s_kham    = (SELECT service_id FROM services WHERE service_code = 'DV-KHAM-TQ' LIMIT 1);
SET @s_caovoi  = (SELECT service_id FROM services WHERE service_code = 'DV-CAOVOI' LIMIT 1);
SET @s_tram    = (SELECT service_id FROM services WHERE service_code = 'DV-TRAM-COMP' LIMIT 1);
SET @s_tuy     = (SELECT service_id FROM services WHERE service_code = 'DV-NOINHA-RHAM' LIMIT 1);
SET @s_nho_rk  = (SELECT service_id FROM services WHERE service_code = 'DV-NHO-RKHON' LIMIT 1);
SET @s_zircon  = (SELECT service_id FROM services WHERE service_code = 'DV-SU-ZIRCO' LIMIT 1);
SET @s_nieng   = (SELECT service_id FROM services WHERE service_code = 'CV-NC-SU2HAM' LIMIT 1);
SET @s_plasma  = (SELECT service_id FROM services WHERE service_code = 'CV-TAYTRANG-PLASMA' LIMIT 1);
SET @s_pano    = (SELECT service_id FROM services WHERE service_code = 'CLS-PANO' LIMIT 1);
SET @s_xqchop  = (SELECT service_id FROM services WHERE service_code = 'CLS-XQ-CHOP' LIMIT 1);

-- 4A. Lịch hẹn NGÀY HÔM NAY (2026-11-29 - CN01 & CN04) để test thử tối nay
INSERT INTO appointments (
    appointment_code, profile_id, branch_id, doctor_id, service_id,
    appointment_date, preferred_session, expected_time, expected_end_time, duration_minutes,
    initial_symptoms, source, status, reschedule_count,
    doctor_required_in_prep_snapshot, doctor_required_in_turnover_snapshot, is_room_exclusive_snapshot,
    preparation_duration_minutes, procedure_duration_minutes, turnover_duration_minutes,
    assigned_room_id, assigned_chair_id, resource_status, is_doctor_requested, overlap_warning_acknowledged, created_at
) VALUES
-- CN01 - 2026-11-29 (6 lịch hẹn: 2 COMPLETED, 1 CHECKED_IN đang khám, 1 CHECKED_IN chờ TT, 1 CONFIRMED, 1 PENDING)
('LH-BV29-01', 15, 1, 8,  @s_zircon, '2026-11-29', 'MORNING',   '08:30:00', '09:30:00', 60, 'Tư vấn bọc răng sứ Zirconia thẩm mỹ răng hàm 16', 'ONLINE',       'COMPLETED',  0, b'0', b'0', b'0', 5, 50, 5, 1, 1, 'OK', b'1', b'0', NOW()),
('LH-BV29-02', 21, 1, 9,  @s_nho_rk, '2026-11-29', 'MORNING',   '09:30:00', '10:30:00', 60, 'Đau sưng vùng răng khôn hàm dưới phải (R48), xin nhổ Piezotome', 'ONLINE', 'CHECKED_IN', 0, b'0', b'0', b'0', 5, 50, 5, 2, 2, 'OK', b'1', b'0', NOW()),
('LH-BV29-03', 22, 1, 8,  @s_tram,   '2026-11-29', 'AFTERNOON', '14:00:00', '14:45:00', 45, 'Sâu răng hàm 36 ê buốt khi uống nước lạnh, cần trám thẩm mỹ', 'PHONE',  'CHECKED_IN', 0, b'0', b'0', b'0', 5, 35, 5, 1, 1, 'OK', b'0', b'0', NOW()),
('LH-BV29-04', 23, 1, 18, @s_nieng,  '2026-11-29', 'AFTERNOON', '15:00:00', '16:00:00', 60, 'Tư vấn niềng răng mắc cài sứ thẩm mỹ 02 hàm & xem lộ trình trả góp', 'ONLINE', 'CHECKED_IN', 0, b'0', b'0', b'0', 5, 50, 5, 3, 3, 'OK', b'1', b'0', NOW()),
('LH-BV29-05', 24, 1, 17, @s_plasma, '2026-11-29', 'EVENING',   '18:30:00', '19:30:00', 60, 'Đăng ký tẩy trắng răng đèn Plasma đón tiệc cuối năm', 'ONLINE', 'CONFIRMED', 0, b'0', b'0', b'0', 5, 50, 5, 1, 1, 'OK', b'0', b'0', NOW()),
('LH-BV29-06', 19, 1, 16, @s_caovoi, '2026-11-29', 'EVENING',   '19:30:00', '20:00:00', 30, 'Lấy cao răng siêu âm và khám răng định kỳ 6 tháng', 'ONLINE', 'PENDING', 0, b'0', b'0', b'0', 0, 30, 0, 2, 2, 'OK', b'0', b'0', NOW()),

-- CN04 (Hòa Lạc) - 2026-11-29 (3 lịch hẹn)
('LH-BV29-HL1', 33, 499, 24, @s_caovoi, '2026-11-29', 'MORNING',   '09:00:00', '09:30:00', 30, 'Lấy cao răng và kiểm tra viêm nướu định kỳ', 'ONLINE', 'CHECKED_IN', 0, b'0', b'0', b'0', 0, 30, 0, 8, 8, 'OK', b'1', b'0', NOW()),
('LH-BV29-HL2', 34, 499, 25, @s_nieng,  '2026-11-29', 'AFTERNOON', '14:30:00', '15:30:00', 60, 'Thăm khám tái khám chỉnh nha định kỳ tháng 11', 'PHONE', 'CONFIRMED', 0, b'0', b'0', b'0', 5, 50, 5, 8, 9, 'OK', b'1', b'0', NOW()),
('LH-BV29-HL3', 38, 499, 26, @s_nho_rk, '2026-11-29', 'AFTERNOON', '16:00:00', '17:00:00', 60, 'Chụp phim và tư vấn nhổ răng khôn hàm dưới mọc lệch', 'ONLINE', 'PENDING', 0, b'0', b'0', b'0', 5, 50, 5, 9, 10, 'OK', b'1', b'0', NOW()),

-- 4B. Lịch hẹn NGÀY MAI BẢO VỆ ĐỒ ÁN (2026-11-30 - Thứ Hai!) - Đầy đủ kịch bản trình diễn trực tiếp!
-- CN01 (Quận 1) - 7 lịch hẹn
('LH-BV30-01', 16, 1, 8,  @s_zircon, '2026-11-30', 'MORNING',   '08:00:00', '09:00:00', 60, 'Thử sườn & gắn hoàn tất mão toàn sứ Zirconia răng 26', 'ONLINE',       'COMPLETED',  0, b'0', b'0', b'0', 5, 50, 5, 1, 1, 'OK', b'1', b'0', NOW()),
('LH-BV30-02', 21, 1, 8,  @s_tuy,    '2026-11-30', 'MORNING',   '09:00:00', '10:00:00', 60, 'Đau nhức âm ỉ răng hàm 36 về đêm, cần điều trị nội nha', 'ONLINE',     'CHECKED_IN', 0, b'0', b'0', b'0', 5, 50, 5, 1, 1, 'OK', b'1', b'0', NOW()),
('LH-BV30-03', 22, 1, 9,  @s_nho_rk, '2026-11-30', 'MORNING',   '09:30:00', '10:30:00', 60, 'Đau cấp lợi trùm răng khôn R48 (Ưu tiên xử lý sớm)', 'RECEPTIONIST',    'CHECKED_IN', 0, b'0', b'0', b'0', 5, 50, 5, 2, 2, 'OK', b'1', b'0', NOW()),
('LH-BV30-04', 23, 1, 16, @s_caovoi, '2026-11-30', 'MORNING',   '10:00:00', '10:30:00', 30, 'Lấy cao răng siêu âm và đánh bóng toàn hàm', 'ONLINE',                  'CHECKED_IN', 0, b'0', b'0', b'0', 0, 30, 0, 2, 2, 'OK', b'0', b'0', NOW()),
('LH-BV30-05', 24, 1, 18, @s_nieng,  '2026-11-30', 'AFTERNOON', '14:00:00', '15:00:00', 60, 'Khám tư vấn niềng răng mắc cài sứ & lấy dấu hàm 3D', 'ONLINE',          'CONFIRMED',  0, b'0', b'0', b'0', 5, 50, 5, 3, 3, 'OK', b'1', b'0', NOW()),
('LH-BV30-06', 15, 1, 17, @s_plasma, '2026-11-30', 'AFTERNOON', '15:30:00', '16:30:00', 60, 'Tẩy trắng răng công nghệ đèn Plasma tại phòng khám', 'ONLINE',          'CONFIRMED',  0, b'0', b'0', b'0', 5, 50, 5, 1, 1, 'OK', b'1', b'0', NOW()),
('LH-BV30-07', 20, 1, 8,  @s_kham,   '2026-11-30', 'AFTERNOON', '16:30:00', '17:00:00', 30, 'Khám tổng quát và kiểm tra sâu răng định kỳ cho gia đình', 'ONLINE',    'PENDING',    0, b'0', b'0', b'0', 0, 30, 0, 1, 1, 'OK', b'0', b'0', NOW()),

-- CN04 (Hòa Lạc) - 5 lịch hẹn ngày bảo vệ 2026-11-30
('LH-BV30-HL1', 33, 499, 24, @s_tram,   '2026-11-30', 'MORNING',   '08:30:00', '09:15:00', 45, 'Hàn phục hồi răng hàm 46 bị vỡ miếng trám cũ', 'ONLINE',     'COMPLETED',  0, b'0', b'0', b'0', 5, 35, 5, 8, 8,  'OK', b'1', b'0', NOW()),
('LH-BV30-HL2', 35, 499, 24, @s_zircon, '2026-11-30', 'MORNING',   '09:30:00', '10:30:00', 60, 'Khám tư vấn phục hình răng toàn sứ thẩm mỹ vùng răng cửa', 'ONLINE', 'CHECKED_IN', 0, b'0', b'0', b'0', 5, 50, 5, 8, 8,  'OK', b'1', b'0', NOW()),
('LH-BV30-HL3', 36, 499, 26, @s_nho_rk, '2026-11-30', 'MORNING',   '10:00:00', '11:00:00', 60, 'Nhổ răng khôn hàm dưới mọc ngầm không đau', 'PHONE',         'CHECKED_IN', 0, b'0', b'0', b'0', 5, 50, 5, 9, 10, 'OK', b'1', b'0', NOW()),
('LH-BV30-HL4', 37, 499, 25, @s_nieng,  '2026-11-30', 'AFTERNOON', '14:00:00', '15:00:00', 60, 'Tư vấn chỉnh nha mắc cài sứ 02 hàm', 'ONLINE',               'CONFIRMED',  0, b'0', b'0', b'0', 5, 50, 5, 8, 9,  'OK', b'1', b'0', NOW()),
('LH-BV30-HL5', 38, 499, 27, @s_plasma, '2026-11-30', 'AFTERNOON', '15:30:00', '16:30:00', 60, 'Tẩy trắng răng đèn Plasma kết hợp lấy cao răng', 'ONLINE',   'PENDING',    0, b'0', b'0', b'0', 5, 50, 5, 9, 10, 'OK', b'0', b'0', NOW());

-- -----------------------------------------------------------------------------
-- 5. LƯỢT KHÁM (VISITS) + HÀNG ĐỢI KANBAN/TV (QUEUE_TICKETS) CHO 29/11 & 30/11
-- -----------------------------------------------------------------------------
-- 5A. Visits ngày 2026-11-29 (CN01 + CN04)
INSERT INTO visits (
    visit_code, profile_id, branch_id, appointment_id, visit_type, check_in_at,
    initial_symptoms, primary_doctor_id, room_id, chair_id, status, completed_at,
    notes, created_at, actual_start_time, actual_end_time, is_booked_and_on_time, is_emergency
)
SELECT 'LK-BV29-01', 15, 1, (SELECT appointment_id FROM appointments WHERE appointment_code='LH-BV29-01'),
       'APPOINTMENT', '2026-11-29 08:25:00', 'Tư vấn bọc răng sứ Zirconia răng 16', 8, 1, 1, 'COMPLETED',
       '2026-11-29 09:20:00', 'Hoàn tất mài cùi, lấy dấu gửi Labo và thanh toán đủ', '2026-11-29 08:25:00',
       '2026-11-29 08:30:00', '2026-11-29 09:20:00', b'1', b'0'
UNION ALL
SELECT 'LK-BV29-02', 21, 1, (SELECT appointment_id FROM appointments WHERE appointment_code='LH-BV29-02'),
       'APPOINTMENT', '2026-11-29 09:20:00', 'Đau sưng răng khôn hàm dưới R48', 9, 2, 2, 'IN_EXAM',
       NULL, 'Đang thăm khám và đọc phim Panorama trên ghế tiểu phẫu', '2026-11-29 09:20:00',
       '2026-11-29 09:30:00', NULL, b'1', b'0'
UNION ALL
SELECT 'LK-BV29-03', 22, 1, (SELECT appointment_id FROM appointments WHERE appointment_code='LH-BV29-03'),
       'APPOINTMENT', '2026-11-29 13:55:00', 'Sâu răng hàm 36 ê buốt khi uống lạnh', 8, 1, 1, 'WAITING_PAYMENT',
       NULL, 'Đã trám Composite thẩm mỹ R36 & kê đơn, chuyển thu ngân thanh toán', '2026-11-29 13:55:00',
       '2026-11-29 14:00:00', '2026-11-29 14:40:00', b'1', b'0'
UNION ALL
SELECT 'LK-BV29-04', 23, 1, (SELECT appointment_id FROM appointments WHERE appointment_code='LH-BV29-04'),
       'APPOINTMENT', '2026-11-29 14:55:00', 'Tư vấn niềng răng mắc cài sứ thẩm mỹ', 18, 3, 3, 'WAITING',
       NULL, 'Bệnh nhân đã check-in đúng giờ, đang chờ gọi vào Phòng Chỉnh nha', '2026-11-29 14:55:00',
       NULL, NULL, b'1', b'0'
UNION ALL
SELECT 'LK-BV29-HL1', 33, 499, (SELECT appointment_id FROM appointments WHERE appointment_code='LH-BV29-HL1'),
       'APPOINTMENT', '2026-11-29 08:55:00', 'Lấy cao răng và kiểm tra viêm nướu định kỳ', 24, 8, 8, 'WAITING_PAYMENT',
       NULL, 'Đã hoàn tất lấy cao răng siêu âm tại Cơ sở Hòa Lạc', '2026-11-29 08:55:00',
       '2026-11-29 09:00:00', '2026-11-29 09:25:00', b'1', b'0';

-- 5B. Visits NGÀY MAI BẢO VỆ (2026-11-30 - CN01 + CN04)
INSERT INTO visits (
    visit_code, profile_id, branch_id, appointment_id, visit_type, check_in_at,
    initial_symptoms, primary_doctor_id, room_id, chair_id, status, completed_at,
    notes, created_at, actual_start_time, actual_end_time, is_booked_and_on_time, is_emergency
)
SELECT 'LK-BV30-01', 16, 1, (SELECT appointment_id FROM appointments WHERE appointment_code='LH-BV30-01'),
       'APPOINTMENT', '2026-11-30 07:55:00', 'Gắn hoàn tất mão toàn sứ Zirconia răng 26', 8, 1, 1, 'COMPLETED',
       '2026-11-30 08:50:00', 'Đã gắn mão sứ sát khít, chỉnh khớp cắn hoàn hảo, bệnh nhân thanh toán đủ', '2026-11-30 07:55:00',
       '2026-11-30 08:00:00', '2026-11-30 08:50:00', b'1', b'0'
UNION ALL
SELECT 'LK-BV30-02', 21, 1, (SELECT appointment_id FROM appointments WHERE appointment_code='LH-BV30-02'),
       'APPOINTMENT', '2026-11-30 08:55:00', 'Đau nhức âm ỉ răng hàm 36 về đêm, cần điều trị nội nha', 8, 1, 1, 'IN_EXAM',
       NULL, 'Đang điều trị trên ghế 01 - đã có chẩn đoán ICD-10, phim X-quang, sơ đồ răng FDI và kế hoạch điều trị', '2026-11-30 08:55:00',
       '2026-11-30 09:00:00', NULL, b'1', b'0'
UNION ALL
SELECT 'LK-BV30-03', 22, 1, (SELECT appointment_id FROM appointments WHERE appointment_code='LH-BV30-03'),
       'EMERGENCY', '2026-11-30 09:15:00', 'Đau cấp sưng lợi trùm răng khôn R48 (Ưu tiên xử lý sớm)', 9, 2, 2, 'WAITING',
       NULL, 'Bệnh nhân đau cấp - lễ tân cấp vé ưu tiên P001 trên hàng đợi', '2026-11-30 09:15:00',
       NULL, NULL, b'1', b'1'
UNION ALL
SELECT 'LK-BV30-04', 23, 1, (SELECT appointment_id FROM appointments WHERE appointment_code='LH-BV30-04'),
       'APPOINTMENT', '2026-11-30 09:45:00', 'Lấy cao răng siêu âm và đánh bóng toàn hàm', 16, 2, 2, 'WAITING',
       NULL, 'Đã check-in, đang chờ đến lượt khám số A003', '2026-11-30 09:45:00',
       NULL, NULL, b'1', b'0'
UNION ALL
SELECT 'LK-BV30-05', 18, 1, NULL,
       'WALK_IN', '2026-11-30 08:40:00', 'Sâu răng cửa 21 & lấy cao răng tổng quát', 17, 1, 1, 'WAITING_PAYMENT',
       NULL, 'Đã hoàn tất thủ thuật & kê đơn thuốc, chờ thu ngân thu tiền mặt/VietQR', '2026-11-30 08:40:00',
       '2026-11-30 08:45:00', '2026-11-30 09:25:00', b'0', b'0'
UNION ALL
SELECT 'LK-BV30-HL1', 33, 499, (SELECT appointment_id FROM appointments WHERE appointment_code='LH-BV30-HL1'),
       'APPOINTMENT', '2026-11-30 08:25:00', 'Hàn phục hồi răng hàm 46 bị vỡ miếng trám cũ', 24, 8, 8, 'COMPLETED',
       '2026-11-30 09:10:00', 'Đã trám Composite thẩm mỹ răng 46 và thu viện phí đầy đủ', '2026-11-30 08:25:00',
       '2026-11-30 08:30:00', '2026-11-30 09:10:00', b'1', b'0'
UNION ALL
SELECT 'LK-BV30-HL2', 35, 499, (SELECT appointment_id FROM appointments WHERE appointment_code='LH-BV30-HL2'),
       'APPOINTMENT', '2026-11-30 09:20:00', 'Khám tư vấn phục hình răng toàn sứ thẩm mỹ', 24, 8, 8, 'IN_EXAM',
       NULL, 'BS.CKI Nguyễn Minh Khang đang khám và tư vấn phác đồ răng sứ Orodent', '2026-11-30 09:20:00',
       '2026-11-30 09:25:00', NULL, b'1', b'0'
UNION ALL
SELECT 'LK-BV30-HL3', 36, 499, (SELECT appointment_id FROM appointments WHERE appointment_code='LH-BV30-HL3'),
       'APPOINTMENT', '2026-11-30 09:50:00', 'Nhổ răng khôn hàm dưới mọc ngầm không đau', 26, 9, 10, 'WAITING',
       NULL, 'Bệnh nhân chờ tại sảnh tầng 1 Cơ sở Hòa Lạc', '2026-11-30 09:50:00',
       NULL, NULL, b'1', b'0';

-- Queue Tickets cho 2026-11-29 & 2026-11-30 (Kanban Board + Màn hình TV Queue)
INSERT INTO queue_tickets (
    visit_id, branch_id, queue_type, queue_date, ticket_number,
    is_priority, display_number, is_emergency, priority_score, status,
    issued_at, called_at, completed_at, priority_reason
)
SELECT (SELECT visit_id FROM visits WHERE visit_code='LK-BV29-01'), 1, 'EXAM', '2026-11-29', 1, 0, 'A001', 0, 0, 'DONE',       '2026-11-29 08:25:00', '2026-11-29 08:30:00', '2026-11-29 09:20:00', NULL
UNION ALL
SELECT (SELECT visit_id FROM visits WHERE visit_code='LK-BV29-02'), 1, 'TREATMENT', '2026-11-29', 2, 1, 'P001', 0, 50, 'IN_SERVICE', '2026-11-29 09:20:00', '2026-11-29 09:30:00', NULL, 'Đau sưng răng khôn cấp tính'
UNION ALL
SELECT (SELECT visit_id FROM visits WHERE visit_code='LK-BV29-03'), 1, 'PAYMENT', '2026-11-29', 3, 0, 'A002', 0, 0, 'DONE',       '2026-11-29 13:55:00', '2026-11-29 14:00:00', '2026-11-29 14:40:00', NULL
UNION ALL
SELECT (SELECT visit_id FROM visits WHERE visit_code='LK-BV29-04'), 1, 'EXAM', '2026-11-29', 4, 0, 'A003', 0, 0, 'WAITING',    '2026-11-29 14:55:00', NULL, NULL, NULL
UNION ALL
SELECT (SELECT visit_id FROM visits WHERE visit_code='LK-BV29-HL1'), 499, 'PAYMENT', '2026-11-29', 1, 0, 'A001', 0, 0, 'DONE',   '2026-11-29 08:55:00', '2026-11-29 09:00:00', '2026-11-29 09:25:00', NULL
-- Ngày bảo vệ 2026-11-30 (CN01)
UNION ALL
SELECT (SELECT visit_id FROM visits WHERE visit_code='LK-BV30-01'), 1, 'EXAM', '2026-11-30', 1, 0, 'A001', 0, 0, 'DONE',       '2026-11-30 07:55:00', '2026-11-30 08:00:00', '2026-11-30 08:50:00', NULL
UNION ALL
SELECT (SELECT visit_id FROM visits WHERE visit_code='LK-BV30-02'), 1, 'EXAM', '2026-11-30', 2, 0, 'A002', 0, 0, 'IN_SERVICE', '2026-11-30 08:55:00', '2026-11-30 09:00:00', NULL, NULL
UNION ALL
SELECT (SELECT visit_id FROM visits WHERE visit_code='LK-BV30-03'), 1, 'TREATMENT', '2026-11-30', 3, 1, 'P001', 1, 100, 'WAITING', '2026-11-30 09:15:00', NULL, NULL, 'Cấp cứu đau lợi trùm răng khôn R48'
UNION ALL
SELECT (SELECT visit_id FROM visits WHERE visit_code='LK-BV30-04'), 1, 'EXAM', '2026-11-30', 4, 0, 'A003', 0, 0, 'WAITING',    '2026-11-30 09:45:00', NULL, NULL, NULL
UNION ALL
SELECT (SELECT visit_id FROM visits WHERE visit_code='LK-BV30-05'), 1, 'PAYMENT', '2026-11-30', 5, 0, 'A004', 0, 0, 'DONE',    '2026-11-30 08:40:00', '2026-11-30 08:45:00', '2026-11-30 09:25:00', NULL
-- Ngày bảo vệ 2026-11-30 (CN04 Hòa Lạc)
UNION ALL
SELECT (SELECT visit_id FROM visits WHERE visit_code='LK-BV30-HL1'), 499, 'EXAM', '2026-11-30', 1, 0, 'A001', 0, 0, 'DONE',       '2026-11-30 08:25:00', '2026-11-30 08:30:00', '2026-11-30 09:10:00', NULL
UNION ALL
SELECT (SELECT visit_id FROM visits WHERE visit_code='LK-BV30-HL2'), 499, 'EXAM', '2026-11-30', 2, 0, 'A002', 0, 0, 'IN_SERVICE', '2026-11-30 09:20:00', '2026-11-30 09:25:00', NULL, NULL
UNION ALL
SELECT (SELECT visit_id FROM visits WHERE visit_code='LK-BV30-HL3'), 499, 'TREATMENT', '2026-11-30', 3, 1, 'P001', 0, 50, 'WAITING', '2026-11-30 09:50:00', NULL, NULL, 'Đã đặt hẹn tiểu phẫu trước';

-- -----------------------------------------------------------------------------
-- 6. HỒ SƠ LÂM SÀNG CHI TIẾT CHO CA ĐANG KHÁM (LK-BV30-02 & LK-BV29-02) + CA CHỜ TT
-- -----------------------------------------------------------------------------
SET @v_bv30_01 = (SELECT visit_id FROM visits WHERE visit_code='LK-BV30-01');
SET @v_bv30_02 = (SELECT visit_id FROM visits WHERE visit_code='LK-BV30-02');
SET @v_bv30_05 = (SELECT visit_id FROM visits WHERE visit_code='LK-BV30-05');
SET @v_bv29_01 = (SELECT visit_id FROM visits WHERE visit_code='LK-BV29-01');
SET @v_bv29_02 = (SELECT visit_id FROM visits WHERE visit_code='LK-BV29-02');
SET @v_bv29_03 = (SELECT visit_id FROM visits WHERE visit_code='LK-BV29-03');
SET @v_hl30_01 = (SELECT visit_id FROM visits WHERE visit_code='LK-BV30-HL1');

-- 6A. Khám lâm sàng
INSERT INTO clinical_examinations (
    visit_id, profile_id, doctor_id, chief_complaint, history_illness,
    vital_signs_json, extraoral_exam, intraoral_exam, periodontal_status, summary_assessment, exam_time
) VALUES
(@v_bv30_02, 21, 8,
 'Đau nhức răng hàm dưới trái (R36) tự phát về đêm, tăng khi ăn đồ nóng lạnh',
 'Bệnh nhân ê buốt răng 36 khoảng 3 tuần, gần đây đau giật từng cơn lan lên thái dương.',
 '{"bloodPressure":"118/76","pulse":"74","temperature":"36.6","weight":"68"}',
 'Mặt cân đối, không sưng nề vùng má, hạch dưới hàm không sờ chạm.',
 'Răng 36 có lỗ sâu lớn mặt nhai lan sát buồng tủy, gõ dọc đau nhẹ, thử lạnh đau kéo dài > 30 giây.',
 'Nướu hồng nhạt, ít cao răng vùng mặt trong răng cửa dưới.',
 'Viêm tủy không hồi phục răng 36 (K04.0). Chỉ định chụp phim X-quang quanh chóp, điều trị tủy nội nha và bọc mão sứ bảo vệ thân răng.',
 '2026-11-30 09:05:00'),
(@v_bv30_05, 18, 17,
 'Ê buốt răng cửa trên (R21) do mẻ cạnh cắn, đồng thời muốn lấy cao răng định kỳ',
 'Răng 21 mẻ góc cắn nhẹ khoảng 1 tháng, chưa đau tự phát.',
 '{"bloodPressure":"120/80","pulse":"72","temperature":"36.5","weight":"70"}',
 'Bình thường, khớp thái dương hàm vận động êm ái.',
 'Răng 21 sâu ngà nông mặt gần, cao răng độ 1-2 vùng hàm dưới.',
 'Viêm nướu nhẹ vùng răng cửa dưới.',
 'Sâu ngà răng 21 & cao răng toàn hàm. Đã hoàn tất lấy cao răng siêu âm và trám thẩm mỹ Composite 3M.',
 '2026-11-30 08:50:00'),
(@v_bv29_02, 21, 9,
 'Đau sưng vùng góc hàm dưới phải (R48), há miệng hơi hạn chế',
 'Đau tái phát 2 lần trong năm nay mỗi khi mọc răng khôn.',
 '{"bloodPressure":"120/78","pulse":"76","temperature":"36.8","weight":"68"}',
 'Hơi sưng nhẹ góc hàm phải.',
 'Răng 48 mọc lệch gần 45 độ, lợi trùm đỏ xung huyết nhẹ, không có mủ.',
 'Nướu quanh R48 viêm nhẹ, các vùng khác ổn định.',
 'Răng khôn R48 mọc kẹt lệch gần (K01.1). Chỉ định chụp Panorama khảo sát ống thần kinh và tiểu phẫu Piezotome.',
 '2026-11-29 09:35:00'),
(@v_bv29_03, 22, 8,
 'Sâu răng hàm 36 ê buốt khi uống nước lạnh',
 'Phát hiện đốm đen mặt nhai răng 36 từ 2 tháng trước.',
 '{"bloodPressure":"115/75","pulse":"70","temperature":"36.5","weight":"52"}',
 'Bình thường.',
 'Răng 36 sâu ngà mặt nhai, chưa lộ tủy, gõ không đau.',
 'Nướu khỏe mạnh.',
 'Sâu ngà răng 36 (K02.1). Đã làm sạch xoang sâu và trám Composite thẩm mỹ 3M.',
 '2026-11-29 14:05:00');

-- 6B. Chẩn đoán ICD-10
INSERT INTO examination_diagnoses (exam_id, visit_id, icd10_code, diagnosis_text, diagnosis_type, tooth_numbers, notes)
SELECT (SELECT exam_id FROM clinical_examinations WHERE visit_id=@v_bv30_02), @v_bv30_02, 'K04.0', 'Viêm tủy răng hàm lớn hàm dưới', 'MAIN', '36', 'Cần điều trị nội nha làm sạch ống tủy và phục hình mão sứ Zirconia'
UNION ALL
SELECT (SELECT exam_id FROM clinical_examinations WHERE visit_id=@v_bv30_05), @v_bv30_05, 'K02.1', 'Sâu ngà răng cửa giữa hàm trên', 'MAIN', '21', 'Trám thẩm mỹ Composite 3M màu A2'
UNION ALL
SELECT (SELECT exam_id FROM clinical_examinations WHERE visit_id=@v_bv30_05), @v_bv30_05, 'K05.1', 'Viêm nướu mạn tính do cao răng', 'SECONDARY', 'Toàn hàm', 'Lấy cao răng siêu âm và đánh bóng'
UNION ALL
SELECT (SELECT exam_id FROM clinical_examinations WHERE visit_id=@v_bv29_02), @v_bv29_02, 'K01.1', 'Răng khôn mọc kẹt / mọc ngầm', 'MAIN', '48', 'Lệch gần 45 độ, chỉ định tiểu phẫu Piezotome'
UNION ALL
SELECT (SELECT exam_id FROM clinical_examinations WHERE visit_id=@v_bv29_03), @v_bv29_03, 'K02.1', 'Sâu ngà răng hàm lớn', 'MAIN', '36', 'Trám phục hồi Composite 3M';

-- 6C. Sơ đồ răng FDI (Patient Odontogram) cho bệnh nhân Nguyễn Minh Tuấn (ca LK-BV30-02)
INSERT INTO patient_odontograms (
    affected_teeth_count, chart_date, chart_type, created_at, created_by_name, created_by_user_id,
    is_deleted, note, payload_json, plan_count, status_count, updated_at, updated_by_name, updated_by_user_id, profile_id, visit_id
) VALUES (
    2, '2026-11-30', 'ADULT', '2026-11-30 09:08:00', 'BS.CKI Hoàng Quang Huy', 7,
    b'0', 'Ghi nhận viêm tủy răng 36 và răng khôn mọc lệch R48 trên sơ đồ FDI',
    '{"version":1,"chartType":"ADULT","notation":"FDI","diseases":[{"Diseaseid":"44","Teethid":"36","Type":1,"Part":"occlusal","Treat":"Điều trị tủy & Bọc sứ Zirconia","Note":"Viêm tủy không hồi phục","Classification":1},{"Diseaseid":"105","Teethid":"48","Type":1,"Part":"face","Treat":"Tiểu phẫu nhổ răng khôn Piezotome","Note":"Mọc lệch gần 45 độ","Classification":1}],"adultDiseases":[{"Diseaseid":"44","Teethid":"36","Type":1,"Part":"occlusal","Treat":"Điều trị tủy & Bọc sứ Zirconia","Note":"Viêm tủy không hồi phục","Classification":1},{"Diseaseid":"105","Teethid":"48","Type":1,"Part":"face","Treat":"Tiểu phẫu nhổ răng khôn Piezotome","Note":"Mọc lệch gần 45 độ","Classification":1}],"childDiseases":[],"summary":{"statusCount":2,"planCount":2,"affectedTeethCount":2}}',
    2, 2, '2026-11-30 09:08:00', 'BS.CKI Hoàng Quang Huy', 7, 21, @v_bv30_02
);

-- 6D. Chỉ định Cận lâm sàng (X-Quang) cho ca LK-BV30-02
INSERT INTO paraclinical_orders (order_code, visit_id, profile_id, doctor_id, status, order_time, completed_at)
VALUES ('CLS-BV30-01', @v_bv30_02, 21, 8, 'COMPLETED', '2026-11-30 09:06:00', '2026-11-30 09:12:00');
SET @po_bv30 = LAST_INSERT_ID();
INSERT INTO paraclinical_order_items (order_id, service_id, tooth_numbers, status, performed_at, result_summary)
VALUES (@po_bv30, @s_xqchop, '36', 'COMPLETED', '2026-11-30 09:12:00', 'Phim quanh chóp R36: Lỗ sâu sát sừng tủy gần, 3 ống tủy rõ, vùng quanh chóp chưa tiêu xương.');

-- 6E. Kế hoạch điều trị chuẩn chuyên môn cho ca đang khám LK-BV30-02 (Bệnh nhân Nguyễn Minh Tuấn)
INSERT INTO treatment_plans (
    plan_code, profile_id, branch_id, doctor_id, plan_name,
    total_estimated_cost, final_estimated_cost, status, start_date, expected_end_date,
    notes, created_at, sent_to_accounting, is_installment, total_paid_amount, visit_id
) VALUES (
    'KH-BV30-01', 21, 1, 8, 'Phác đồ Nội nha điều trị tủy & Phục hình mão sứ Zirconia răng 36',
    6350000.00, 6350000.00, 'IN_PROGRESS', '2026-11-30', '2026-12-07',
    'Giai đoạn 1: Chụp phim X-quang & Điều trị tủy răng 36. Giai đoạn 2: Mài cùi, lấy dấu Labo & gắn mão toàn sứ Zirconia.',
    '2026-11-30 09:14:00', b'0', b'0', 0.00, @v_bv30_02
);
SET @tp_bv30 = LAST_INSERT_ID();

INSERT INTO treatment_plan_stages (plan_id, stage_order, stage_name, status, description, expected_end_date)
VALUES
(@tp_bv30, 1, 'Giai đoạn 1: Chẩn đoán hình ảnh & Điều trị nội nha răng 36', 'IN_PROGRESS', 'Chụp phim quanh chóp, mở tủy, tạo hình và trám bít hệ thống 3 ống tủy', '2026-11-30'),
(@tp_bv30, 2, 'Giai đoạn 2: Phục hình mão toàn sứ Zirconia bảo vệ thân răng', 'PENDING', 'Mài cùi răng 36, lấy dấu gửi Labo An Việt và gắn hoàn tất mão sứ', '2026-12-07');

SET @stg1 = (SELECT stage_id FROM treatment_plan_stages WHERE plan_id=@tp_bv30 AND stage_order=1 LIMIT 1);
SET @stg2 = (SELECT stage_id FROM treatment_plan_stages WHERE plan_id=@tp_bv30 AND stage_order=2 LIMIT 1);

INSERT INTO treatment_plan_items (stage_id, plan_id, service_id, tooth_numbers, quantity, estimated_price, status, step_name)
VALUES
(@stg1, @tp_bv30, @s_xqchop, '36', 1.00,   50000.00, 'COMPLETED',   'Chụp phim X-quang quanh chóp răng 36'),
(@stg1, @tp_bv30, @s_tuy,    '36', 1.00, 1800000.00, 'IN_PROGRESS', 'Điều trị tủy răng hàm lớn 36 (3 ống tủy)'),
(@stg2, @tp_bv30, @s_zircon, '36', 1.00, 4500000.00, 'PLANNED',     'Bọc mão toàn sứ Zirconia cao cấp răng 36');

-- 6F. Thủ thuật đã thực hiện (performed_services) cho các ca 29/11 & 30/11
INSERT INTO performed_services (
    visit_id, profile_id, branch_id, service_id, tooth_numbers, quantity,
    unit_price, discount_amount, final_price, doctor_id, completed_at, status, clinical_notes
) VALUES
-- Ca COMPLETED 30/11 (LK-BV30-01 - Phạm Quốc Bảo)
(@v_bv30_01, 16, 1, @s_zircon, '26', 1.00, 4500000.00, 0.00, 4500000.00, 8, '2026-11-30 08:45:00', 'COMPLETED', 'Gắn hoàn tất mão toàn sứ Zirconia răng 26 bằng xi-măng Resin'),
-- Ca WAITING_PAYMENT 30/11 (LK-BV30-05 - Trần Đức Minh -> chờ Thu ngân thu tiền lúc bảo vệ!)
(@v_bv30_05, 18, 1, @s_caovoi, 'Toàn hàm', 1.00, 300000.00, 0.00, 300000.00, 17, '2026-11-30 09:00:00', 'COMPLETED', 'Lấy cao răng siêu âm & đánh bóng 2 hàm'),
(@v_bv30_05, 18, 1, @s_tram,   '21',       1.00, 450000.00, 0.00, 450000.00, 17, '2026-11-30 09:20:00', 'COMPLETED', 'Trám thẩm mỹ phục hồi góc cắn răng 21 bằng Composite 3M màu A2'),
-- Ca COMPLETED 29/11 (LK-BV29-01 - Hoàng Quang Huy)
(@v_bv29_01, 15, 1, @s_zircon, '16', 1.00, 4500000.00, 0.00, 4500000.00, 8, '2026-11-29 09:15:00', 'COMPLETED', 'Phục hình mão sứ Zirconia cao cấp răng 16'),
-- Ca WAITING_PAYMENT 29/11 (LK-BV29-03 - Trần Thu Hà)
(@v_bv29_03, 22, 1, @s_tram,   '36', 1.00, 450000.00, 0.00, 450000.00, 8, '2026-11-29 14:35:00', 'COMPLETED', 'Trám phục hồi sâu ngà răng 36'),
-- Ca COMPLETED 30/11 CN04 Hòa Lạc (LK-BV30-HL1 - Nguyễn Hoàng Minh)
(@v_hl30_01, 33, 499, @s_tram, '46', 1.00, 450000.00, 0.00, 450000.00, 24, '2026-11-30 09:05:00', 'COMPLETED', 'Hàn phục hồi răng hàm 46 tại Cơ sở Hòa Lạc');

-- 6G. Đơn thuốc (prescriptions + items) cho ca LK-BV30-05 (chờ Thu ngân/Kho bán thuốc) & LK-BV30-01
INSERT INTO prescriptions (
    prescription_code, visit_id, profile_id, branch_id, doctor_id,
    diagnosis_text, advice_notes, followup_date, status, created_at, inventory_deducted
) VALUES
('DT-BV30-01', @v_bv30_05, 18, 1, 17,
 'K02.1 - Sâu ngà răng 21 & K05.1 - Viêm nướu mạn tính',
 'Chải răng nhẹ nhàng bằng bàn chải lông mềm, hạn chế đồ uống sẫm màu trong 48 giờ sau trám thẩm mỹ. Tái khám định kỳ sau 6 tháng.',
 '2027-05-30', 'PENDING', '2026-11-30 09:22:00', b'0'),
('DT-BV29-01', @v_bv29_03, 22, 1, 8,
 'K02.1 - Sâu ngà răng hàm lớn 36',
 'Tránh nhai thức ăn quá cứng bên hàm trái trong 24 giờ đầu. Súc miệng nước muối sinh lý sau bữa ăn.',
 '2026-12-14', 'PENDING', '2026-11-29 14:38:00', b'0');

SET @rx_30 = (SELECT prescription_id FROM prescriptions WHERE prescription_code='DT-BV30-01');
SET @rx_29 = (SELECT prescription_id FROM prescriptions WHERE prescription_code='DT-BV29-01');

INSERT INTO prescription_items (prescription_id, medication_id, drug_name, dosage, duration_days, quantity, bought_quantity, unit, usage_instruction, unit_price)
VALUES
(@rx_30, 8,  'Efferalgan 500mg', '1 viên khi ê buốt', 3, 6.00, 0.00, 'Viên', 'Uống sau ăn khi có cảm giác ê buốt, cách nhau tối thiểu 4-6 giờ', 5000.00),
(@rx_30, 19, 'Dung dịch Chlorhexidine 0,12%', 'Súc miệng 2 lần/ngày', 7, 1.00, 0.00, 'Chai', 'Súc miệng 15ml sau đánh răng sáng và tối trong 30 giây', 125000.00),
(@rx_29, 8,  'Efferalgan 500mg', '1 viên khi đau', 3, 4.00, 0.00, 'Viên', 'Uống sau ăn khi ê buốt nhẹ', 5000.00);

-- -----------------------------------------------------------------------------
-- 7. HÓA ĐƠN & THANH TOÁN (ĐA DẠNG TRẠNG THÁI: PAID + UNPAID CHỜ THU NGÂN)
-- -----------------------------------------------------------------------------
-- 7A. Hóa đơn PAID ngày 2026-11-29 (CN01 - Hoàng Quang Huy - 4.500.000đ)
INSERT INTO invoices (
    invoice_code, invoice_type, visit_id, profile_id, branch_id, cashier_id,
    total_service_amount, total_medicine_amount, discount_amount, promotion_discount, point_discount,
    total_vat_amount, total_amount, paid_amount, remaining_debt, payment_status, status,
    issued_at, updated_at, notes, surcharge_amount, surcharge_paid_amount, surcharge_remaining_debt, points_redeemed
) VALUES
('HD-BV29-001', 'SERVICE', @v_bv29_01, 15, 1, 2,
 4500000.00, 0.00, 0.00, 0.00, 0.00, 0.00, 4500000.00, 4500000.00, 0.00, 'PAID', 'CONFIRMED',
 '2026-11-29 09:20:00', '2026-11-29 09:22:00', 'Thanh toán phục hình răng toàn sứ Zirconia R16 qua chuyển khoản VietQR', 0.00, 0.00, 0.00, 0),
-- 7B. Hóa đơn PAID ngày 2026-11-30 (CN01 - Phạm Quốc Bảo - 4.500.000đ)
('HD-BV30-001', 'SERVICE', @v_bv30_01, 16, 1, 2,
 4500000.00, 0.00, 0.00, 0.00, 0.00, 0.00, 4500000.00, 4500000.00, 0.00, 'PAID', 'CONFIRMED',
 '2026-11-30 08:50:00', '2026-11-30 08:52:00', 'Thanh toán gắn hoàn tất mão toàn sứ Zirconia R26', 0.00, 0.00, 0.00, 0),
-- 7C. Hóa đơn UNPAID ngày 2026-11-30 (CN01 - Trần Đức Minh - 750.000đ) -> ĐỂ THU NGÂN DEMO THU TIỀN / VIETQR!
('HD-BV30-002', 'SERVICE', @v_bv30_05, 18, 1, 2,
 750000.00, 0.00, 0.00, 0.00, 0.00, 0.00, 750000.00, 0.00, 750000.00, 'UNPAID', 'CONFIRMED',
 '2026-11-30 09:26:00', '2026-11-30 09:26:00', 'Chờ bệnh nhân thanh toán dịch vụ lấy cao răng & trám thẩm mỹ R21', 0.00, 0.00, 0.00, 0),
-- 7D. Hóa đơn PAID ngày 2026-11-30 (CN04 Hòa Lạc - Nguyễn Hoàng Minh - 450.000đ)
('HD-BV30-HL1', 'SERVICE', @v_hl30_01, 33, 499, 29,
 450000.00, 0.00, 0.00, 0.00, 0.00, 0.00, 450000.00, 450000.00, 0.00, 'PAID', 'CONFIRMED',
 '2026-11-30 09:10:00', '2026-11-30 09:12:00', 'Thanh toán trám thẩm mỹ răng 46 tại Cơ sở Hòa Lạc', 0.00, 0.00, 0.00, 0);

SET @inv_29_1 = (SELECT invoice_id FROM invoices WHERE invoice_code='HD-BV29-001');
SET @inv_30_1 = (SELECT invoice_id FROM invoices WHERE invoice_code='HD-BV30-001');
SET @inv_30_2 = (SELECT invoice_id FROM invoices WHERE invoice_code='HD-BV30-002');
SET @inv_hl_1 = (SELECT invoice_id FROM invoices WHERE invoice_code='HD-BV30-HL1');

INSERT INTO invoice_items (
    item_type, invoice_id, service_id, item_name, quantity, unit, unit_price, final_amount,
    line_order, discount_amount, payable_amount, paid_amount, remaining_debt, payment_status, vat_amount, vat_rate
) VALUES
('SERVICE', @inv_29_1, @s_zircon, 'Bọc răng sứ Zirconia cao cấp', 1.00, 'Răng', 4500000.00, 4500000.00, 1, 0.00, 4500000.00, 4500000.00, 0.00, 'PAID', 0.00, 0.00),
('SERVICE', @inv_30_1, @s_zircon, 'Bọc răng sứ Zirconia cao cấp', 1.00, 'Răng', 4500000.00, 4500000.00, 1, 0.00, 4500000.00, 4500000.00, 0.00, 'PAID', 0.00, 0.00),
('SERVICE', @inv_30_2, @s_caovoi, 'Lấy cao răng & Đánh bóng siêu âm', 1.00, 'Lần', 300000.00, 300000.00, 1, 0.00, 300000.00, 0.00, 300000.00, 'UNPAID', 0.00, 0.00),
('SERVICE', @inv_30_2, @s_tram,   'Trám răng thẩm mỹ Composite 3M', 1.00, 'Răng', 450000.00, 450000.00, 2, 0.00, 450000.00, 0.00, 450000.00, 'UNPAID', 0.00, 0.00),
('SERVICE', @inv_hl_1, @s_tram,   'Trám răng thẩm mỹ Composite 3M', 1.00, 'Răng', 450000.00, 450000.00, 1, 0.00, 450000.00, 450000.00, 0.00, 'PAID', 0.00, 0.00);

INSERT INTO payments (
    payment_code, invoice_id, profile_id, branch_id, payment_type, payment_method,
    amount, transaction_ref, idempotency_key, notes, cashier_id, paid_at
) VALUES
('TT-BV29-001', @inv_29_1, 15, 1,   'PAYMENT', 'BANK_TRANSFER', 4500000.00, 'MB-QR-20261129-001', 'IDEM-BV29-001', 'Thu tiền chuyển khoản VietQR MBBank', 2,   '2026-11-29 09:22:00'),
('TT-BV30-001', @inv_30_1, 16, 1,   'PAYMENT', 'BANK_TRANSFER', 4500000.00, 'MB-QR-20261130-001', 'IDEM-BV30-001', 'Thu tiền chuyển khoản VietQR MBBank', 2,   '2026-11-30 08:52:00'),
('TT-BV30-HL1', @inv_hl_1, 33, 499, 'PAYMENT', 'CASH',           450000.00, 'CASH-HL-20261130-1', 'IDEM-BV30-HL1', 'Thu tiền mặt tại quầy Cơ sở Hòa Lạc', 29, '2026-11-30 09:12:00');

-- -----------------------------------------------------------------------------
-- 8. ĐÁNH GIÁ DỊCH VỤ (SERVICE REVIEWS), TƯ VẤN ĐẶT LỊCH & CSKH NGÀY BẢO VỆ
-- -----------------------------------------------------------------------------
INSERT INTO service_reviews (visit_id, profile_id, branch_id, rating, comment, tags, clinic_response, created_at)
VALUES
(@v_bv29_01, 15, 1, 5, 'Bác sĩ Hoàng Quang Huy tư vấn rất tận tâm, mài răng nhẹ nhàng không ê buốt, phòng khám sạch đẹp hiện đại.', 'Bác sĩ tận tâm,Không đau,Phòng khám sạch đẹp', 'Nha khoa Cường Việt chân thành cảm ơn anh Hoàng Quang Huy đã tin tưởng lựa chọn dịch vụ!', '2026-11-29 10:30:00'),
(@v_bv30_01, 16, 1, 5, 'Mão sứ Zirconia lắp rất khít và tự nhiên như răng thật, quy trình đặt lịch và thanh toán QR nhanh gọn.', 'Chất lượng cao,Thẩm mỹ tự nhiên,Nhanh gọn', 'Cảm ơn anh Phạm Quốc Bảo! Chúc anh luôn giữ nụ cười rạng rỡ và hẹn gặp lại anh kỳ kiểm tra định kỳ.', '2026-11-30 09:15:00'),
(@v_hl30_01, 33, 499, 5, 'Cơ sở Hòa Lạc mới khai trương rất khang trang, lễ tân niềm nở, bác sĩ Khang làm nhẹ tay.', 'Cơ sở mới đẹp,Nhân viên nhiệt tình', 'Nha khoa Cường Việt Cơ sở Hòa Lạc cảm ơn đánh giá quý báu của anh Minh!', '2026-11-30 09:30:00');

-- Yêu cầu tư vấn đặt lịch mới (Booking Consultation Requests) để Lễ tân demo xử lý!
INSERT INTO booking_consultation_requests (
    request_code, request_key, guest_name, guest_phone, branch_id, service_id, preferred_doctor_id,
    preferred_date, preferred_session, preferred_time, status, notes, version, created_at, updated_at
) VALUES
('TV-BV30-01', 'REQ-BV30-01', 'Nguyễn Thảo Nhi',   '0912345678', 1,   @s_nieng,  18, '2026-12-01', 'MORNING',   '09:30:00', 'NEW',       'Muốn hỏi chi tiết gói niềng răng mắc cài sứ trả góp 0% và lịch trống tuần này.', 0, '2026-11-29 18:15:00', '2026-11-29 18:15:00'),
('TV-BV30-02', 'REQ-BV30-02', 'Lê Tuấn Anh',       '0983456789', 1,   @s_zircon, 8,  '2026-12-01', 'AFTERNOON', '14:30:00', 'NEW',       'Cần tư vấn bọc 4 răng sứ thẩm mỹ Orodent hoặc Nacera và thời gian hoàn thiện.', 0, '2026-11-29 19:20:00', '2026-11-29 19:20:00'),
('TV-BV30-03', 'REQ-BV30-03', 'Phạm Minh Châu',    '0974567890', 499, @s_plasma, 24, '2026-12-02', 'AFTERNOON', '15:00:00', 'CONTACTED', 'Đã gọi tư vấn gói tẩy trắng Plasma 1.500.000đ, khách hẹn chốt giờ sáng mai.', 0, '2026-11-29 20:00:00', '2026-11-29 20:10:00');

-- Nhiệm vụ CSKH đến hạn ngày 2026-11-29 & 2026-11-30
INSERT INTO customer_care_tasks (
    task_code, profile_id, branch_id, task_type, visit_id, appointment_id,
    assigned_staff_id, due_date, status, notes
) VALUES
('CSKH-BV29-01', 24, 1, 'APPOINTMENT_REMINDER', NULL, (SELECT appointment_id FROM appointments WHERE appointment_code='LH-BV30-05'),
 11, '2026-11-29', 'PENDING', 'Gọi nhắc lịch hẹn tư vấn niềng răng mắc cài sứ lúc 14:00 ngày 30/11/2026 cho chị Phạm Thảo Vy'),
('CSKH-BV30-01', 15, 1, 'POST_TREATMENT_FOLLOWUP', @v_bv29_01, NULL,
 11, '2026-11-30', 'PENDING', 'Hỏi thăm cảm giác ăn nhai và độ êm ái sau gắn mão toàn sứ Zirconia răng 16'),
('CSKH-BV30-02', 16, 1, 'PAYMENT_REMINDER', NULL, NULL,
 11, '2026-11-30', 'PENDING', 'Nhắc thanh toán khoản công nợ còn lại 1.000.000đ hóa đơn tiểu phẫu răng khôn R48'),
('CSKH-BV30-HL1', 37, 499, 'APPOINTMENT_REMINDER', NULL, (SELECT appointment_id FROM appointments WHERE appointment_code='LH-BV30-HL4'),
 28, '2026-11-30', 'PENDING', 'Nhắc anh Đỗ Văn Hùng lịch hẹn tư vấn chỉnh nha lúc 14:00 chiều nay tại Cơ sở Hòa Lạc');

SET SQL_SAFE_UPDATES = 1;
