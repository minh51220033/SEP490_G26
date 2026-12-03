
package com.cvdcms.service.impl;

import com.cvdcms.entity.User;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.security.RbacCatalog;
import com.cvdcms.service.BranchAccessService;
import com.cvdcms.service.BranchService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Triển khai nghiệp vụ kiểm tra quyền truy cập cơ sở.
 */
@Service
public class BranchAccessServiceImpl implements BranchAccessService {

    private final UserRepository userRepository;
    private BranchService branchService;

    public BranchAccessServiceImpl(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Autowired(required = false)
    public void setBranchService(@Lazy BranchService branchService) {
        this.branchService = branchService;
    }

    /**
     * - ADMIN toàn hệ thống (primary_branch_id == null hoặc root 'admin'): truy cập mọi cơ sở.
     * - ADMIN chi nhánh (primary_branch_id != null): chỉ truy cập cơ sở trực thuộc của mình.
     * - QUAN_LY_KHO / nhân sự khác: chỉ truy cập cơ sở được phân công ACTIVE.
     */
    @Override
    @Transactional(readOnly = true)
    public boolean canAccessBranch(Long userId, Long branchId) {
        if (userId == null || userId <= 0
                || branchId == null || branchId <= 0) {
            return false;
        }

        if (isSystemAdmin(userId)) {
            return true;
        }

        if (userRepository.hasActiveAdminRole(userId)) {
            if (branchService != null) {
                return branchService.canUserAccessBranch(userId, branchId);
            }
            User user = userRepository.findById(userId).orElse(null);
            return user != null && user.getBranch() != null && branchId.equals(user.getBranch().getBranchId());
        }

        Long count = userRepository.countActiveWarehouseAssignments(
                userId, branchId
        );

        if (count != null && count > 0) {
            return true;
        }

        Long invPermCount = userRepository.countActiveInventoryPermissionForBranch(userId, branchId);
        if (invPermCount != null && invPermCount > 0) {
            return true;
        }

        return branchService != null
                && userRepository.hasActiveSupplierManagementRole(userId)
                && branchService.canUserAccessBranch(userId, branchId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isAdmin(Long userId) {
        if (userId == null || userId <= 0) {
            return false;
        }

        return userRepository.hasActiveAdminRole(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isSystemAdmin(Long userId) {
        if (userId == null || userId <= 0) {
            return false;
        }
        User user = userRepository.findById(userId).orElse(null);
        return RbacCatalog.isSystemAdmin(user);
    }
}
