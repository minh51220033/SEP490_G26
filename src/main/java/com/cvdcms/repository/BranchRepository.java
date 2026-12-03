
package com.cvdcms.repository;

import com.cvdcms.entity.Branch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BranchRepository extends JpaRepository<Branch, Long> {

    // Kiểm tra mã chi nhánh đã tồn tại hay chưa.
    boolean existsByBranchCode(String branchCode);

    List<Branch> findByIsActiveTrue();

    // Lấy danh sách chi nhánh theo thứ tự tên (sort trên Java để tránh MySQL 8 Out of sort memory với 3 cột JSON).
    default List<Branch> findAllByOrderByBranchNameAsc() {
        List<Branch> list = new java.util.ArrayList<>(findAll());
        list.sort(java.util.Comparator.comparing(Branch::getBranchName, java.util.Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        return list;
    }

    // Lấy các chi nhánh đang hoạt động (sort trên Java để tránh MySQL 8 Out of sort memory với 3 cột JSON).
    default List<Branch> findByIsActiveTrueOrderByBranchNameAsc() {
        List<Branch> list = new java.util.ArrayList<>(findByIsActiveTrue());
        list.sort(java.util.Comparator.comparing(Branch::getBranchName, java.util.Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        return list;
    }

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Branch b WHERE b.branchId = :branchId")
    java.util.Optional<Branch> findByIdForUpdate(@Param("branchId") Long branchId);

    /**
     * Lấy danh sách chi nhánh đang hoạt động mà tài khoản được phép truy cập.
     *
     * ADMIN:
     * - Xem tất cả chi nhánh đang hoạt động.
     *
     * QUAN_LY_KHO:
     * - Chỉ xem chi nhánh được phân công.
     * - Phân công phải còn hiệu lực theo ngày và trạng thái.
     */
    @Query(value = """
    SELECT DISTINCT b.*
    FROM branches b
    WHERE b.is_active = 1
      AND (
          EXISTS (
              SELECT 1
              FROM users u
              WHERE u.user_id = :userId
                AND UPPER(u.status) = 'ACTIVE'
                AND UPPER(u.primary_role) IN ('ADMIN', 'ROLE_ADMIN')
                AND (u.primary_branch_id IS NULL OR LOWER(u.username) = 'admin')
          )
          OR EXISTS (
              SELECT 1
              FROM users u
              LEFT JOIN staff_profiles sp ON sp.user_id = u.user_id AND UPPER(sp.status) = 'ACTIVE'
              WHERE u.user_id = :userId
                AND UPPER(u.status) = 'ACTIVE'
                AND (
                    u.primary_branch_id = b.branch_id
                    OR sp.primary_branch_id = b.branch_id
                )
          )
      )
    ORDER BY b.branch_name ASC
    """, nativeQuery = true)
    List<Branch> findAccessibleBranchesByUserId(
            @Param("userId") Long userId
    );

    /**
     * Đếm tổng số bản ghi nghiệp vụ liên quan đến chi nhánh.
     * Dùng để kiểm tra xem chi nhánh có thể xóa an toàn khi tạo nhầm hay không.
     */
    @Query(value = """
        SELECT (
            (SELECT COUNT(*) FROM clinic_resources WHERE branch_id = :branchId) +
            (SELECT COUNT(*) FROM staff_profiles WHERE primary_branch_id = :branchId) +
            (SELECT COUNT(*) FROM staff_shifts WHERE branch_id = :branchId) +
            (SELECT COUNT(*) FROM appointments WHERE branch_id = :branchId) +
            (SELECT COUNT(*) FROM visits WHERE branch_id = :branchId) +
            (SELECT COUNT(*) FROM invoices WHERE branch_id = :branchId) +
            (SELECT COUNT(*) FROM financial_transactions WHERE branch_id = :branchId) +
            (SELECT COUNT(*) FROM treatment_plans WHERE branch_id = :branchId) +
            (SELECT COUNT(*) FROM queue_tickets WHERE branch_id = :branchId) +
            (SELECT COUNT(*) FROM inventory_batches WHERE branch_id = :branchId) +
            (SELECT COUNT(*) FROM stock_movements WHERE branch_id = :branchId) +
            (SELECT COUNT(*) FROM users WHERE primary_branch_id = :branchId)
        )
    """, nativeQuery = true)
    long countOperationalReferences(@Param("branchId") Long branchId);
}
