package com.cvdcms.security;

import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.PrimaryRole;
import com.cvdcms.entity.vo.UserAccessControlVO;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Danh mục RBAC tĩnh chuẩn (Static Role -> Permission Catalog) thay thế các bảng roles, permissions,
 * role_permissions, user_roles, user_permissions trong cv_dcms_v2_compact.sql.
 */
public final class RbacCatalog {

    public static final Set<String> ADMIN_EXCLUDED_PERMISSIONS = Set.of(
            "HR_MY_ATTENDANCE", "SCHEDULE_MY", "HR_LEAVE_REQUESTS"
    );

    /**
     * Các quyền quản trị hệ thống lõi chỉ dành riêng cho vai trò Quản trị viên (ADMIN),
     * không được phép gán cho các vai trò nghiệp vụ khác nhằm chống leo thang đặc quyền.
     */
    public static final Set<String> ADMIN_ONLY_PERMISSIONS = Set.of(
            "ACCOUNT_MANAGE", "ROLE_MANAGE", "BRANCH_MANAGE", "SYSTEM_AUDIT"
    );

    public static final Set<String> FINANCE_PERMISSION_CODES = Set.of(
            "INVOICE_VIEW", "INVOICE_CREATE", "PAYMENT_COLLECT", "REFUND_MANAGE",
            "FINANCE_DASHBOARD", "FINANCE_DEBT", "FINANCE_DEPOSIT", "FINANCE_EXPENSES",
            "FINANCE_PAYROLL", "FINANCE_PAYROLL_ADVANCES", "FINANCE_COMMISSION_CONFIG",
            "FINANCE_OWNER_DISTRIBUTIONS", "FINANCE_REPORTS"
    );

    public static final Set<String> INVENTORY_PERMISSION_CODES = Set.of(
            "INVENTORY_VIEW", "INVENTORY_MANAGE", "SUPPLIER_MANAGE",
            "INVENTORY_STOCK", "INVENTORY_BATCHES", "INVENTORY_RECEIPT",
            "INVENTORY_ISSUE", "INVENTORY_TRANSFER", "INVENTORY_MATERIALS",
            "INVENTORY_CATEGORIES", "LABO_SUPPLIERS"
    );

    public record PermissionDef(long id, String code, String module, String description) {}

    public static final class RoleDef {
        private final long id;
        private final String code;
        private final PrimaryRole primaryRole;
        private String displayName;
        private String description;
        private final boolean system;
        private volatile boolean active;
        private final Set<String> permissionCodes;

        public RoleDef(long id, String code, PrimaryRole primaryRole, String displayName,
                       String description, boolean system, boolean active, Collection<String> permissionCodes) {
            this.id = id;
            this.code = code.toUpperCase(Locale.ROOT);
            this.primaryRole = primaryRole;
            this.displayName = displayName;
            this.description = description;
            this.system = system;
            this.active = active;
            this.permissionCodes = ConcurrentHashMap.newKeySet();
            if (permissionCodes != null) {
                for (String p : permissionCodes) {
                    if (p != null && !p.isBlank()) {
                        this.permissionCodes.add(p.trim().toUpperCase(Locale.ROOT));
                    }
                }
            }
        }

        public long getId() { return id; }
        public String getCode() { return code; }
        public PrimaryRole getPrimaryRole() { return primaryRole; }
        public String getDisplayName() { return displayName; }
        public void setDisplayName(String displayName) { this.displayName = displayName; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public boolean isSystem() { return system; }
        public boolean isActive() { return active; }
        public void setActive(boolean active) { this.active = active; }
        public Set<String> getPermissionCodes() { return permissionCodes; }
    }

    private static final List<PermissionDef> PERMISSIONS = new ArrayList<>();
    private static final Map<String, PermissionDef> PERM_BY_CODE = new LinkedHashMap<>();
    private static final Map<Long, PermissionDef> PERM_BY_ID = new LinkedHashMap<>();

    private static final Map<String, RoleDef> ROLES_BY_CODE = new ConcurrentHashMap<>();
    private static final Map<Long, RoleDef> ROLES_BY_ID = new ConcurrentHashMap<>();
    private static final AtomicLong ROLE_ID_SEQ = new AtomicLong(100L);

    static {
        initPermissions();
        initDefaultRoles();
    }

    private RbacCatalog() {}

    private static void addPerm(long id, String code, String module, String description) {
        PermissionDef def = new PermissionDef(id, code, module, description);
        PERMISSIONS.add(def);
        PERM_BY_CODE.put(code.toUpperCase(Locale.ROOT), def);
        PERM_BY_ID.put(id, def);
    }

    private static void initPermissions() {
        long i = 1;
        // 1. RECEPTION
        addPerm(i++, "PATIENT_PROFILE_MANAGE", "RECEPTION", "Quản lý khách hàng: Tiếp nhận bệnh nhân & quản lý hồ sơ hành chính");
        addPerm(i++, "RECEPTION_MEMBERSHIPS", "RECEPTION", "Thẻ bệnh nhân: Tra cứu thẻ thành viên & điểm tích lũy");
        addPerm(i++, "APPOINTMENT_MANAGE", "RECEPTION", "Quản lý lịch hẹn: Xem danh sách, tạo & quản lý lịch hẹn khám");
        addPerm(i++, "RECEPTION_CHECKIN", "RECEPTION", "Tiếp đón & Check-in: Check-in bệnh nhân & phân luồng tiếp đón");
        addPerm(i++, "APPOINTMENT_VIEW", "RECEPTION", "Hàng chờ gọi số: Theo dõi hàng chờ khám tại phòng khám");
        addPerm(i++, "RECEPTION_DISPATCH", "RECEPTION", "Điều phối ghế nha (Lễ tân): Bảng Kanban điều phối bệnh nhân vào ghế khám");
        addPerm(i++, "CUSTOMER_CARE_MANAGE", "RECEPTION", "Chăm sóc khách hàng: Quản lý nhắc hẹn sau điều trị & CSKH");

        // 2. CLINICAL
        addPerm(i++, "CLINICAL_DAILY_VISITS", "CLINICAL", "Phiên khám & Chẩn đoán: Xem danh sách ca khám & thực hiện phiên khám");
        addPerm(i++, "CLINICAL_WORKFLOWS", "CLINICAL", "Quy trình kỹ thuật: Thiết lập & thực hiện quy trình kỹ thuật lâm sàng Bộ Y Tế");
        addPerm(i++, "CLINICAL_DISPATCH", "CLINICAL", "Điều phối ghế điều trị: Theo dõi & điều phối ca khám ghế nha");
        addPerm(i++, "PRESCRIPTION_WRITE", "CLINICAL", "Đơn thuốc & Dặn dò: Kê đơn thuốc & dặn dò bệnh nhân sau điều trị");
        addPerm(i++, "TREATMENT_PLAN_MANAGE", "CLINICAL", "Kế hoạch điều trị: Lập phác đồ điều trị nha khoa nhiều giai đoạn");
        addPerm(i++, "CLINICAL_PHOTOS", "CLINICAL", "Ảnh chụp lâm sàng: Xem & tải hình ảnh khoang miệng trước/sau điều trị");
        addPerm(i++, "CLINICAL_XRAY", "CLINICAL", "Phim X-quang NanoPix: Trình xem và đối chiếu ảnh chụp X-quang");
        addPerm(i++, "MEDICAL_RECORD_VIEW", "CLINICAL", "Hồ sơ bệnh án điện tử (EMR): Xem bệnh án điện tử EMR & lịch sử điều trị");
        addPerm(i++, "CLINICAL_LABO", "CLINICAL", "Phiếu đặt xưởng Labo: Quản lý phiếu gửi mẫu chế tác răng sứ");
        addPerm(i++, "LABO_SUPPLIERS", "CLINICAL", "Nhà cung cấp Labo: Quản lý danh sách đối tác xưởng gia công răng sứ");
        addPerm(i++, "LABO_PRICING", "CLINICAL", "Bảng giá Labo: Quản lý đơn giá gia công phôi sứ & khí cụ nha khoa");

        // 3. FINANCE
        addPerm(i++, "FINANCE_DASHBOARD", "FINANCE", "Tổng quan viện phí: Bảng điều khiển tài chính, viện phí & công nợ khách hàng");
        addPerm(i++, "INVOICE_CREATE", "FINANCE", "Hóa đơn viện phí: Lập hóa đơn viện phí mới & áp dụng voucher");
        addPerm(i++, "FINANCE_DEBT", "FINANCE", "Công nợ khách hàng: Theo dõi số dư nợ viện phí & trả góp");
        addPerm(i++, "FINANCE_DEPOSIT", "FINANCE", "Tiền tạm ứng (Đặt cọc): Quản lý thu/hoàn tiền đặt cọc tạm ứng của bệnh nhân");
        addPerm(i++, "REFUND_MANAGE", "FINANCE", "Hoàn tiền viện phí: Tiếp nhận & xử lý yêu cầu hoàn tiền dịch vụ");
        addPerm(i++, "PAYMENT_COLLECT", "FINANCE", "Lịch sử thanh toán: Thu tiền viện phí, gạch nợ & in biên lai");
        addPerm(i++, "FINANCE_EXPENSES", "FINANCE", "Chi phí vận hành: Quản lý phiếu chi & chi phí hoạt động phòng khám");
        addPerm(i++, "FINANCE_PAYROLL", "FINANCE", "Bảng lương nhân sự: Tính lương, phụ cấp và tổng hợp bảng lương tháng");
        addPerm(i++, "FINANCE_PAYROLL_ADVANCES", "FINANCE", "Tạm ứng lương: Quản lý và phê duyệt yêu cầu tạm ứng lương nhân viên");
        addPerm(i++, "FINANCE_COMMISSION_CONFIG", "FINANCE", "Cấu hình hoa hồng: Thiết lập tỷ lệ chia hoa hồng thủ thuật bác sĩ/phụ tá");
        addPerm(i++, "FINANCE_OWNER_DISTRIBUTIONS", "FINANCE", "Phân chia lợi nhuận: Quản lý cổ tức và phân bổ lợi nhuận chủ đầu tư");

        // 4. INVENTORY
        addPerm(i++, "INVENTORY_STOCK", "INVENTORY", "Tồn kho vật tư: Tra cứu tồn kho chi nhánh & cảnh báo chạm ngưỡng");
        addPerm(i++, "INVENTORY_BATCHES", "INVENTORY", "Lô & Hạn dùng: Quản lý số lô vật tư và cảnh báo hạn sử dụng");
        addPerm(i++, "INVENTORY_RECEIPT", "INVENTORY", "Phiếu nhập kho: Lập và quản lý phiếu nhập kho vật tư y tế");
        addPerm(i++, "INVENTORY_ISSUE", "INVENTORY", "Phiếu xuất kho: Lập và quản lý phiếu xuất kho sử dụng điều trị");
        addPerm(i++, "INVENTORY_TRANSFER", "INVENTORY", "Điều chuyển kho: Điều chuyển vật tư giữa các chi nhánh cơ sở");
        addPerm(i++, "INVENTORY_MATERIALS", "INVENTORY", "Danh mục vật tư: Quản lý danh mục mặt hàng vật tư tiêu hao");
        addPerm(i++, "INVENTORY_CATEGORIES", "INVENTORY", "Nhóm vật tư: Quản lý phân nhóm vật tư và đơn vị tính");
        addPerm(i++, "SUPPLIER_MANAGE", "INVENTORY", "NCC & Công nợ: Quản lý danh mục nhà cung cấp & công nợ phải trả");

        // 5. HR
        addPerm(i++, "STAFF_MANAGE", "HR", "Hồ sơ nhân sự: Quản lý danh sách nhân viên, chứng chỉ hành nghề & hợp đồng");
        addPerm(i++, "SCHEDULE_MANAGE", "HR", "Phân ca làm việc: Xếp lịch phân ca tuần cho nhân viên chi nhánh");
        addPerm(i++, "HR_BRANCH_ATTENDANCE", "HR", "Chấm công chi nhánh: Bảng tổng hợp chấm công thực tế toàn cơ sở");
        addPerm(i++, "HR_LEAVE_APPROVE", "HR", "Duyệt nghỉ phép: Tiếp nhận và phê duyệt đơn xin nghỉ phép/khóa lịch nhân sự");
        addPerm(i++, "HR_MY_ATTENDANCE", "HR", "Chấm công cá nhân: Check-in/Check-out hàng ngày & tra cứu lịch sử công");
        addPerm(i++, "SCHEDULE_MY", "HR", "Lịch trực tuần của tôi: Xem lịch làm việc cá nhân hàng tuần");
        addPerm(i++, "HR_LEAVE_REQUESTS", "HR", "Yêu cầu nghỉ / Khóa lịch: Gửi đơn xin nghỉ phép & khóa lịch khám cá nhân");

        // 6. SYSTEM
        addPerm(i++, "ACCOUNT_MANAGE", "SYSTEM", "Danh sách tài khoản: Tạo tài khoản, khóa/mở khóa tài khoản nhân viên");
        addPerm(i++, "ROLE_MANAGE", "SYSTEM", "Vai trò & Phân quyền: Cấu hình ma trận phân quyền vai trò hệ thống");
        addPerm(i++, "SYSTEM_BANS", "SYSTEM", "Tài khoản bị cấm bình luận: Quản lý danh sách tài khoản bị khóa bình luận");
        addPerm(i++, "BRANCH_MANAGE", "SYSTEM", "Quản lý cơ sở: Quản lý danh sách chi nhánh, phòng khám & ghế nha");
        addPerm(i++, "CATALOG_SERVICES", "SYSTEM", "Danh mục dịch vụ: Quản lý danh mục dịch vụ nha khoa & bảng giá");
        addPerm(i++, "CATALOG_SERVICE_CATEGORIES", "SYSTEM", "Nhóm dịch vụ: Quản lý phân nhóm chuyên khoa dịch vụ nha khoa");
        addPerm(i++, "CATALOG_MEDICATIONS", "SYSTEM", "Danh mục thuốc: Quản lý danh mục thuốc biệt dược & liều dùng");
        addPerm(i++, "CATALOG_ICD10", "SYSTEM", "Danh mục ICD-10: Quản lý bảng mã bệnh quốc tế ICD-10");
        addPerm(i++, "CATALOG_MEMBERSHIP_TIERS", "SYSTEM", "Hạng thẻ & Tích điểm: Quản lý hạng thành viên & quy tắc tích điểm");
        addPerm(i++, "CATALOG_PROMOTIONS", "SYSTEM", "Khuyến mãi & Voucher: Quản lý chương trình ưu đãi & mã giảm giá");
        addPerm(i++, "CATALOG_NEWS", "SYSTEM", "Bài viết tin tức: Đăng tải bài viết tin tức, kiến thức nha khoa");
        addPerm(i++, "NEWS_COMMENTS_MODERATE", "SYSTEM", "Kiểm duyệt bình luận: Kiểm duyệt và quản lý bình luận bài viết tin tức");
        addPerm(i++, "SYSTEM_AUDIT", "SYSTEM", "Nhật ký thao tác: Nhật ký kiểm toán thao tác người dùng hệ thống");
        addPerm(i++, "FINANCE_REPORTS", "SYSTEM", "Tổng quan điều hành (29.1): Báo cáo tổng quan chỉ số điều hành phòng khám");
        addPerm(i++, "REPORT_FINANCIAL", "SYSTEM", "Báo cáo Tài chính & Dòng tiền (29.2): Phân tích doanh thu, thực thu và chi phí");
        addPerm(i++, "REPORT_DEBTS", "SYSTEM", "Báo cáo Công nợ Bệnh nhân: Thống kê và phân tích tuổi nợ viện phí");
        addPerm(i++, "REPORT_OPERATIONAL", "SYSTEM", "Báo cáo Vận hành & Nguồn khách: Thống kê lượt khám và hiệu suất bác sĩ");
    }

    private static void initDefaultRoles() {
        List<String> adminPerms = PERMISSIONS.stream()
                .map(PermissionDef::code)
                .filter(c -> !ADMIN_EXCLUDED_PERMISSIONS.contains(c))
                .toList();

        registerBuiltInRole(new RoleDef(
                PrimaryRole.ADMIN.getStableId(), "ADMIN", PrimaryRole.ADMIN,
                PrimaryRole.ADMIN.getDisplayName(), PrimaryRole.ADMIN.getDescription(),
                true, true, adminPerms
        ));

        registerBuiltInRole(new RoleDef(
                PrimaryRole.DOCTOR.getStableId(), "BAC_SI", PrimaryRole.DOCTOR,
                PrimaryRole.DOCTOR.getDisplayName(), PrimaryRole.DOCTOR.getDescription(),
                true, true, List.of(
                        "CLINICAL_DAILY_VISITS", "CLINICAL_WORKFLOWS", "CLINICAL_DISPATCH",
                        "PRESCRIPTION_WRITE", "TREATMENT_PLAN_MANAGE", "CLINICAL_PHOTOS",
                        "CLINICAL_XRAY", "CLINICAL_LABO", "LABO_SUPPLIERS", "LABO_PRICING", "MEDICAL_RECORD_VIEW",
                        "APPOINTMENT_VIEW", "RECEPTION_MEMBERSHIPS", "CUSTOMER_CARE_MANAGE",
                        "SCHEDULE_MY", "HR_MY_ATTENDANCE", "HR_LEAVE_REQUESTS"
                )
        ));

        registerBuiltInRole(new RoleDef(
                PrimaryRole.RECEPTIONIST.getStableId(), "LE_TAN", PrimaryRole.RECEPTIONIST,
                PrimaryRole.RECEPTIONIST.getDisplayName(), PrimaryRole.RECEPTIONIST.getDescription(),
                true, true, List.of(
                        "PATIENT_PROFILE_MANAGE", "RECEPTION_MEMBERSHIPS", "APPOINTMENT_MANAGE",
                        "RECEPTION_CHECKIN", "APPOINTMENT_VIEW", "RECEPTION_DISPATCH",
                        "CUSTOMER_CARE_MANAGE", "SCHEDULE_MY", "HR_MY_ATTENDANCE"
                )
        ));

        registerBuiltInRole(new RoleDef(
                PrimaryRole.ACCOUNTANT.getStableId(), "KE_TOAN", PrimaryRole.ACCOUNTANT,
                PrimaryRole.ACCOUNTANT.getDisplayName(), PrimaryRole.ACCOUNTANT.getDescription(),
                true, true, List.of(
                        "FINANCE_DASHBOARD", "INVOICE_CREATE", "PAYMENT_COLLECT", "FINANCE_DEPOSIT",
                        "FINANCE_DEBT", "REFUND_MANAGE", "FINANCE_EXPENSES", "FINANCE_PAYROLL",
                        "FINANCE_PAYROLL_ADVANCES", "FINANCE_COMMISSION_CONFIG", "FINANCE_OWNER_DISTRIBUTIONS",
                        "FINANCE_REPORTS", "REPORT_FINANCIAL", "REPORT_DEBTS", "REPORT_OPERATIONAL",
                        "SCHEDULE_MY", "HR_MY_ATTENDANCE", "HR_LEAVE_REQUESTS"
                )
        ));

        registerBuiltInRole(new RoleDef(
                PrimaryRole.PATIENT.getStableId(), "BENH_NHAN", PrimaryRole.PATIENT,
                PrimaryRole.PATIENT.getDisplayName(), PrimaryRole.PATIENT.getDescription(),
                true, true, List.of()
        ));

        registerBuiltInRole(new RoleDef(
                PrimaryRole.INVENTORY_MANAGER.getStableId(), "QUAN_LY_KHO", PrimaryRole.INVENTORY_MANAGER,
                PrimaryRole.INVENTORY_MANAGER.getDisplayName(), PrimaryRole.INVENTORY_MANAGER.getDescription(),
                true, true, List.of(
                        "INVENTORY_STOCK", "INVENTORY_BATCHES", "INVENTORY_RECEIPT", "INVENTORY_ISSUE",
                        "INVENTORY_TRANSFER", "INVENTORY_MATERIALS", "INVENTORY_CATEGORIES", "SUPPLIER_MANAGE",
                        "SCHEDULE_MY", "HR_MY_ATTENDANCE"
                )
        ));
    }

    private static void registerBuiltInRole(RoleDef def) {
        ROLES_BY_CODE.put(def.getCode(), def);
        ROLES_BY_ID.put(def.getId(), def);
    }

    // ==================== CATALOG LOOKUPS ====================

    public static List<PermissionDef> getAllPermissions() {
        return Collections.unmodifiableList(PERMISSIONS);
    }

    public static PermissionDef findPermissionByCode(String code) {
        if (code == null || code.isBlank()) return null;
        return PERM_BY_CODE.get(code.trim().toUpperCase(Locale.ROOT));
    }

    public static PermissionDef findPermissionById(Long id) {
        return id == null ? null : PERM_BY_ID.get(id);
    }

    public static List<RoleDef> getAllRoles() {
        return ROLES_BY_ID.values().stream()
                .sorted(Comparator.comparingLong(RoleDef::getId))
                .toList();
    }

    public static RoleDef findRoleById(Long id) {
        return id == null ? null : ROLES_BY_ID.get(id);
    }

    public static RoleDef findRoleByCode(String code) {
        if (code == null || code.isBlank()) return null;
        String norm = PrimaryRole.normalize(code);
        RoleDef direct = ROLES_BY_CODE.get(norm);
        if (direct != null) return direct;
        PrimaryRole pr = PrimaryRole.fromCode(norm);
        if (pr != null) {
            return ROLES_BY_ID.get(pr.getStableId());
        }
        return null;
    }

    public static RoleDef createCustomRole(String code, String displayName, String description, Collection<String> permissionCodes) {
        String norm = PrimaryRole.normalize(code);
        if (ROLES_BY_CODE.containsKey(norm)) {
            throw new IllegalArgumentException("Mã vai trò '" + norm + "' đã tồn tại trong hệ thống.");
        }
        long id = ROLE_ID_SEQ.incrementAndGet();
        RoleDef def = new RoleDef(id, norm, PrimaryRole.RECEPTIONIST, displayName, description, false, true, permissionCodes);
        ROLES_BY_CODE.put(norm, def);
        ROLES_BY_ID.put(id, def);
        return def;
    }

    public static void updateRolePermissions(Long roleId, Collection<String> permissionCodes) {
        RoleDef def = findRoleById(roleId);
        if (def == null) return;
        boolean allowAdminOnly = def.getPrimaryRole() == PrimaryRole.ADMIN;
        def.getPermissionCodes().clear();
        if (permissionCodes != null) {
            for (String c : permissionCodes) {
                if (c != null && !c.isBlank()) {
                    String norm = c.trim().toUpperCase(Locale.ROOT);
                    if (!allowAdminOnly && ADMIN_ONLY_PERMISSIONS.contains(norm)) {
                        continue;
                    }
                    def.getPermissionCodes().add(norm);
                }
            }
        }
    }

    public static boolean deleteCustomRole(Long roleId) {
        RoleDef def = findRoleById(roleId);
        if (def == null || def.isSystem()) {
            return false;
        }
        ROLES_BY_ID.remove(roleId);
        ROLES_BY_CODE.remove(def.getCode());
        return true;
    }

    // ==================== USER EFFECTIVE RBAC ====================

    public static boolean isUserActive(User user) {
        if (user == null) return false;
        String st = user.getStatus();
        return st == null || "ACTIVE".equalsIgnoreCase(st.trim());
    }

    public static List<String> getEffectiveRoleCodes(User user) {
        if (user == null) return List.of();
        LinkedHashSet<String> codes = new LinkedHashSet<>();
        PrimaryRole pr = user.getPrimaryRole();
        UserAccessControlVO ac = user.getAccessControl();
        if (ac != null && ac.getExtraRoles() != null) {
            for (String extra : ac.getExtraRoles()) {
                if (extra != null && !extra.isBlank()) {
                    codes.add(PrimaryRole.normalize(extra));
                }
            }
        }
        if (pr != null) {
            codes.add(pr.getLegacyCode());
        }
        return new ArrayList<>(codes);
    }

    public static List<String> getEffectiveRoleDisplayNames(User user) {
        List<String> codes = getEffectiveRoleCodes(user);
        List<String> result = new ArrayList<>();
        for (String code : codes) {
            RoleDef def = findRoleByCode(code);
            result.add(def != null ? def.getDisplayName() : code);
        }
        return result;
    }

    public static boolean hasRole(User user, String... roleNames) {
        if (user == null || roleNames == null || roleNames.length == 0) return false;
        PrimaryRole pr = user.getPrimaryRole();
        List<String> extras = user.getAccessControl() != null && user.getAccessControl().getExtraRoles() != null
                ? user.getAccessControl().getExtraRoles()
                : List.of();

        for (String target : roleNames) {
            if (target == null || target.isBlank()) continue;
            String normTarget = PrimaryRole.normalize(target);
            if (pr != null && pr.matchesCode(normTarget)) {
                RoleDef def = findRoleById(pr.getStableId());
                if (def == null || def.isActive()) {
                    return true;
                }
            }
            for (String extra : extras) {
                if (extra != null && PrimaryRole.normalize(extra).equals(normTarget)) {
                    RoleDef def = findRoleByCode(extra);
                    if (def == null || def.isActive()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static boolean isRootAdmin(User user) {
        return user != null
                && isUserActive(user)
                && user.getUsername() != null
                && "admin".equalsIgnoreCase(user.getUsername().trim());
    }

    public static boolean isAdmin(User user) {
        if (user == null || !isUserActive(user)) return false;
        if (isRootAdmin(user)) {
            return true;
        }
        return hasRole(user, "ADMIN");
    }

    /**
     * Admin toàn hệ thống: tài khoản root 'admin' hoặc tài khoản ADMIN không gán chi nhánh cụ thể
     * (primary_branch_id == null và không có managedBranchIds).
     * Ngược lại, tài khoản ADMIN có gán 1 hoặc nhiều chi nhánh là Admin phạm vi chi nhánh.
     */
    public static boolean isSystemAdmin(User user) {
        if (!isAdmin(user)) return false;
        if (isRootAdmin(user)) return true;
        if (user.getBranch() != null) return false;
        UserAccessControlVO ac = user.getAccessControl();
        if (ac != null && ac.getManagedBranchIds() != null) {
            for (Long bId : ac.getManagedBranchIds()) {
                if (bId != null && bId > 0) return false;
            }
        }
        return true;
    }

    public static boolean isBranchScopedAdmin(User user) {
        return isAdmin(user) && !isSystemAdmin(user);
    }

    /**
     * Trả về tập hợp ID chi nhánh mà tài khoản trực thuộc / được giao quản lý (gồm primary_branch_id + managedBranchIds).
     * Trả rỗng nếu là Admin toàn hệ thống.
     */
    public static Set<Long> getManagedBranchIds(User user) {
        if (user == null || isSystemAdmin(user)) {
            return Collections.emptySet();
        }
        LinkedHashSet<Long> ids = new LinkedHashSet<>();
        if (user.getBranch() != null && user.getBranch().getBranchId() != null) {
            ids.add(user.getBranch().getBranchId());
        }
        UserAccessControlVO ac = user.getAccessControl();
        if (ac != null && ac.getManagedBranchIds() != null) {
            for (Long bId : ac.getManagedBranchIds()) {
                if (bId != null && bId > 0) {
                    ids.add(bId);
                }
            }
        }
        return ids;
    }

    /**
     * Admin không bị cắt giảm quyền chi tiết (tài khoản gốc 'admin' hoặc Admin có đủ toàn quyền vai trò ADMIN).
     * Nếu Admin phụ đã bị bỏ tích bớt quyền (customPermissionsEnabled = true hoặc có revokedPermissions),
     * phương thức trả về false để toàn bộ Interceptor & Sidebar bắt buộc kiểm tra đúng từng mã quyền hiệu lực.
     */
    public static boolean isUnrestrictedAdmin(User user) {
        if (!isAdmin(user)) return false;
        if (isRootAdmin(user)) return true;
        UserAccessControlVO ac = user.getAccessControl();
        if (ac == null) return true;
        if (Boolean.TRUE.equals(ac.getCustomPermissionsEnabled())) return false;
        return ac.getRevokedPermissions() == null || ac.getRevokedPermissions().isEmpty();
    }

    public static boolean isPatient(User user) {
        if (user == null) return false;
        if (user.getPrimaryRole() != PrimaryRole.PATIENT) return false;
        List<String> extras = user.getAccessControl() != null ? user.getAccessControl().getExtraRoles() : null;
        if (extras != null) {
            for (String extra : extras) {
                String norm = PrimaryRole.normalize(extra);
                if (!norm.isEmpty() && !"PATIENT".equals(norm) && !"BENH_NHAN".equals(norm)) {
                    return false;
                }
            }
        }
        return true;
    }

    public static Set<String> getEffectivePermissions(User user) {
        if (user == null || !isUserActive(user)) {
            return Collections.emptySet();
        }
        if (isAdmin(user)) {
            LinkedHashSet<String> all = new LinkedHashSet<>();
            RoleDef adminDef = findRoleByCode("ADMIN");
            if (adminDef != null && adminDef.getPermissionCodes() != null && !adminDef.getPermissionCodes().isEmpty() && !isRootAdmin(user)) {
                all.addAll(adminDef.getPermissionCodes());
            } else {
                for (PermissionDef p : PERMISSIONS) {
                    if (!ADMIN_EXCLUDED_PERMISSIONS.contains(p.code())) {
                        all.add(p.code());
                    }
                }
            }
            UserAccessControlVO adminAc = user.getAccessControl();
            if (!isRootAdmin(user) && adminAc != null) {
                if (Boolean.TRUE.equals(adminAc.getCustomPermissionsEnabled())) {
                    Set<String> granted = new LinkedHashSet<>();
                    if (adminAc.getGrantedPermissions() != null) {
                        for (String g : adminAc.getGrantedPermissions()) {
                            if (g != null && !g.isBlank()) {
                                granted.add(g.trim().toUpperCase(Locale.ROOT));
                            }
                        }
                    }
                    all.retainAll(granted);
                }
                if (adminAc.getRevokedPermissions() != null) {
                    for (String rev : adminAc.getRevokedPermissions()) {
                        if (rev != null && !rev.isBlank()) {
                            all.remove(rev.trim().toUpperCase(Locale.ROOT));
                        }
                    }
                }
            }
            return all;
        }

        LinkedHashSet<String> base = new LinkedHashSet<>();
        for (String roleCode : getEffectiveRoleCodes(user)) {
            RoleDef def = findRoleByCode(roleCode);
            if (def != null && def.isActive()) {
                base.addAll(def.getPermissionCodes());
            }
        }

        UserAccessControlVO ac = user.getAccessControl();
        if (ac != null) {
            boolean customEnabled = Boolean.TRUE.equals(ac.getCustomPermissionsEnabled());
            if (customEnabled) {
                Set<String> granted = new LinkedHashSet<>();
                if (ac.getGrantedPermissions() != null) {
                    for (String g : ac.getGrantedPermissions()) {
                        if (g != null && !g.isBlank()) {
                            granted.add(g.trim().toUpperCase(Locale.ROOT));
                        }
                    }
                }
                base.retainAll(granted);
            } else if (ac.getGrantedPermissions() != null && !ac.getGrantedPermissions().isEmpty()) {
                for (String g : ac.getGrantedPermissions()) {
                    if (g != null && !g.isBlank()) {
                        base.add(g.trim().toUpperCase(Locale.ROOT));
                    }
                }
            }
            if (ac.getRevokedPermissions() != null) {
                for (String rev : ac.getRevokedPermissions()) {
                    if (rev != null && !rev.isBlank()) {
                        base.remove(rev.trim().toUpperCase(Locale.ROOT));
                    }
                }
            }
        }

        base.removeAll(ADMIN_ONLY_PERMISSIONS);
        return base;
    }

    public static boolean hasPermission(User user, String permissionCode) {
        if (user == null || permissionCode == null || permissionCode.isBlank()) return false;
        if (!isUserActive(user)) return false;
        if (isUnrestrictedAdmin(user)) return true;
        return getEffectivePermissions(user).contains(permissionCode.trim().toUpperCase(Locale.ROOT));
    }

    public static boolean hasFinanceAccess(User user) {
        if (user == null || !isUserActive(user)) return false;
        if (isUnrestrictedAdmin(user)) return true;
        Set<String> perms = getEffectivePermissions(user);
        for (String code : perms) {
            if (FINANCE_PERMISSION_CODES.contains(code)) return true;
            PermissionDef def = findPermissionByCode(code);
            if (def != null && "FINANCE".equalsIgnoreCase(def.module())) return true;
        }
        return false;
    }

    public static boolean hasInventoryAccess(User user) {
        if (user == null || !isUserActive(user)) return false;
        if (isUnrestrictedAdmin(user)) return true;
        Set<String> perms = getEffectivePermissions(user);
        for (String code : perms) {
            if (INVENTORY_PERMISSION_CODES.contains(code)) return true;
            PermissionDef def = findPermissionByCode(code);
            if (def != null && "INVENTORY".equalsIgnoreCase(def.module())) return true;
        }
        return false;
    }

    public static boolean hasAccountManagementAccess(User user) {
        if (user == null || !isUserActive(user)) return false;
        return hasPermission(user, "ACCOUNT_MANAGE");
    }

    public static void applyRoleDefToUser(User user, RoleDef roleDef) {
        if (user == null || roleDef == null) return;
        user.setPrimaryRole(roleDef.getPrimaryRole());
        UserAccessControlVO ac = user.getOrCreateAccessControl();
        List<String> extras = ac.getOrCreateExtraRoles();
        extras.clear();
        if (!roleDef.getPrimaryRole().matchesCode(roleDef.getCode())) {
            extras.add(roleDef.getCode());
        }
    }

    // ==================== SYNTHETIC VIEW ADAPTERS (COMPATIBILITY) ====================

    public static final class PermissionView {
        private Long permissionId;
        private String permissionCode;
        private String module;
        private String description;

        public Long getPermissionId() { return permissionId; }
        public void setPermissionId(Long permissionId) { this.permissionId = permissionId; }
        public String getPermissionCode() { return permissionCode; }
        public void setPermissionCode(String permissionCode) { this.permissionCode = permissionCode; }
        public String getModule() { return module; }
        public void setModule(String module) { this.module = module; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof PermissionView that)) return false;
            return Objects.equals(permissionCode, that.permissionCode);
        }

        @Override
        public int hashCode() {
            return Objects.hash(permissionCode);
        }
    }

    public static final class RoleView {
        private Long roleId;
        private String roleName;
        private String displayName;
        private String description;
        private Boolean isSystem = false;
        private Boolean isActive = true;
        private Set<PermissionView> permissions = new LinkedHashSet<>();

        public Long getRoleId() { return roleId; }
        public void setRoleId(Long roleId) { this.roleId = roleId; }
        public String getRoleName() { return roleName; }
        public void setRoleName(String roleName) { this.roleName = roleName; }
        public String getDisplayName() { return displayName; }
        public void setDisplayName(String displayName) { this.displayName = displayName; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public Boolean getIsSystem() { return isSystem; }
        public void setIsSystem(Boolean isSystem) { this.isSystem = isSystem; }
        public Boolean getIsActive() { return isActive; }
        public void setIsActive(Boolean isActive) { this.isActive = isActive; }
        public Set<PermissionView> getPermissions() { return permissions; }
        public void setPermissions(Set<PermissionView> permissions) { this.permissions = permissions != null ? permissions : new LinkedHashSet<>(); }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof RoleView that)) return false;
            return Objects.equals(roleName, that.roleName);
        }

        @Override
        public int hashCode() {
            return Objects.hash(roleName);
        }
    }

    public static PermissionView toSyntheticPermission(PermissionDef def) {
        PermissionView p = new PermissionView();
        p.setPermissionId(def.id());
        p.setPermissionCode(def.code());
        p.setModule(def.module());
        p.setDescription(def.description());
        return p;
    }

    public static List<PermissionView> getAllSyntheticPermissions() {
        return PERMISSIONS.stream().map(RbacCatalog::toSyntheticPermission).toList();
    }

    public static RoleView toSyntheticRole(RoleDef def) {
        RoleView r = new RoleView();
        r.setRoleId(def.getId());
        r.setRoleName(def.getCode());
        r.setDisplayName(def.getDisplayName());
        r.setDescription(def.getDescription());
        r.setIsSystem(def.isSystem());
        r.setIsActive(def.isActive());
        Set<PermissionView> perms = new LinkedHashSet<>();
        for (String code : def.getPermissionCodes()) {
            PermissionDef pd = findPermissionByCode(code);
            if (pd != null) {
                perms.add(toSyntheticPermission(pd));
            }
        }
        r.setPermissions(perms);
        return r;
    }

    public static List<RoleView> getAllSyntheticRoles() {
        return getAllRoles().stream().map(RbacCatalog::toSyntheticRole).toList();
    }

    public static Set<RoleView> toSyntheticRoles(User user) {
        Set<RoleView> result = new LinkedHashSet<>();
        for (String code : getEffectiveRoleCodes(user)) {
            RoleDef def = findRoleByCode(code);
            if (def != null) {
                result.add(toSyntheticRole(def));
            } else {
                RoleView fallback = new RoleView();
                fallback.setRoleName(code);
                fallback.setDisplayName(code);
                fallback.setIsActive(true);
                result.add(fallback);
            }
        }
        return result;
    }

    public static Set<PermissionView> toSyntheticCustomPermissions(User user) {
        Set<PermissionView> result = new LinkedHashSet<>();
        if (user == null || user.getAccessControl() == null || user.getAccessControl().getGrantedPermissions() == null) {
            return result;
        }
        for (String code : user.getAccessControl().getGrantedPermissions()) {
            PermissionDef def = findPermissionByCode(code);
            if (def != null) {
                result.add(toSyntheticPermission(def));
            }
        }
        return result;
    }

    public static final class TokenView {
        private String token;
        private com.cvdcms.entity.enums.TokenType tokenType;
        private Boolean isUsed = false;
        private java.time.LocalDateTime expiryDate;
        private User user;

        public String getToken() { return token; }
        public void setToken(String token) { this.token = token; }
        public com.cvdcms.entity.enums.TokenType getTokenType() { return tokenType; }
        public void setTokenType(com.cvdcms.entity.enums.TokenType tokenType) { this.tokenType = tokenType; }
        public Boolean getIsUsed() { return isUsed; }
        public void setIsUsed(Boolean isUsed) { this.isUsed = isUsed; }
        public java.time.LocalDateTime getExpiryDate() { return expiryDate; }
        public void setExpiryDate(java.time.LocalDateTime expiryDate) { this.expiryDate = expiryDate; }
        public User getUser() { return user; }
        public void setUser(User user) { this.user = user; }
    }

    public static String hashToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) return null;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            return rawToken;
        }
    }
}
