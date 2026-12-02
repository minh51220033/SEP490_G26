package com.cvdcms.service;

import com.cvdcms.DTO.MemberCardDTO;
import com.cvdcms.DTO.PointAdjustmentDTO;
import com.cvdcms.entity.FinancialTransaction;
import com.cvdcms.entity.PatientLoyaltyWallet;
import com.cvdcms.entity.PointTransaction;

import java.util.List;

public interface LoyaltyService {

    PatientLoyaltyWallet getOrCreateWallet(Long profileId);

    MemberCardDTO getMemberCard(Long profileId);

    List<PointTransaction> getPointHistory(Long profileId);

    PointTransaction recordPaymentPoints(FinancialTransaction payment);

    PointTransaction recordRefundAdjustment(FinancialTransaction refund);

    PointTransaction adjustPoints(PointAdjustmentDTO dto, Long staffUserId);

    List<MemberCardDTO> searchMemberCards(String keyword, Long branchId);
}
