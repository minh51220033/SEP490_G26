package com.cvdcms.entity;

import com.cvdcms.entity.enums.PrimaryRole;
import com.cvdcms.entity.enums.UserType;
import com.cvdcms.entity.vo.UserAccessControlVO;
import com.cvdcms.security.RbacCatalog;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(
        name = "users",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_users_username",
                        columnNames = "username"
                ),
                @UniqueConstraint(
                        name = "uk_users_email",
                        columnNames = "email"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "username", nullable = false, length = 80)
    private String username;

    @Column(name = "email", length = 150)
    private String email;

    @Column(name = "phone_number", length = 25)
    private String phoneNumber;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(name = "primary_role", nullable = false, length = 30)
    private PrimaryRole primaryRole = PrimaryRole.PATIENT;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "primary_branch_id")
    private Branch branch;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "access_control_json", columnDefinition = "json")
    private UserAccessControlVO accessControl;

    @Column(name = "refresh_token_hash", length = 255)
    private String refreshTokenHash;

    @Column(name = "token_expires_at")
    private LocalDateTime tokenExpiresAt;

    @Column(name = "status", nullable = false, length = 30)
    private String status = "ACTIVE";

    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdDate;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // Một tài khoản có thể quản lý nhiều hồ sơ bệnh nhân
    @OneToMany(
            mappedBy = "ownerUser",
            fetch = FetchType.LAZY
    )
    private Set<PatientProfile> patientProfiles = new HashSet<>();

    public UserAccessControlVO getOrCreateAccessControl() {
        if (this.accessControl == null) {
            this.accessControl = new UserAccessControlVO();
        }
        return this.accessControl;
    }

    public String getFullName() {
        return this.username;
    }

    // ==================== @Transient COMPATIBILITY ACCESSORS ====================

    @Transient
    public Boolean getIsActive() {
        return this.status == null || "ACTIVE".equalsIgnoreCase(this.status.trim());
    }

    public void setIsActive(Boolean active) {
        if (Boolean.FALSE.equals(active)) {
            this.status = "INACTIVE";
        } else {
            this.status = "ACTIVE";
        }
    }

    @Transient
    public UserType getUserType() {
        return (this.primaryRole == null || this.primaryRole == PrimaryRole.PATIENT)
                ? UserType.PATIENT
                : UserType.STAFF;
    }

    public void setUserType(UserType userType) {
        if (userType == UserType.PATIENT) {
            if (this.primaryRole == null) {
                this.primaryRole = PrimaryRole.PATIENT;
            }
        } else if (userType == UserType.STAFF && (this.primaryRole == null || this.primaryRole == PrimaryRole.PATIENT)) {
            this.primaryRole = PrimaryRole.RECEPTIONIST;
        }
    }

    @Transient
    public Boolean getCustomPermissionsEnabled() {
        return this.accessControl != null && Boolean.TRUE.equals(this.accessControl.getCustomPermissionsEnabled());
    }

    public void setCustomPermissionsEnabled(Boolean enabled) {
        getOrCreateAccessControl().setCustomPermissionsEnabled(Boolean.TRUE.equals(enabled));
    }

    @Transient
    public Set<RbacCatalog.RoleView> getRoles() {
        return RbacCatalog.toSyntheticRoles(this);
    }

    public void setRoles(Set<RbacCatalog.RoleView> roles) {
        if (roles == null || roles.isEmpty()) {
            return;
        }
        List<String> extras = new ArrayList<>();
        PrimaryRole resolvedPrimary = null;
        for (RbacCatalog.RoleView r : roles) {
            if (r == null || r.getRoleName() == null) continue;
            String norm = PrimaryRole.normalize(r.getRoleName());
            PrimaryRole pr = PrimaryRole.fromCode(norm);
            if (resolvedPrimary == null && pr != null) {
                resolvedPrimary = pr;
                if (!pr.matchesCode(norm)) {
                    extras.add(norm);
                }
            } else if (!norm.isEmpty()) {
                extras.add(norm);
            }
        }
        if (resolvedPrimary != null) {
            this.primaryRole = resolvedPrimary;
        }
        if (!extras.isEmpty() || this.accessControl != null) {
            getOrCreateAccessControl().setExtraRoles(extras);
        }
    }

    @Transient
    public Set<RbacCatalog.PermissionView> getCustomPermissions() {
        return RbacCatalog.toSyntheticCustomPermissions(this);
    }

    public void setCustomPermissions(Set<RbacCatalog.PermissionView> permissions) {
        List<String> codes = new ArrayList<>();
        if (permissions != null) {
            for (RbacCatalog.PermissionView p : permissions) {
                if (p != null && p.getPermissionCode() != null && !p.getPermissionCode().isBlank()) {
                    codes.add(p.getPermissionCode().trim().toUpperCase());
                }
            }
        }
        getOrCreateAccessControl().setGrantedPermissions(codes);
    }
}
