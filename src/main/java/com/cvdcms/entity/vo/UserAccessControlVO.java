package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class UserAccessControlVO {
    private List<String> extraRoles;
    private Boolean customPermissionsEnabled;
    private List<String> grantedPermissions;
    private List<String> revokedPermissions;
    private List<Long> managedBranchIds;
    private List<ActiveTokenInfo> activeTokens;
    private CommentBanInfo commentBan;

    @JsonIgnore

    public List<Long> getOrCreateManagedBranchIds() {
        if (this.managedBranchIds == null) {
            this.managedBranchIds = new ArrayList<>();
        }
        return this.managedBranchIds;
    }
  
    @JsonIgnore
    public List<String> getOrCreateExtraRoles() {
        if (this.extraRoles == null) {
            this.extraRoles = new ArrayList<>();
        }
        return this.extraRoles;
    }

    @JsonIgnore
    public List<String> getOrCreateGrantedPermissions() {
        if (this.grantedPermissions == null) {
            this.grantedPermissions = new ArrayList<>();
        }
        return this.grantedPermissions;
    }

    @JsonIgnore
    public List<String> getOrCreateRevokedPermissions() {
        if (this.revokedPermissions == null) {
            this.revokedPermissions = new ArrayList<>();
        }
        return this.revokedPermissions;
    }

    @JsonIgnore
    public List<ActiveTokenInfo> getOrCreateActiveTokens() {
        if (this.activeTokens == null) {
            this.activeTokens = new ArrayList<>();
        }
        return this.activeTokens;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ActiveTokenInfo {
        private String token;
        private String tokenType;
        private LocalDateTime expiresAt;
        private LocalDateTime createdAt;
        private Boolean used;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CommentBanInfo {
        private Boolean active;
        private String reason;
        private Long bannedByUserId;
        private String bannedByUsername;
        private LocalDateTime bannedAt;
        private LocalDateTime expiresAt;
    }
}
