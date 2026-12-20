package com.cvdcms.repository;

import com.cvdcms.entity.StockMovement;
import com.cvdcms.entity.enums.StockMovementType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    boolean existsByMovementCode(String movementCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM StockMovement m WHERE m.movementId = :movementId")
    Optional<StockMovement> findByIdForUpdate(@Param("movementId") Long movementId);

    @Query("""
        SELECT m
        FROM StockMovement m
        JOIN FETCH m.branch b
        LEFT JOIN FETCH m.supplier s
        JOIN FETCH m.item it
        JOIN FETCH m.batch bt
        LEFT JOIN FETCH m.performedBy u
        WHERE m.movementCode = :movementCode
          AND (:movementType IS NULL OR m.movementType = :movementType)
        ORDER BY m.movementId ASC
        """)
    List<StockMovement> findByMovementCodeWithDetails(
            @Param("movementCode") String movementCode,
            @Param("movementType") StockMovementType movementType
    );

    @Query("""
        SELECT m
        FROM StockMovement m
        JOIN FETCH m.branch b
        LEFT JOIN FETCH m.supplier s
        JOIN FETCH m.item it
        JOIN FETCH m.batch bt
        LEFT JOIN FETCH m.performedBy u
        WHERE m.movementType = com.cvdcms.entity.enums.StockMovementType.RECEIPT
          AND b.branchId = :branchId
          AND (:supplierId IS NULL OR s.supplierId = :supplierId)
          AND (:fromDt IS NULL OR m.movementAt >= :fromDt)
          AND (:toDt IS NULL OR m.movementAt <= :toDt)
        ORDER BY m.movementAt DESC, m.movementId DESC
        """)
    List<StockMovement> findReceiptsByBranchWithDetails(
            @Param("branchId") Long branchId,
            @Param("supplierId") Long supplierId,
            @Param("fromDt") LocalDateTime fromDt,
            @Param("toDt") LocalDateTime toDt
    );

    @Query("""
        SELECT m
        FROM StockMovement m
        JOIN FETCH m.branch b
        LEFT JOIN FETCH m.supplier s
        JOIN FETCH m.item it
        JOIN FETCH m.batch bt
        LEFT JOIN FETCH m.performedBy u
        WHERE m.movementType IN :types
          AND b.branchId = :branchId
          AND (:fromDt IS NULL OR m.movementAt >= :fromDt)
          AND (:toDt IS NULL OR m.movementAt <= :toDt)
        ORDER BY m.movementAt DESC, m.movementId DESC
        """)
    List<StockMovement> findIssuesByBranchWithDetails(
            @Param("branchId") Long branchId,
            @Param("types") Collection<StockMovementType> types,
            @Param("fromDt") LocalDateTime fromDt,
            @Param("toDt") LocalDateTime toDt
    );

    @Query("""
        SELECT m
        FROM StockMovement m
        JOIN FETCH m.branch b
        JOIN FETCH m.item it
        JOIN FETCH m.batch bt
        LEFT JOIN FETCH m.performedBy u
        WHERE m.movementType = com.cvdcms.entity.enums.StockMovementType.TRANSFER_OUT
          AND (b.branchId = :branchId OR m.referenceId = :branchId)
          AND (:destinationBranchId IS NULL OR m.referenceId = :destinationBranchId)
          AND (:fromDt IS NULL OR m.movementAt >= :fromDt)
          AND (:toDt IS NULL OR m.movementAt <= :toDt)
        ORDER BY m.movementAt DESC, m.movementId DESC
        """)
    List<StockMovement> findTransfersByBranchWithDetails(
            @Param("branchId") Long branchId,
            @Param("destinationBranchId") Long destinationBranchId,
            @Param("fromDt") LocalDateTime fromDt,
            @Param("toDt") LocalDateTime toDt
    );

    @Query("""
        SELECT m
        FROM StockMovement m
        JOIN FETCH m.branch b
        JOIN FETCH m.item it
        JOIN FETCH m.batch bt
        WHERE m.referenceType = :refType
          AND m.referenceId = :refId
        ORDER BY m.movementId ASC
        """)
    List<StockMovement> findByReferenceWithDetails(
            @Param("refType") String refType,
            @Param("refId") Long refId
    );

    List<StockMovement> findByReferenceTypeAndReferenceIdOrderByMovementIdAsc(String referenceType, Long referenceId);

    @Query("""
        SELECT COALESCE(SUM(m.qtyChange * m.unitCost), 0)
        FROM StockMovement m
        WHERE m.movementType = com.cvdcms.entity.enums.StockMovementType.RECEIPT
          AND m.branch.branchId = :branchId
          AND m.supplier.supplierId = :supplierId
        """)
    BigDecimal sumReceiptAmountByBranchAndSupplier(
            @Param("branchId") Long branchId,
            @Param("supplierId") Long supplierId
    );

    @Query("""
        SELECT COUNT(DISTINCT m.movementCode)
        FROM StockMovement m
        WHERE m.movementType = com.cvdcms.entity.enums.StockMovementType.RECEIPT
          AND m.branch.branchId = :branchId
          AND m.supplier.supplierId = :supplierId
        """)
    long countReceiptsByBranchAndSupplier(
            @Param("branchId") Long branchId,
            @Param("supplierId") Long supplierId
    );

    @Query("""
        SELECT m.supplier.supplierId, COUNT(DISTINCT m.movementCode), COALESCE(SUM(m.qtyChange * m.unitCost), 0)
        FROM StockMovement m
        WHERE m.movementType = com.cvdcms.entity.enums.StockMovementType.RECEIPT
          AND m.branch.branchId = :branchId
          AND m.supplier.supplierId IN :supplierIds
        GROUP BY m.supplier.supplierId
        """)
    List<Object[]> aggregateReceiptsByBranchAndSuppliers(
            @Param("branchId") Long branchId,
            @Param("supplierIds") Collection<Long> supplierIds
    );

    @Query("""
        SELECT COALESCE(SUM(m.qtyChange * m.unitCost), 0)
        FROM StockMovement m
        WHERE m.movementType = com.cvdcms.entity.enums.StockMovementType.RECEIPT
          AND m.movementCode = :movementCode
        """)
    BigDecimal sumReceiptTotalByMovementCode(@Param("movementCode") String movementCode);

    @Query("""
        SELECT m.item.itemId, MAX(m.movementAt)
        FROM StockMovement m
        WHERE m.branch.branchId = :branchId
        GROUP BY m.item.itemId
        """)
    List<Object[]> findLatestMovementAtByBranch(@Param("branchId") Long branchId);
}
