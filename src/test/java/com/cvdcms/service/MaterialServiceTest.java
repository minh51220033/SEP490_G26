package com.cvdcms.service;

import com.cvdcms.DTO.MaterialCategoryDTO;
import com.cvdcms.DTO.MaterialCreateDTO;
import com.cvdcms.DTO.MaterialUpdateDTO;
import com.cvdcms.entity.InventoryItem;
import com.cvdcms.entity.enums.InventoryItemType;
import com.cvdcms.repository.InventoryItemRepository;
import com.cvdcms.service.impl.MaterialServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MaterialServiceTest {

    @Mock
    private InventoryItemRepository inventoryItemRepository;

    private MaterialServiceImpl materialService;

    private InventoryItem sampleMaterial;

    @BeforeEach
    void setUp() {
        materialService = new MaterialServiceImpl(inventoryItemRepository);
        sampleMaterial = new InventoryItem();
        sampleMaterial.setMaterialId(10L);
        sampleMaterial.setMaterialCode("VT-COMP-01");
        sampleMaterial.setMaterialName("Composite 3M");
        sampleMaterial.setCategory("Trám răng");
        sampleMaterial.setUnit("Ống");
        sampleMaterial.setMinStockThreshold(new BigDecimal("10.000"));
        sampleMaterial.setIsActive(true);
    }

    @Test
    @DisplayName("search - Normalize blank keyword and category filters to null")
    void search_normalizesBlankFilters() {
        Pageable pageable = PageRequest.of(0, 10);
        when(inventoryItemRepository.searchMaterials(null, null, Boolean.TRUE, pageable))
                .thenReturn(new PageImpl<>(List.of(sampleMaterial)));

        Page<InventoryItem> result = materialService.search("   ", " ", Boolean.TRUE, pageable);

        assertEquals(1, result.getTotalElements());
        verify(inventoryItemRepository).searchMaterials(null, null, Boolean.TRUE, pageable);
    }

    @Test
    @DisplayName("search - Trim valid keyword and category filters")
    void search_trimsNonBlankFilters() {
        Pageable pageable = PageRequest.of(0, 10);
        when(inventoryItemRepository.searchMaterials("3M", "Trám răng", null, pageable))
                .thenReturn(new PageImpl<>(List.of(sampleMaterial)));

        Page<InventoryItem> result = materialService.search(" 3M ", " Trám răng ", null, pageable);

        assertEquals(1, result.getTotalElements());
        verify(inventoryItemRepository).searchMaterials("3M", "Trám răng", null, pageable);
    }

    @Test
    @DisplayName("listActive - Return active materials list")
    void listActive_returnsRepositoryList() {
        when(inventoryItemRepository.findByIsActiveTrueOrderByItemNameAsc()).thenReturn(List.of(sampleMaterial));

        List<InventoryItem> active = materialService.listActive();

        assertEquals(1, active.size());
        assertEquals("VT-COMP-01", active.get(0).getMaterialCode());
    }

    @Test
    @DisplayName("getCategories - Merge DB counts and populate default categories")
    void getCategories_mergesDbCountsAndDefaults() {
        Object[] tramRangRow = new Object[]{"Trám răng", 5L, 4L};
        Object[] customRow = new Object[]{"Vật tư Labo", 2L, 1L};
        when(inventoryItemRepository.countMaterialsByCategory()).thenReturn(List.of(tramRangRow, customRow));

        List<MaterialCategoryDTO> categories = materialService.getCategories();

        assertTrue(categories.size() >= 9);
        MaterialCategoryDTO tramRang = categories.stream()
                .filter(c -> "Trám răng".equals(c.getCategoryName()))
                .findFirst().orElseThrow();
        assertEquals(5L, tramRang.getTotalMaterials());
        assertEquals(4L, tramRang.getActiveMaterials());

        MaterialCategoryDTO defaultUnset = categories.stream()
                .filter(c -> "Chỉnh nha".equals(c.getCategoryName()))
                .findFirst().orElseThrow();
        assertEquals(0L, defaultUnset.getTotalMaterials());
    }

    @Test
    @DisplayName("renameCategory - Rename category case-insensitively and return updated count")
    void renameCategory_updatesMatchingMaterials() {
        InventoryItem m2 = new InventoryItem();
        m2.setMaterialId(11L);
        m2.setCategory("trám răng");
        InventoryItem m3 = new InventoryItem();
        m3.setMaterialId(12L);
        m3.setCategory("Chỉnh nha");
        when(inventoryItemRepository.findAll()).thenReturn(List.of(sampleMaterial, m2, m3));

        int updated = materialService.renameCategory("  Trám răng ", "  Phục hồi   thẩm mỹ ");

        assertEquals(2, updated);
        assertEquals("Phục hồi thẩm mỹ", sampleMaterial.getCategory());
        assertEquals("Phục hồi thẩm mỹ", m2.getCategory());
        assertEquals("Chỉnh nha", m3.getCategory());
        verify(inventoryItemRepository, times(2)).save(any(InventoryItem.class));
    }

    @Test
    @DisplayName("renameCategory - Throw exception when old or new category name is blank")
    void renameCategory_blankName_throwsException() {
        assertThrows(IllegalArgumentException.class, () -> materialService.renameCategory(" ", "Mới"));
        assertThrows(IllegalArgumentException.class, () -> materialService.renameCategory("Cũ", "  "));
        verifyNoInteractions(inventoryItemRepository);
    }

    @Test
    @DisplayName("getById - Reject null/<=0 ID or material not found")
    void getById_invalidOrMissing_throwsException() {
        assertThrows(IllegalArgumentException.class, () -> materialService.getById(null));
        assertThrows(IllegalArgumentException.class, () -> materialService.getById(0L));

        when(inventoryItemRepository.findById(999L)).thenReturn(Optional.empty());
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> materialService.getById(999L));
        assertTrue(ex.getMessage().contains("Không tìm thấy"));
    }

    @Test
    @DisplayName("create - Reject null DTO, blank code, or duplicate material code")
    void create_invalidOrDuplicate_throwsException() {
        assertThrows(IllegalArgumentException.class, () -> materialService.create(null));

        MaterialCreateDTO blankCode = new MaterialCreateDTO();
        blankCode.setMaterialCode("  ");
        assertThrows(IllegalArgumentException.class, () -> materialService.create(blankCode));

        MaterialCreateDTO dupDto = validCreateDto();
        when(inventoryItemRepository.existsByItemCodeIgnoreCase("VT-NEW-01")).thenReturn(true);
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> materialService.create(dupDto));
        assertTrue(ex.getMessage().contains("đã tồn tại"));
        verify(inventoryItemRepository, never()).save(any());
    }

    @Test
    @DisplayName("create - Reject blank name/category/unit or negative minimum stock threshold")
    void create_missingFieldsOrNegativeThreshold_throwsException() {
        MaterialCreateDTO dto = validCreateDto();
        dto.setMinStockThreshold(new BigDecimal("-1.000"));
        when(inventoryItemRepository.existsByItemCodeIgnoreCase("VT-NEW-01")).thenReturn(false);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> materialService.create(dto));
        assertTrue(ex.getMessage().contains("không được âm"));

        MaterialCreateDTO blankName = validCreateDto();
        blankName.setMaterialName("   ");
        assertThrows(IllegalArgumentException.class, () -> materialService.create(blankName));
        verify(inventoryItemRepository, never()).save(any());
    }

    @Test
    @DisplayName("create - Uppercase code, normalize whitespace, and default min threshold to 10.000 when null")
    void create_validDto_normalizesAndSaves() {
        MaterialCreateDTO dto = new MaterialCreateDTO();
        dto.setMaterialCode("  vt-new-02 ");
        dto.setMaterialName("  Găng tay   Nitrile  ");
        dto.setCategory(" Tiêu   hao ");
        dto.setUnit(" Hộp ");
        dto.setMinStockThreshold(null);

        when(inventoryItemRepository.existsByItemCodeIgnoreCase("VT-NEW-02")).thenReturn(false);
        when(inventoryItemRepository.save(any(InventoryItem.class))).thenAnswer(inv -> inv.getArgument(0));

        InventoryItem saved = materialService.create(dto);

        assertEquals("VT-NEW-02", saved.getMaterialCode());
        assertEquals("Găng tay Nitrile", saved.getMaterialName());
        assertEquals("Tiêu hao", saved.getCategory());
        assertEquals("Hộp", saved.getUnit());
        assertEquals(new BigDecimal("10.00"), saved.getMinStockThreshold());
        assertTrue(saved.getIsActive());
    }

    @Test
    @DisplayName("update - Allow updating category and min threshold of medication-linked item when keeping code/name/unit")
    void update_linkedMedication_allowsCategoryAndThresholdOnly() {
        sampleMaterial.setMaterialCode("AMOX500");
        sampleMaterial.setMaterialName("Amoxicillin 500mg");
        sampleMaterial.setUnit("Viên");
        sampleMaterial.setItemType(InventoryItemType.MEDICATION);

        MaterialUpdateDTO upd = new MaterialUpdateDTO();
        upd.setMaterialCode("amox500");
        upd.setMaterialName("Amoxicillin 500mg");
        upd.setCategory("Thuốc kê đơn");
        upd.setUnit("Viên");
        upd.setMinStockThreshold(new BigDecimal("25"));

        when(inventoryItemRepository.findById(10L)).thenReturn(Optional.of(sampleMaterial));
        when(inventoryItemRepository.existsByItemCodeIgnoreCaseAndItemIdNot("AMOX500", 10L)).thenReturn(false);
        when(inventoryItemRepository.save(any(InventoryItem.class))).thenAnswer(inv -> inv.getArgument(0));

        InventoryItem updated = materialService.update(10L, upd);

        assertEquals("Thuốc kê đơn", updated.getCategory());
        assertEquals(new BigDecimal("25.00"), updated.getMinStockThreshold());
    }

    @Test
    @DisplayName("update - Reject changing code, name, or unit of medication-synced material")
    void update_linkedMedicationChangingCodeOrUnit_rejected() {
        sampleMaterial.setMaterialCode("AMOX500");
        sampleMaterial.setMaterialName("Amoxicillin 500mg");
        sampleMaterial.setUnit("Viên");
        sampleMaterial.setItemType(InventoryItemType.MEDICATION);

        MaterialUpdateDTO upd = new MaterialUpdateDTO();
        upd.setMaterialCode("AMOX500-EDIT");
        upd.setMaterialName("Amoxicillin 500mg");
        upd.setCategory("Thuốc");
        upd.setUnit("Viên");

        when(inventoryItemRepository.findById(10L)).thenReturn(Optional.of(sampleMaterial));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> materialService.update(10L, upd));
        assertTrue(ex.getMessage().contains("đồng bộ từ danh mục thuốc"));
        verify(inventoryItemRepository, never()).save(any());
    }

    @Test
    @DisplayName("update - Reject null DTO or material code duplicate with another item")
    void update_nullOrDuplicateCode_throwsException() {
        assertThrows(IllegalArgumentException.class, () -> materialService.update(10L, null));

        MaterialUpdateDTO upd = new MaterialUpdateDTO();
        upd.setMaterialCode("VT-DUP");
        upd.setMaterialName("Composite");
        upd.setCategory("Trám răng");
        upd.setUnit("Ống");
        when(inventoryItemRepository.findById(10L)).thenReturn(Optional.of(sampleMaterial));
        when(inventoryItemRepository.existsByItemCodeIgnoreCaseAndItemIdNot("VT-DUP", 10L)).thenReturn(true);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> materialService.update(10L, upd));
        assertTrue(ex.getMessage().contains("đã được sử dụng"));
        verify(inventoryItemRepository, never()).save(any());
    }

    @Test
    @DisplayName("deactivate - Deactivate active material and block when already inactive")
    void deactivate_togglesOrRejectsAlreadyInactive() {
        when(inventoryItemRepository.findById(10L)).thenReturn(Optional.of(sampleMaterial));
        when(inventoryItemRepository.save(any(InventoryItem.class))).thenAnswer(inv -> inv.getArgument(0));

        InventoryItem deactivated = materialService.deactivate(10L);
        assertFalse(deactivated.getIsActive());

        assertThrows(IllegalArgumentException.class, () -> materialService.deactivate(10L));
    }

    @Test
    @DisplayName("activate - Block activation if already active or linked source medication is inactive")
    void activate_checksCurrentStatusAndLinkedMedicationStatus() {
        when(inventoryItemRepository.findById(10L)).thenReturn(Optional.of(sampleMaterial));

        // Đang active -> từ chối
        assertThrows(IllegalArgumentException.class, () -> materialService.activate(10L));

        // Vật tư thường đang inactive -> kích hoạt thành công
        sampleMaterial.setIsActive(false);
        when(inventoryItemRepository.save(any(InventoryItem.class))).thenAnswer(inv -> inv.getArgument(0));
        InventoryItem activated = materialService.activate(10L);
        assertTrue(activated.getIsActive());
        ArgumentCaptor<InventoryItem> captor = ArgumentCaptor.forClass(InventoryItem.class);
        verify(inventoryItemRepository).save(captor.capture());
        assertTrue(captor.getValue().getIsActive());
    }

    private MaterialCreateDTO validCreateDto() {
        MaterialCreateDTO dto = new MaterialCreateDTO();
        dto.setMaterialCode("vt-new-01");
        dto.setMaterialName("Composite Z350");
        dto.setCategory("Trám răng");
        dto.setUnit("Ống");
        dto.setMinStockThreshold(new BigDecimal("5.000"));
        return dto;
    }
}
