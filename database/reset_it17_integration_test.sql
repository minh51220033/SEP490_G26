-- ============================================================================
-- CV-DCMS (cv_dcms_v2_compact) - RESET / CLEANUP INTEGRATION TEST DATA (IT17)
-- Xoa toan bo du lieu seed IT17 va du lieu phat sinh trong qua trinh chay test.
-- Khong anh huong toi du lieu nghiep vu/demo goc cua he thong.
-- ============================================================================

USE `cv_dcms_v2_compact`;
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;
SET SQL_SAFE_UPDATES = 0;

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

SET SQL_SAFE_UPDATES = 1;
SET FOREIGN_KEY_CHECKS = 1;
