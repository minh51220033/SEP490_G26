package com.cvdcms.repository;

import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.PrimaryRole;
import com.cvdcms.entity.enums.UserType;
import com.cvdcms.security.RbacCatalog;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    // =========================================================
    // 1. CÁC HÀM PHỤC VỤ ĐĂNG NHẬP VÀ XÁC THỰC TÀI KHOẢN
    // =========================================================

    Optional<User> findByUsername(String username);

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByPhoneNumber(String phoneNumber);

    boolean existsByPhoneNumberIn(Collection<String> phoneNumbers);

    boolean existsByUsername(String username);

    Optional<User> findByPhoneNumber(String phoneNumber);

    long countByStatusIgnoreCase(String status);

    long countByPrimaryRole(PrimaryRole primaryRole);

    long countByPrimaryRoleNot(PrimaryRole primaryRole);

    List<User> findByStatusIgnoreCase(String status);

    List<User> findByPrimaryRole(PrimaryRole primaryRole);

    List<User> findByPrimaryRoleAndStatusIgnoreCase(PrimaryRole primaryRole, String status);

    default long countByIsActive(Boolean isActive) {
        if (Boolean.TRUE.equals(isActive)) {
            return countByStatusIgnoreCase("ACTIVE");
        }
        return Math.max(0L, count() - countByStatusIgnoreCase("ACTIVE"));
    }

    default long countByUserType(UserType userType) {
        if (userType == null) {
            return count();
        }
        return userType == UserType.PATIENT
                ? countByPrimaryRole(PrimaryRole.PATIENT)
                : countByPrimaryRoleNot(PrimaryRole.PATIENT);
    }

    // =========================================================
    // 2. TÌM TÀI KHOẢN THEO VAI TRÒ (DỰA TRÊN primaryRole + accessControl)
    // =========================================================

    default List<User> findByRole(RbacCatalog.RoleView role) {
        if (role == null || role.getRoleName() == null) {
            return List.of();
        }
        return findAll().stream()
                .filter(u -> RbacCatalog.hasRole(u, role.getRoleName()))
                .toList();
    }

    default List<User> findByRole_RoleId(Integer roleId) {
        if (roleId == null) {
            return List.of();
        }
        RbacCatalog.RoleDef def = RbacCatalog.findRoleById(roleId.longValue());
        if (def == null) {
            return List.of();
        }
        return findAll().stream()
                .filter(u -> RbacCatalog.hasRole(u, def.getCode()))
                .toList();
    }

    default List<User> findActiveReceptionistsAndAdminsByBranch(Long branchId) {
        return findByStatusIgnoreCase("ACTIVE").stream()
                .filter(u -> RbacCatalog.hasRole(u, "ADMIN", "LE_TAN", "RECEPTIONIST"))
                .filter(u -> u.getBranch() == null
                        || branchId == null
                        || branchId.equals(u.getBranch().getBranchId()))
                .toList();
    }

    default List<User> findActiveAdminUsers() {
        return findAll().stream()
                .filter(RbacCatalog::isAdmin)
                .toList();
    }

    default List<User> findByRole_RoleIdNot(Integer roleId) {
        if (roleId == null) {
            return findAll();
        }
        RbacCatalog.RoleDef def = RbacCatalog.findRoleById(roleId.longValue());
        if (def == null) {
            return findAll();
        }
        return findAll().stream()
                .filter(u -> !RbacCatalog.hasRole(u, def.getCode()))
                .toList();
    }

    default List<User> findByEmailContainingAndRole_RoleId(String email, Integer roleId) {
        String kw = email == null ? "" : email.toLowerCase();
        return findByRole_RoleId(roleId).stream()
                .filter(u -> u.getEmail() != null && u.getEmail().toLowerCase().contains(kw))
                .toList();
    }

    default List<User> findByEmailContainingAndRole_RoleIdNot(String email, Integer roleId) {
        String kw = email == null ? "" : email.toLowerCase();
        return findByRole_RoleIdNot(roleId).stream()
                .filter(u -> u.getEmail() != null && u.getEmail().toLowerCase().contains(kw))
                .toList();
    }

    // =========================================================
    // 3. TÌM KIẾM, LỌC VÀ PHÂN TRANG TÀI KHOẢN
    // =========================================================

    @Query("""
            SELECT DISTINCT u
            FROM User u
            LEFT JOIN FETCH u.branch b
            LEFT JOIN u.patientProfiles p
            LEFT JOIN StaffProfile sp ON sp.user = u
            WHERE (
                    :keyword = ''
                    OR LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%'))
                    OR LOWER(COALESCE(p.fullName, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                    OR LOWER(COALESCE(sp.fullName, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                    OR LOWER(COALESCE(u.email, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                    OR COALESCE(u.phoneNumber, '') LIKE CONCAT('%', :keyword, '%')
                )
              AND (:branchId IS NULL OR b.branchId = :branchId)
              AND LOWER(u.username) <> 'admin'
            ORDER BY u.userId DESC
            """)
    List<User> searchNonAdminUsersRaw(
            @Param("keyword") String keyword,
            @Param("branchId") Long branchId);

    default Page<User> searchUsers(
            String keyword,
            Integer roleId,
            Boolean active,
            Long branchId,
            UserType userType,
            Pageable pageable) {
        return searchUsersInBranches(keyword, roleId, active, branchId, null, userType, pageable);
    }

    default Page<User> searchUsersInBranches(
            String keyword,
            Integer roleId,
            Boolean active,
            Long branchId,
            Collection<Long> allowedBranchIds,
            UserType userType,
            Pageable pageable) {
        return searchUsersInBranches(keyword, roleId, active, branchId, allowedBranchIds, userType, false, pageable);
    }

    default Page<User> searchUsersInBranches(
            String keyword,
            Integer roleId,
            Boolean active,
            Long branchId,
            Collection<Long> allowedBranchIds,
            UserType userType,
            boolean excludeAdminAccounts,
            Pageable pageable) {
        return searchUsersInBranches(keyword, roleId, active, branchId, allowedBranchIds, userType, excludeAdminAccounts, null, pageable);
    }

    default Page<User> searchUsersInBranches(
            String keyword,
            Integer roleId,
            Boolean active,
            Long branchId,
            Collection<Long> allowedBranchIds,
            UserType userType,
            boolean excludeAdminAccounts,
            java.util.Map<Long, java.util.Set<Long>> staffBranchesByUserId,
            Pageable pageable) {
        String kw = keyword == null ? "" : keyword.trim();
        RbacCatalog.RoleDef roleDef = roleId != null ? RbacCatalog.findRoleById(roleId.longValue()) : null;

        List<User> filtered = searchNonAdminUsersRaw(kw, null).stream()
                .filter(u -> !RbacCatalog.isRootAdmin(u))
                .filter(u -> !excludeAdminAccounts || !RbacCatalog.isAdmin(u))
                .filter(u -> {
                    java.util.Set<Long> userBranches = new java.util.LinkedHashSet<>(RbacCatalog.getManagedBranchIds(u));
                    if (u.getBranch() != null && u.getBranch().getBranchId() != null) {
                        userBranches.add(u.getBranch().getBranchId());
                    }
                    if (staffBranchesByUserId != null && u.getUserId() != null) {
                        java.util.Set<Long> sb = staffBranchesByUserId.get(u.getUserId());
                        if (sb != null) {
                            userBranches.addAll(sb);
                        }
                    }
                    if (branchId != null && !userBranches.contains(branchId)) {
                        return false;
                    }
                    if (allowedBranchIds == null) {
                        return true;
                    }
                    if (RbacCatalog.isSystemAdmin(u)) {
                        return false;
                    }
                    return userBranches.stream().anyMatch(allowedBranchIds::contains);
                })
                .filter(u -> active == null || active.equals(u.getIsActive()))
                .filter(u -> userType == null || userType == u.getUserType())
                .filter(u -> roleId == null || (roleDef != null && RbacCatalog.hasRole(u, roleDef.getCode())))
                .toList();

        if (pageable == null || pageable.isUnpaged()) {
            return new PageImpl<>(filtered);
        }
        int start = (int) pageable.getOffset();
        if (start >= filtered.size()) {
            return new PageImpl<>(List.of(), pageable, filtered.size());
        }
        int end = Math.min(start + pageable.getPageSize(), filtered.size());
        return new PageImpl<>(filtered.subList(start, end), pageable, filtered.size());
    }

    // =========================================================
    // 4. TÌM TÀI KHOẢN ĐẦU TIÊN THEO TÊN VAI TRÒ
    // =========================================================

    default User findFirstByRole_RoleNameAndIsActiveOrderByUserIdAsc(String roleName, Boolean isActive) {
        return findAll().stream()
                .filter(u -> RbacCatalog.hasRole(u, roleName))
                .filter(u -> isActive == null || isActive.equals(u.getIsActive()))
                .min(Comparator.comparing(User::getUserId))
                .orElse(null);
    }

    default User findFirstByRole_RoleName(String roleName) {
        return findAll().stream()
                .filter(u -> RbacCatalog.hasRole(u, roleName))
                .min(Comparator.comparing(User::getUserId))
                .orElse(null);
    }

    // =========================================================
    // 5. KIỂM TRA QUYỀN & VAI TRÒ TĨNH (RbacCatalog)
    // =========================================================

    default boolean hasActiveAdminRole(Long userId) {
        if (userId == null) return false;
        return findById(userId).map(RbacCatalog::isAdmin).orElse(false);
    }

    default boolean isSystemAdmin(Long userId) {
        if (userId == null) return false;
        return findById(userId).map(RbacCatalog::isSystemAdmin).orElse(false);
    }

    default java.util.Set<Long> findManagedBranchIds(Long userId) {
        if (userId == null) return java.util.Set.of();
        return findById(userId).map(RbacCatalog::getManagedBranchIds).orElse(java.util.Set.of());
    }

    default List<String> findActiveRoleNamesByUserId(Long userId) {
        if (userId == null) return List.of();
        return findById(userId)
                .filter(RbacCatalog::isUserActive)
                .map(RbacCatalog::getEffectiveRoleCodes)
                .orElse(List.of());
    }

    default boolean hasActiveFinanceRole(Long userId) {
        if (userId == null) return false;
        return findById(userId).map(RbacCatalog::hasFinanceAccess).orElse(false);
    }

    default boolean hasActiveAccountManagementRole(Long userId) {
        if (userId == null) return false;
        return findById(userId).map(RbacCatalog::hasAccountManagementAccess).orElse(false);
    }

    default boolean hasActiveSupplierManagementRole(Long userId) {
        if (userId == null) return false;
        return findById(userId).map(RbacCatalog::hasInventoryAccess).orElse(false);
    }

    default Optional<User> findByIdWithRolesAndPermissions(Long userId) {
        return userId == null ? Optional.empty() : findById(userId);
    }

    default List<String> findActivePermissionCodesByUserId(Long userId) {
        if (userId == null) return List.of();
        return findById(userId)
                .map(u -> (List<String>) new ArrayList<>(RbacCatalog.getEffectivePermissions(u)))
                .orElse(List.of());
    }

    default boolean hasActivePermission(Long userId, String permissionCode) {
        if (userId == null || permissionCode == null) return false;
        return findById(userId)
                .map(u -> RbacCatalog.hasPermission(u, permissionCode))
                .orElse(false);
    }

    default boolean hasActiveWarehouseAssignment(Long userId, Long branchId) {
        return countActiveWarehouseAssignments(userId, branchId) > 0L;
    }

    default Long countActiveWarehouseAssignments(Long userId, Long branchId) {
        if (userId == null || branchId == null) return 0L;
        return findById(userId)
                .filter(RbacCatalog::isUserActive)
                .filter(u -> RbacCatalog.hasRole(u, "QUAN_LY_KHO"))
                .filter(u -> u.getBranch() != null && branchId.equals(u.getBranch().getBranchId()))
                .map(u -> 1L)
                .orElse(0L);
    }

    default Long countActiveInventoryPermissionForBranch(Long userId, Long branchId) {
        if (userId == null || branchId == null) return 0L;
        return findById(userId)
                .filter(RbacCatalog::isUserActive)
                .filter(RbacCatalog::hasInventoryAccess)
                .filter(u -> RbacCatalog.isSystemAdmin(u)
                        || (u.getBranch() != null && branchId.equals(u.getBranch().getBranchId()))
                        || RbacCatalog.getManagedBranchIds(u).contains(branchId))
                .map(u -> 1L)
                .orElse(0L);
    }

    @Query("SELECT u FROM User u WHERE u.accessControl IS NOT NULL")
    List<User> findUsersWithAccessControl();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.userId = :userId")
    Optional<User> findByIdForUpdate(@Param("userId") Long userId);
}
