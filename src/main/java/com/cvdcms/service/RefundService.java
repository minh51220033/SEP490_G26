package com.cvdcms.service;

import com.cvdcms.DTO.RefundRequestDTO;
import com.cvdcms.entity.FinancialTransaction;
import com.cvdcms.entity.enums.RefundMethod;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

public interface RefundService {

    FinancialTransaction processRefund(RefundRequestDTO request, Long staffUserId);

    Page<FinancialTransaction> getRefunds(
            Long branchId,
            RefundMethod refundMethod,
            String keyword,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable
    );

    List<FinancialTransaction> getRefundsByInvoiceId(Long invoiceId);

    List<FinancialTransaction> getRefundsByProfileId(Long profileId);

    List<FinancialTransaction> getRefundsByProfileId(Long profileId, List<Long> allowedBranchIds);

    FinancialTransaction getRefundById(Long refundId);
}
