package com.cvdcms.service.impl;

import com.cvdcms.DTO.MedicationDTO;
import com.cvdcms.entity.InventoryItem;
import com.cvdcms.entity.enums.InventoryItemType;
import com.cvdcms.repository.InventoryItemRepository;
import com.cvdcms.repository.PrescriptionItemRepository;
import com.cvdcms.service.MedicationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class MedicationServiceImpl implements MedicationService {

    public static final String MEDICATION_MATERIAL_CATEGORY = "Thuốc";

    private static final BigDecimal DEFAULT_MIN_STOCK = new BigDecimal("10.00");

    private final InventoryItemRepository inventoryItemRepository;
    private final PrescriptionItemRepository prescriptionItemRepository;

    @Override
    @Transactional(readOnly = true)
    public List<MedicationDTO> getAllMedications() {
        return inventoryItemRepository.findByItemTypeOrderByItemNameAsc(InventoryItemType.MEDICATION).stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public MedicationDTO getMedicationById(Long id) {
        return toDTO(findOrThrow(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MedicationDTO createMedication(MedicationDTO dto) {
        if (dto == null) {
            throw new IllegalArgumentException("Dữ liệu thuốc không được để trống.");
        }
        if (dto.getDrugCode() == null || dto.getDrugCode().isBlank()) {
            throw new IllegalArgumentException("Mã thuốc không được để trống.");
        }
        if (dto.getDrugName() == null || dto.getDrugName().isBlank()) {
            throw new IllegalArgumentException("Tên thuốc không được để trống.");
        }
        String code = normalizeCode(dto.getDrugCode());
        inventoryItemRepository.findByItemCodeIgnoreCase(code).ifPresent(existing -> {
            if (existing.isMedication()) {
                throw new IllegalArgumentException("Mã thuốc '" + code + "' đã tồn tại.");
            }
            throw new IllegalArgumentException(materialConflictMessage(code, existing));
        });

        InventoryItem entity = new InventoryItem();
        entity.setItemType(InventoryItemType.MEDICATION);
        entity.setCategoryName(MEDICATION_MATERIAL_CATEGORY);
        entity.setMinStockThreshold(DEFAULT_MIN_STOCK);
        entity.setIsPrescriptionDrug(true);
        entity.setIsActive(true);
        mapFromDTO(dto, entity);

        InventoryItem saved = inventoryItemRepository.saveAndFlush(entity);
        log.info("Đã tạo thuốc mới {} - {} (item_id={})", saved.getItemCode(), saved.getItemName(), saved.getItemId());
        return toDTO(saved);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MedicationDTO updateMedication(Long id, MedicationDTO dto) {
        InventoryItem entity = findOrThrow(id);

        if (dto == null || dto.getDrugName() == null || dto.getDrugName().isBlank()) {
            throw new IllegalArgumentException("Tên thuốc không được để trống.");
        }
        if (dto.getDrugCode() == null || dto.getDrugCode().isBlank()) {
            throw new IllegalArgumentException("Mã thuốc không được để trống.");
        }
        String code = normalizeCode(dto.getDrugCode());
        inventoryItemRepository.findByItemCodeIgnoreCase(code)
                .filter(other -> !other.getItemId().equals(id))
                .ifPresent(other -> {
                    if (other.isMedication()) {
                        throw new IllegalArgumentException("Mã thuốc '" + code + "' đã tồn tại.");
                    }
                    throw new IllegalArgumentException(materialConflictMessage(code, other));
                });

        mapFromDTO(dto, entity);
        InventoryItem saved = inventoryItemRepository.save(entity);
        log.info("Đã cập nhật thuốc ID={}: {} - {}", id, saved.getItemCode(), saved.getItemName());
        return toDTO(saved);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void toggleMedicationStatus(Long id) {
        InventoryItem entity = findOrThrow(id);
        entity.setIsActive(!Boolean.TRUE.equals(entity.getIsActive()));
        inventoryItemRepository.save(entity);
        log.info("Đã đổi trạng thái thuốc ID={} → isActive={}", id, entity.getIsActive());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteMedication(Long id) {
        InventoryItem entity = findOrThrow(id);
        long usedCount = prescriptionItemRepository.countByMedication_ItemId(id);
        if (usedCount > 0) {
            throw new IllegalArgumentException(
                    "Không thể xóa: thuốc '" + entity.getItemName() + "' đang được dùng trong " + usedCount + " đơn thuốc. Hãy chuyển sang Ngừng sử dụng thay thế.");
        }

        long stockRefs = inventoryItemRepository.countBatches(id) + inventoryItemRepository.countMovements(id);
        if (stockRefs > 0) {
            throw new IllegalArgumentException(
                    "Không thể xóa: thuốc '" + entity.getItemName() + "' đã phát sinh giao dịch trong kho vật tư. Hãy chuyển sang Ngừng sử dụng thay thế.");
        }

        inventoryItemRepository.deleteById(id);
        log.info("Đã xóa thuốc ID={}", id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MedicationDTO> searchMedications(String keyword) {
        String kw = keyword == null ? "" : keyword.trim();
        return inventoryItemRepository.searchMedicationsByKeyword(kw).stream()
                .map(this::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MedicationDTO> searchMedicationsPage(String keyword, Boolean active, Pageable pageable) {
        String kw = keyword == null ? "" : keyword.trim();
        Pageable safePageable = remapMedicationPageable(pageable);
        return inventoryItemRepository.searchMedicationsPage(kw, active, safePageable)
                .map(this::toDTO);
    }

    private Pageable remapMedicationPageable(Pageable pageable) {
        if (pageable == null) {
            return PageRequest.of(0, 15, Sort.by(Sort.Direction.ASC, "itemName"));
        }
        Sort remapped = Sort.by(pageable.getSort().stream()
                .map(order -> {
                    String prop = switch (order.getProperty()) {
                        case "drugCode" -> "itemCode";
                        case "drugName" -> "itemName";
                        case "salePrice" -> "sellingPrice";
                        case "unit" -> "baseUnit";
                        case "medicationId" -> "itemId";
                        default -> order.getProperty();
                    };
                    return new Sort.Order(order.getDirection(), prop);
                })
                .collect(Collectors.toList()));
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                remapped.isSorted() ? remapped : Sort.by(Sort.Direction.ASC, "itemName"));
    }

    private InventoryItem findOrThrow(Long id) {
        InventoryItem item = inventoryItemRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thuốc ID: " + id));
        if (!item.isMedication()) {
            throw new IllegalArgumentException("Không tìm thấy thuốc ID: " + id);
        }
        return item;
    }

    private String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }

    private String materialConflictMessage(String code, InventoryItem existing) {
        return "Mã thuốc '" + code + "' đang trùng với mã của mặt hàng kho '"
                + existing.getItemName() + "' (nhóm: " + existing.getCategoryName()
                + "). Hệ thống không tự động liên kết. Vui lòng dùng mã thuốc khác hoặc đối soát với Quản lý kho.";
    }

    private void mapFromDTO(MedicationDTO dto, InventoryItem entity) {
        entity.setItemCode(dto.getDrugCode() == null ? "" : normalizeCode(dto.getDrugCode()));
        entity.setItemName(dto.getDrugName().trim());
        entity.setActiveIngredient(dto.getActiveIngredient() != null ? dto.getActiveIngredient().trim() : null);
        entity.setBaseUnit(dto.getUnit() != null && !dto.getUnit().isBlank() ? dto.getUnit().trim() : "Viên");
        entity.setUsageInstruction(dto.getUsageInstruction() != null ? dto.getUsageInstruction().trim() : null);
        if (dto.getSalePrice() != null) {
            if (dto.getSalePrice().compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Giá bán thuốc không được âm.");
            }
            entity.setSellingPrice(dto.getSalePrice());
        } else if (entity.getSellingPrice() == null) {
            entity.setSellingPrice(BigDecimal.ZERO);
        }
    }

    private MedicationDTO toDTO(InventoryItem e) {
        return MedicationDTO.builder()
                .medicationId(e.getItemId())
                .drugCode(e.getItemCode())
                .drugName(e.getItemName())
                .activeIngredient(e.getActiveIngredient())
                .unit(e.getBaseUnit())
                .usageInstruction(e.getUsageInstruction())
                .isActive(e.getIsActive())
                .salePrice(e.getSellingPrice())
                .materialId(e.getItemId())
                .build();
    }
}
