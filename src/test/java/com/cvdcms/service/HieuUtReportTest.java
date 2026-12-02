package com.cvdcms.service;

import com.cvdcms.DTO.*;
import com.cvdcms.config.ChatStompChannelInterceptor;
import com.cvdcms.config.ChatStompPrincipal;
import com.cvdcms.config.ChatWebSocketHandshakeInterceptor;
import com.cvdcms.controller.BranchInventoryController;
import com.cvdcms.controller.ChatWebSocketController;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.entity.vo.*;
import com.cvdcms.event.CustomerCareDomainEvents.CustomerCareRealtimeBroadcastEvent;
import com.cvdcms.repository.*;
import com.cvdcms.service.*;
import com.cvdcms.service.impl.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("HieuUtReport")
class HieuUtReportTest {

    private static final ZoneId CLINIC_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private static Branch branch(Long id, String code, String name, boolean active) {
        Branch b = new Branch();
        b.setBranchId(id);
        b.setBranchCode(code);
        b.setBranchName(name);
        b.setIsActive(active);
        return b;
    }

    private static InventoryItem activeMaterial(Long id, String code, String name) {
        InventoryItem m = new InventoryItem();
        m.setItemId(id);
        m.setItemCode(code);
        m.setItemName(name);
        m.setCategoryName("Trám răng");
        m.setItemType(InventoryItemType.DENTAL_MATERIAL);
        m.setBaseUnit("Ống");
        m.setMinStockThreshold(new BigDecimal("10.00"));
        m.setIsActive(true);
        return m;
    }

    private static Supplier activeSupplier(Long id, String code, String name) {
        Supplier s = new Supplier();
        s.setSupplierId(id);
        s.setSupplierCode(code);
        s.setSupplierName(name);
        s.setTaxCode("0101234567");
        s.setPhoneNumber("0901234567");
        s.setAddress("Quận 1, TP.HCM");
        s.setIsActive(true);
        return s;
    }

    private static StaffProfile activeStaff(Long id, String code, String name, String position, User user) {
        StaffProfile sp = new StaffProfile();
        sp.setStaffId(id);
        sp.setStaffCode(code);
        sp.setFullName(name);
        sp.setPositionTitle(position);
        sp.setStatus(StaffStatus.ACTIVE);
        sp.setUser(user);
        return sp;
    }

    private static User activeUser(Long id, String username, UserType type, Branch b) {
        User u = new User();
        u.setUserId(id);
        u.setUsername(username);
        u.setUserType(type);
        u.setBranch(b);
        u.setIsActive(true);
        u.setStatus("ACTIVE");
        return u;
    }

    private static String buildValidSignatureDataUrl() throws Exception {
        BufferedImage img = new BufferedImage(100, 40, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, 100, 40);
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(3f));
        g.drawLine(10, 10, 80, 30);
        g.dispose();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(baos.toByteArray());
    }

    // =========================================================================
    // 33. ManageMaterialSupplier (10 cases)
    // =========================================================================
    @Nested
    @DisplayName("ManageMaterialSupplier")
    class ManageMaterialSupplier {
        @Mock InventoryItemRepository inventoryItemRepository;
        @Mock SupplierRepository supplierRepository;
        @Mock PrescriptionItemRepository prescriptionItemRepository;

        MaterialServiceImpl materialService;
        SupplierServiceImpl supplierService;
        MedicationServiceImpl medicationService;

        @BeforeEach
        void setUp() {
            materialService = new MaterialServiceImpl(inventoryItemRepository);
            supplierService = new SupplierServiceImpl(supplierRepository);
            medicationService = new MedicationServiceImpl(inventoryItemRepository, prescriptionItemRepository);
        }

        @Test
        @DisplayName("UTCID01 (B) - Create material normalizes code, trims text, and defaults minStockThreshold to 10.000")
        void utcid01() {
            MaterialCreateDTO dto = new MaterialCreateDTO();
            dto.setMaterialCode(" vt-new-02 ");
            dto.setMaterialName(" Găng tay ");
            dto.setCategory(" Tiêu hao ");
            dto.setUnit(" Hộp ");
            dto.setMinStockThreshold(null);

            when(inventoryItemRepository.existsByItemCodeIgnoreCase("VT-NEW-02")).thenReturn(false);
            when(inventoryItemRepository.save(any(InventoryItem.class))).thenAnswer(inv -> inv.getArgument(0));

            InventoryItem saved = materialService.create(dto);
            assertEquals("VT-NEW-02", saved.getMaterialCode());
            assertEquals("Găng tay", saved.getMaterialName());
            assertEquals(new BigDecimal("10.00"), saved.getMinStockThreshold());
            verify(inventoryItemRepository, times(1)).save(any(InventoryItem.class));
        }

        @Test
        @DisplayName("UTCID02 (A) - Create material rejects null DTO, blank code, or duplicate code VT-NEW-01")
        void utcid02() {
            assertThrows(IllegalArgumentException.class, () -> materialService.create(null));

            MaterialCreateDTO blankCode = new MaterialCreateDTO();
            blankCode.setMaterialCode("  ");
            assertThrows(IllegalArgumentException.class, () -> materialService.create(blankCode));

            MaterialCreateDTO dup = new MaterialCreateDTO();
            dup.setMaterialCode("VT-NEW-01");
            dup.setMaterialName("Gloves");
            dup.setCategory("Tiêu hao");
            dup.setUnit("Hộp");
            when(inventoryItemRepository.existsByItemCodeIgnoreCase("VT-NEW-01")).thenReturn(true);
            assertThrows(IllegalArgumentException.class, () -> materialService.create(dup));
            verify(inventoryItemRepository, never()).save(any());
        }

        @Test
        @DisplayName("UTCID03 (N) - Update medication-synced material AMOX500 allows category & threshold 25.000 change")
        void utcid03() {
            InventoryItem existing = activeMaterial(10L, "AMOX500", "Amoxicillin 500mg");
            existing.setUnit("Viên");
            existing.setItemType(InventoryItemType.MEDICATION);

            MaterialUpdateDTO upd = new MaterialUpdateDTO();
            upd.setMaterialCode("AMOX500");
            upd.setMaterialName("Amoxicillin 500mg");
            upd.setCategory("Thuốc kê đơn");
            upd.setUnit("Viên");
            upd.setMinStockThreshold(new BigDecimal("25"));

            when(inventoryItemRepository.findById(10L)).thenReturn(Optional.of(existing));
            when(inventoryItemRepository.existsByItemCodeIgnoreCaseAndItemIdNot("AMOX500", 10L)).thenReturn(false);
            when(inventoryItemRepository.save(any(InventoryItem.class))).thenAnswer(inv -> inv.getArgument(0));

            InventoryItem updated = materialService.update(10L, upd);
            assertEquals("Thuốc kê đơn", updated.getCategory());
            assertEquals(new BigDecimal("25.00"), updated.getMinStockThreshold());
            verify(inventoryItemRepository, times(1)).save(any(InventoryItem.class));
        }

        @Test
        @DisplayName("UTCID04 (A) - Update medication-synced material rejects changing materialCode to AMOX500-EDIT")
        void utcid04() {
            InventoryItem existing = activeMaterial(10L, "AMOX500", "Amoxicillin 500mg");
            existing.setUnit("Viên");
            existing.setItemType(InventoryItemType.MEDICATION);

            MaterialUpdateDTO upd = new MaterialUpdateDTO();
            upd.setMaterialCode("AMOX500-EDIT");
            upd.setMaterialName("Amoxicillin 500mg");
            upd.setCategory("Thuốc");
            upd.setUnit("Viên");

            when(inventoryItemRepository.findById(10L)).thenReturn(Optional.of(existing));
            assertThrows(IllegalArgumentException.class, () -> materialService.update(10L, upd));
            verify(inventoryItemRepository, never()).save(any());
        }

        @Test
        @DisplayName("UTCID05 (A) - Activate material blocks already active or inactive linked medication; activates inactive regular")
        void utcid05() {
            InventoryItem mat = activeMaterial(10L, "VT-10", "Gauzes");
            when(inventoryItemRepository.findById(10L)).thenReturn(Optional.of(mat));
            assertThrows(IllegalArgumentException.class, () -> materialService.activate(10L));

            mat.setIsActive(false);
            when(inventoryItemRepository.save(any(InventoryItem.class))).thenAnswer(inv -> inv.getArgument(0));
            InventoryItem activated = materialService.activate(10L);
            assertTrue(activated.getIsActive());
            verify(inventoryItemRepository, times(1)).save(mat);
        }

        @Test
        @DisplayName("UTCID06 (N) - Create supplier normalizes code, converts blank optional fields to null, and sets active")
        void utcid06() {
            SupplierCreateDTO dto = new SupplierCreateDTO();
            dto.setSupplierCode(" ncc-dentsply ");
            dto.setSupplierName("  Công ty   Dentsply  ");
            dto.setTaxCode("   ");
            dto.setPhoneNumber("");
            dto.setAddress("  Hà Nội ");

            when(supplierRepository.existsBySupplierCodeIgnoreCase("NCC-DENTSPLY")).thenReturn(false);
            when(supplierRepository.save(any(Supplier.class))).thenAnswer(inv -> inv.getArgument(0));

            Supplier saved = supplierService.create(dto);
            assertEquals("NCC-DENTSPLY", saved.getSupplierCode());
            assertNull(saved.getTaxCode());
            assertNull(saved.getPhoneNumber());
            assertTrue(saved.getIsActive());
            verify(supplierRepository, times(1)).save(any(Supplier.class));
        }

        @Test
        @DisplayName("UTCID07 (A) - Create supplier rejects null DTO, blank code/name, or duplicate code NCC-3M")
        void utcid07() {
            assertThrows(IllegalArgumentException.class, () -> supplierService.create(null));

            SupplierCreateDTO dup = new SupplierCreateDTO();
            dup.setSupplierCode("NCC-3M");
            dup.setSupplierName("3M");
            when(supplierRepository.existsBySupplierCodeIgnoreCase("NCC-3M")).thenReturn(true);
            assertThrows(IllegalArgumentException.class, () -> supplierService.create(dup));

            SupplierCreateDTO blankName = new SupplierCreateDTO();
            blankName.setSupplierCode("NCC-OK");
            blankName.setSupplierName("   ");
            when(supplierRepository.existsBySupplierCodeIgnoreCase("NCC-OK")).thenReturn(false);
            assertThrows(IllegalArgumentException.class, () -> supplierService.create(blankName));
            verify(supplierRepository, never()).save(any());
        }

        @Test
        @DisplayName("UTCID08 (A) - Toggle supplier status succeeds for valid transitions and blocks duplicate transitions")
        void utcid08() {
            Supplier s = activeSupplier(10L, "NCC-3M", "Công ty 3M");
            when(supplierRepository.findById(10L)).thenReturn(Optional.of(s));
            when(supplierRepository.save(any(Supplier.class))).thenAnswer(inv -> inv.getArgument(0));

            assertThrows(IllegalArgumentException.class, () -> supplierService.activate(10L));
            Supplier dec = supplierService.deactivate(10L);
            assertFalse(dec.getIsActive());
            assertThrows(IllegalArgumentException.class, () -> supplierService.deactivate(10L));
            Supplier act = supplierService.activate(10L);
            assertTrue(act.getIsActive());
            verify(supplierRepository, times(2)).save(s);
        }

        @Test
        @DisplayName("UTCID09 (N) - Create medication saves Medication 7L and syncs one linked InventoryItem AMOX500")
        void utcid09() {
            MedicationDTO dto = MedicationDTO.builder()
                    .drugCode(" amox500 ")
                    .drugName("Amoxicillin 500mg")
                    .activeIngredient("Amoxicillin")
                    .unit("Viên")
                    .usageInstruction("Uống sau ăn")
                    .build();

            when(inventoryItemRepository.findByItemCodeIgnoreCase("AMOX500")).thenReturn(Optional.empty());
            when(inventoryItemRepository.saveAndFlush(any(InventoryItem.class))).thenAnswer(inv -> {
                InventoryItem m = inv.getArgument(0);
                m.setItemId(7L);
                return m;
            });

            MedicationDTO res = medicationService.createMedication(dto);
            assertEquals(7L, res.getMedicationId());
            verify(inventoryItemRepository, times(1)).saveAndFlush(argThat(mat ->
                    "AMOX500".equals(mat.getItemCode()) && mat.isMedication()));
        }
    }
}