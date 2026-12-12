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

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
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
    private User managerUser;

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

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Transient
    private LocalDateTime updatedAt;

    // ==================== DELEGATING ACCESSORS (session_policies_json) ====================

    @Transient
    public String getImageUrl() {
        return sessionPolicies != null ? sessionPolicies.getImageUrl() : null;
    }

    public void setImageUrl(String imageUrl) {
        getSessionPoliciesSafe().setImageUrl(imageUrl);
    }

    @Transient
    public LocalTime getOpeningTime() {
        return (sessionPolicies != null && sessionPolicies.getOpeningTime() != null)
                ? sessionPolicies.getOpeningTime() : LocalTime.of(8, 0);
    }

    public void setOpeningTime(LocalTime openingTime) {
        getSessionPoliciesSafe().setOpeningTime(openingTime);
    }

    @Transient
    public LocalTime getClosingTime() {
        return (sessionPolicies != null && sessionPolicies.getClosingTime() != null)
                ? sessionPolicies.getClosingTime() : LocalTime.of(20, 0);
    }

    public void setClosingTime(LocalTime closingTime) {
        getSessionPoliciesSafe().setClosingTime(closingTime);
    }

    @Transient
    public String getWorkingDays() {
        return (sessionPolicies != null && sessionPolicies.getWorkingDays() != null && !sessionPolicies.getWorkingDays().isBlank())
                ? sessionPolicies.getWorkingDays() : "2,3,4,5,6,7,CN";
    }

    public void setWorkingDays(String workingDays) {
        getSessionPoliciesSafe().setWorkingDays(workingDays);
    }

    @Transient
    public boolean isWorkingOn(LocalDate date) {
        if (date == null) {
            return true;
        }
        String days = getWorkingDays();
        if (days == null || days.isBlank()) {
            return true;
        }
        String token = date.getDayOfWeek() == DayOfWeek.SUNDAY
                ? "CN"
                : String.valueOf(date.getDayOfWeek().getValue() + 1);
        return Arrays.stream(days.split("[,;]"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .anyMatch(token::equalsIgnoreCase);
    }

    @Transient
    public String getAllowedIpRange() {
        return sessionPolicies != null ? sessionPolicies.getAllowedIpRange() : null;
    }

    public void setAllowedIpRange(String allowedIpRange) {
        getSessionPoliciesSafe().setAllowedIpRange(allowedIpRange);
    }

    @Transient
    public String getTvConfigJson() {
        return sessionPolicies != null ? sessionPolicies.getTvConfigJson() : null;
    }

    public void setTvConfigJson(String tvConfigJson) {
        getSessionPoliciesSafe().setTvConfigJson(tvConfigJson);
    }

    @Transient
    public Boolean getResourceEngineEnabled() {
        return (sessionPolicies != null && sessionPolicies.getResourceEngineEnabled() != null)
                ? sessionPolicies.getResourceEngineEnabled() : Boolean.FALSE;
    }

    public void setResourceEngineEnabled(Boolean resourceEngineEnabled) {
        getSessionPoliciesSafe().setResourceEngineEnabled(resourceEngineEnabled);
    }

    @Transient
    public Long getManagerUserId() {
        if (managerUser != null && managerUser.getUserId() != null) {
            return managerUser.getUserId();
        }
        return sessionPolicies != null ? sessionPolicies.getManagerUserId() : null;
    }

    public void setManagerUserId(Long managerUserId) {
        getSessionPoliciesSafe().setManagerUserId(managerUserId);
    }

    public void setManagerUser(User managerUser) {
        this.managerUser = managerUser;
        getSessionPoliciesSafe().setManagerUserId(managerUser != null ? managerUser.getUserId() : null);
    }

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
