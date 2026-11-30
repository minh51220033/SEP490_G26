-- =============================================================================
-- SEED TỒN KHO TOÀN BỘ 16 LOẠI THUỐC CHO TẤT CẢ 4 CHI NHÁNH (CHUẨN FEFO - 2 LÔ/THUỐC)
-- Chạy 1 lần (Idempotent 100%): Bấm kê đơn / bán bất kỳ thuốc nào cũng trừ kho FEFO ngay lập tức!
-- =============================================================================

SET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;
SET SQL_SAFE_UPDATES = 0;

-- 1. Dọn phiếu nhập cũ của script này nếu chạy lại (tự xóa stock_receipt_items qua ON DELETE CASCADE)
DELETE FROM stock_receipts WHERE receipt_code LIKE 'PN-BV30-%';

-- 2. Nạp 2 LÔ THUỐC ACTIVE CÒN HẠN cho MỖI THUỐC tại MỖI CHI NHÁNH (CN01, CN02, CN03, CN04)
--    - Lô A (hạn 2027-03-31): Cận hạn hơn -> hệ thống FEFO sẽ tự động xuất trừ lô này TRƯỚC!
--    - Lô B (hạn 2028-06-30): Hạn xa hơn -> giữ dự phòng phía sau để chứng minh FEFO trước Hội đồng.
INSERT INTO material_batches (
    branch_id, material_id, batch_number, expiry_date,
    quantity_remaining, import_price, supplier_id, status
)
SELECT
    b.branch_id,
    m.material_id,
    CONCAT('LO26A-', m.drug_code) AS batch_number,
    '2027-03-31' AS expiry_date,
    CASE WHEN LOWER(m.unit) LIKE '%chai%' THEN 10.000 ELSE 30.000 END AS quantity_remaining,
    ROUND(GREATEST(m.sale_price, 1000.00) * 0.70, 2) AS import_price,
    2 AS supplier_id, -- NCC-SEPTODONT (Công ty Dược & Vật tư Nha khoa Septodont)
    'ACTIVE' AS status
FROM branches b
CROSS JOIN medications m
WHERE b.is_active = 1
  AND m.is_active = 1
  AND m.material_id IS NOT NULL
ON DUPLICATE KEY UPDATE
    expiry_date        = VALUES(expiry_date),
    quantity_remaining = VALUES(quantity_remaining),
    import_price       = VALUES(import_price),
    supplier_id        = VALUES(supplier_id),
    status             = 'ACTIVE';

INSERT INTO material_batches (
    branch_id, material_id, batch_number, expiry_date,
    quantity_remaining, import_price, supplier_id, status
)
SELECT
    b.branch_id,
    m.material_id,
    CONCAT('LO26B-', m.drug_code) AS batch_number,
    '2028-06-30' AS expiry_date,
    CASE WHEN LOWER(m.unit) LIKE '%chai%' THEN 20.000 ELSE 70.000 END AS quantity_remaining,
    ROUND(GREATEST(m.sale_price, 1000.00) * 0.70, 2) AS import_price,
    2 AS supplier_id,
    'ACTIVE' AS status
FROM branches b
CROSS JOIN medications m
WHERE b.is_active = 1
  AND m.is_active = 1
  AND m.material_id IS NOT NULL
ON DUPLICATE KEY UPDATE
    expiry_date        = VALUES(expiry_date),
    quantity_remaining = VALUES(quantity_remaining),
    import_price       = VALUES(import_price),
    supplier_id        = VALUES(supplier_id),
    status             = 'ACTIVE';

-- 3. Tạo Phiếu nhập kho chuẩn chứng từ cho từng chi nhánh (để màn hình Lịch sử nhập kho khớp 100%)
INSERT INTO stock_receipts (
    receipt_code, branch_id, supplier_id, supplier_invoice_no,
    receipt_date, total_amount, receiver_id, notes,
    signed_at, signed_by_name, signed_by_user_id
)
SELECT
    CONCAT('PN-BV30-B', b.branch_id) AS receipt_code,
    b.branch_id,
    2 AS supplier_id,
    CONCAT('HDNCC-20261130-', b.branch_code) AS supplier_invoice_no,
    '2026-11-30' AS receipt_date,
    0.00 AS total_amount,
    13 AS receiver_id, -- KHO-001: Lê Mạnh Hùng
    CONCAT('Nhập lô thuốc định kỳ phục vụ khám chữa bệnh - ', b.branch_name) AS notes,
    '2026-11-30 07:30:00' AS signed_at,
    'Lê Mạnh Hùng' AS signed_by_name,
    264 AS signed_by_user_id
FROM branches b
WHERE b.is_active = 1;

INSERT INTO stock_receipt_items (
    receipt_id, material_id, batch_number, expiry_date, quantity, unit_price
)
SELECT
    sr.receipt_id,
    mb.material_id,
    mb.batch_number,
    mb.expiry_date,
    mb.quantity_remaining,
    mb.import_price
FROM stock_receipts sr
JOIN material_batches mb
  ON mb.branch_id = sr.branch_id
 AND (mb.batch_number LIKE 'LO26A-%' OR mb.batch_number LIKE 'LO26B-%')
WHERE sr.receipt_code LIKE 'PN-BV30-%';

-- Cập nhật đúng tổng tiền từng phiếu nhập kho
UPDATE stock_receipts sr
JOIN (
    SELECT receipt_id, SUM(quantity * unit_price) AS calc_total
    FROM stock_receipt_items
    GROUP BY receipt_id
) t ON t.receipt_id = sr.receipt_id
SET sr.total_amount = t.calc_total
WHERE sr.receipt_code LIKE 'PN-BV30-%';

-- 4. Đồng bộ chuẩn xác branch_inventory.current_stock = TỔNG các lô ACTIVE còn hạn
INSERT INTO branch_inventory (branch_id, material_id, current_stock, last_updated)
SELECT
    mb.branch_id,
    mb.material_id,
    SUM(mb.quantity_remaining) AS current_stock,
    NOW() AS last_updated
FROM material_batches mb
JOIN medications m ON m.material_id = mb.material_id
WHERE mb.status = 'ACTIVE'
  AND mb.expiry_date >= CURDATE()
  AND mb.quantity_remaining > 0
GROUP BY mb.branch_id, mb.material_id
ON DUPLICATE KEY UPDATE
    current_stock = VALUES(current_stock),
    last_updated  = NOW();

SET SQL_SAFE_UPDATES = 1;

-- 5. Kiểm tra nhanh kết quả tồn kho tại Cơ sở Quận 1 (CN01)
SELECT
    b.branch_code,
    m.drug_code,
    m.drug_name,
    m.unit,
    bi.current_stock AS tong_ton_kho,
    COUNT(mb.batch_id) AS so_lo_active,
    MIN(mb.expiry_date) AS han_gan_nhat_FEFO
FROM branch_inventory bi
JOIN branches b    ON b.branch_id = bi.branch_id
JOIN medications m ON m.material_id = bi.material_id
JOIN material_batches mb
  ON mb.branch_id = bi.branch_id
 AND mb.material_id = bi.material_id
 AND mb.status = 'ACTIVE'
 AND mb.expiry_date >= CURDATE()
WHERE b.branch_id = 1
GROUP BY b.branch_code, m.drug_code, m.drug_name, m.unit, bi.current_stock
ORDER BY m.drug_code;
