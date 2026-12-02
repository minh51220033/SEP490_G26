package com.cvdcms.service;

import com.cvdcms.DTO.SalaryAdvanceRequestDTO;
import com.cvdcms.entity.FinancialTransaction;
import com.cvdcms.entity.enums.RefundMethod;
import com.cvdcms.entity.enums.SalaryAdvanceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

public interface SalaryAdvanceService {

    Page<FinancialTransaction> getAdvances(
            Long branchId,
            List<Long> allowedBranchIds,
            SalaryAdvanceStatus status,
            Long staffId,
            LocalDateTime startDate,
            LocalDateTime endDate,
            String keyword,
            Pageable pageable
    );

    FinancialTransaction getAdvanceDetail(Long advanceId, Long currentUserId);

    FinancialTransaction createAdvanceRequest(SalaryAdvanceRequestDTO dto, Long currentUserId);

    FinancialTransaction approveAdvance(Long advanceId, Long approverUserId);

    FinancialTransaction payAdvance(Long advanceId, RefundMethod paymentMethod, Long payerUserId);

    FinancialTransaction rejectAdvance(Long advanceId, String reason, Long rejecterUserId);

    List<FinancialTransaction> getActiveAdvancesForStaff(Long staffId);
}
