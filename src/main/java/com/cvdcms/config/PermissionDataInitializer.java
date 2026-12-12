package com.cvdcms.config;

import com.cvdcms.entity.Branch;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.StaffStatus;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.security.RbacCatalog;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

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
