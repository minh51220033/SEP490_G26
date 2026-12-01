package com.cvdcms.entity;

import com.cvdcms.entity.enums.CommissionType;
import com.cvdcms.security.RbacCatalog;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "commission_policies")
@Getter
@Setter
@NoArgsConstructor
public class CommissionPolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "policy_id")
    private Long policyId;

    @Column(name = "policy_name", nullable = false, length = 150)
    private String policyName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id")
    private Service service;

    @Column(name = "role_id")
    private Long roleId;

    @Transient
    public RbacCatalog.RoleView getRole() {
        if (roleId == null) return null;
        RbacCatalog.RoleDef def = RbacCatalog.findRoleById(roleId);
        return def != null ? RbacCatalog.toSyntheticRole(def) : null;
    }

    public void setRole(RbacCatalog.RoleView role) {
        this.roleId = role != null ? role.getRoleId() : null;
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "staff_id")
    private StaffProfile staff;

    @Enumerated(EnumType.STRING)
    @Column(name = "commission_type", nullable = false, length = 20)
    private CommissionType commissionType = CommissionType.PERCENTAGE;

    @Column(name = "commission_value", nullable = false, precision = 15, scale = 2)
    private BigDecimal commissionValue;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = false;
}
