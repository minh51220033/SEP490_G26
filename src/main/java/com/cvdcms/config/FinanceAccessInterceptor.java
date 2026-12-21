package com.cvdcms.config;

import com.cvdcms.entity.User;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * [Phân hệ]: Tài chính & Kế toán - Phân quyền truy cập
 * [Vai trò]: Bộ chặn (HandlerInterceptor) kiểm soát đăng nhập, quyền hạn tài chính và phạm vi chi nhánh cho toàn bộ trang và API tài chính.
 */
@Component
public class FinanceAccessInterceptor implements HandlerInterceptor {

    private final UserRepository userRepository;
    private final StaffProfileRepository staffProfileRepository;
    private BranchRepository branchRepository;

    /**
     * [Hàm hỗ trợ]: Khởi tạo interceptor với repository người dùng và hồ sơ nhân sự.
     */
    public FinanceAccessInterceptor(
            UserRepository userRepository,
            StaffProfileRepository staffProfileRepository
    ) {
        this.userRepository = userRepository;
        this.staffProfileRepository = staffProfileRepository;
    }

    /**
     * [Hàm hỗ trợ]: Tiêm phụ thuộc BranchRepository (tùy chọn) phục vụ mở rộng kiểm tra chi nhánh.
     */
    @Autowired(required = false)
    public void setBranchRepository(BranchRepository branchRepository) {
        this.branchRepository = branchRepository;
    }

    /**
     * [Chức năng]: Kiểm tra xác thực đăng nhập, trạng thái tài khoản, quyền tài chính và phạm vi chi nhánh trước khi cho phép vào controller tài chính.
     * [Mục đích]: Chặn truy cập trái phép vào các trang và API tài chính; Admin được toàn quyền mọi chi nhánh (`isFinanceAdmin = true`), trong khi Thu ngân/Kế toán bắt buộc có vai trò/quyền tài chính hợp lệ, chỉ thao tác trong các chi nhánh đang được phân công (`ACTIVE` hoặc chi nhánh gốc) trên cả query param `branchId` lẫn path `/branches/{branchId}`, và bị chặn cấu hình hoa hồng hoặc duyệt tạm ứng nếu thiếu quyền tương ứng.
     */
    @Override
    public boolean preHandle(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler
    ) throws IOException {

        String uri = request.getRequestURI();
        boolean isApi = uri.contains("/api/") || "XMLHttpRequest".equals(request.getHeader("X-Requested-With"));

        HttpSession session = request.getSession(false);

        // 1. Kiểm tra đăng nhập
        if (session == null || !(session.getAttribute("loggedInUser") instanceof User sessionUser)) {
            if (isApi) {
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Vui lòng đăng nhập để truy cập tài nguyên tài chính.");
            } else {
                response.sendRedirect(request.getContextPath() + "/login");
            }
            return false;
        }

        Long userId = sessionUser.getUserId();
        if (userId == null || userId <= 0) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Thông tin tài khoản không hợp lệ.");
            return false;
        }

        // 2. Kiểm tra tài khoản còn hoạt động trong Database
        User dbUser = userRepository.findById(userId).orElse(null);
        if (dbUser == null || !Boolean.TRUE.equals(dbUser.getIsActive()) || !"ACTIVE".equalsIgnoreCase(dbUser.getStatus())) {
            if (isApi) {
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Tài khoản không tồn tại hoặc đã bị khóa.");
            } else {
                response.sendRedirect(request.getContextPath() + "/login");
            }
            return false;
        }

        // 3. Kiểm tra vai trò hoặc quyền hạn phân hệ Tài chính trực tiếp từ bản ghi dbUser vừa tải (không truy vấn lặp lại bảng users)
        boolean isAdmin = com.cvdcms.security.RbacCatalog.isAdmin(dbUser);
        List<String> userRoles = com.cvdcms.security.RbacCatalog.isUserActive(dbUser)
                ? com.cvdcms.security.RbacCatalog.getEffectiveRoleCodes(dbUser)
                : List.of();
        // Đồng bộ lại session ngay để phản ánh tức thì nếu tài khoản vừa bị đổi vai trò
        session.setAttribute("loggedInUser", dbUser);
        session.setAttribute("isAdmin", isAdmin);
        if (userRoles != null) {
            session.setAttribute("roleNames", userRoles);
        }
        boolean hasFinancePermission = com.cvdcms.security.RbacCatalog.hasPermission(dbUser, "INVOICE_VIEW")
                || com.cvdcms.security.RbacCatalog.hasPermission(dbUser, "INVOICE_CREATE")
                || com.cvdcms.security.RbacCatalog.hasPermission(dbUser, "PAYMENT_COLLECT")
                || com.cvdcms.security.RbacCatalog.hasPermission(dbUser, "REFUND_MANAGE")
                || com.cvdcms.security.RbacCatalog.hasPermission(dbUser, "FINANCE_DASHBOARD")
                || com.cvdcms.security.RbacCatalog.hasPermission(dbUser, "FINANCE_DEBT")
                || com.cvdcms.security.RbacCatalog.hasPermission(dbUser, "FINANCE_DEPOSIT")
                || com.cvdcms.security.RbacCatalog.hasPermission(dbUser, "FINANCE_EXPENSES")
                || com.cvdcms.security.RbacCatalog.hasPermission(dbUser, "FINANCE_PAYROLL")
                || com.cvdcms.security.RbacCatalog.hasPermission(dbUser, "FINANCE_PAYROLL_ADVANCES")
                || com.cvdcms.security.RbacCatalog.hasPermission(dbUser, "FINANCE_COMMISSION_CONFIG")
                || com.cvdcms.security.RbacCatalog.hasPermission(dbUser, "FINANCE_OWNER_DISTRIBUTIONS");
        boolean isUnrestrictedAdmin = com.cvdcms.security.RbacCatalog.isUnrestrictedAdmin(dbUser);
        boolean isFinanceRole = isUnrestrictedAdmin || hasFinancePermission || com.cvdcms.security.RbacCatalog.hasFinanceAccess(dbUser);

        if (!isFinanceRole) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Bạn không có quyền truy cập phân hệ Tài chính & Kế toán.");
            return false;
        }

        // 4. Chỉ Admin toàn hệ thống (primary_branch_id == null hoặc root 'admin') mới xem mọi chi nhánh;
        // Admin chi nhánh, Kế toán & Thu ngân phải tuân theo chi nhánh được phân công / trực thuộc.
        boolean isSystemAdmin = isAdmin && com.cvdcms.security.RbacCatalog.isSystemAdmin(dbUser);
        if (isSystemAdmin) {
            request.setAttribute("isFinanceAdmin", Boolean.TRUE);
            return true;
        } else {
            java.util.LinkedHashSet<Long> mergedBranchIds = new java.util.LinkedHashSet<>();
            com.cvdcms.entity.StaffProfile staffProfile = staffProfileRepository.findByUserUserId(userId).orElse(null);
            if (staffProfile != null && staffProfile.hasExplicitBranchAssignments()) {
                mergedBranchIds.addAll(staffProfile.getActiveBranchIds());
            } else {
                if (staffProfile != null) {
                    mergedBranchIds.addAll(staffProfile.getActiveBranchIds());
                }
                if (dbUser.getBranch() != null && dbUser.getBranch().getBranchId() != null) {
                    mergedBranchIds.add(dbUser.getBranch().getBranchId());
                }
                mergedBranchIds.addAll(com.cvdcms.security.RbacCatalog.getManagedBranchIds(dbUser));
            }
            List<Long> activeBranchIds = new ArrayList<>(mergedBranchIds);
            if (activeBranchIds.isEmpty()) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Tài khoản nhân viên chưa được phân công chi nhánh làm việc hợp lệ.");
                return false;
            }
            request.setAttribute("isFinanceAdmin", Boolean.FALSE);
            request.setAttribute("currentUserActiveBranchIds", activeBranchIds);

            // Chặn nhân sự chưa được cấp quyền can thiệp cấu hình hoa hồng hoặc duyệt/từ chối tạm ứng
            if ((uri.contains("/payroll/commission-config") || uri.contains("/payroll/config"))
                    && !isUnrestrictedAdmin
                    && !com.cvdcms.security.RbacCatalog.hasPermission(dbUser, "FINANCE_COMMISSION_CONFIG")) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Tài khoản của bạn không có quyền chỉnh sửa cấu hình hoa hồng.");
                return false;
            }
            if (uri.matches(".*/payroll/advances/[^/]+/(approve|reject).*")
                    && !isUnrestrictedAdmin
                    && !com.cvdcms.security.RbacCatalog.hasPermission(dbUser, "FINANCE_PAYROLL_ADVANCES")) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Tài khoản của bạn không có quyền duyệt tạm ứng lương.");
                return false;
            }

            // Kiểm tra tham số branchId nếu có trên URL hoặc form
            String branchIdParam = request.getParameter("branchId");
            if (branchIdParam != null && !branchIdParam.trim().isEmpty()) {
                try {
                    Long requestedBranchId = Long.parseLong(branchIdParam.trim());
                    if (!activeBranchIds.contains(requestedBranchId)) {
                        response.sendError(HttpServletResponse.SC_FORBIDDEN, "Bạn không có quyền truy cập dữ liệu tại chi nhánh ID: " + requestedBranchId);
                        return false;
                    }
                } catch (NumberFormatException ignored) {
                    // Để controller validate định dạng
                }
            }

            // Kiểm tra branchId trên Path variable dạng /branches/{branchId}
            java.util.regex.Matcher branchPathMatcher = java.util.regex.Pattern.compile(".*/branches/(\\d+).*").matcher(uri);
            if (branchPathMatcher.matches()) {
                try {
                    Long pathBranchId = Long.parseLong(branchPathMatcher.group(1));
                    if (!activeBranchIds.contains(pathBranchId)) {
                        response.sendError(HttpServletResponse.SC_FORBIDDEN, "Bạn không có quyền truy cập dữ liệu tại chi nhánh ID: " + pathBranchId);
                        return false;
                    }
                } catch (NumberFormatException ignored) {}
            }
        }

        return true;
    }
}
