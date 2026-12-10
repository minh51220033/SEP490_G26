package com.cvdcms.controller;

import com.cvdcms.DTO.InventoryItemDTO;
import com.cvdcms.DTO.SupplierDebtSummaryDTO;
import com.cvdcms.entity.InventoryBatch;
import com.cvdcms.entity.InventoryItem;
import com.cvdcms.entity.User;
import com.cvdcms.repository.InventoryBatchRepository;
import com.cvdcms.repository.InventoryItemRepository;
import com.cvdcms.service.BranchAccessService;
import com.cvdcms.service.BranchInventoryService;
import com.cvdcms.service.SupplierPaymentService;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

@RestController
@RequestMapping("/api/inventory")
public class BranchInventoryController {

    private final BranchInventoryService inventoryService;
    private final BranchAccessService branchAccessService;
    private final InventoryBatchRepository batchRepository;
    private final SupplierPaymentService supplierPaymentService;

    @Autowired(required = false)
    private InventoryItemRepository inventoryItemRepository;

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "inventoryId",
            "currentStock",
            "lastUpdated"
    );

    public BranchInventoryController(
            BranchInventoryService inventoryService,
            BranchAccessService branchAccessService,
            InventoryBatchRepository batchRepository,
            SupplierPaymentService supplierPaymentService) {
        this.inventoryService = inventoryService;
        this.branchAccessService = branchAccessService;
        this.batchRepository = batchRepository;
        this.supplierPaymentService = supplierPaymentService;
    }

    @GetMapping
    public Page<InventoryItemDTO> getInventory(
            @RequestParam Long branchId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean lowStock,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "lastUpdated") String sortBy,
            @RequestParam(defaultValue = "desc") String direction,
            HttpSession session) {

        Object loggedIn = session.getAttribute("loggedInUser");
        if (!(loggedIn instanceof User user) || user.getUserId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Phiên đăng nhập không hợp lệ. Vui lòng đăng nhập lại.");
        }
        if (!branchAccessService.canAccessBranch(user.getUserId(), branchId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền truy cập cơ sở này.");
        }
        if (page < 0) {
            throw new IllegalArgumentException("Số trang không được nhỏ hơn 0.");
        }
        if (size < 1 || size > 100) {
            throw new IllegalArgumentException("Kích thước trang phải từ 1 đến 100.");
        }
        String normalizedSortBy = sortBy == null ? "" : sortBy.trim();
        if (!ALLOWED_SORT_FIELDS.contains(normalizedSortBy)) {
            throw new IllegalArgumentException("Trường sắp xếp không hợp lệ.");
        }
        Sort.Direction sortDirection;
        try {
            sortDirection = Sort.Direction.fromString(direction == null ? "desc" : direction.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Chiều sắp xếp chỉ chấp nhận asc hoặc desc.");
        }

        Pageable pageable = PageRequest.of(page, size, Sort.by(sortDirection, normalizedSortBy));
        return inventoryService.search(branchId, keyword, lowStock, pageable);
    }

    @GetMapping("/picker-materials")
    public Map<String, Object> getPickerMaterials(
            @RequestParam Long branchId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "ALL") String stockFilter,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpSession session) {

        Object loggedIn = session != null ? session.getAttribute("loggedInUser") : null;
        if (!(loggedIn instanceof User user) || user.getUserId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Phiên đăng nhập không hợp lệ. Vui lòng đăng nhập lại.");
        }
        if (branchId == null || branchId <= 0) {
            throw new IllegalArgumentException("Chi nhánh không hợp lệ.");
        }
        if (!branchAccessService.canAccessBranch(user.getUserId(), branchId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền truy cập cơ sở này.");
        }

        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        String kw = keyword != null && !keyword.isBlank() ? keyword.trim().toLowerCase(Locale.ROOT) : null;
        String cat = category != null && !category.isBlank() && !"ALL".equalsIgnoreCase(category.trim())
                ? category.trim()
                : null;
        String filterMode = stockFilter != null ? stockFilter.trim().toUpperCase(Locale.ROOT) : "ALL";

        List<InventoryItem> activeMaterials = inventoryItemRepository != null
                ? inventoryItemRepository.findByIsActiveTrueOrderByItemNameAsc()
                : List.of();

        Map<Long, BigDecimal> stockByMatId = new HashMap<>();
        List<Object[]> stockRows = batchRepository.sumActiveStockByBranch(branchId);
        if (stockRows != null) {
            for (Object[] row : stockRows) {
                if (row != null && row.length >= 2 && row[0] instanceof Number idNum) {
                    BigDecimal qty = row[1] instanceof BigDecimal bd ? bd : BigDecimal.ZERO;
                    stockByMatId.put(idNum.longValue(), qty);
                }
            }
        }

        LocalDate today = LocalDate.now();
        List<InventoryBatch> batches = batchRepository.findBatchesWithStockByBranch(branchId, null);
        Map<Long, BigDecimal> availableStockByMatId = new HashMap<>();
        Map<Long, BigDecimal> expiredStockByMatId = new HashMap<>();
        Map<Long, LocalDate> nearestExpiryByMatId = new HashMap<>();
        Map<Long, Integer> activeBatchCountByMatId = new HashMap<>();
        Map<Long, Integer> expiredBatchCountByMatId = new HashMap<>();

        if (batches != null) {
            for (InventoryBatch b : batches) {
                if (b.getItem() == null || b.getItem().getItemId() == null) {
                    continue;
                }
                Long mid = b.getItem().getItemId();
                BigDecimal rem = b.getQtyOnHand() != null ? b.getQtyOnHand() : BigDecimal.ZERO;
                if (rem.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                if ((b.getExpiryDate() != null && b.getExpiryDate().isBefore(today))
                        || b.getStatus() == com.cvdcms.entity.enums.BatchStatus.EXPIRED) {
                    expiredStockByMatId.merge(mid, rem, BigDecimal::add);
                    expiredBatchCountByMatId.merge(mid, 1, Integer::sum);
                } else if (b.getStatus() == com.cvdcms.entity.enums.BatchStatus.LOCKED
                        || b.getStatus() == com.cvdcms.entity.enums.BatchStatus.RECALLED) {
                    // Lô bị khóa / thu hồi không tính vào tồn khả dụng để xuất
                    continue;
                } else {
                    availableStockByMatId.merge(mid, rem, BigDecimal::add);
                    activeBatchCountByMatId.merge(mid, 1, Integer::sum);
                    if (b.getExpiryDate() != null) {
                        LocalDate prev = nearestExpiryByMatId.get(mid);
                        if (prev == null || b.getExpiryDate().isBefore(prev)) {
                            nearestExpiryByMatId.put(mid, b.getExpiryDate());
                        }
                    }
                }
            }
        }

        Set<String> distinctCategories = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        List<Map<String, Object>> filtered = new ArrayList<>();

        for (InventoryItem m : activeMaterials) {
            if (m.getCategoryName() != null && !m.getCategoryName().isBlank()) {
                distinctCategories.add(m.getCategoryName().trim());
            }
            if (cat != null && (m.getCategoryName() == null || !m.getCategoryName().trim().equalsIgnoreCase(cat))) {
                continue;
            }
            if (kw != null) {
                String mCode = m.getItemCode() != null ? m.getItemCode().toLowerCase(Locale.ROOT) : "";
                String mName = m.getItemName() != null ? m.getItemName().toLowerCase(Locale.ROOT) : "";
                String mCat = m.getCategoryName() != null ? m.getCategoryName().toLowerCase(Locale.ROOT) : "";
                String mUnit = m.getBaseUnit() != null ? m.getBaseUnit().toLowerCase(Locale.ROOT) : "";
                if (!mCode.contains(kw) && !mName.contains(kw) && !mCat.contains(kw) && !mUnit.contains(kw)) {
                    continue;
                }
            }

            Long mid = m.getItemId();
            BigDecimal currentStock = stockByMatId.getOrDefault(mid, BigDecimal.ZERO);
            BigDecimal availableStock = availableStockByMatId.getOrDefault(mid, BigDecimal.ZERO);
            BigDecimal expiredStock = expiredStockByMatId.getOrDefault(mid, BigDecimal.ZERO);
            BigDecimal minThreshold = m.getMinStockThreshold() != null ? m.getMinStockThreshold() : BigDecimal.ZERO;

            if ("IN_STOCK".equals(filterMode) && currentStock.compareTo(BigDecimal.ZERO) <= 0) continue;
            if ("AVAILABLE_STOCK".equals(filterMode) && availableStock.compareTo(BigDecimal.ZERO) <= 0) continue;
            if ("LOW_STOCK".equals(filterMode) && currentStock.compareTo(minThreshold) > 0) continue;
            if ("EXPIRED_ONLY".equals(filterMode) && expiredStock.compareTo(BigDecimal.ZERO) <= 0) continue;

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("materialId", mid);
            item.put("materialCode", m.getItemCode());
            item.put("materialName", m.getItemName());
            item.put("category", m.getCategoryName());
            item.put("unit", m.getBaseUnit());
            item.put("minStockThreshold", minThreshold);
            item.put("currentStock", currentStock);
            item.put("availableStock", availableStock);
            item.put("expiredStock", expiredStock);
            item.put("nearestExpiryDate", nearestExpiryByMatId.get(mid));
            item.put("activeBatchCount", activeBatchCountByMatId.getOrDefault(mid, 0));
            item.put("expiredBatchCount", expiredBatchCountByMatId.getOrDefault(mid, 0));
            filtered.add(item);
        }

        int totalElements = filtered.size();
        int totalPages = Math.max(1, (int) Math.ceil((double) totalElements / safeSize));
        int fromIndex = Math.min(safePage * safeSize, totalElements);
        int toIndex = Math.min(fromIndex + safeSize, totalElements);
        List<Map<String, Object>> pageContent = filtered.subList(fromIndex, toIndex);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("content", pageContent);
        response.put("page", safePage);
        response.put("size", safeSize);
        response.put("totalElements", totalElements);
        response.put("totalPages", totalPages);
        response.put("hasMore", toIndex < totalElements);
        response.put("categories", new ArrayList<>(distinctCategories));
        return response;
    }

    @GetMapping("/summary")
    public Map<String, Object> getInventorySummary(
            @RequestParam Long branchId,
            HttpSession session) {

        Object loggedIn = session != null ? session.getAttribute("loggedInUser") : null;
        if (!(loggedIn instanceof User user) || user.getUserId() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Phiên đăng nhập không hợp lệ. Vui lòng đăng nhập lại.");
        }
        if (branchId == null || branchId <= 0) {
            throw new IllegalArgumentException("Chi nhánh không hợp lệ.");
        }
        if (!branchAccessService.canAccessBranch(user.getUserId(), branchId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền truy cập cơ sở này.");
        }

        LocalDate today = LocalDate.now();
        LocalDate thresholdDate = today.plusDays(30);

        List<Object[]> aggregated = batchRepository.aggregateStockByBranch(branchId, null);
        long totalItems = 0L;
        long lowStockItems = 0L;
        long outOfStockItems = 0L;
        if (aggregated != null) {
            totalItems = aggregated.size();
            for (Object[] row : aggregated) {
                if (row == null || row.length < 10) continue;
                BigDecimal stock = row[8] instanceof BigDecimal bd ? bd : BigDecimal.ZERO;
                BigDecimal minTh = row[9] instanceof BigDecimal bd ? bd : BigDecimal.ZERO;
                if (stock.compareTo(minTh) <= 0) {
                    lowStockItems++;
                }
                if (stock.compareTo(BigDecimal.ZERO) <= 0) {
                    outOfStockItems++;
                }
            }
        }

        long expiredBatches = batchRepository.countExpiredBatchesWithStock(branchId, today);
        long expiringSoonBatches = batchRepository.countExpiringSoonBatchesWithStock(branchId, today, thresholdDate);
        long expiringOrExpiredBatches = expiredBatches + expiringSoonBatches;

        List<SupplierDebtSummaryDTO> debts = supplierPaymentService.getDebtSummaries(branchId, null, user.getUserId());
        BigDecimal totalSupplierDebt = BigDecimal.ZERO;
        long suppliersWithDebtCount = 0L;
        for (SupplierDebtSummaryDTO d : debts) {
            BigDecimal rem = d.getRemainingDebt() != null ? d.getRemainingDebt() : BigDecimal.ZERO;
            if (rem.compareTo(BigDecimal.ZERO) > 0) {
                totalSupplierDebt = totalSupplierDebt.add(rem);
                suppliersWithDebtCount++;
            }
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("branchId", branchId);
        summary.put("totalItems", totalItems);
        summary.put("lowStockItems", lowStockItems);
        summary.put("outOfStockItems", outOfStockItems);
        summary.put("expiringOrExpiredBatches", expiringOrExpiredBatches);
        summary.put("expiredBatches", expiredBatches);
        summary.put("expiringSoonBatches", expiringSoonBatches);
        summary.put("totalSupplierDebt", totalSupplierDebt);
        summary.put("suppliersWithDebtCount", suppliersWithDebtCount);
        return summary;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleResponseStatus(ResponseStatusException ex) {
        String msg = ex.getReason() != null ? ex.getReason() : "Yêu cầu không hợp lệ.";
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of("message", msg));
    }
}
