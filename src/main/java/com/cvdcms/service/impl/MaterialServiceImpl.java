package com.cvdcms.service.impl;

import com.cvdcms.DTO.MaterialCategoryDTO;
import com.cvdcms.DTO.MaterialCreateDTO;
import com.cvdcms.DTO.MaterialUpdateDTO;
import com.cvdcms.entity.InventoryItem;
import com.cvdcms.entity.enums.InventoryItemType;
import com.cvdcms.repository.InventoryItemRepository;
import com.cvdcms.service.MaterialService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class MaterialServiceImpl implements MaterialService {

    private static final List<String> DEFAULT_CATEGORIES = List.of(
            "Trám răng",
            "Chỉnh nha",
            "Thuốc tê",
            "Tiêu hao",
            "Nội nha",
            "Phục hình",
            "Cấy ghép Implant",
            "Vật tư vô trùng"
    );

    private final List<String> managedCategories = new CopyOnWriteArrayList<>(DEFAULT_CATEGORIES);
    private final InventoryItemRepository inventoryItemRepository;

    public MaterialServiceImpl(InventoryItemRepository inventoryItemRepository) {
        this.inventoryItemRepository = inventoryItemRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<InventoryItem> search(
            String keyword,
            String category,
            Boolean active,
            Pageable pageable) {

        String normalizedKeyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        String normalizedCategory = (category == null || category.isBlank()) ? null : category.trim();

        return inventoryItemRepository.searchMaterials(
                normalizedKeyword,
                normalizedCategory,
                active,
                pageable
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<InventoryItem> listActive() {
        return inventoryItemRepository.findByIsActiveTrueOrderByItemNameAsc();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MaterialCategoryDTO> getCategories() {
        Map<String, MaterialCategoryDTO> map = new LinkedHashMap<>();

        for (Object[] row : inventoryItemRepository.countMaterialsByCategory()) {
            String catName = (String) row[0];
            long total = row[1] == null ? 0L : ((Number) row[1]).longValue();
            long active = row[2] == null ? 0L : ((Number) row[2]).longValue();
            map.put(catName.toLowerCase(Locale.ROOT), new MaterialCategoryDTO(catName, total, active));
        }

        for (String defaultCat : managedCategories) {
            map.putIfAbsent(
                    defaultCat.toLowerCase(Locale.ROOT),
                    new MaterialCategoryDTO(defaultCat, 0L, 0L)
            );
        }

        return new ArrayList<>(map.values());
    }

    @Override
    @Transactional
    public int renameCategory(String oldCategory, String newCategory) {
        String oldCat = normalizeRequired(oldCategory, "Tên nhóm vật tư hiện tại");
        String newCat = normalizeRequired(newCategory, "Tên nhóm vật tư mới");
        if (newCat.length() > 100) {
            throw new IllegalArgumentException("Tên nhóm vật tư mới không được vượt quá 100 ký tự.");
        }
        if (oldCat.equals(newCat)) {
            throw new IllegalArgumentException("Tên nhóm vật tư mới phải khác tên hiện tại.");
        }

        List<InventoryItem> all = inventoryItemRepository.findAll();
        List<InventoryItem> toSave = new ArrayList<>();
        for (InventoryItem m : all) {
            if (m.getCategoryName() != null && m.getCategoryName().trim().equalsIgnoreCase(oldCat)) {
                m.setCategoryName(newCat);
                toSave.add(m);
            }
        }
        if (!toSave.isEmpty()) {
            inventoryItemRepository.saveAllAndFlush(toSave);
        }

        boolean updatedDefault = false;
        synchronized (managedCategories) {
            int oldIdx = -1;
            int newIdx = -1;
            for (int i = 0; i < managedCategories.size(); i++) {
                String current = managedCategories.get(i);
                if (oldIdx < 0 && current.equalsIgnoreCase(oldCat)) {
                    oldIdx = i;
                }
                if (newIdx < 0 && current.equalsIgnoreCase(newCat)) {
                    newIdx = i;
                }
            }
            if (oldIdx >= 0) {
                if (newIdx >= 0 && newIdx != oldIdx) {
                    managedCategories.remove(oldIdx);
                } else {
                    managedCategories.set(oldIdx, newCat);
                }
                updatedDefault = true;
            }
        }

        if (toSave.isEmpty() && !updatedDefault) {
            throw new IllegalArgumentException("Không tìm thấy nhóm vật tư \"" + oldCat + "\" cần đổi tên.");
        }
        return toSave.size();
    }

    @Override
    @Transactional(readOnly = true)
    public InventoryItem getById(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("Mã định danh vật tư không hợp lệ.");
        }
        return inventoryItemRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy vật tư."));
    }

    @Override
    @Transactional
    public InventoryItem create(MaterialCreateDTO dto) {
        if (dto == null) {
            throw new IllegalArgumentException("Dữ liệu vật tư không được để trống.");
        }

        String code = normalizeCode(dto.getMaterialCode());
        if (inventoryItemRepository.existsByItemCodeIgnoreCase(code)) {
            throw new IllegalArgumentException("Mã vật tư đã tồn tại.");
        }

        String cat = normalizeRequired(dto.getCategory(), "Nhóm vật tư");
        InventoryItem item = new InventoryItem();
        item.setItemCode(code);
        item.setItemName(normalizeRequired(dto.getMaterialName(), "Tên vật tư"));
        item.setCategoryName(cat);
        item.setItemType("Tiêu hao".equalsIgnoreCase(cat)
                ? InventoryItemType.CONSUMABLE
                : InventoryItemType.DENTAL_MATERIAL);
        item.setBaseUnit(normalizeRequired(dto.getUnit(), "Đơn vị tính"));
        item.setMinStockThreshold(normalizeThreshold(dto.getMinStockThreshold()));
        item.setIsPrescriptionDrug(false);
        item.setIsActive(true);

        return inventoryItemRepository.save(item);
    }

    @Override
    @Transactional
    public InventoryItem update(Long id, MaterialUpdateDTO dto) {
        if (dto == null) {
            throw new IllegalArgumentException("Dữ liệu vật tư không được để trống.");
        }

        InventoryItem item = getById(id);
        String code = normalizeCode(dto.getMaterialCode());

        if (item.isMedication()) {
            String newName = normalizeRequired(dto.getMaterialName(), "Tên vật tư");
            String newUnit = normalizeRequired(dto.getUnit(), "Đơn vị tính");
            if (!code.equalsIgnoreCase(item.getItemCode())
                    || !newName.equals(item.getItemName())
                    || !newUnit.equals(item.getBaseUnit())) {
                throw new IllegalArgumentException(
                        "Mặt hàng này được đồng bộ từ danh mục thuốc. Mã, tên và đơn vị chỉ được sửa tại trang Quản lý danh mục thuốc.");
            }
        }

        if (inventoryItemRepository.existsByItemCodeIgnoreCaseAndItemIdNot(code, id)) {
            throw new IllegalArgumentException("Mã vật tư đã được sử dụng bởi vật tư khác.");
        }

        item.setItemCode(code);
        item.setItemName(normalizeRequired(dto.getMaterialName(), "Tên vật tư"));
        item.setCategoryName(normalizeRequired(dto.getCategory(), "Nhóm vật tư"));
        item.setBaseUnit(normalizeRequired(dto.getUnit(), "Đơn vị tính"));
        item.setMinStockThreshold(normalizeThreshold(dto.getMinStockThreshold()));

        return inventoryItemRepository.save(item);
    }

    @Override
    @Transactional
    public InventoryItem deactivate(Long id) {
        InventoryItem item = getById(id);
        if (Boolean.FALSE.equals(item.getIsActive())) {
            throw new IllegalArgumentException("Vật tư đã ở trạng thái ngừng sử dụng.");
        }
        item.setIsActive(false);
        return inventoryItemRepository.save(item);
    }

    @Override
    @Transactional
    public InventoryItem activate(Long id) {
        InventoryItem item = getById(id);
        if (Boolean.TRUE.equals(item.getIsActive())) {
            throw new IllegalArgumentException("Vật tư đang hoạt động.");
        }
        item.setIsActive(true);
        return inventoryItemRepository.save(item);
    }

    private String normalizeCode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Mã vật tư không được để trống.");
        }
        return code.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizeRequired(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " không được để trống.");
        }
        return value.trim().replaceAll("\\s+", " ");
    }

    private BigDecimal normalizeThreshold(BigDecimal value) {
        if (value == null) {
            return new BigDecimal("10.00");
        }
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Ngưỡng tồn tối thiểu không được âm.");
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
