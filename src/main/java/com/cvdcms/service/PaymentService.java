package com.cvdcms.service;

import com.cvdcms.DTO.PaymentRequestDTO;
import com.cvdcms.entity.FinancialTransaction;
import com.cvdcms.entity.enums.PaymentMethod;
import com.cvdcms.entity.enums.PaymentType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

public interface PaymentService {

    FinancialTransaction processPayment(PaymentRequestDTO request, Long cashierUserId);

    FinancialTransaction processAdvanceDeposit(PaymentRequestDTO request, Long cashierUserId);

    Page<FinancialTransaction> getPayments(
            Long branchId,
            PaymentType paymentType,
            PaymentMethod paymentMethod,
            String keyword,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable
    );

    List<FinancialTransaction> getPaymentsByInvoiceId(Long invoiceId);

    List<FinancialTransaction> getPatientDepositHistory(Long profileId);

    default List<FinancialTransaction> getPatientDepositHistory(Long profileId, List<Long> allowedBranchIds) {
        if (allowedBranchIds == null) {
            return getPatientDepositHistory(profileId);
        }
        if (allowedBranchIds.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        return getPatientDepositHistory(profileId).stream()
                .filter(tx -> tx.getBranch() != null && allowedBranchIds.contains(tx.getBranch().getBranchId()))
                .toList();
    }

    FinancialTransaction getPaymentById(Long paymentId);
}
