package com.cvdcms.config;

import com.cvdcms.entity.Branch;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.AssignmentStatus;
import com.cvdcms.entity.enums.StaffStatus;
import com.cvdcms.entity.vo.StaffEmploymentProfileVO;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.security.RbacCatalog;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

/**
 * Danh mục Tập quyền tĩnh chuẩn của hệ thống nay được quản lý trực tiếp trong {@link RbacCatalog}.
 * Đồng thời tự động đảm bảo tài khoản Admin tổng ('admin') có 1 bản ghi hồ sơ hệ thống trong staff_profiles
 * (ẩn khỏi giao diện Nhân sự / Phân ca / Bảng lương) để các nghiệp vụ Tài chính, Kho, CSKH không lỗi thiếu StaffProfile.
 */
@Component
public class PermissionDataInitializer implements ApplicationRunner {

    @Autowired(required = false)
    private UserRepository userRepository;

    @Autowired(required = false)
    private StaffProfileRepository staffProfileRepository;

    @Autowired(required = false)
    private BranchRepository branchRepository;

    @Override
    public void run(ApplicationArguments args) {
        ensureRootAdminSystemStaffProfile();
        syncUserManagedBranchesFromStaffProfiles();
    }

    /**
     * Đồng bộ trường access_control_json.managedBranchIds của User theo đúng phân công chi nhánh đang hiệu lực
     * trong staff_profiles.employment_profile_json (tránh lệch dữ liệu seed hoặc dữ liệu cũ khiến nhân sự 1 chi nhánh
     * vẫn hiện nhiều chi nhánh trong bộ chọn cơ sở).
     */
    private void syncUserManagedBranchesFromStaffProfiles() {
        if (userRepository == null || staffProfileRepository == null) {
            return;
        }
        try {
            for (User u : userRepository.findAll()) {
                if (u == null || u.getUserId() == null || RbacCatalog.isRootAdmin(u)) {
                    continue;
                }
                StaffProfile sp = staffProfileRepository.findByUser_UserId(u.getUserId()).orElse(null);
                if (sp == null || !sp.hasExplicitBranchAssignments()) {
                    continue;
                }
                LinkedHashSet<Long> activeBranchIds = new LinkedHashSet<>();
                for (StaffEmploymentProfileVO.BranchAssignmentVO a : sp.getBranchAssignmentsList()) {
                    if (a != null
                            && (a.getStatus() == null || a.getStatus() == AssignmentStatus.ACTIVE)
                            && a.getBranchId() != null) {
                        activeBranchIds.add(a.getBranchId());
                    }
                }
                List<Long> expectedManaged = activeBranchIds.size() > 1 ? new ArrayList<>(activeBranchIds) : null;
                List<Long> currentManaged = u.getAccessControl() != null ? u.getAccessControl().getManagedBranchIds() : null;
                boolean same = (expectedManaged == null && (currentManaged == null || currentManaged.isEmpty()))
                        || Objects.equals(expectedManaged, currentManaged);
                if (!same) {
                    u.getOrCreateAccessControl().setManagedBranchIds(expectedManaged);
                    userRepository.save(u);
                }
            }
        } catch (Exception ignored) {
            // Bỏ qua an toàn khi DB chưa khởi tạo hoặc chạy test cô lập
        }
    }

    private void ensureRootAdminSystemStaffProfile() {
        if (userRepository == null || staffProfileRepository == null || branchRepository == null) {
            return;
        }
        try {
            User rootAdmin = userRepository.findByUsername("admin").orElse(null);
            if (rootAdmin == null || rootAdmin.getUserId() == null) {
                return;
            }
            if (staffProfileRepository.findByUser_UserId(rootAdmin.getUserId()).isPresent()) {
                return;
            }
            Branch defaultBranch = branchRepository.findAll().stream()
                    .filter(b -> b != null && b.getBranchId() != null)
                    .min(Comparator.comparing(Branch::getBranchId))
                    .orElse(null);
            if (defaultBranch == null) {
                return;
            }

            String staffCode = "NV-ADM-ROOT";
            if (staffProfileRepository.existsByStaffCode(staffCode)) {
                staffCode = "NV-ADM-" + rootAdmin.getUserId();
            }

            StaffProfile profile = new StaffProfile();
            profile.setUser(rootAdmin);
            profile.setPrimaryBranch(defaultBranch);
            profile.setStaffCode(staffCode);
            profile.setFullName("Quản trị viên hệ thống");
            profile.setPhoneNumber(rootAdmin.getPhoneNumber());
            profile.setEmail(rootAdmin.getEmail());
            profile.setPositionTitle("Quản trị viên tổng");
            profile.setBaseSalary(BigDecimal.ZERO);
            profile.setStatus(StaffStatus.ACTIVE);
            staffProfileRepository.save(profile);
        } catch (Exception ignored) {
            // Bỏ qua an toàn nếu DB chưa khởi tạo hoặc đang chạy test cô lập
        }
    }

    public void syncAllPermissionsAndDefaultRoles() {
        // No-op: roles and permissions are statically defined in RbacCatalog.
    }

    public static List<PermissionSeed> getStandardPermissionSeeds() {
        return RbacCatalog.getAllPermissions().stream()
                .map(p -> new PermissionSeed(p.code(), p.module(), p.description()))
                .toList();
    }

    public record PermissionSeed(String code, String module, String description) {
    }
}
