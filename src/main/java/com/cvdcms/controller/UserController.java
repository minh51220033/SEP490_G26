package com.cvdcms.controller;

import com.cvdcms.DTO.UserRegisterDTO;
import com.cvdcms.DTO.FinancialReportDTO;
import com.cvdcms.DTO.OperationalReportDTO;
import com.cvdcms.DTO.ReportDashboardDTO;
import com.cvdcms.DTO.ReportFilterDTO;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.PrimaryRole;
import com.cvdcms.entity.enums.TokenType;
import com.cvdcms.entity.vo.UserAccessControlVO;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.repository.PatientProfileRepository;
import com.cvdcms.security.RbacCatalog;
import com.cvdcms.service.EmailService;
import com.cvdcms.service.ReportService;
import org.springframework.format.annotation.DateTimeFormat;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;

import jakarta.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * [Phân hệ]: Xác thực người dùng, Cổng khách hàng & Dashboard quản trị (/home)
 * [Vai trò]: Controller xử lý đăng nhập, đăng ký, quên mật khẩu bằng OTP, đăng xuất, điều hướng trang chủ cổng khách hàng và tích hợp màn hình Dashboard báo cáo thực thu trừ hoàn/vận hành cho Quản trị viên tại /home.
 */
@Controller
public class UserController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EmailService emailService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PatientProfileRepository patientProfileRepository;

    @Autowired
    private StaffProfileRepository staffProfileRepository;

    @Autowired(required = false)
    private ReportService reportService;

    @Autowired(required = false)
    private BranchRepository branchRepository;

    @Autowired(required = false)
    private com.cvdcms.service.CustomerPortalService customerPortalService;

    @Autowired(required = false)
    private com.cvdcms.service.ServiceCatalogService serviceCatalogService;

    /**
     * [Hàm hỗ trợ]: Xác định chi nhánh đang hoạt động áp dụng trên cổng khách hàng (ưu tiên chi nhánh gắn trên tài khoản, chi nhánh ưa thích trong hồ sơ bệnh nhân mặc định hoặc chi nhánh đã chọn trong session).
     */
    private Branch resolveUserPortalBranch(HttpSession session, List<Branch> activeBranches) {
        if (session == null) {
            return null;
        }
        if (session.getAttribute("loggedInUser") instanceof User sessionUser && sessionUser.getUserId() != null) {
            User dbUser = userRepository.findById(sessionUser.getUserId()).orElse(sessionUser);
            if (dbUser != null && dbUser.getBranch() != null && Boolean.TRUE.equals(dbUser.getBranch().getIsActive())) {
                return dbUser.getBranch();
            }
            PatientProfile defaultProfile = patientProfileRepository
                    .findFirstByUser_UserIdAndIsDefaultTrue(sessionUser.getUserId())
                    .orElse(null);
            if (defaultProfile != null
                    && defaultProfile.getPreferredBranch() != null
                    && Boolean.TRUE.equals(defaultProfile.getPreferredBranch().getIsActive())) {
                return defaultProfile.getPreferredBranch();
            }
        }
        Object selectedBranchIdObj = session.getAttribute("selectedPortalBranchId");
        if (selectedBranchIdObj instanceof Long selectedId && activeBranches != null) {
            for (Branch b : activeBranches) {
                if (selectedId.equals(b.getBranchId())) {
                    return b;
                }
            }
        }
        return null;
    }

    /**
     * [Hàm hỗ trợ]: Nạp dữ liệu trang chủ cổng khách hàng không cần phiên đăng nhập (gọi lại bản đầy đủ với session = null).
     */
    private String populateCustomerPortalHome(Model model) {
        return populateCustomerPortalHome(model, null);
    }

    /**
     * [Chức năng]: Nạp đầy đủ dữ liệu hiển thị cho trang chủ Cổng khách hàng (portal/home).
     * [Mục đích]: Tải danh sách chi nhánh đang hoạt động, hotline liên hệ theo cơ sở, danh mục và dịch vụ nổi bật, khuyến mãi đang chạy, bác sĩ tiêu biểu và tin tức mới nhất từ CustomerPortalService và ServiceCatalogService.
     */
    private String populateCustomerPortalHome(Model model, HttpSession session) {
        model.addAttribute("activeNav", "home");
        if (customerPortalService != null) {
            List<Branch> branches = customerPortalService.getActiveBranches();
            Branch currentBranch = resolveUserPortalBranch(session, branches);
            Long targetBranchId = currentBranch != null ? currentBranch.getBranchId() : null;

            boolean isLoggedIn = session != null && session.getAttribute("loggedInUser") != null;
            String effectivePhone = "0987654321";
            if (isLoggedIn || currentBranch != null) {
                Branch phoneBranch = currentBranch != null ? currentBranch : customerPortalService.getPrimaryBranch();
                if (phoneBranch != null && phoneBranch.getPhone() != null && !phoneBranch.getPhone().isBlank()) {
                    effectivePhone = phoneBranch.getPhone().trim();
                }
            }

            List<Service> allPortalServices = customerPortalService.getFeaturedServices(Integer.MAX_VALUE);
            List<Service> topFeatured = allPortalServices.size() <= 5
                    ? allPortalServices
                    : allPortalServices.subList(0, 5);
            List<Service> bookingServices = allPortalServices.stream()
                    .filter(s -> Boolean.TRUE.equals(s.getIsBookableOnline()))
                    .sorted(java.util.Comparator.comparing(
                            s -> s.getServiceName() == null ? "" : s.getServiceName(),
                            String.CASE_INSENSITIVE_ORDER))
                    .toList();

            model.addAttribute("currentPortalBranch", currentBranch);
            model.addAttribute("effectiveContactPhone", effectivePhone);
            model.addAttribute("categories", serviceCatalogService != null ? serviceCatalogService.getActiveCategories() : List.of());
            model.addAttribute("portalServices", allPortalServices);
            model.addAttribute("bookingServices", bookingServices);
            model.addAttribute("featuredServices", topFeatured);
            model.addAttribute("servicePromotions", customerPortalService.getActiveServicePromotionsMap(targetBranchId));
            model.addAttribute("featuredDoctors", customerPortalService.getFeaturedDoctors(4, targetBranchId));
            model.addAttribute("allDoctors", customerPortalService.getPublicDoctors(null, null, null));
            model.addAttribute("latestNews", customerPortalService.getLatestPublishedNews(4, targetBranchId));
            model.addAttribute("branches", branches);
        } else {
            model.addAttribute("currentPortalBranch", null);
            model.addAttribute("effectiveContactPhone", "0987654321");
            model.addAttribute("categories", List.of());
            model.addAttribute("portalServices", List.of());
            model.addAttribute("bookingServices", List.of());
            model.addAttribute("featuredServices", List.of());
            model.addAttribute("servicePromotions", java.util.Map.of());
            model.addAttribute("featuredDoctors", List.of());
            model.addAttribute("allDoctors", List.of());
            model.addAttribute("latestNews", List.of());
            model.addAttribute("branches", List.of());
        }
        return "portal/home";
    }

    /**
     * [Hàm hỗ trợ]: Kiểm tra danh sách vai trò của người dùng có chứa ít nhất một vai trò nhân sự nội bộ (khác vai trò bệnh nhân BENH_NHAN/PATIENT) hay không.
     */
    private boolean hasStaffRole(List<String> roleNames) {
        if (roleNames == null) {
            return false;
        }
        for (String r : roleNames) {
            if (r == null) continue;
            String norm = r.trim().toUpperCase(Locale.ROOT);
            if (!"BENH_NHAN".equals(norm) && !"ROLE_BENH_NHAN".equals(norm)
                    && !"PATIENT".equals(norm) && !"ROLE_PATIENT".equals(norm)) {
                return true;
            }
        }
        return false;
    }

    // =====================================================
    // BIỂU THỨC KIỂM TRA DỮ LIỆU ĐẦU VÀO
    // =====================================================

    // Username: 4–50 ký tự, bắt đầu bằng chữ hoặc số.
    // Cho phép chữ cái, chữ số, dấu chấm, gạch dưới và gạch ngang.
    private static final Pattern USERNAME_PATTERN =
            Pattern.compile("^[A-Za-z0-9][A-Za-z0-9._-]{3,49}$");

    // Email: kiểm tra cấu trúc cơ bản và phần tên miền.
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile(
                    "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
            );

    // Số điện thoại Việt Nam: bắt đầu bằng 0, tổng cộng 10 hoặc 11 chữ số.
    private static final Pattern PHONE_PATTERN =
            Pattern.compile("^0\\d{9,10}$");

    // OTP: chính xác 6 chữ số.
    private static final Pattern OTP_PATTERN =
            Pattern.compile("^\\d{6}$");

    // =====================================================
    // QUẢN LÝ VÒNG ĐỜI REFRESH TOKEN (TokenType.REFRESH)
    // =====================================================

    /**
     * [Chức năng]: Thu hồi các Refresh Token cũ và cấp phát Refresh Token mới có thời hạn 24 giờ cho phiên đăng nhập.
     * [Mục đích]: Đảm bảo bảo mật vòng đời phiên đăng nhập bằng cách đánh dấu đã sử dụng toàn bộ TokenType.REFRESH cũ của user, lưu token mới vào bảng tokens và ghi vào HttpSession.
     */
    private RbacCatalog.TokenView issueNewRefreshToken(User user, HttpSession session) {
        if (user == null || user.getUserId() == null) {
            return null;
        }
        String rawToken = UUID.randomUUID().toString();
        LocalDateTime expiresAt = LocalDateTime.now().plusHours(24);
        user.setRefreshTokenHash(RbacCatalog.hashToken(rawToken));
        user.setTokenExpiresAt(expiresAt);
        userRepository.save(user);

        RbacCatalog.TokenView transientToken = new RbacCatalog.TokenView();
        transientToken.setToken(rawToken);
        transientToken.setTokenType(TokenType.REFRESH);
        transientToken.setIsUsed(false);
        transientToken.setExpiryDate(expiresAt);
        transientToken.setUser(user);

        if (session != null) {
            session.setAttribute("refreshToken", rawToken);
            session.setAttribute("refreshTokenExpiry", expiresAt);
        }
        return transientToken;
    }

    /**
     * [Hàm hỗ trợ]: Thu hồi toàn bộ Refresh Token của tài khoản khi đăng xuất hoặc đổi mật khẩu.
     */
    private void revokeAllRefreshTokens(User user) {
        if (user == null || user.getUserId() == null) {
            return;
        }
        user.setRefreshTokenHash(null);
        user.setTokenExpiresAt(null);
        userRepository.save(user);
    }

    // =====================================================
    // CHE EMAIL
    // =====================================================

    /**
     * [Hàm hỗ trợ]: Che bớt phần tên trước ký tự @ của địa chỉ email để hiển thị an toàn trên màn hình xác thực OTP quên mật khẩu.
     */
    private String maskEmail(String email) {

        if (email == null || !email.contains("@")) {
            return "";
        }

        int atIndex = email.indexOf("@");

        String prefix = email.substring(0, atIndex);
        String domain = email.substring(atIndex);

        if (prefix.length() <= 2) {
            return prefix.charAt(0) + "****" + domain;
        }

        return prefix.substring(0, 2)
                + "********"
                + domain;
    }



    /**
     * [Chức năng]: Hiển thị trang đích Cổng khách hàng (GET / hoặc GET /portal).
     * [Mục đích]: Nếu đã đăng nhập, đồng bộ lại thông tin tài khoản, vai trò và hồ sơ bệnh nhân mặc định từ CSDL vào session/model rồi nạp dữ liệu trang chủ portal/home.
     */
    @GetMapping({"/", "/portal"})
    public String customerPortalLanding(HttpSession session, Model model) {
        Object loggedInUser = session != null ? session.getAttribute("loggedInUser") : null;
        if (loggedInUser instanceof User sessionUser && sessionUser.getUserId() != null) {
            User user = userRepository.findById(sessionUser.getUserId()).orElse(null);
            if (user != null && Boolean.TRUE.equals(user.getIsActive())) {
                session.setAttribute("loggedInUser", user);
                List<String> roleNames = user.getRoles() != null
                        ? user.getRoles().stream().map(RbacCatalog.RoleView::getRoleName).toList()
                        : List.of();
                session.setAttribute("roleNames", roleNames);
                model.addAttribute("roleNames", roleNames);
                PatientProfile defaultProfile = patientProfileRepository
                        .findFirstByUser_UserIdAndIsDefaultTrue(user.getUserId())
                        .orElse(null);
                if (defaultProfile != null) {
                    model.addAttribute("defaultPatientProfile", defaultProfile);
                    session.setAttribute("defaultPatientProfile", defaultProfile);
                }
            }
        }
        return populateCustomerPortalHome(model, session);
    }


    /**
     * [Chức năng]: Điều hướng trang chủ chính sau đăng nhập và hiển thị Dashboard quản trị tích hợp cho Admin (GET /home).
     * [Mục đích]: Kiểm tra phiên đăng nhập, trạng thái hoạt động của tài khoản và vai trò, đồng bộ danh sách vai trò/mã quyền/tên hiển thị/cơ sở vào session; điều hướng về portal/home nếu là bệnh nhân hoặc xem chế độ portal, ngược lại hiển thị user/home và gọi populateAdminDashboard nếu là Admin để tải báo cáo tổng quan, báo cáo tài chính thực thu trừ hoàn và vận hành theo bộ lọc chi nhánh/ngày.
     */
    @GetMapping("/home")
    public String home(
            @RequestParam(value = "view", required = false) String view,
            @RequestParam(value = "branchId", required = false) Long branchId,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "tab", required = false, defaultValue = "overview") String tab,
            HttpSession session,
            Model model
    ) {
        if (session == null || !(session.getAttribute("loggedInUser") instanceof User)) {
            return populateCustomerPortalHome(model);
        }

        // 1. Kiểm tra người dùng đã đăng nhập chưa
        Object loggedInUser = session.getAttribute("loggedInUser");

        if (!(loggedInUser instanceof User)) {
            return "redirect:/login";
        }

        User sessionUser = (User) loggedInUser;

        // 2. Lấy thông tin tài khoản mới nhất từ database
        User user = userRepository.findById(sessionUser.getUserId())
                .orElse(null);

        if (user == null || !Boolean.TRUE.equals(user.getIsActive())) {
            session.invalidate();
            return "redirect:/login";
        }

        // Kiểm tra vai trò của tài khoản có đang hoạt động hay không
        boolean hasActiveRole = user.getRoles() != null && user.getRoles().stream()
                .anyMatch(r -> r != null && Boolean.TRUE.equals(r.getIsActive()));
        if (!hasActiveRole && !isAdmin(user)) {
            session.invalidate();
            return "redirect:/login";
        }

        // Cập nhật tài khoản mới nhất vào session
        session.setAttribute("loggedInUser", user);
        session.setAttribute("username", user.getUsername());

        // 3. Lấy danh sách vai trò và tập quyền tĩnh của tài khoản
        List<String> roleNames = user.getRoles()
                .stream()
                .map(RbacCatalog.RoleView::getRoleName)
                .toList();
        List<String> permissionCodes = userRepository.findActivePermissionCodesByUserId(user.getUserId());

        session.setAttribute("roleNames", roleNames);
        session.setAttribute("permissionCodes", permissionCodes);
        model.addAttribute("roleNames", roleNames);
        model.addAttribute("permissionCodes", permissionCodes);
        boolean isAdmin = userRepository.hasActiveAdminRole(user.getUserId());
        session.setAttribute("isAdmin", isAdmin);
        model.addAttribute("isAdmin", isAdmin);

        // 4. Tên hiển thị mặc định là username
        String displayName = user.getUsername();

        // 5. Khởi tạo giá trị mặc định cho hồ sơ và cơ sở (ưu tiên context GlobalBranchControllerAdvice / session)
        model.addAttribute("defaultPatientProfile", null);
        Object adviceBranchName = model.getAttribute("currentBranchName");
        String currentBranchName = (adviceBranchName instanceof String bn && !bn.isBlank())
                ? bn
                : (session.getAttribute("currentBranchName") instanceof String sbn && !sbn.isBlank()
                    ? sbn
                    : (user.getBranch() != null && user.getBranch().getBranchName() != null ? user.getBranch().getBranchName() : (isAdmin ? "Toàn hệ thống" : "Chưa xác định cơ sở")));

        Object adviceBranchAddress = model.getAttribute("currentBranchAddress");
        String currentBranchAddress = (adviceBranchAddress instanceof String ba && !ba.isBlank())
                ? ba
                : (session.getAttribute("currentBranchAddress") instanceof String sba && !sba.isBlank()
                    ? sba
                    : (user.getBranch() != null && user.getBranch().getAddress() != null ? user.getBranch().getAddress() : ""));

        // 6. Nếu là nhân sự/bác sĩ/admin có hồ sơ nhân sự, ưu tiên lấy tên nhân sự
        StaffProfile staffProfile = staffProfileRepository.findByUser_UserId(user.getUserId()).orElse(null);
        if (staffProfile != null && staffProfile.getFullName() != null && !staffProfile.getFullName().isBlank()) {
            displayName = staffProfile.getFullName();
        }

        // 7. Tìm hồ sơ bệnh nhân mặc định của tài khoản
        PatientProfile defaultProfile =
                patientProfileRepository
                        .findFirstByUser_UserIdAndIsDefaultTrue(user.getUserId())
                        .orElse(null);

        if (defaultProfile != null) {

            // Truyền hồ sơ mặc định sang HTML để lấy avatarUrl
            model.addAttribute("defaultPatientProfile", defaultProfile);
            session.setAttribute("defaultPatientProfile", defaultProfile);

            // Nếu có họ tên, dùng họ tên làm tên hiển thị
            if (defaultProfile.getFullName() != null
                    && !defaultProfile.getFullName().isBlank()) {
                displayName = defaultProfile.getFullName();
            }

            // Lấy cơ sở ưu tiên từ hồ sơ mặc định nếu người dùng chưa chọn cơ sở cụ thể
            Branch branch = defaultProfile.getPreferredBranch();

            if (branch != null && adviceBranchName == null) {
                if (branch.getBranchName() != null && !branch.getBranchName().isBlank()) {
                    currentBranchName = branch.getBranchName();
                }
                if (branch.getAddress() != null && !branch.getAddress().isBlank()) {
                    currentBranchAddress = branch.getAddress();
                }
            }
        }

        model.addAttribute("displayName", displayName);
        model.addAttribute("currentBranchName", currentBranchName);
        model.addAttribute("currentBranchAddress", currentBranchAddress);
        session.setAttribute("displayName", displayName);
        session.setAttribute("currentBranchName", currentBranchName);
        session.setAttribute("currentBranchAddress", currentBranchAddress);

        if (!hasStaffRole(roleNames) || "portal".equalsIgnoreCase(view)) {
            return populateCustomerPortalHome(model, session);
        }

        boolean isSystemAdmin = RbacCatalog.isSystemAdmin(user);
        boolean isUnrestrictedAdmin = RbacCatalog.isUnrestrictedAdmin(user);
        boolean isAccountant = hasAccountantRole(roleNames);
        boolean canViewOverviewTab = isUnrestrictedAdmin || hasPermissionCode(permissionCodes, "FINANCE_REPORTS");
        boolean canViewFinancialTab = isUnrestrictedAdmin || hasPermissionCode(permissionCodes, "REPORT_FINANCIAL");
        boolean canViewDebtsTab = isUnrestrictedAdmin || hasPermissionCode(permissionCodes, "REPORT_DEBTS");
        boolean canViewOperationalTab = isUnrestrictedAdmin || hasPermissionCode(permissionCodes, "REPORT_OPERATIONAL");
        boolean hasAnyReportTab = canViewOverviewTab || canViewFinancialTab || canViewDebtsTab || canViewOperationalTab;
        boolean showHomeDashboard = isAdmin || isAccountant;

        model.addAttribute("isSystemAdmin", isSystemAdmin);
        model.addAttribute("isUnrestrictedAdmin", isUnrestrictedAdmin);
        model.addAttribute("isAccountant", isAccountant);
        model.addAttribute("showHomeDashboard", showHomeDashboard);
        model.addAttribute("canViewOverviewTab", canViewOverviewTab);
        model.addAttribute("canViewFinancialTab", canViewFinancialTab);
        model.addAttribute("canViewDebtsTab", canViewDebtsTab);
        model.addAttribute("canViewOperationalTab", canViewOperationalTab);
        model.addAttribute("hasAnyReportTab", hasAnyReportTab);

        if (showHomeDashboard) {
            populateHomeDashboard(
                    model, session, user, staffProfile,
                    isAdmin, isSystemAdmin, isAccountant,
                    canViewOverviewTab, canViewFinancialTab, canViewDebtsTab, canViewOperationalTab,
                    hasAnyReportTab, permissionCodes,
                    branchId, startDate, endDate, tab
            );
        }

        return "user/home";
    }

    private boolean hasAccountantRole(List<String> roleNames) {
        if (roleNames == null) return false;
        for (String r : roleNames) {
            if (r == null) continue;
            String norm = r.trim().toUpperCase(Locale.ROOT);
            if ("KE_TOAN".equals(norm) || "ROLE_KE_TOAN".equals(norm)
                    || "ACCOUNTANT".equals(norm) || "ROLE_ACCOUNTANT".equals(norm)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasPermissionCode(List<String> permissionCodes, String code) {
        if (permissionCodes == null || code == null) return false;
        for (String p : permissionCodes) {
            if (p != null && code.equalsIgnoreCase(p.trim())) {
                return true;
            }
        }
        return false;
    }

    private String resolveAllowedReportTab(
            String requestedTab,
            boolean canOverview,
            boolean canFinancial,
            boolean canDebts,
            boolean canOperational
    ) {
        String norm = requestedTab != null ? requestedTab.trim().toLowerCase(Locale.ROOT) : "overview";
        if ("overview".equals(norm) && canOverview) return "overview";
        if ("financial".equals(norm) && canFinancial) return "financial";
        if ("debts".equals(norm) && canDebts) return "debts";
        if ("operational".equals(norm) && canOperational) return "operational";
        if (canOverview) return "overview";
        if (canFinancial) return "financial";
        if (canDebts) return "debts";
        if (canOperational) return "operational";
        return "overview";
    }

    /**
     * [Chức năng]: Nạp toàn bộ dữ liệu Dashboard tổng quan (Admin & Kế toán), khóa chặt phạm vi chi nhánh theo phân quyền.
     * [Mục đích]: Admin toàn hệ thống được xem toàn chuỗi hoặc lọc 1 cơ sở; Admin chi nhánh & Kế toán chỉ xem dữ liệu trong danh sách chi nhánh được phân công (chống IDOR).
     */
    private void populateHomeDashboard(
            Model model,
            HttpSession session,
            User user,
            StaffProfile staffProfile,
            boolean isAdmin,
            boolean isSystemAdmin,
            boolean isAccountant,
            boolean canViewOverviewTab,
            boolean canViewFinancialTab,
            boolean canViewDebtsTab,
            boolean canViewOperationalTab,
            boolean hasAnyReportTab,
            List<String> permissionCodes,
            Long branchId,
            LocalDate startDate,
            LocalDate endDate,
            String tab
    ) {
        model.addAttribute("activeMenu", "home");
        if (reportService == null) {
            return;
        }

        List<Branch> allowedBranches;
        Long effectiveBranchId = null;
        Collection<Long> resolvedBranchIds;

        if (isSystemAdmin) {
            allowedBranches = branchRepository != null
                    ? branchRepository.findByIsActiveTrueOrderByBranchNameAsc()
                    : List.of();
            effectiveBranchId = branchId;
            if (effectiveBranchId == null && session != null) {
                Object sId = session.getAttribute("currentBranchId");
                if (sId instanceof Long sid && sid > 0) {
                    effectiveBranchId = sid;
                }
            }
            resolvedBranchIds = (effectiveBranchId != null && effectiveBranchId > 0)
                    ? List.of(effectiveBranchId)
                    : null;
        } else {
            java.util.LinkedHashSet<Long> allowedIdSet = new java.util.LinkedHashSet<>(RbacCatalog.getManagedBranchIds(user));
            if (staffProfile != null) {
                allowedIdSet.addAll(staffProfile.getActiveBranchIds());
            }
            if (user.getBranch() != null && user.getBranch().getBranchId() != null) {
                allowedIdSet.add(user.getBranch().getBranchId());
            }
            if (allowedIdSet.isEmpty()) {
                model.addAttribute("branches", List.of());
                model.addAttribute("selectedBranchId", null);
                model.addAttribute("warningMessage", "Tài khoản chưa được phân công cơ sở làm việc hợp lệ. Vui lòng liên hệ Quản trị viên.");
                return;
            }
            allowedBranches = branchRepository != null
                    ? branchRepository.findAllById(allowedIdSet).stream()
                        .sorted(java.util.Comparator.comparing(
                                b -> b.getBranchName() != null ? b.getBranchName() : "",
                                String.CASE_INSENSITIVE_ORDER))
                        .toList()
                    : List.of();

            if (branchId != null && branchId > 0) {
                if (allowedIdSet.contains(branchId)) {
                    effectiveBranchId = branchId;
                } else {
                    model.addAttribute("warningMessage", "Bạn chỉ được xem số liệu tại các cơ sở được phân công.");
                }
            }
            if (effectiveBranchId == null && session != null) {
                Object sId = session.getAttribute("currentBranchId");
                if (sId instanceof Long sid && allowedIdSet.contains(sid)) {
                    effectiveBranchId = sid;
                }
            }
            if (effectiveBranchId == null && allowedBranches.size() == 1) {
                effectiveBranchId = allowedBranches.get(0).getBranchId();
            }
            resolvedBranchIds = (effectiveBranchId != null && effectiveBranchId > 0)
                    ? List.of(effectiveBranchId)
                    : new java.util.ArrayList<>(allowedIdSet);
        }

        LocalDate safeEnd = (endDate != null) ? endDate : LocalDate.now();
        LocalDate safeStart = (startDate != null) ? startDate : safeEnd.withDayOfMonth(1);
        if (safeStart.isAfter(safeEnd)) {
            safeStart = safeEnd.withDayOfMonth(1);
            model.addAttribute("warningMessage", "Ngày bắt đầu không được lớn hơn ngày kết thúc. Hệ thống đã tự động điều chỉnh về đầu tháng.");
        }

        String branchDisplayName = resolveBranchDisplayName(effectiveBranchId, allowedBranches, isSystemAdmin);
        String resolvedTab = resolveAllowedReportTab(tab, canViewOverviewTab, canViewFinancialTab, canViewDebtsTab, canViewOperationalTab);

        if (hasAnyReportTab) {
            ReportDashboardDTO dashboard = reportService.getDashboardReport(resolvedBranchIds, safeStart, safeEnd, branchDisplayName);
            FinancialReportDTO financial = reportService.getFinancialReport(resolvedBranchIds, safeStart, safeEnd);
            OperationalReportDTO operational = reportService.getOperationalReport(resolvedBranchIds, safeStart, safeEnd);
            model.addAttribute("dashboard", dashboard);
            model.addAttribute("financial", financial);
            model.addAttribute("operational", operational);
        } else if (isAccountant && (hasPermissionCode(permissionCodes, "FINANCE_DEBT") || hasPermissionCode(permissionCodes, "FINANCE_DASHBOARD"))) {
            FinancialReportDTO financial = reportService.getFinancialReport(resolvedBranchIds, safeStart, safeEnd);
            model.addAttribute("financial", financial);
        }

        if (isAdmin) {
            long todayAppointments = reportService.countTodayAppointments(resolvedBranchIds, LocalDate.now());
            long waitingPatients = reportService.countWaitingPatients(resolvedBranchIds, LocalDate.now());
            model.addAttribute("todayAppointments", todayAppointments);
            model.addAttribute("waitingPatients", waitingPatients);
        }
        if (isAccountant) {
            long waitingPaymentVisits = reportService.countWaitingPaymentVisits(resolvedBranchIds);
            long pendingSalaryAdvances = reportService.countPendingSalaryAdvances(resolvedBranchIds);
            model.addAttribute("waitingPaymentVisits", waitingPaymentVisits);
            model.addAttribute("pendingSalaryAdvances", pendingSalaryAdvances);
        }

        ReportFilterDTO filter = new ReportFilterDTO();
        filter.setBranchId(effectiveBranchId);
        filter.setStartDate(safeStart);
        filter.setEndDate(safeEnd);
        filter.setTab(resolvedTab);

        model.addAttribute("filter", filter);
        model.addAttribute("branches", allowedBranches);
        model.addAttribute("selectedBranchId", effectiveBranchId);
        model.addAttribute("branchDisplayName", branchDisplayName);
        model.addAttribute("activeTab", resolvedTab);
    }

    /**
     * [Hàm hỗ trợ]: Lấy tên chi nhánh hiển thị tương ứng với branchId đang lọc trên Dashboard quản trị.
     */
    private String resolveBranchDisplayName(Long branchId, List<Branch> allowedBranches, boolean isSystemAdmin) {
        if (branchId != null && branchId > 0 && allowedBranches != null) {
            return allowedBranches.stream()
                    .filter(b -> b.getBranchId().equals(branchId))
                    .map(Branch::getBranchName)
                    .findFirst()
                    .orElse("Chi nhánh " + branchId);
        }
        if (isSystemAdmin) {
            return "Toàn bộ hệ thống";
        }
        if (allowedBranches != null && allowedBranches.size() == 1) {
            return allowedBranches.get(0).getBranchName();
        }
        int count = allowedBranches != null ? allowedBranches.size() : 0;
        return "Các cơ sở được phân công (" + count + " cơ sở)";
    }

    // =====================================================
    // LOGIN - GET
    // =====================================================

    /**
     * [Chức năng]: Hiển thị trang đăng nhập hệ thống (GET /login).
     * [Mục đích]: Chuyển thông báo tạm (notification) từ HttpSession sang Model nếu có (ví dụ sau khi đổi mật khẩu thành công) và trả về view user/login.
     */
    @GetMapping("/login")
    public String showLoginForm(
            HttpSession session,
            Model model) {

        Object notification =
                session.getAttribute("notification");

        if (notification != null) {

            model.addAttribute(
                    "notification",
                    notification
            );

            session.removeAttribute("notification");
        }

        return "user/login";
    }


    // =====================================================
    // LOGIN - POST
    // =====================================================

    /**
     * [Chức năng]: Xử lý xác thực đăng nhập tài khoản người dùng (POST /login).
     * [Mục đích]: Kiểm tra tên đăng nhập, trạng thái khóa tài khoản, vai trò còn hoạt động, đối chiếu mật khẩu BCrypt; cập nhật lastLoginAt, cấp Refresh Token, nạp thông tin tài khoản/vai trò/quyền vào session và tự động gắn hồ sơ bệnh nhân mặc định hoặc điều hướng hoàn thiện hồ sơ (/profile/complete) đối với tài khoản bệnh nhân.
     */
    @PostMapping("/login")
    public String processLogin(
            @RequestParam("username") String username,
            @RequestParam("password") String password,
            HttpSession session,
            Model model) {

        // ---------------------------------------------
        // USERNAME
        // ---------------------------------------------

        username = username == null
                ? ""
                : username.trim();


        // ---------------------------------------------
        // CHECK INPUT
        // ---------------------------------------------

        if (username.isEmpty() ||
                password == null ||
                password.isEmpty()) {

            model.addAttribute(
                    "error",
                    "Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu."
            );

            return "user/login";
        }


        // ---------------------------------------------
        // FIND USER
        // ---------------------------------------------

        Optional<User> userOpt =
                userRepository.findByUsername(username);


        // ---------------------------------------------
        // USER NOT FOUND
        // ---------------------------------------------

        if (userOpt.isEmpty()) {

            model.addAttribute(
                    "error",
                    "Tên đăng nhập hoặc mật khẩu không đúng!"
            );

            return "user/login";
        }


        User user = userOpt.get();


        // ---------------------------------------------
        // CHECK ACTIVE
        // ---------------------------------------------

        if (user.getIsActive() == null ||
                !user.getIsActive()) {

            model.addAttribute(
                    "error",
                    "Tài khoản của bạn đã bị khóa. Vui lòng liên hệ quản trị viên."
            );

            return "user/login";
        }

        // ---------------------------------------------
        // CHECK ROLE ACTIVE (Chặn tài khoản thuộc vai trò đã bị ngừng hoạt động)
        // ---------------------------------------------
        boolean hasActiveRole = false;
        String inactiveRoleName = null;

        if (user.getRoles() != null && !user.getRoles().isEmpty()) {
            for (RbacCatalog.RoleView r : user.getRoles()) {
                if (r != null) {
                    if (Boolean.TRUE.equals(r.getIsActive())) {
                        hasActiveRole = true;
                        break;
                    } else if (inactiveRoleName == null) {
                        inactiveRoleName = r.getDisplayName() != null ? r.getDisplayName() : r.getRoleName();
                    }
                }
            }
        }

        if (!hasActiveRole && !isAdmin(user)) {
            String roleMsg = (inactiveRoleName != null)
                    ? "Vai trò của bạn (" + inactiveRoleName + ") đã bị tạm ngưng hoạt động trên toàn hệ thống. Vui lòng liên hệ Quản trị viên."
                    : "Tài khoản của bạn chưa được kích hoạt vai trò hợp lệ. Vui lòng liên hệ Quản trị viên.";
            model.addAttribute("error", roleMsg);
            return "user/login";
        }


        // ---------------------------------------------
        // CHECK PASSWORD - BCrypt
        // ---------------------------------------------

        if (!passwordEncoder.matches(
                password,
                user.getPassword())) {

            model.addAttribute(
                    "error",
                    "Tên đăng nhập hoặc mật khẩu không đúng!"
            );

            return "user/login";
        }



        // =============================================
        // ĐĂNG NHẬP THÀNH CÔNG
        // =============================================

        // Ghi nhận thời điểm đăng nhập gần nhất.
        user.setLastLoginAt(LocalDateTime.now());
        user = userRepository.save(user);

        // Xóa trạng thái cơ sở tạm từ phiên trước (nếu có) để luôn đồng bộ mới theo DB của tài khoản
        session.removeAttribute("selectedPortalBranchId");
        session.removeAttribute("currentBranchName");
        session.removeAttribute("currentBranchAddress");
        session.removeAttribute("currentBranchId");
        session.removeAttribute("defaultPatientProfile");

        session.setAttribute("loggedInUser", user);
        session.setAttribute("username", user.getUsername());
        if (user.getBranch() != null && Boolean.TRUE.equals(user.getBranch().getIsActive())) {
            session.setAttribute("selectedPortalBranchId", user.getBranch().getBranchId());
            session.setAttribute("currentBranchName", user.getBranch().getBranchName());
        }

        // Cấp phát Refresh Token mới cho phiên đăng nhập
        issueNewRefreshToken(user, session);

        // Lưu tên các vai trò và tập quyền tĩnh vào session.
        session.setAttribute(
                "roleNames",
                user.getRoles()
                        .stream()
                        .map(RbacCatalog.RoleView::getRoleName)
                        .toList()
        );
        session.setAttribute(
                "permissionCodes",
                userRepository.findActivePermissionCodesByUserId(user.getUserId())
        );
        session.setAttribute(
                "isAdmin",
                userRepository.hasActiveAdminRole(user.getUserId())
        );

        // Hồ sơ bệnh nhân chỉ là điều kiện vào portal của tài khoản bệnh nhân.
        if (user.getRoles().stream().noneMatch(role ->
                "BENH_NHAN".equalsIgnoreCase(role.getRoleName()))) {
            return "redirect:/home";
        }

        // =============================================
        // KIỂM TRA HỒ SƠ CƠ BẢN CHO TÀI KHOẢN BỆNH NHÂN
        // =============================================

        boolean hasDefaultProfile =
                patientProfileRepository
                        .existsByUser_UserIdAndIsDefaultTrue(
                                user.getUserId()
                        );

        if (!hasDefaultProfile) {
            List<PatientProfile> existingProfiles =
                    patientProfileRepository
                            .findByUser_UserIdOrderByIsDefaultDescProfileIdDesc(
                                    user.getUserId()
                            );
            if (!existingProfiles.isEmpty()) {
                PatientProfile primaryProfile = existingProfiles.get(0);
                primaryProfile.setIsDefault(true);
                patientProfileRepository.save(primaryProfile);
                hasDefaultProfile = true;
            }
        }

        if (!hasDefaultProfile) {
            return "redirect:/profile/complete";
        }

        // Đã có hồ sơ mặc định thì vào trang chính.
        return "redirect:/home";

    }

    // =====================================================
    // REGISTER - GET
    // =====================================================

    /**
     * [Chức năng]: Hiển thị biểu mẫu đăng ký tài khoản bệnh nhân mới (GET /register).
     * [Mục đích]: Khởi tạo đối tượng UserRegisterDTO rỗng trong Model và trả về trang user/register.
     */
    @GetMapping("/register")
    public String showRegisterForm(Model model) {

        model.addAttribute(
                "registerDTO",
                new UserRegisterDTO()
        );

        return "user/register";
    }


    // =====================================================
    // REGISTER - POST
    // =====================================================

    /**
     * [Chức năng]: Xử lý đăng ký tài khoản bệnh nhân mới và tự động đăng nhập (POST /register).
     * [Mục đích]: Kiểm tra hợp lệ định dạng và trùng lặp username, mật khẩu, email, số điện thoại; gán vai trò BENH_NHAN, mã hóa mật khẩu BCrypt, tự động liên kết hồ sơ bệnh nhân đã tạo tại quầy theo số điện thoại nếu có, cấp Refresh Token vào session và chuyển về /home hoặc /profile/complete.
     */
    @PostMapping("/register")
    public String processRegister(
            @ModelAttribute("registerDTO")
            UserRegisterDTO dto,
            Model model,
            HttpSession session) {

        // -----------------------------
        // USERNAME
        // -----------------------------

        // Chuẩn hóa username, không cho phép giá trị null.
        String username = dto.getUsername() == null
                ? ""
                : dto.getUsername().trim();

        // Kiểm tra bắt buộc và định dạng username.
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            model.addAttribute(
                    "error",
                    "Tên đăng nhập phải từ 4 đến 50 ký tự, "
                            + "bắt đầu bằng chữ hoặc số và chỉ chứa "
                            + "chữ cái, chữ số, dấu chấm, gạch dưới "
                            + "hoặc gạch ngang."
            );

            model.addAttribute("registerDTO", dto);
            return "user/register";
        }

        // Kiểm tra username đã tồn tại.
        if (userRepository.findByUsername(username).isPresent()) {
            model.addAttribute(
                    "error",
                    "Tên đăng nhập đã tồn tại. Vui lòng chọn tên khác."
            );

            model.addAttribute("registerDTO", dto);
            return "user/register";
        }


        // -----------------------------
        // PASSWORD
        // -----------------------------

        String password = dto.getPassword();

        if (password == null ||
                password.length() < 8 ||
                password.length() > 64) {

            model.addAttribute(
                    "error",
                    "Mật khẩu phải từ 8 đến 64 ký tự."
            );

            return "user/register";
        }


        // -----------------------------
        // CONFIRM PASSWORD
        // -----------------------------

        String confirmPassword =
                dto.getConfirmPassword();

        if (!password.equals(confirmPassword)) {

            model.addAttribute(
                    "error",
                    "Mật khẩu xác minh không khớp."
            );

            return "user/register";
        }


        // -----------------------------
        // EMAIL
        // -----------------------------
        String email = dto.getEmail() == null
                ? ""
                : dto.getEmail().trim().toLowerCase(Locale.ROOT);

        if (email.isEmpty()
                || email.length() > 254
                || !EMAIL_PATTERN.matcher(email).matches()) {

            model.addAttribute("error", "Email không hợp lệ.");
            model.addAttribute("registerDTO", dto);
            return "user/register";
        }

        // -----------------------------
        // PHONE
        // -----------------------------
        String phoneNumber = dto.getPhoneNumber() == null
                ? ""
                : dto.getPhoneNumber().trim();

        if (!PHONE_PATTERN.matcher(phoneNumber).matches()) {
            model.addAttribute(
                    "error",
                    "Số điện thoại phải bắt đầu bằng số 0 "
                            + "và gồm 10 hoặc 11 chữ số."
            );

            model.addAttribute("registerDTO", dto);
            return "user/register";
        }

        // -----------------------------
        // KIỂM TRA TRÙNG DỮ LIỆU
        // -----------------------------
        if (userRepository.existsByEmail(email)) {
            model.addAttribute(
                    "error",
                    "Email đã được sử dụng. Vui lòng nhập email khác."
            );

            model.addAttribute("registerDTO", dto);
            return "user/register";
        }

        if (userRepository.existsByPhoneNumber(phoneNumber)) {
            model.addAttribute(
                    "error",
                    "Số điện thoại đã được sử dụng. Vui lòng nhập số khác."
            );

            model.addAttribute("registerDTO", dto);
            return "user/register";
        }

        // =============================================
        // TẠO TÀI KHOẢN BỆNH NHÂN (primary_role = PATIENT)
        // =============================================

        User user = new User();

        user.setUsername(username);

        // Mật khẩu luôn được mã hóa bằng BCrypt.
        user.setPassword(passwordEncoder.encode(password));

        user.setEmail(email);
        user.setPhoneNumber(phoneNumber);
        user.setStatus("ACTIVE");
        user.setPrimaryRole(PrimaryRole.PATIENT);
        user.setLastLoginAt(LocalDateTime.now());

        user = userRepository.save(user);

        // Tự động tìm kiếm và liên kết hồ sơ bệnh nhân đã được tạo trước đó tại quầy lễ tân (dựa theo Số điện thoại)
        boolean hasLinkedProfile = false;
        if (phoneNumber != null && !phoneNumber.isBlank() && patientProfileRepository != null) {
            List<PatientProfile> unlinkedProfiles = patientProfileRepository.findByPhoneNumber(phoneNumber);
            for (PatientProfile profile : unlinkedProfiles) {
                if (profile.getUser() == null) {
                    profile.setUser(user);
                    if (!hasLinkedProfile && (profile.getIsDefault() == null || !profile.getIsDefault())) {
                        profile.setIsDefault(true);
                    }
                    patientProfileRepository.save(profile);
                    hasLinkedProfile = true;
                }
            }
        }

        // =============================================
        // ĐĂNG NHẬP NGAY SAU KHI ĐĂNG KÝ
        // =============================================

        session.setAttribute("loggedInUser", user);
        session.setAttribute("username", user.getUsername());

        issueNewRefreshToken(user, session);

        List<String> roleNames = user.getRoles()
                .stream()
                .map(RbacCatalog.RoleView::getRoleName)
                .toList();

        session.setAttribute("roleNames", roleNames);
        session.setAttribute(
                "permissionCodes",
                userRepository.findActivePermissionCodesByUserId(user.getUserId())
        );

        if (hasLinkedProfile) {
            session.setAttribute(
                    "notification",
                    "Đăng ký tài khoản thành công! Hồ sơ khám bệnh tại phòng khám của bạn đã được tự động liên kết."
            );
            return "redirect:/home";
        }

        session.setAttribute(
                "notification",
                "Đăng ký tài khoản thành công. Vui lòng hoàn thiện hồ sơ."
        );

        // URL này cần khớp với @GetMapping trong ProfileController.
        return "redirect:/profile/complete";

    }


    // =====================================================
    // FORGOT PASSWORD - GET
    // =====================================================

    /**
     * [Chức năng]: Hiển thị trang yêu cầu đặt lại mật khẩu (GET /forgot-password).
     * [Mục đích]: Trả về giao diện user/forgot-password để người dùng nhập tên đăng nhập nhận mã OTP qua email.
     */
    @GetMapping("/forgot-password")
    public String showForgotPasswordPage() {

        return "user/forgot-password";
    }


    // =====================================================
    // FORGOT PASSWORD - POST
    // =====================================================

    /**
     * [Chức năng]: Xử lý yêu cầu quên mật khẩu và gửi mã OTP 6 chữ số qua email (POST /forgot-password).
     * [Mục đích]: Tìm tài khoản theo username, sinh mã OTP ngẫu nhiên bằng SecureRandom có hiệu lực 5 phút, lưu TokenType.OTP vào bảng tokens, gửi email qua EmailService (có fallback dev hint nếu lỗi SMTP), lưu thông tin phiên đặt lại mật khẩu và chuyển sang /verify-otp.
     */
    @PostMapping("/forgot-password")
    public String processForgotPassword(
            @RequestParam("username") String username,
            HttpSession session,
            Model model) {

        username = username == null
                ? ""
                : username.trim();

        if (username.isEmpty()) {

            model.addAttribute(
                    "error",
                    "Vui lòng nhập tên đăng nhập."
            );

            return "user/forgot-password";
        }


        Optional<User> userOpt =
                userRepository.findByUsername(username);

        if (userOpt.isEmpty()) {

            model.addAttribute(
                    "error",
                    "Nếu tài khoản tồn tại, hệ thống sẽ gửi mã OTP đến email đã đăng ký."
            );

            return "user/forgot-password";
        }


        User user = userOpt.get();

        String email = user.getEmail();


        if (email == null || email.isBlank()) {

            model.addAttribute(
                    "error",
                    "Nếu tài khoản tồn tại, hệ thống sẽ gửi mã OTP đến email đã đăng ký."
            );

            return "user/forgot-password";
        }


        // =================================================
        // TẠO OTP BẰNG SECURE RANDOM
        // =================================================

        SecureRandom secureRandom =
                new SecureRandom();

        int otpNumber =
                secureRandom.nextInt(1_000_000);

        String otp =
                String.format(
                        "%06d",
                        otpNumber
                );


        // =================================================
        // TẠO TOKEN OTP TRONG access_control_json
        // =================================================

        List<UserAccessControlVO.ActiveTokenInfo> tokens = user.getOrCreateAccessControl().getOrCreateActiveTokens();
        for (UserAccessControlVO.ActiveTokenInfo existing : tokens) {
            if ("OTP".equalsIgnoreCase(existing.getTokenType())) {
                existing.setUsed(true);
            }
        }
        tokens.add(UserAccessControlVO.ActiveTokenInfo.builder()
                .token(otp)
                .tokenType("OTP")
                .createdAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .used(false)
                .build());
        userRepository.save(user);


        // =================================================
        // GỬI EMAIL
        // =================================================

        String emailContent =
                "Xin chào,\n\n"
                        + "Bạn vừa yêu cầu đặt lại mật khẩu cho tài khoản: "
                        + username
                        + "\n\n"
                        + "Mã OTP của bạn là: "
                        + otp
                        + "\n\n"
                        + "Mã OTP có hiệu lực trong 5 phút "
                        + "và chỉ được sử dụng một lần.\n\n"
                        + "Nếu bạn không thực hiện yêu cầu này, "
                        + "vui lòng bỏ qua email này.\n\n"
                        + "Trân trọng,\n"
                        + "CV-DCMS";


        try {
            emailService.sendSimpleMail(
                    email,
                    "CV-DCMS - Mã OTP đặt lại mật khẩu",
                    emailContent
            );
        } catch (Exception e) {
            System.err.println("[OTP ERROR] Không thể gửi email qua SMTP: " + e.getMessage());
            System.out.println("==================================================================");
            System.out.println(">>> [OTP TEST / DEV FALLBACK] Mã OTP cho tài khoản [" + username + "] là: " + otp);
            System.out.println("==================================================================");
            session.setAttribute("otpDevHint", "Hệ thống chưa kết nối được máy chủ gửi mail SMTP. Mã OTP cho tài khoản của bạn là: " + otp);
        }


        // =================================================
        // LƯU THÔNG TIN RESET VÀO SESSION
        // =================================================

        session.setAttribute(
                "resetUsername",
                username
        );

        session.setAttribute(
                "maskedEmail",
                maskEmail(email)
        );


        return "redirect:/verify-otp";
    }


    // =====================================================
    // VERIFY OTP - GET
    // =====================================================

    /**
     * [Chức năng]: Hiển thị trang nhập mã xác thực OTP đặt lại mật khẩu (GET /verify-otp).
     * [Mục đích]: Kiểm tra phiên quên mật khẩu (resetUsername) trong session, truyền địa chỉ email đã che vào Model và trả về view user/verify-otp.
     */
    @GetMapping("/verify-otp")
    public String showVerifyOtpPage(
            HttpSession session,
            Model model) {

        String username =
                (String) session
                        .getAttribute("resetUsername");

        if (username == null) {

            return "redirect:/forgot-password";
        }

        model.addAttribute(
                "maskedEmail",
                session.getAttribute("maskedEmail")
        );

        Object otpDevHint = session.getAttribute("otpDevHint");
        if (otpDevHint != null) {
            model.addAttribute("otpDevHint", otpDevHint);
            session.removeAttribute("otpDevHint");
        }

        return "user/verify-otp";
    }


    // =====================================================
    // VERIFY OTP - POST
    // =====================================================

    /**
     * [Chức năng]: Kiểm tra và xác thực mã OTP 6 chữ số của người dùng (POST /verify-otp).
     * [Mục đích]: Xác thực định dạng OTP, đối chiếu bản ghi token chưa dùng và còn hạn trong TokenRepository, đánh dấu token đã sử dụng (xóa nếu hết hạn), đặt cờ resetVerified vào session và điều hướng sang /reset-password.
     */
    @PostMapping("/verify-otp")
    public String processVerifyOtp(
            @RequestParam("otp") String otp,
            HttpSession session,
            Model model) {

        String username =
                (String) session
                        .getAttribute("resetUsername");


        if (username == null) {

            return "redirect:/forgot-password";
        }


        otp = otp == null ? "" : otp.trim();

        if (!OTP_PATTERN.matcher(otp).matches()) {
            model.addAttribute("error", "Mã OTP phải gồm 6 chữ số.");
            model.addAttribute(
                    "maskedEmail",
                    session.getAttribute("maskedEmail")
            );

            return "user/verify-otp";
        }


        User user =
                userRepository
                        .findByUsername(username)
                        .orElse(null);


        if (user == null) {

            return "redirect:/forgot-password";
        }


        List<UserAccessControlVO.ActiveTokenInfo> activeTokens = user.getAccessControl() != null
                && user.getAccessControl().getActiveTokens() != null
                ? user.getAccessControl().getActiveTokens()
                : List.of();

        UserAccessControlVO.ActiveTokenInfo matchedToken = null;
        for (int idx = activeTokens.size() - 1; idx >= 0; idx--) {
            UserAccessControlVO.ActiveTokenInfo t = activeTokens.get(idx);
            if (t != null && "OTP".equalsIgnoreCase(t.getTokenType()) && otp.equals(t.getToken())) {
                matchedToken = t;
                break;
            }
        }

        if (matchedToken == null || Boolean.TRUE.equals(matchedToken.getUsed())) {

            model.addAttribute(
                    "error",
                    "Mã OTP không hợp lệ hoặc đã được sử dụng."
            );

            model.addAttribute(
                    "maskedEmail",
                    session.getAttribute("maskedEmail")
            );

            return "user/verify-otp";
        }

        if (matchedToken.getExpiresAt() == null ||
                matchedToken.getExpiresAt().isBefore(LocalDateTime.now())) {

            matchedToken.setUsed(true);
            userRepository.save(user);

            model.addAttribute(
                    "error",
                    "Mã OTP đã hết hạn. Vui lòng yêu cầu mã mới."
            );

            model.addAttribute(
                    "maskedEmail",
                    session.getAttribute("maskedEmail")
            );

            return "user/verify-otp";
        }

        // Đánh dấu OTP đã sử dụng
        matchedToken.setUsed(true);
        userRepository.save(user);

        session.setAttribute(
                "resetVerified",
                true
        );


        return "redirect:/reset-password";
    }


    // =====================================================
    // RESET PASSWORD - GET
    // =====================================================


    /**
     * [Chức năng]: Hiển thị trang đặt mật khẩu mới sau khi đã xác thực OTP (GET /reset-password).
     * [Mục đích]: Bắt buộc tồn tại resetUsername và cờ resetVerified = true trong session, nếu không chuyển ngược về /forgot-password.
     */
    @GetMapping("/reset-password")
    public String showResetPasswordPage(
            HttpSession session) {

        String username =
                (String) session
                        .getAttribute("resetUsername");

        Boolean verified =
                (Boolean) session
                        .getAttribute("resetVerified");


        if (username == null ||
                !Boolean.TRUE.equals(verified)) {

            return "redirect:/forgot-password";
        }


        return "user/reset-password";
    }


    // =====================================================
    // RESET PASSWORD - POST
    // =====================================================

    /**
     * [Chức năng]: Lưu mật khẩu mới sau xác thực OTP và thu hồi toàn bộ phiên đăng nhập cũ (POST /reset-password).
     * [Mục đích]: Kiểm tra cờ resetVerified, hợp lệ độ dài và khớp mật khẩu xác nhận, mã hóa BCrypt cập nhật User, thu hồi toàn bộ Refresh Token cũ qua revokeAllRefreshTokens, xóa thuộc tính reset khỏi session và chuyển hướng về /login.
     */
    @PostMapping("/reset-password")
    public String processResetPassword(
            @RequestParam("newPassword")
            String newPassword,

            @RequestParam("confirmPassword")
            String confirmPassword,

            HttpSession session,
            Model model) {


        String username =
                (String) session
                        .getAttribute("resetUsername");

        Boolean verified =
                (Boolean) session
                        .getAttribute("resetVerified");


        if (username == null ||
                !Boolean.TRUE.equals(verified)) {

            return "redirect:/forgot-password";
        }


        // =================================================
        // PASSWORD
        // =================================================

        if (newPassword == null ||
                newPassword.length() < 8 ||
                newPassword.length() > 64) {

            model.addAttribute(
                    "error",
                    "Mật khẩu mới phải từ 8 đến 64 ký tự."
            );

            return "user/reset-password";
        }


        if (confirmPassword == null
                || !newPassword.equals(confirmPassword)) {

            model.addAttribute(
                    "error",
                    "Mật khẩu xác minh không khớp."
            );

            return "user/reset-password";
        }


        // =================================================
        // TÌM USER
        // =================================================

        User user =
                userRepository
                        .findByUsername(username)
                        .orElse(null);


        if (user == null) {

            return "redirect:/login";
        }


        // =================================================
        // ĐỔI PASSWORD & THU HỒI REFRESH TOKEN CŨ
        // =================================================

        user.setPassword(
                passwordEncoder.encode(
                        newPassword
                )
        );

        userRepository.save(user);
        revokeAllRefreshTokens(user);


        // =================================================
        // XÓA SESSION RESET
        // =================================================

        session.removeAttribute(
                "resetUsername"
        );

        session.removeAttribute(
                "maskedEmail"
        );

        session.removeAttribute(
                "resetVerified"
        );


        session.setAttribute(
                "notification",
                "Đổi mật khẩu thành công! Vui lòng đăng nhập bằng mật khẩu mới."
        );


        return "redirect:/login";
    }


    // ================= ĐĂNG XUẤT =================

    /**
     * [Chức năng]: Đăng xuất tài khoản người dùng khỏi hệ thống (POST /logout).
     * [Mục đích]: Thu hồi tất cả Refresh Token đang hoạt động của tài khoản, hủy HttpSession hiện tại và điều hướng về trang /login.
     */
    @PostMapping("/logout")
    public String logout(HttpSession session) {
        Object loggedInUser = session.getAttribute("loggedInUser");
        if (loggedInUser instanceof User user) {
            revokeAllRefreshTokens(user);
        }
        session.invalidate();

        return "redirect:/login";
    }

    /**
     * [Hàm hỗ trợ]: Kiểm tra đối tượng User có sở hữu vai trò ADMIN hoặc ROLE_ADMIN trong danh sách vai trò hay không.
     */
    private boolean isAdmin(User user) {
        if (user == null || user.getRoles() == null) {
            return false;
        }
        return user.getRoles().stream()
                .filter(Objects::nonNull)
                .map(RbacCatalog.RoleView::getRoleName)
                .filter(Objects::nonNull)
                .anyMatch(n -> n.equalsIgnoreCase("ADMIN") || n.equalsIgnoreCase("ROLE_ADMIN"));
    }

}
