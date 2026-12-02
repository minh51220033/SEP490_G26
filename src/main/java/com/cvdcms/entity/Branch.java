package com.cvdcms.entity;

import com.cvdcms.entity.vo.BranchBankAccountVO;
import com.cvdcms.entity.vo.BranchRoomTransitionRuleVO;
import com.cvdcms.entity.vo.BranchSessionPoliciesVO;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(
        name = "branches",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_branches_branch_code",
                        columnNames = "branch_code"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
public class Branch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "branch_id")
    private Long branchId;

    @Column(name = "branch_code", nullable = false, length = 30)
    private String branchCode;

    @Column(name = "branch_name", nullable = false, length = 150)
    private String branchName;

    @Column(name = "address", length = 255)
    private String address;

    @Column(name = "phone", length = 25)
    private String phone;

    @Column(name = "email", length = 120)
    private String email;

    @Column(name = "tax_code", length = 30)
    private String taxCode;

    @Transient
    private String imageUrl;

    @Transient
    private User managerUser;

    @Transient
    private LocalTime openingTime = LocalTime.of(8, 0);

    @Transient
    private LocalTime closingTime = LocalTime.of(20, 0);

    @Transient
    private String workingDays = "2,3,4,5,6,7,CN";

    @Transient
    private String allowedIpRange;

    @Transient
    private String tvConfigJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "bank_accounts_json", columnDefinition = "json")
    private List<BranchBankAccountVO> bankAccounts = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "session_policies_json", columnDefinition = "json")
    private BranchSessionPoliciesVO sessionPolicies;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "room_transition_rules_json", columnDefinition = "json")
    private List<BranchRoomTransitionRuleVO> roomTransitionRules = new ArrayList<>();

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @Transient
    private Boolean resourceEngineEnabled = false;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Transient
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "preferredBranch", fetch = FetchType.LAZY)
    private Set<PatientProfile> patientProfiles = new HashSet<>();

    @Transient
    public List<BranchBankAccountVO> getBankAccountsSafe() {
        if (this.bankAccounts == null) {
            this.bankAccounts = new ArrayList<>();
        }
        return this.bankAccounts;
    }

    @Transient
    public BranchSessionPoliciesVO getSessionPoliciesSafe() {
        if (this.sessionPolicies == null) {
            this.sessionPolicies = new BranchSessionPoliciesVO();
        }
        return this.sessionPolicies;
    }

    @Transient
    public List<BranchRoomTransitionRuleVO> getRoomTransitionRulesSafe() {
        if (this.roomTransitionRules == null) {
            this.roomTransitionRules = new ArrayList<>();
        }
        return this.roomTransitionRules;
    }
}
