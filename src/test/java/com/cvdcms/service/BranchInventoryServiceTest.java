package com.cvdcms.service;

import com.cvdcms.DTO.InventoryItemDTO;
import com.cvdcms.repository.InventoryBatchRepository;
import com.cvdcms.service.impl.BranchInventoryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BranchInventoryServiceTest {

    @Mock
    private InventoryBatchRepository inventoryRepository;

    private BranchInventoryServiceImpl inventoryService;

    @BeforeEach
    void setUp() {
        inventoryService = new BranchInventoryServiceImpl(inventoryRepository);
    }

    @Test
    @DisplayName("search - Reject when branchId is null or <= 0")
    void search_invalidBranchId_throwsException() {
        Pageable pageable = PageRequest.of(0, 10);

        IllegalArgumentException exNull = assertThrows(IllegalArgumentException.class,
                () -> inventoryService.search(null, "comp", false, pageable));
        assertTrue(exNull.getMessage().contains("Chi nhánh"));

        assertThrows(IllegalArgumentException.class,
                () -> inventoryService.search(0L, "comp", false, pageable));
        verifyNoInteractions(inventoryRepository);
    }

    @Test
    @DisplayName("search - Reject when pageable is null")
    void search_nullPageable_throwsException() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> inventoryService.search(1L, "comp", false, null));
        assertTrue(ex.getMessage().contains("phân trang"));
        verifyNoInteractions(inventoryRepository);
    }

    @Test
    @DisplayName("search - Normalize blank/whitespace keyword to null before querying")
    void search_blankKeyword_normalizedToNull() {
        Pageable pageable = PageRequest.of(0, 10);
        when(inventoryRepository.aggregateStockByBranch(1L, null))
                .thenReturn(Collections.emptyList());

        Page<InventoryItemDTO> result = inventoryService.search(1L, "   ", Boolean.TRUE, pageable);

        assertNotNull(result);
        assertEquals(0, result.getTotalElements());
        verify(inventoryRepository).aggregateStockByBranch(1L, null);
    }

    @Test
    @DisplayName("search - Trim keyword and map full aggregated stock fields to InventoryItemDTO")
    void search_validParams_mapsEntityToDto() {
        Pageable pageable = PageRequest.of(0, 10);
        LocalDateTime updatedAt = LocalDateTime.of(2026, 11, 10, 14, 30);
        Object[] row = new Object[]{
                55L, 1L, "Cơ sở Quận 1",
                100L, "VT-01", "Composite 3M", "Trám răng", "Ống",
                new BigDecimal("18.500"), new BigDecimal("5.000"), updatedAt
        };

        when(inventoryRepository.aggregateStockByBranch(1L, "composite"))
                .thenReturn(List.<Object[]>of(row));

        Page<InventoryItemDTO> page = inventoryService.search(1L, "  composite  ", null, pageable);

        assertEquals(1, page.getTotalElements());
        InventoryItemDTO dto = page.getContent().get(0);
        assertEquals(55L, dto.getInventoryId());
        assertEquals(1L, dto.getBranchId());
        assertEquals("Cơ sở Quận 1", dto.getBranchName());
        assertEquals(100L, dto.getMaterialId());
        assertEquals("VT-01", dto.getMaterialCode());
        assertEquals("Composite 3M", dto.getMaterialName());
        assertEquals("Trám răng", dto.getCategory());
        assertEquals("Ống", dto.getUnit());
        assertEquals(new BigDecimal("18.500"), dto.getCurrentStock());
        assertEquals(new BigDecimal("5.000"), dto.getMinStockThreshold());
        assertEquals(updatedAt, dto.getLastUpdated());
    }
}
