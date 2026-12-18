package com.cvdcms.repository;

import com.cvdcms.entity.FinancialTransaction;
import com.cvdcms.entity.enums.FinancialPaymentMethod;
import com.cvdcms.entity.enums.FinancialTxCategory;
import com.cvdcms.entity.enums.FinancialTxStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
public interface FinancialTransactionRepository extends JpaRepository<FinancialTransaction, Long> {

    boolean existsByTxCode(String txCode);

    Optional<FinancialTransaction> findByTxCode(String txCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM FinancialTransaction t WHERE t.txId = :txId")
    Optional<FinancialTransaction> findByIdForUpdate(@Param("txId") Long txId);

    @Query("""
        SELECT t FROM FinancialTransaction t
        LEFT JOIN FETCH t.patientProfile pp
        LEFT JOIN FETCH t.branch b
        LEFT JOIN FETCH t.staff st
        LEFT JOIN FETCH t.supplier sup
        LEFT JOIN FETCH t.invoice inv
        LEFT JOIN FETCH t.createdBy cb
        LEFT JOIN FETCH t.approvedByUser ab
        WHERE t.txId = :txId
        """)
    Optional<FinancialTransaction> findWithDetailsById(@Param("txId") Long txId);

    // ===================== PATIENT PAYMENT / DEPOSIT =====================

    List<FinancialTransaction> findByInvoice_InvoiceIdAndTxCategoryInOrderByTransactedAtDesc(
            Long invoiceId,
            Collection<FinancialTxCategory> categories
    );

    List<FinancialTransaction> findByInvoice_InvoiceIdAndTxCategoryInOrderByTransactedAtAscTxIdAsc(
            Long invoiceId,
            Collection<FinancialTxCategory> categories
    );

    List<FinancialTransaction> findByPatientProfile_ProfileIdAndTxCategoryInOrderByTransactedAtDesc(
            Long profileId,
            Collection<FinancialTxCategory> categories
    );

    @Query("""
        SELECT t FROM FinancialTransaction t
        WHERE t.patientProfile.profileId = :profileId
          AND t.txCategory IN :categories
          AND (:branchIds IS NULL OR t.branch.branchId IN :branchIds)
        ORDER BY t.transactedAt DESC
        """)
    List<FinancialTransaction> findByPatientAndBranchesAndCategories(
            @Param("profileId") Long profileId,
            @Param("branchIds") Collection<Long> branchIds,
            @Param("categories") Collection<FinancialTxCategory> categories
    );

    @Query(
            value = """
                SELECT t FROM FinancialTransaction t
                JOIN t.patientProfile pp
                JOIN t.branch b
                LEFT JOIN t.invoice inv
                WHERE t.txCategory IN :categories
                  AND (:branchId IS NULL OR b.branchId = :branchId)
                  AND (:paymentMethod IS NULL OR t.txPaymentMethod IN :paymentMethod)
                  AND (:startDate IS NULL OR t.transactedAt >= :startDate)
                  AND (:endDate IS NULL OR t.transactedAt <= :endDate)
                  AND (
                      :keyword IS NULL OR :keyword = ''
                      OR LOWER(t.txCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                      OR LOWER(pp.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                      OR LOWER(pp.patientCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                      OR pp.phoneNumber LIKE CONCAT('%', :keyword, '%')
                      OR (inv IS NOT NULL AND LOWER(inv.invoiceCode) LIKE LOWER(CONCAT('%', :keyword, '%')))
                  )
                """,
            countQuery = """
                SELECT COUNT(t) FROM FinancialTransaction t
                JOIN t.patientProfile pp
                JOIN t.branch b
                LEFT JOIN t.invoice inv
                WHERE t.txCategory IN :categories
                  AND (:branchId IS NULL OR b.branchId = :branchId)
                  AND (:paymentMethod IS NULL OR t.txPaymentMethod IN :paymentMethod)
                  AND (:startDate IS NULL OR t.transactedAt >= :startDate)
                  AND (:endDate IS NULL OR t.transactedAt <= :endDate)
                  AND (
                      :keyword IS NULL OR :keyword = ''
                      OR LOWER(t.txCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                      OR LOWER(pp.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                      OR LOWER(pp.patientCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                      OR pp.phoneNumber LIKE CONCAT('%', :keyword, '%')
                      OR (inv IS NOT NULL AND LOWER(inv.invoiceCode) LIKE LOWER(CONCAT('%', :keyword, '%')))
                  )
                """
    )
    Page<FinancialTransaction> findFilteredPatientTransactions(
            @Param("categories") Collection<FinancialTxCategory> categories,
            @Param("branchId") Long branchId,
            @Param("paymentMethod") Collection<FinancialPaymentMethod> paymentMethod,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            @Param("keyword") String keyword,
            Pageable pageable
    );

    @Query("""
        SELECT COALESCE(SUM(t.amount), 0) FROM FinancialTransaction t
        JOIN t.patientProfile pp
        JOIN t.branch b
        LEFT JOIN t.invoice inv
        WHERE t.txCategory IN :categories
          AND (:branchId IS NULL OR b.branchId = :branchId)
          AND (:paymentMethod IS NULL OR t.txPaymentMethod IN :paymentMethod)
          AND (:startDate IS NULL OR t.transactedAt >= :startDate)
          AND (:endDate IS NULL OR t.transactedAt <= :endDate)
          AND (
              :keyword IS NULL OR :keyword = ''
              OR LOWER(t.txCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR LOWER(pp.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR LOWER(pp.patientCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
              OR pp.phoneNumber LIKE CONCAT('%', :keyword, '%')
              OR (inv IS NOT NULL AND LOWER(inv.invoiceCode) LIKE LOWER(CONCAT('%', :keyword, '%')))
          )
        """)
    BigDecimal sumFilteredPatientTransactions(
            @Param("categories") Collection<FinancialTxCategory> categories,
            @Param("branchId") Long branchId,
            @Param("paymentMethod") Collection<FinancialPaymentMethod> paymentMethod,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            @Param("keyword") String keyword
    );

    @Query(
            value = """
                SELECT t FROM FinancialTransaction t
                LEFT JOIN FETCH t.invoice
                WHERE t.patientProfile.profileId = :profileId
                  AND t.txCategory IN :categories
                  AND (:branchIds IS NULL OR t.branch.branchId IN :branchIds)
                  AND (:startDate IS NULL OR t.transactedAt >= :startDate)
                  AND (:endDate IS NULL OR t.transactedAt < :endDate)
                """,
            countQuery = """
                SELECT COUNT(t) FROM FinancialTransaction t
                WHERE t.patientProfile.profileId = :profileId
                  AND t.txCategory IN :categories
                  AND (:branchIds IS NULL OR t.branch.branchId IN :branchIds)
                  AND (:startDate IS NULL OR t.transactedAt >= :startDate)
                  AND (:endDate IS NULL OR t.transactedAt < :endDate)
                """
    )
    Page<FinancialTransaction> findPatientPaymentsByDates(
            @Param("profileId") Long profileId,
            @Param("categories") Collection<FinancialTxCategory> categories,
            @Param("branchIds") Collection<Long> branchIds,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            Pageable pageable
    );

    @Query("""
        SELECT COALESCE(SUM(t.amount), 0) FROM FinancialTransaction t
        WHERE t.txCategory IN :categories
          AND (:branchId IS NULL OR t.branch.branchId = :branchId)
          AND t.status IN (com.cvdcms.entity.enums.FinancialTxStatus.COMPLETED, com.cvdcms.entity.enums.FinancialTxStatus.PAID)
          AND (:startDate IS NULL OR t.transactedAt >= :startDate)
          AND (:endDate IS NULL OR t.transactedAt <= :endDate)
        """)
    BigDecimal sumAmountByCategoryAndBranch(
            @Param("categories") Collection<FinancialTxCategory> categories,
            @Param("branchId") Long branchId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );

    @Query("""
        SELECT COALESCE(SUM(t.amount), 0) FROM FinancialTransaction t
        WHERE t.txCategory IN :categories
          AND (:branchId IS NULL OR t.branch.branchId = :branchId)
          AND t.txPaymentMethod <> com.cvdcms.entity.enums.FinancialPaymentMethod.WALLET_DEPOSIT
          AND t.status IN (com.cvdcms.entity.enums.FinancialTxStatus.COMPLETED, com.cvdcms.entity.enums.FinancialTxStatus.PAID)
          AND (:startDate IS NULL OR t.transactedAt >= :startDate)
          AND (:endDate IS NULL OR t.transactedAt <= :endDate)
        """)
    BigDecimal sumRealRevenue(
            @Param("categories") Collection<FinancialTxCategory> categories,
            @Param("branchId") Long branchId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );

    @Query("""
        SELECT COALESCE(SUM(t.amount), 0) FROM FinancialTransaction t
        WHERE t.txCategory IN :categories
          AND (:branchId IS NULL OR t.branch.branchId = :branchId)
          AND t.txPaymentMethod = com.cvdcms.entity.enums.FinancialPaymentMethod.WALLET_DEPOSIT
          AND t.status IN (com.cvdcms.entity.enums.FinancialTxStatus.COMPLETED, com.cvdcms.entity.enums.FinancialTxStatus.PAID)
          AND (:startDate IS NULL OR t.transactedAt >= :startDate)
          AND (:endDate IS NULL OR t.transactedAt <= :endDate)
        """)
    BigDecimal sumDepositWalletUsed(
            @Param("categories") Collection<FinancialTxCategory> categories,
            @Param("branchId") Long branchId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );

    @Query("""
        SELECT COALESCE(SUM(t.amount), 0) FROM FinancialTransaction t
        WHERE t.txCategory IN :categories
          AND (:branchIds IS NULL OR t.branch.branchId IN :branchIds)
          AND t.txPaymentMethod IN :methods
          AND t.status IN (com.cvdcms.entity.enums.FinancialTxStatus.COMPLETED, com.cvdcms.entity.enums.FinancialTxStatus.PAID)
          AND (:startDate IS NULL OR t.transactedAt >= :startDate)
          AND (:endExclusive IS NULL OR t.transactedAt < :endExclusive)
        """)
    BigDecimal sumAmountByMethodsAndBranches(
            @Param("categories") Collection<FinancialTxCategory> categories,
            @Param("branchIds") Collection<Long> branchIds,
            @Param("methods") Collection<FinancialPaymentMethod> methods,
            @Param("startDate") LocalDateTime startDate,
            @Param("endExclusive") LocalDateTime endExclusive
    );

    @Query("""
        SELECT COALESCE(SUM(t.amount), 0) FROM FinancialTransaction t
        WHERE t.txCategory IN :categories
          AND (:branchIds IS NULL OR t.branch.branchId IN :branchIds)
          AND t.txPaymentMethod <> com.cvdcms.entity.enums.FinancialPaymentMethod.WALLET_DEPOSIT
          AND t.status IN (com.cvdcms.entity.enums.FinancialTxStatus.COMPLETED, com.cvdcms.entity.enums.FinancialTxStatus.PAID)
          AND (:startDate IS NULL OR t.transactedAt >= :startDate)
          AND (:endExclusive IS NULL OR t.transactedAt < :endExclusive)
        """)
    BigDecimal sumRealRevenueByBranches(
            @Param("categories") Collection<FinancialTxCategory> categories,
            @Param("branchIds") Collection<Long> branchIds,
            @Param("startDate") LocalDateTime startDate,
            @Param("endExclusive") LocalDateTime endExclusive
    );

    @Query("""
        SELECT COALESCE(SUM(t.amount), 0) FROM FinancialTransaction t
        WHERE t.txCategory IN :categories
          AND (:branchIds IS NULL OR t.branch.branchId IN :branchIds)
          AND t.txPaymentMethod = com.cvdcms.entity.enums.FinancialPaymentMethod.WALLET_DEPOSIT
          AND t.status IN (com.cvdcms.entity.enums.FinancialTxStatus.COMPLETED, com.cvdcms.entity.enums.FinancialTxStatus.PAID)
          AND (:startDate IS NULL OR t.transactedAt >= :startDate)
          AND (:endExclusive IS NULL OR t.transactedAt < :endExclusive)
        """)
    BigDecimal sumDepositWalletUsedByBranches(
            @Param("categories") Collection<FinancialTxCategory> categories,
            @Param("branchIds") Collection<Long> branchIds,
            @Param("startDate") LocalDateTime startDate,
            @Param("endExclusive") LocalDateTime endExclusive
    );

    @Query("""
        SELECT COALESCE(SUM(t.amount), 0) FROM FinancialTransaction t
        WHERE t.txCategory = :category
          AND (:branchIds IS NULL OR t.branch.branchId IN :branchIds)
          AND t.status IN (com.cvdcms.entity.enums.FinancialTxStatus.COMPLETED, com.cvdcms.entity.enums.FinancialTxStatus.PAID)
          AND (:startDate IS NULL OR t.transactedAt >= :startDate)
          AND (:endExclusive IS NULL OR t.transactedAt < :endExclusive)
        """)
    BigDecimal sumByCategoryAndBranches(
            @Param("category") FinancialTxCategory category,
            @Param("branchIds") Collection<Long> branchIds,
            @Param("startDate") LocalDateTime startDate,
            @Param("endExclusive") LocalDateTime endExclusive
    );

    @Query("""
        SELECT t.transactedAt, t.amount
        FROM FinancialTransaction t
        WHERE t.txCategory IN :categories
          AND (:branchIds IS NULL OR t.branch.branchId IN :branchIds)
          AND t.txPaymentMethod <> com.cvdcms.entity.enums.FinancialPaymentMethod.WALLET_DEPOSIT
          AND t.status IN (com.cvdcms.entity.enums.FinancialTxStatus.COMPLETED, com.cvdcms.entity.enums.FinancialTxStatus.PAID)
          AND (:startDate IS NULL OR t.transactedAt >= :startDate)
          AND (:endExclusive IS NULL OR t.transactedAt < :endExclusive)
        ORDER BY t.transactedAt ASC
        """)
    List<Object[]> findDailyRealPaymentsForPeriod(
            @Param("categories") Collection<FinancialTxCategory> categories,
            @Param("branchIds") Collection<Long> branchIds,
            @Param("startDate") LocalDateTime startDate,
            @Param("endExclusive") LocalDateTime endExclusive
    );

    @Query("""
        SELECT t.transactedAt, t.amount
        FROM FinancialTransaction t
        WHERE t.txCategory = com.cvdcms.entity.enums.FinancialTxCategory.PATIENT_REFUND
          AND (:branchIds IS NULL OR t.branch.branchId IN :branchIds)
          AND t.status IN (com.cvdcms.entity.enums.FinancialTxStatus.COMPLETED, com.cvdcms.entity.enums.FinancialTxStatus.PAID)
          AND (:startDate IS NULL OR t.transactedAt >= :startDate)
          AND (:endExclusive IS NULL OR t.transactedAt < :endExclusive)
        """)
    List<Object[]> findDailyRefundsForPeriod(
            @Param("branchIds") Collection<Long> branchIds,
            @Param("startDate") LocalDateTime startDate,
            @Param("endExclusive") LocalDateTime endExclusive
    );

    @Query("""
        SELECT t FROM FinancialTransaction t
        LEFT JOIN FETCH t.patientProfile pp
        LEFT JOIN FETCH t.branch b
        LEFT JOIN FETCH t.staff st
        LEFT JOIN FETCH t.invoice inv
        LEFT JOIN FETCH t.createdBy cb
        WHERE t.txCategory IN :categories
          AND (:branchIds IS NULL OR b.branchId IN :branchIds)
          AND (:startDate IS NULL OR t.transactedAt >= :startDate)
          AND (:endExclusive IS NULL OR t.transactedAt < :endExclusive)
          AND (:excludeCancelled = FALSE OR t.status <> com.cvdcms.entity.enums.FinancialTxStatus.CANCELLED)
        ORDER BY t.transactedAt DESC
        """)
    List<FinancialTransaction> findAllByCategoriesForReport(
            @Param("categories") Collection<FinancialTxCategory> categories,
            @Param("branchIds") Collection<Long> branchIds,
            @Param("startDate") LocalDateTime startDate,
            @Param("endExclusive") LocalDateTime endExclusive,
            @Param("excludeCancelled") boolean excludeCancelled
    );

    @Query("""
        SELECT t.branch.branchId, t.txCategory, t.txPaymentMethod, COALESCE(SUM(t.amount), 0)
        FROM FinancialTransaction t
        WHERE t.txCategory IN :categories
          AND (:branchIds IS NULL OR t.branch.branchId IN :branchIds)
          AND (:startDate IS NULL OR t.transactedAt >= :startDate)
          AND (:endExclusive IS NULL OR t.transactedAt < :endExclusive)
        GROUP BY t.branch.branchId, t.txCategory, t.txPaymentMethod
        """)
    List<Object[]> sumPaymentsByBranchCategoryAndMethod(
            @Param("categories") Collection<FinancialTxCategory> categories,
            @Param("branchIds") Collection<Long> branchIds,
            @Param("startDate") LocalDateTime startDate,
            @Param("endExclusive") LocalDateTime endExclusive
    );

    @Query("""
        SELECT DISTINCT t.invoice.invoiceId FROM FinancialTransaction t
        WHERE t.txCategory = com.cvdcms.entity.enums.FinancialTxCategory.PATIENT_REFUND
          AND t.invoice.invoiceId IN :invoiceIds
        """)
    List<Long> findInvoiceIdsWithRefunds(@Param("invoiceIds") Collection<Long> invoiceIds);

    @Query("""
        SELECT t FROM FinancialTransaction t
        WHERE t.txCategory IN :categories
        """)
    List<FinancialTransaction> findByTxCategoryIn(@Param("categories") Collection<FinancialTxCategory> categories);

    List<FinancialTransaction> findByTxCategoryOrderByTransactedAtDesc(FinancialTxCategory category);

    // ===================== SUPPLIER PAYMENTS =====================

    @Query("""
        SELECT t FROM FinancialTransaction t
        JOIN FETCH t.branch b
        JOIN FETCH t.supplier s
        LEFT JOIN FETCH t.staff st
        WHERE t.txCategory = com.cvdcms.entity.enums.FinancialTxCategory.SUPPLIER_PAYMENT
          AND b.branchId = :branchId
          AND (:supplierId IS NULL OR s.supplierId = :supplierId)
          AND (:fromDt IS NULL OR t.transactedAt >= :fromDt)
          AND (:toDt IS NULL OR t.transactedAt <= :toDt)
        ORDER BY t.transactedAt DESC, t.txId DESC
        """)
    List<FinancialTransaction> findSupplierPayments(
            @Param("branchId") Long branchId,
            @Param("supplierId") Long supplierId,
            @Param("fromDt") LocalDateTime fromDt,
            @Param("toDt") LocalDateTime toDt
    );

    @Query("""
        SELECT COALESCE(SUM(t.amount), 0) FROM FinancialTransaction t
        WHERE t.txCategory = com.cvdcms.entity.enums.FinancialTxCategory.SUPPLIER_PAYMENT
          AND t.branch.branchId = :branchId
          AND t.supplier.supplierId = :supplierId
          AND t.status <> com.cvdcms.entity.enums.FinancialTxStatus.CANCELLED
        """)
    BigDecimal sumSupplierPaidByBranchAndSupplier(
            @Param("branchId") Long branchId,
            @Param("supplierId") Long supplierId
    );

    @Query("""
        SELECT t.supplier.supplierId, COALESCE(SUM(t.amount), 0) FROM FinancialTransaction t
        WHERE t.txCategory = com.cvdcms.entity.enums.FinancialTxCategory.SUPPLIER_PAYMENT
          AND t.branch.branchId = :branchId
          AND t.supplier.supplierId IN :supplierIds
          AND t.status <> com.cvdcms.entity.enums.FinancialTxStatus.CANCELLED
        GROUP BY t.supplier.supplierId
        """)
    List<Object[]> aggregateSupplierPaidByBranchAndSuppliers(
            @Param("branchId") Long branchId,
            @Param("supplierIds") Collection<Long> supplierIds
    );

    @Query("""
        SELECT t FROM FinancialTransaction t
        WHERE t.txCategory = com.cvdcms.entity.enums.FinancialTxCategory.SUPPLIER_PAYMENT
          AND t.branch.branchId = :branchId
          AND t.supplier.supplierId = :supplierId
          AND t.amount = :amount
          AND t.transactedAt >= :since
        """)
    List<FinancialTransaction> findRecentDuplicateSupplierPayments(
            @Param("branchId") Long branchId,
            @Param("supplierId") Long supplierId,
            @Param("amount") BigDecimal amount,
            @Param("since") LocalDateTime since
    );

    // ===================== OPERATING EXPENSES / PAYROLL =====================

    @Query("""
        SELECT t FROM FinancialTransaction t
        LEFT JOIN FETCH t.branch b
        LEFT JOIN FETCH t.createdBy u
        WHERE t.txCategory IN (com.cvdcms.entity.enums.FinancialTxCategory.OPERATING_EXPENSE, com.cvdcms.entity.enums.FinancialTxCategory.PAYROLL_PAYOUT)
          AND (:branchIds IS NULL OR b.branchId IN :branchIds)
        ORDER BY t.transactedAt DESC, t.txId DESC
        """)
    List<FinancialTransaction> findOperatingExpensesByBranches(@Param("branchIds") Collection<Long> branchIds);

    @Query("""
        SELECT COALESCE(SUM(t.amount), 0) FROM FinancialTransaction t
        WHERE t.txCategory IN (com.cvdcms.entity.enums.FinancialTxCategory.OPERATING_EXPENSE, com.cvdcms.entity.enums.FinancialTxCategory.PAYROLL_PAYOUT)
          AND (:branchIds IS NULL OR t.branch.branchId IN :branchIds)
          AND (:startDate IS NULL OR t.transactedAt >= :startDate)
          AND (:endExclusive IS NULL OR t.transactedAt < :endExclusive)
          AND t.status IN (com.cvdcms.entity.enums.FinancialTxStatus.COMPLETED, com.cvdcms.entity.enums.FinancialTxStatus.PAID)
        """)
    BigDecimal sumActiveOperatingExpenses(
            @Param("branchIds") Collection<Long> branchIds,
            @Param("startDate") LocalDateTime startDate,
            @Param("endExclusive") LocalDateTime endExclusive
    );

    @Query("""
        SELECT t.branch.branchId, COALESCE(SUM(t.amount), 0) FROM FinancialTransaction t
        WHERE t.txCategory IN (com.cvdcms.entity.enums.FinancialTxCategory.OPERATING_EXPENSE, com.cvdcms.entity.enums.FinancialTxCategory.PAYROLL_PAYOUT)
          AND (:branchIds IS NULL OR t.branch.branchId IN :branchIds)
          AND (:startDate IS NULL OR t.transactedAt >= :startDate)
          AND (:endExclusive IS NULL OR t.transactedAt < :endExclusive)
          AND t.status IN (com.cvdcms.entity.enums.FinancialTxStatus.COMPLETED, com.cvdcms.entity.enums.FinancialTxStatus.PAID)
        GROUP BY t.branch.branchId
        """)
    List<Object[]> sumActiveOperatingExpensesByBranch(
            @Param("branchIds") Collection<Long> branchIds,
            @Param("startDate") LocalDateTime startDate,
            @Param("endExclusive") LocalDateTime endExclusive
    );

    @Query("""
        SELECT COUNT(t) FROM FinancialTransaction t
        WHERE t.txCategory = com.cvdcms.entity.enums.FinancialTxCategory.SALARY_ADVANCE
          AND t.status = com.cvdcms.entity.enums.FinancialTxStatus.PENDING
          AND (:branchIds IS NULL OR t.branch.branchId IN :branchIds)
        """)
    long countPendingSalaryAdvancesByBranches(@Param("branchIds") Collection<Long> branchIds);

    List<FinancialTransaction> findByPayroll_PayrollIdAndTxCategoryIn(Long payrollId, Collection<FinancialTxCategory> categories);

    // ===================== SALARY ADVANCES =====================

    @Query("""
        SELECT t FROM FinancialTransaction t
        JOIN FETCH t.staff s
        JOIN FETCH t.branch b
        LEFT JOIN FETCH t.createdBy u
        WHERE t.txCategory = com.cvdcms.entity.enums.FinancialTxCategory.SALARY_ADVANCE
          AND (:branchIds IS NULL OR b.branchId IN :branchIds)
          AND (:status IS NULL OR t.status = :status)
          AND (:staffId IS NULL OR s.staffId = :staffId)
          AND (:startDate IS NULL OR t.transactedAt >= :startDate)
          AND (:endDate IS NULL OR t.transactedAt <= :endDate)
        ORDER BY t.transactedAt DESC, t.txId DESC
        """)
    List<FinancialTransaction> findSalaryAdvancesFiltered(
            @Param("branchIds") Collection<Long> branchIds,
            @Param("status") FinancialTxStatus status,
            @Param("staffId") Long staffId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT t FROM FinancialTransaction t
        WHERE t.txCategory = com.cvdcms.entity.enums.FinancialTxCategory.SALARY_ADVANCE
          AND t.staff.staffId = :staffId
          AND t.status = com.cvdcms.entity.enums.FinancialTxStatus.PAID
        ORDER BY t.txId ASC
        """)
    List<FinancialTransaction> findPaidSalaryAdvancesByStaffForUpdate(@Param("staffId") Long staffId);

    @Query("""
        SELECT t FROM FinancialTransaction t
        WHERE t.txCategory = com.cvdcms.entity.enums.FinancialTxCategory.SALARY_ADVANCE
          AND t.staff.staffId = :staffId
          AND t.status = com.cvdcms.entity.enums.FinancialTxStatus.PAID
        ORDER BY t.transactedAt ASC, t.txId ASC
        """)
    List<FinancialTransaction> findPaidSalaryAdvancesByStaff(@Param("staffId") Long staffId);

    // ===================== OWNER DISTRIBUTIONS =====================

    @Query("""
        SELECT t FROM FinancialTransaction t
        LEFT JOIN FETCH t.branch b
        LEFT JOIN FETCH t.staff st
        WHERE t.txCategory = com.cvdcms.entity.enums.FinancialTxCategory.OWNER_DISTRIBUTION
          AND (:branchIds IS NULL OR b IS NULL OR b.branchId IN :branchIds)
          AND (:status IS NULL OR t.status = :status)
        ORDER BY t.transactedAt DESC, t.txId DESC
        """)
    List<FinancialTransaction> findOwnerDistributionsFiltered(
            @Param("branchIds") Collection<Long> branchIds,
            @Param("status") FinancialTxStatus status
    );

    // ===================== IDEMPOTENCY & BANK SNAPSHOT LOOKUPS =====================

    @Query(
            value = "SELECT * FROM financial_transactions WHERE tx_category IN (:categories) AND JSON_UNQUOTE(JSON_EXTRACT(bank_snapshot_json, '$.idempotencyKey')) = :key LIMIT 1",
            nativeQuery = true
    )
    Optional<FinancialTransaction> findByIdempotencyKeyNative(
            @Param("categories") Collection<String> categories,
            @Param("key") String idempotencyKey
    );

    @Query(
            value = "SELECT * FROM financial_transactions WHERE tx_category IN ('PATIENT_PAYMENT','PATIENT_DEPOSIT') AND JSON_UNQUOTE(JSON_EXTRACT(bank_snapshot_json, '$.transactionRef')) = :ref LIMIT 1",
            nativeQuery = true
    )
    Optional<FinancialTransaction> findByTransactionRefNative(@Param("ref") String transactionRef);

    @Query(
            value = "SELECT COUNT(*) FROM financial_transactions WHERE tx_category IN ('PATIENT_PAYMENT','PATIENT_DEPOSIT') AND JSON_EXTRACT(bank_snapshot_json, '$.bankAccountId') = :accountId",
            nativeQuery = true
    )
    long countByBankAccountIdNative(@Param("accountId") Long accountId);
}
