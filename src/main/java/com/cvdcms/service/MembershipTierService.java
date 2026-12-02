package com.cvdcms.service;

import com.cvdcms.DTO.MembershipTierDTO;
import com.cvdcms.entity.Promotion;

import java.math.BigDecimal;
import java.util.List;

public interface MembershipTierService {

    List<Promotion> getAllTiers();

    List<Promotion> getActiveTiers();

    Promotion getTierById(Long tierId);

    Promotion getTierByCode(String tierCode);

    Promotion createTier(MembershipTierDTO dto);

    Promotion updateTier(Long tierId, MembershipTierDTO dto);

    Promotion toggleTierStatus(Long tierId);

    Promotion findHighestQualifyingTier(BigDecimal totalSpent);

    void recalculatePatientTier(Long profileId);
}
