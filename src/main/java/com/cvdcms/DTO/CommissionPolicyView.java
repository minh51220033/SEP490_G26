package com.cvdcms.DTO;

import com.cvdcms.entity.Service;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.enums.CommissionType;
import com.cvdcms.security.RbacCatalog;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
public class CommissionPolicyView {
    private Long policyId;
    private String policyName;
    private Service service;
    private Long roleId;
    private StaffProfile staff;
    private CommissionType commissionType = CommissionType.PERCENTAGE;
    private BigDecimal commissionValue;
    private Boolean isActive = false;

    public RbacCatalog.RoleDef getRole() {
        return roleId != null ? RbacCatalog.findRoleById(roleId) : null;
    }
}
