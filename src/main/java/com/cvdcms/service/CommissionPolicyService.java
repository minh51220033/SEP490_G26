package com.cvdcms.service;

import com.cvdcms.DTO.CommissionPolicyDTO;
import com.cvdcms.DTO.CommissionPolicyView;

import java.util.List;

public interface CommissionPolicyService {

    List<CommissionPolicyView> getAllPolicies();

    CommissionPolicyView getPolicyById(Long policyId);

    CommissionPolicyView savePolicy(CommissionPolicyDTO dto);

    CommissionPolicyView savePolicy(CommissionPolicyDTO dto, Long currentUserId);

    void togglePolicyStatus(Long policyId, boolean isActive);

    void togglePolicyStatus(Long policyId, boolean isActive, Long currentUserId);

    void deletePolicy(Long policyId);

    void deletePolicy(Long policyId, Long currentUserId);
}
