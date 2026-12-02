package com.cvdcms.service;

import com.cvdcms.DTO.OwnerDistributionRequestDTO;
import com.cvdcms.entity.FinancialTransaction;
import com.cvdcms.entity.enums.OwnerDistributionStatus;
import com.cvdcms.entity.enums.RefundMethod;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface OwnerDistributionService {

    Page<FinancialTransaction> getDistributions(
            Integer month,
            Integer year,
            OwnerDistributionStatus status,
            Pageable pageable
    );

    Page<FinancialTransaction> getDistributions(
            List<Long> allowedBranchIds,
            Integer month,
            Integer year,
            OwnerDistributionStatus status,
            Pageable pageable
    );

    FinancialTransaction getDistributionDetail(Long distributionId);

    FinancialTransaction createProposal(OwnerDistributionRequestDTO dto, Long currentUserId);

    FinancialTransaction approveDistribution(Long distributionId, Long currentUserId);

    FinancialTransaction rejectDistribution(Long distributionId, String reason, Long currentUserId);

    FinancialTransaction payDistribution(Long distributionId, RefundMethod paymentMethod, String paymentReference, Long currentUserId);
}
