package com.cvdcms.config;

import com.cvdcms.entity.InventoryItem;
import com.cvdcms.entity.enums.InventoryItemType;
import com.cvdcms.repository.InventoryItemRepository;
import com.cvdcms.service.impl.MedicationServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Chuẩn hóa metadata cho các mặt hàng thuốc ({@code itemType = MEDICATION}) trong bảng hợp nhất {@code inventory_items}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MedicationInventorySyncInitializer implements ApplicationRunner {

    private final InventoryItemRepository inventoryItemRepository;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void run(ApplicationArguments args) {
        try {
            int synced = syncAllMedicationsToInventory();
            log.info("MedicationInventorySyncInitializer hoàn tất (chuẩn hóa {} mặt hàng thuốc).", synced);
        } catch (Exception e) {
            log.warn("Không thể chạy chuẩn hóa thuốc-kho lúc khởi động: {}", e.getMessage());
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public int syncAllMedicationsToInventory() {
        List<InventoryItem> medications = inventoryItemRepository
                .findByItemTypeOrderByItemNameAsc(InventoryItemType.MEDICATION);
        int updated = 0;
        for (InventoryItem med : medications) {
            boolean dirty = false;
            if (med.getCategoryName() == null || med.getCategoryName().isBlank()) {
                med.setCategoryName(MedicationServiceImpl.MEDICATION_MATERIAL_CATEGORY);
                dirty = true;
            }
            if (med.getBaseUnit() == null || med.getBaseUnit().isBlank()) {
                med.setBaseUnit("Viên");
                dirty = true;
            }
            if (med.getMinStockThreshold() == null) {
                med.setMinStockThreshold(new BigDecimal("10.00"));
                dirty = true;
            }
            if (dirty) {
                inventoryItemRepository.save(med);
                updated++;
            }
        }
        return updated;
    }
}
