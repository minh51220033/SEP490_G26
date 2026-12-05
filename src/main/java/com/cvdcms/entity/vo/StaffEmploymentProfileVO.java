package com.cvdcms.entity.vo;


import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.cvdcms.entity.enums.AssignmentStatus;
import com.cvdcms.entity.enums.DoctorServicePermissionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Thông tin hồ sơ nghề nghiệp, phân công chi nhánh và quyền dịch vụ chuyên môn của nhân sự
 * (staff_profiles.employment_profile_json).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class StaffEmploymentProfileVO {
    private String idCardNumber;
    private String department;
    private String specialty;
    private String mohDoctorCode;
    private String bankAccountNumber;
    private String bankName;
    private LocalDate hireDate;

    @Builder.Default
    private List<BranchAssignmentVO> branchAssignments = new ArrayList<>();

    @Builder.Default
    private List<ServicePermissionVO> servicePermissions = new ArrayList<>();

    @Builder.Default
    private List<RoomAssignmentVO> roomAssignments = new ArrayList<>();

    @JsonIgnore
    public List<BranchAssignmentVO> getOrCreateBranchAssignments() {
        if (this.branchAssignments == null) {
            this.branchAssignments = new ArrayList<>();
        }
        return this.branchAssignments;
    }

    @JsonIgnore
    public List<ServicePermissionVO> getOrCreateServicePermissions() {
        if (this.servicePermissions == null) {
            this.servicePermissions = new ArrayList<>();
        }
        return this.servicePermissions;
    }

    @JsonIgnore
    public List<RoomAssignmentVO> getOrCreateRoomAssignments() {
        if (this.roomAssignments == null) {
            this.roomAssignments = new ArrayList<>();
        }
        return this.roomAssignments;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class RoomAssignmentVO {
        private Long assignmentId;
        private Long branchId;
        private Long roomId;
        private Boolean isPrimary;
        private LocalDate effectiveFrom;
        private LocalDate effectiveTo;
        private com.cvdcms.entity.enums.DoctorAssignmentStatus status;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class BranchAssignmentVO {
        private Long assignmentId;
        private Long branchId;
        private String branchCode;
        private String branchName;
        private Long roleId;
        private String roleCode;
        private String roleDisplayName;
        private Boolean isPrimary;
        private LocalDate startDate;
        private LocalDate endDate;
        private AssignmentStatus status;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ServicePermissionVO {
        private Long permissionId;
        private Long serviceId;
        private String serviceCode;
        private String serviceName;
        private Long branchId;
        private LocalDate effectiveFrom;
        private LocalDate effectiveTo;
        private DoctorServicePermissionStatus status;
        private String note;
    }
}
