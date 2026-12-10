package com.cvdcms.repository;

import com.cvdcms.entity.InventoryBatch;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface InventoryBatchRepository extends JpaRepository<InventoryBatch, Long> {

    @Query(
            value = """
                SELECT b
                FROM InventoryBatch b
                JOIN FETCH b.branch br
                JOIN FETCH b.item m
                LEFT JOIN FETCH b.supplier s
                WHERE b.branch.branchId = :branchId
                  AND (:keyword IS NULL
                       OR LOWER(m.itemCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                       OR LOWER(m.itemName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                       OR LOWER(b.batchNumber) LIKE LOWER(CONCAT('%', :keyword, '%')))
                  AND (:expiryFrom IS NULL OR b.expiryDate >= :expiryFrom)
                  AND (:expiryTo IS NULL OR b.expiryDate <= :expiryTo)
                """,
            countQuery = """
                SELECT COUNT(b)
                FROM InventoryBatch b
                JOIN b.item m
                WHERE b.branch.branchId = :branchId
                  AND (:keyword IS NULL
                       OR LOWER(m.itemCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                       OR LOWER(m.itemName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                       OR LOWER(b.batchNumber) LIKE LOWER(CONCAT('%', :keyword, '%')))
                  AND (:expiryFrom IS NULL OR b.expiryDate >= :expiryFrom)
                  AND (:expiryTo IS NULL OR b.expiryDate <= :expiryTo)
                """
    )
    Page<InventoryBatch> searchBatches(
            @Param("branchId") Long branchId,
            @Param("keyword") String keyword,
            @Param("expiryFrom") LocalDate expiryFrom,
            @Param("expiryTo") LocalDate expiryTo,
            Pageable pageable
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT b
        FROM InventoryBatch b
        WHERE b.branch.branchId = :branchId
          AND b.item.itemId = :itemId
          AND LOWER(b.batchNumber) = LOWER(:batchNumber)
        """)
    Optional<InventoryBatch> findForUpdate(
            @Param("branchId") Long branchId,
            @Param("itemId") Long itemId,
            @Param("batchNumber") String batchNumber
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT b
        FROM InventoryBatch b
        JOIN FETCH b.item m
        LEFT JOIN FETCH b.supplier s
        WHERE b.batchId = :batchId
        """)
    Optional<InventoryBatch> findByIdForUpdate(@Param("batchId") Long batchId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT b
        FROM InventoryBatch b
        JOIN FETCH b.item m
        LEFT JOIN FETCH b.supplier s
        WHERE b.branch.branchId = :branchId
          AND b.item.itemId = :itemId
          AND b.qtyOnHand > 0
          AND (b.expiryDate IS NULL OR b.expiryDate >= :today)
          AND b.status IN (com.cvdcms.entity.enums.BatchStatus.AVAILABLE, com.cvdcms.entity.enums.BatchStatus.ACTIVE)
        ORDER BY CASE WHEN b.expiryDate IS NULL THEN 1 ELSE 0 END, b.expiryDate ASC, b.batchId ASC
        """)
    List<InventoryBatch> findAvailableBatchesFefoForUpdate(
            @Param("branchId") Long branchId,
            @Param("itemId") Long itemId,
            @Param("today") LocalDate today
    );

    @Query("""
        SELECT b
        FROM InventoryBatch b
        JOIN FETCH b.item m
        WHERE b.branch.branchId = :branchId
          AND b.item.itemId IN :itemIds
          AND b.qtyOnHand > 0
          AND (b.expiryDate IS NULL OR b.expiryDate >= :today)
          AND b.status IN (com.cvdcms.entity.enums.BatchStatus.AVAILABLE, com.cvdcms.entity.enums.BatchStatus.ACTIVE)
        ORDER BY CASE WHEN b.expiryDate IS NULL THEN 1 ELSE 0 END, b.expiryDate ASC, b.batchId ASC
        """)
    List<InventoryBatch> findActiveAvailableBatchesByBranchAndItemIds(
            @Param("branchId") Long branchId,
            @Param("itemIds") Collection<Long> itemIds,
            @Param("today") LocalDate today
    );

    @Query("""
        SELECT b.item.itemId, COALESCE(SUM(b.qtyOnHand), 0)
        FROM InventoryBatch b
        WHERE b.branch.branchId = :branchId
          AND b.item.itemId IN :itemIds
          AND b.qtyOnHand > 0
          AND (b.expiryDate < :today OR b.status = com.cvdcms.entity.enums.BatchStatus.EXPIRED)
        GROUP BY b.item.itemId
        """)
    List<Object[]> sumExpiredStockByBranchAndItemIds(
            @Param("branchId") Long branchId,
            @Param("itemIds") Collection<Long> itemIds,
            @Param("today") LocalDate today
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT b
        FROM InventoryBatch b
        JOIN FETCH b.item m
        LEFT JOIN FETCH b.supplier s
        WHERE b.branch.branchId = :branchId
          AND b.item.itemId = :itemId
          AND b.qtyOnHand > 0
          AND b.expiryDate < :today
        ORDER BY b.expiryDate ASC, b.batchId ASC
        """)
    List<InventoryBatch> findExpiredBatchesForUpdate(
            @Param("branchId") Long branchId,
            @Param("itemId") Long itemId,
            @Param("today") LocalDate today
    );

    @Query("""
        SELECT b
        FROM InventoryBatch b
        JOIN FETCH b.branch br
        JOIN FETCH b.item m
        LEFT JOIN FETCH b.supplier s
        WHERE b.branch.branchId = :branchId
          AND (:itemId IS NULL OR b.item.itemId = :itemId)
          AND b.qtyOnHand > 0
        ORDER BY b.expiryDate ASC, b.batchId ASC
        """)
    List<InventoryBatch> findBatchesWithStockByBranch(
            @Param("branchId") Long branchId,
            @Param("itemId") Long itemId
    );

    @Query("""
        SELECT COALESCE(SUM(b.qtyOnHand), 0)
        FROM InventoryBatch b
        WHERE b.branch.branchId = :branchId
          AND b.item.itemId = :itemId
        """)
    BigDecimal sumOnHandByBranchAndItem(
            @Param("branchId") Long branchId,
            @Param("itemId") Long itemId
    );

    /**
     * Tổng hợp tồn kho khả dụng (loại trừ lô hết hạn, LOCKED, RECALLED) theo từng mặt hàng tại chi nhánh.
     * Trả về: [minBatchId, branchId, branchName, itemId, itemCode, itemName, categoryName, baseUnit, sumUsableQtyOnHand, minStockThreshold, maxCreatedAt]
     */
    @Query("""
        SELECT MIN(b.batchId),
               br.branchId,
               br.branchName,
               m.itemId,
               m.itemCode,
               m.itemName,
               m.categoryName,
               m.baseUnit,
               COALESCE(SUM(CASE
                   WHEN (b.expiryDate IS NULL OR b.expiryDate >= CURRENT_DATE)
                    AND b.status IN (com.cvdcms.entity.enums.BatchStatus.AVAILABLE, com.cvdcms.entity.enums.BatchStatus.ACTIVE)
                   THEN b.qtyOnHand
                   ELSE 0
               END), 0),
               m.minStockThreshold,
               MAX(b.createdAt)
        FROM InventoryBatch b
        JOIN b.branch br
        JOIN b.item m
        WHERE br.branchId = :branchId
          AND (:keyword IS NULL
               OR LOWER(m.itemCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(m.itemName) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(COALESCE(m.categoryName, '')) LIKE LOWER(CONCAT('%', :keyword, '%')))
        GROUP BY br.branchId, br.branchName, m.itemId, m.itemCode, m.itemName, m.categoryName, m.baseUnit, m.minStockThreshold
        """)
    List<Object[]> aggregateStockByBranch(
            @Param("branchId") Long branchId,
            @Param("keyword") String keyword
    );

    /**
     * Tổng hợp tồn kho đang hoạt động tại chi nhánh cho Material Picker.
     * Trả về: [itemId, sumQtyOnHand]
     */
    @Query("""
        SELECT b.item.itemId, COALESCE(SUM(b.qtyOnHand), 0)
        FROM InventoryBatch b
        JOIN b.item m
        WHERE b.branch.branchId = :branchId
          AND m.isActive = TRUE
        GROUP BY b.item.itemId
        """)
    List<Object[]> sumActiveStockByBranch(@Param("branchId") Long branchId);

    @Query("""
        SELECT COUNT(DISTINCT b.item.itemId)
        FROM InventoryBatch b
        WHERE b.branch.branchId = :branchId
        """)
    long countDistinctItemsByBranch(@Param("branchId") Long branchId);

    @Query("""
        SELECT COUNT(b)
        FROM InventoryBatch b
        WHERE b.branch.branchId = :branchId
          AND b.qtyOnHand > 0
          AND b.expiryDate < :today
        """)
    long countExpiredBatchesWithStock(
            @Param("branchId") Long branchId,
            @Param("today") LocalDate today
    );

    @Query("""
        SELECT COUNT(b)
        FROM InventoryBatch b
        WHERE b.branch.branchId = :branchId
          AND b.qtyOnHand > 0
          AND b.expiryDate >= :today
          AND b.expiryDate <= :thresholdDate
        """)
    long countExpiringSoonBatchesWithStock(
            @Param("branchId") Long branchId,
            @Param("today") LocalDate today,
            @Param("thresholdDate") LocalDate thresholdDate
    );
}
