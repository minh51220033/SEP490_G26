package com.cvdcms.service.impl;

import com.cvdcms.DTO.InventoryItemDTO;
import com.cvdcms.repository.InventoryBatchRepository;
import com.cvdcms.repository.StockMovementRepository;
import com.cvdcms.service.BranchInventoryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class BranchInventoryServiceImpl implements BranchInventoryService {

    private final InventoryBatchRepository batchRepository;
    @Autowired(required = false)
    private StockMovementRepository stockMovementRepository;

    public BranchInventoryServiceImpl(InventoryBatchRepository batchRepository) {
        this.batchRepository = batchRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<InventoryItemDTO> search(
            Long branchId,
            String keyword,
            Boolean lowStock,
            Pageable pageable) {

        if (branchId == null || branchId <= 0) {
            throw new IllegalArgumentException("Chi nhánh không hợp lệ.");
        }
        if (pageable == null) {
            throw new IllegalArgumentException("Thông tin phân trang không hợp lệ.");
        }

        String normalizedKeyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();

        Map<Long, LocalDateTime> latestMovementByItem = new HashMap<>();
        if (stockMovementRepository != null) {
            List<Object[]> movRows = stockMovementRepository.findLatestMovementAtByBranch(branchId);
            if (movRows != null) {
                for (Object[] mr : movRows) {
                    if (mr != null && mr.length >= 2 && mr[0] instanceof Number idNum && mr[1] instanceof LocalDateTime ldt) {
                        latestMovementByItem.put(idNum.longValue(), ldt);
                    }
                }
            }
        }

        List<Object[]> rows = batchRepository.aggregateStockByBranch(branchId, normalizedKeyword);
        List<InventoryItemDTO> items = new ArrayList<>();
        if (rows != null) {
            for (Object[] row : rows) {
                if (row == null || row.length < 11) continue;
                Long invId = row[0] instanceof Number n ? n.longValue() : null;
                Long bId = row[1] instanceof Number n ? n.longValue() : branchId;
                String bName = row[2] != null ? row[2].toString() : "";
                Long matId = row[3] instanceof Number n ? n.longValue() : null;
                String matCode = row[4] != null ? row[4].toString() : "";
                String matName = row[5] != null ? row[5].toString() : "";
                String cat = row[6] != null ? row[6].toString() : "";
                String unit = row[7] != null ? row[7].toString() : "";
                BigDecimal currentStock = toBigDecimal(row[8]);
                BigDecimal threshold = toBigDecimal(row[9]);
                LocalDateTime lastUpdated = row[10] instanceof LocalDateTime ldt ? ldt : null;
                LocalDateTime movAt = matId != null ? latestMovementByItem.get(matId) : null;
                if (movAt != null && (lastUpdated == null || movAt.isAfter(lastUpdated))) {
                    lastUpdated = movAt;
                }

                boolean isLow = currentStock.compareTo(threshold) <= 0;
                if (Boolean.TRUE.equals(lowStock) && !isLow) continue;
                if (Boolean.FALSE.equals(lowStock) && isLow) continue;

                items.add(new InventoryItemDTO(
                        invId != null ? invId : matId,
                        bId,
                        bName,
                        matId,
                        matCode,
                        matName,
                        cat,
                        unit,
                        currentStock,
                        threshold,
                        lastUpdated
                ));
            }
        }

        Comparator<InventoryItemDTO> comparator = resolveComparator(pageable.getSort());
        items.sort(comparator);

        int total = items.size();
        int start = (int) Math.min((long) pageable.getPageNumber() * pageable.getPageSize(), total);
        int end = Math.min(start + pageable.getPageSize(), total);
        return new PageImpl<>(items.subList(start, end), pageable, total);
    }

    private Comparator<InventoryItemDTO> resolveComparator(Sort sort) {
        if (sort == null || sort.isUnsorted()) {
            return Comparator.comparing(InventoryItemDTO::getLastUpdated, Comparator.nullsLast(Comparator.reverseOrder()));
        }
        Sort.Order first = sort.iterator().next();
        Comparator<InventoryItemDTO> cmp = switch (first.getProperty()) {
            case "inventoryId" -> Comparator.comparing(InventoryItemDTO::getInventoryId, Comparator.nullsLast(Comparator.naturalOrder()));
            case "currentStock" -> Comparator.comparing(InventoryItemDTO::getCurrentStock, Comparator.nullsLast(Comparator.naturalOrder()));
            case "materialName" -> Comparator.comparing(InventoryItemDTO::getMaterialName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
            default -> Comparator.comparing(InventoryItemDTO::getLastUpdated, Comparator.nullsLast(Comparator.naturalOrder()));
        };
        return first.isDescending() ? cmp.reversed() : cmp;
    }

    private static BigDecimal toBigDecimal(Object val) {
        if (val instanceof BigDecimal bd) return bd;
        if (val instanceof Number n) return new BigDecimal(n.toString());
        return BigDecimal.ZERO;
    }
}
