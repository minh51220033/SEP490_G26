package com.cvdcms.service;

import com.cvdcms.DTO.OperatingExpenseRequestDTO;
import com.cvdcms.entity.FinancialTransaction;
import com.cvdcms.entity.enums.ExpenseSourceType;
import com.cvdcms.entity.enums.RefundMethod;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface OperatingExpenseService {

    Page<FinancialTransaction> getExpenses(
            Long branchId,
            List<Long> allowedBranchIds,
            String category,
            ExpenseSourceType sourceType,
            RefundMethod paymentMethod,
            LocalDate startDate,
            LocalDate endDate,
            Boolean isCancelled,
            String keyword,
            Pageable pageable
    );

    FinancialTransaction getExpenseDetail(Long expenseId, Long currentUserId);

    FinancialTransaction createManualExpense(OperatingExpenseRequestDTO dto, Long currentUserId);

    FinancialTransaction updateManualExpense(Long expenseId, OperatingExpenseRequestDTO dto, String editReason, Long currentUserId);

    FinancialTransaction cancelExpense(Long expenseId, String reason, Long currentUserId);

    void cancelAutomatedPayrollExpense(Long periodId, String reason, Long currentUserId);

    BigDecimal getTotalActiveExpenses(Long branchId, List<Long> allowedBranchIds, LocalDate startDate, LocalDate endDate);

    BigDecimal getTotalActiveExpenses(
            Long branchId,
            List<Long> allowedBranchIds,
            String category,
            ExpenseSourceType sourceType,
            RefundMethod paymentMethod,
            LocalDate startDate,
            LocalDate endDate,
            String keyword
    );

    List<String> getCommonExpenseCategories();
}
