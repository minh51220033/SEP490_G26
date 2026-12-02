package com.cvdcms.service;

import com.cvdcms.DTO.MemberCardDTO;
import com.cvdcms.DTO.PointAdjustmentDTO;
import com.cvdcms.entity.FinancialTransaction;
import com.cvdcms.entity.PatientLoyaltyLedger;

import java.util.List;

public interface LoyaltyService {

    MemberCardDTO getMemberCard(Long profileId);

    List<PatientLoyaltyLedger> getPointHistory(Long profileId);

    PatientLoyaltyLedger recordPaymentPoints(FinancialTransaction payment);

    PatientLoyaltyLedger recordRefundAdjustment(FinancialTransaction refund);

    PatientLoyaltyLedger adjustPoints(PointAdjustmentDTO dto, Long staffUserId);

    List<MemberCardDTO> searchMemberCards(String keyword, Long branchId);
}
