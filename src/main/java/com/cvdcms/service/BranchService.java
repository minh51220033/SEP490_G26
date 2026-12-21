package com.cvdcms.service;

import com.cvdcms.DTO.BranchConfigDTO;
import com.cvdcms.DTO.ManagerOptionDTO;
import com.cvdcms.entity.Branch;
import com.cvdcms.entity.ClinicResource;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.StaffShift;
import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.AppointmentStatus;
import com.cvdcms.entity.enums.ChairStatus;
import com.cvdcms.entity.enums.ClinicResourceType;
import com.cvdcms.repository.AppointmentBookingLockRepository;
import com.cvdcms.repository.AppointmentRepository;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.ClinicResourceRepository;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.StaffShiftRepository;
import com.cvdcms.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Isolation;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class BranchService {

    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final AppointmentRepository appointmentRepository;
    private final ClinicResourceRepository clinicResourceRepository;
    private final StaffShiftRepository staffShiftRepository;

    @Autowired(required = false)
    private AppointmentBookingLockRepository bookingLockRepository;

    // Constructor injection: Spring tự truyền Repository vào Service.
    public BranchService(
            BranchRepository branchRepository,
            UserRepository userRepository,
            StaffProfileRepository staffProfileRepository,
            AppointmentRepository appointmentRepository,
            ClinicResourceRepository clinicResourceRepository,
            StaffShiftRepository staffShiftRepository) {
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
        this.staffProfileRepository = staffProfileRepository;
        this.appointmentRepository = appointmentRepository;
        this.clinicResourceRepository = clinicResourceRepository;
        this.staffShiftRepository = staffShiftRepository;
    }

    // Danh sách tài khoản có thể đảm nhiệm vai trò Quản lý / Trưởng chi nhánh kèm Họ tên & Chức danh.
    @Transactional(readOnly = true)
    public List<ManagerOptionDTO> getPotentialManagers() {
        List<User> users = userRepository.findAll().stream()
                .filter(u -> Boolean.TRUE.equals(u.getIsActive()))
                .filter(u -> u.getRoles().stream().anyMatch(r ->
                        "ADMIN".equalsIgnoreCase(r.getRoleName())
                                || "BAC_SI".equalsIgnoreCase(r.getRoleName())
                                || "ROLE_ADMIN".equalsIgnoreCase(r.getRoleName())))
                .toList();

        Map<Long, StaffProfile> staffByUserId = staffProfileRepository.findAll().stream()
                .filter(s -> s.getUser() != null && s.getUser().getUserId() != null)
                .collect(Collectors.toMap(s -> s.getUser().getUserId(), s -> s, (a, b) -> a));

        List<ManagerOptionDTO> list = new ArrayList<>();
        for (User u : users) {
            StaffProfile staff = staffByUserId.get(u.getUserId());
            String fullName = staff != null ? staff.getFullName() : null;
            boolean isDoctor = u.getRoles().stream().anyMatch(r -> "BAC_SI".equalsIgnoreCase(r.getRoleName()));
            boolean isAdmin = u.getRoles().stream().anyMatch(r -> "ADMIN".equalsIgnoreCase(r.getRoleName()) || "ROLE_ADMIN".equalsIgnoreCase(r.getRoleName()));

            String roleDisplay = isDoctor ? "Bác sĩ" : (isAdmin ? "Quản trị viên" : "Quản lý");
            String displayName;
            if (fullName != null && !fullName.isBlank()) {
                if (isDoctor) {
                    displayName = "BS. " + fullName + " (" + u.getUsername() + ")";
                } else {
                    displayName = fullName + " (" + u.getUsername() + ") - " + roleDisplay;
                }
            } else {
                displayName = u.getUsername() + " (" + roleDisplay + ")";
            }

            list.add(new ManagerOptionDTO(u.getUserId(), u.getUsername(), fullName, roleDisplay, displayName));
        }

        list.sort((a, b) -> a.getDisplayName().compareToIgnoreCase(b.getDisplayName()));
        return list;
    }

    // Map nhanh từ userId -> Tên hiển thị người quản lý cơ sở
    @Transactional(readOnly = true)
    public Map<Long, String> getManagerDisplayMap() {
        return getPotentialManagers().stream()
                .collect(Collectors.toMap(ManagerOptionDTO::getUserId, ManagerOptionDTO::getDisplayName, (a, b) -> a));
    }

    // Lấy toàn bộ chi nhánh để hiển thị ở trang quản lý.
    @Transactional(readOnly = true)
    public List<Branch> getAllBranches() {
        return hydrateManagerUsers(branchRepository.findAllByOrderByBranchNameAsc());
    }

    // Chỉ lấy chi nhánh đang hoạt động.
    // Sau này dùng danh sách này khi người dùng đặt lịch.
    @Transactional(readOnly = true)
    public List<Branch> getActiveBranches() {
        return hydrateManagerUsers(branchRepository.findByIsActiveTrueOrderByBranchNameAsc());
    }

    private Branch hydrateManagerUser(Branch branch) {
        if (branch == null) {
            return null;
        }
        Long managerId = branch.getSessionPolicies() != null ? branch.getSessionPolicies().getManagerUserId() : null;
        if (managerId != null && (branch.getManagerUser() == null || !managerId.equals(branch.getManagerUser().getUserId()))) {
            branch.setManagerUser(userRepository.findById(managerId).orElse(null));
        }
        return branch;
    }

    private List<Branch> hydrateManagerUsers(List<Branch> branches) {
        if (branches == null || branches.isEmpty()) {
            return branches;
        }
        List<Long> managerIds = branches.stream()
                .map(b -> b.getSessionPolicies() != null ? b.getSessionPolicies().getManagerUserId() : null)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (!managerIds.isEmpty()) {
            Map<Long, User> userMap = userRepository.findAllById(managerIds).stream()
                    .collect(Collectors.toMap(User::getUserId, u -> u, (a, b) -> a));
            for (Branch b : branches) {
                Long mid = b.getSessionPolicies() != null ? b.getSessionPolicies().getManagerUserId() : null;
                if (mid != null) {
                    b.setManagerUser(userMap.get(mid));
                }
            }
        }
        return branches;
    }

    // Thêm chi nhánh mới sau khi kiểm tra dữ liệu đầu vào.
    @Transactional
    public void createBranch(Branch branch) {
        // Chuẩn hóa mã chi nhánh để tránh các trường hợp
        // "CN01", "cn01" hoặc " CN01 " bị coi là mã khác nhau.
        String code = branch.getBranchCode();

        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Mã chi nhánh không được để trống.");
        }

        code = code.trim().toUpperCase(Locale.ROOT);
        if (!code.matches("^[A-Z0-9_\\-]{2,30}$")) {
            throw new IllegalArgumentException("Mã chi nhánh chỉ được chứa chữ cái không dấu, số, dấu gạch ngang/dưới (2-30 ký tự).");
        }
        branch.setBranchCode(code);

        // Kiểm tra tên chi nhánh.
        if (branch.getBranchName() == null
                || branch.getBranchName().isBlank()) {
            throw new IllegalArgumentException("Tên chi nhánh không được để trống.");
        }
        String name = branch.getBranchName().trim();
        if (name.length() > 150) {
            throw new IllegalArgumentException("Tên chi nhánh tối đa 150 ký tự.");
        }
        branch.setBranchName(name);

        // Kiểm tra địa chỉ chi nhánh.
        if (branch.getAddress() == null || branch.getAddress().isBlank()) {
            throw new IllegalArgumentException("Địa chỉ chi nhánh không được để trống.");
        }
        String address = branch.getAddress().trim();
        if (address.length() > 255) {
            throw new IllegalArgumentException("Địa chỉ chi nhánh tối đa 255 ký tự.");
        }
        branch.setAddress(address);

        // Kiểm tra số điện thoại, email và mã số thuế
        branch.setPhone(validatePhone(branch.getPhone()));
        branch.setEmail(validateEmail(branch.getEmail()));
        branch.setTaxCode(validateTaxCode(branch.getTaxCode()));
        branch.setImageUrl(blankToNull(branch.getImageUrl()));

        if (branch.getManagerUser() != null && branch.getManagerUser().getUserId() != null) {
            branch.setManagerUser(userRepository.findById(branch.getManagerUser().getUserId()).orElse(null));
        } else {
            branch.setManagerUser(null);
        }

        // Không cho phép tạo hai chi nhánh có cùng mã.
        if (branchRepository.existsByBranchCode(code)) {
            throw new IllegalArgumentException("Mã chi nhánh đã tồn tại.");
        }

        // Chi nhánh mới mặc định hoạt động.
        branch.setIsActive(true);

        branchRepository.save(branch);
    }

    // Ngừng hoạt động chi nhánh thay vì xóa vật lý.
    // Xử lý tự động: Chặn nếu còn lịch hẹn dở dang, bảo trì ghế nha, hủy ca trực tương lai.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deactivateBranch(Long branchId) {
        Branch branch = (bookingLockRepository != null
                ? bookingLockRepository.findByIdForBooking(branchId)
                : branchRepository.findById(branchId))
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh."));

        LocalDate today = LocalDate.now();

        // 1. Kiểm tra Lịch hẹn dở dang: Chặn đóng chi nhánh nếu còn lịch hẹn tương lai hoặc trong ngày chưa hoàn thành
        List<AppointmentStatus> pendingStatuses = List.of(
                AppointmentStatus.PENDING,
                AppointmentStatus.CONFIRMED,
                AppointmentStatus.CHECKED_IN
        );
        long pendingAppointments = appointmentRepository.countPendingAppointmentsByBranch(branchId, today, pendingStatuses);
        if (pendingAppointments > 0) {
            throw new IllegalStateException("Không thể ngừng hoạt động: Chi nhánh \"" + branch.getBranchName()
                    + "\" hiện còn " + pendingAppointments + " lịch hẹn chưa hoàn thành (chờ khám hoặc đang tiếp đón). "
                    + "Vui lòng yêu cầu Lễ tân hủy hoặc dời lịch hẹn trước khi đóng cơ sở!");
        }

        // 2. Tự động vô hiệu hóa toàn bộ ghế nha thuộc chi nhánh (chuyển sang trạng thái MAINTENANCE)
        List<ClinicResource> chairs = clinicResourceRepository
                .findByBranchBranchIdAndResourceTypeOrderByResourceCodeAsc(branchId, ClinicResourceType.DENTAL_CHAIR);
        for (ClinicResource chair : chairs) {
            if (chair.getChairStatus() != ChairStatus.MAINTENANCE) {
                chair.setChairStatus(ChairStatus.MAINTENANCE);
            }
        }
        clinicResourceRepository.saveAll(chairs);

        // 3. Tự động hủy các ca trực tương lai đã xếp (từ ngày mai trở đi)
        List<StaffShift> futureSchedules = staffShiftRepository
                .findByBranchAndDateRangeWithDetails(branchId, today.plusDays(1), today.plusYears(2))
                .stream()
                .filter(s -> "ACTIVE".equalsIgnoreCase(s.getStatus()))
                .toList();
        for (StaffShift schedule : futureSchedules) {
            schedule.setStatus("CANCELLED");
            String note = schedule.getNotes();
            schedule.setNotes((note != null && !note.isBlank() ? note + " - " : "") + "[Hệ thống: Chi nhánh tạm ngừng hoạt động]");
        }
        staffShiftRepository.saveAll(futureSchedules);

        // 4. Cập nhật ngừng hoạt động cơ sở
        branch.setIsActive(false);
        branchRepository.save(branch);
    }

    // Kích hoạt lại một chi nhánh đã ngừng hoạt động.
    @Transactional
    public void activateBranch(Long branchId) {
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh."));

        // Khôi phục lại trạng thái ghế nha sang AVAILABLE (nếu đang ở trạng thái MAINTENANCE)
        List<ClinicResource> chairs = clinicResourceRepository
                .findByBranchBranchIdAndResourceTypeOrderByResourceCodeAsc(branchId, ClinicResourceType.DENTAL_CHAIR);
        for (ClinicResource chair : chairs) {
            if (chair.getChairStatus() == ChairStatus.MAINTENANCE) {
                chair.setChairStatus(ChairStatus.AVAILABLE);
            }
        }
        clinicResourceRepository.saveAll(chairs);

        // Khôi phục lại các ca trực tương lai bị hủy do tạm ngừng chi nhánh
        LocalDate today = LocalDate.now();
        List<StaffShift> cancelledSchedules = staffShiftRepository
                .findByBranchAndDateRangeWithDetails(branchId, today, today.plusYears(2))
                .stream()
                .filter(s -> "CANCELLED".equalsIgnoreCase(s.getStatus()))
                .toList();
        for (StaffShift schedule : cancelledSchedules) {
            String note = schedule.getNotes();
            if (note != null && note.contains("[Hệ thống: Chi nhánh tạm ngừng hoạt động]")) {
                schedule.setStatus("ACTIVE");
                String cleanNote = note.replace("[Hệ thống: Chi nhánh tạm ngừng hoạt động]", "")
                        .replace(" - ", "")
                        .trim();
                schedule.setNotes(cleanNote.isBlank() ? null : cleanNote);
            }
        }
        staffShiftRepository.saveAll(cancelledSchedules);

        branch.setIsActive(true);
        branchRepository.save(branch);
    }

    // Lấy chi nhánh theo ID cho trang chi tiết.
    @Transactional(readOnly = true)
    public Branch getBranchById(Long branchId) {
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh."));
        return hydrateManagerUser(branch);
    }

    // Cập nhật thông tin cơ bản (mã chi nhánh giữ nguyên).
    @Transactional
    public void updateBranch(Long branchId, Branch data) {
        Branch branch = getBranchById(branchId);

        if (data.getBranchName() == null || data.getBranchName().isBlank()) {
            throw new IllegalArgumentException("Tên chi nhánh không được để trống.");
        }
        String name = data.getBranchName().trim();
        if (name.length() > 150) {
            throw new IllegalArgumentException("Tên chi nhánh tối đa 150 ký tự.");
        }

        if (data.getAddress() == null || data.getAddress().isBlank()) {
            throw new IllegalArgumentException("Địa chỉ chi nhánh không được để trống.");
        }
        String address = data.getAddress().trim();
        if (address.length() > 255) {
            throw new IllegalArgumentException("Địa chỉ chi nhánh tối đa 255 ký tự.");
        }

        branch.setBranchName(name);
        branch.setAddress(address);
        branch.setPhone(validatePhone(data.getPhone()));
        branch.setEmail(validateEmail(data.getEmail()));
        branch.setTaxCode(validateTaxCode(data.getTaxCode()));
        if (data.getImageUrl() != null && !data.getImageUrl().isBlank()) {
            branch.setImageUrl(data.getImageUrl().trim());
        }

        if (data.getManagerUser() != null && data.getManagerUser().getUserId() != null) {
            branch.setManagerUser(userRepository.findById(data.getManagerUser().getUserId()).orElse(null));
        } else {
            branch.setManagerUser(null);
        }

        branchRepository.save(branch);
    }

    // Cấu hình dải IP Wifi chấm công (SCR-40.3), giờ mở cửa và ngày làm việc.
    @Transactional
    public void updateBranchConfig(Long branchId, BranchConfigDTO config) {
        Branch branch = getBranchById(branchId);

        if (config.getOpeningTime() != null && config.getClosingTime() != null
                && !config.getOpeningTime().isBefore(config.getClosingTime())) {
            throw new IllegalArgumentException("Giờ mở cửa phải trước giờ đóng cửa.");
        }

        String allowedIp = validateAllowedIpRange(config.getAllowedIpRange());

        String tvJson = blankToNull(config.getTvConfigJson());
        if (tvJson != null) {
            try {
                new ObjectMapper().readTree(tvJson);
            } catch (Exception ex) {
                throw new IllegalArgumentException("Cấu hình TV phải là JSON hợp lệ.");
            }
            branch.setTvConfigJson(tvJson);
        }

        branch.setAllowedIpRange(allowedIp);
        if (config.getOpeningTime() != null) {
            branch.setOpeningTime(config.getOpeningTime());
        }
        if (config.getClosingTime() != null) {
            branch.setClosingTime(config.getClosingTime());
        }
        if (config.getWorkingDays() != null && !config.getWorkingDays().isBlank()) {
            branch.setWorkingDays(config.getWorkingDays().trim());
        }
        branchRepository.save(branch);
    }

    private String validateAllowedIpRange(String rawRange) {
        String cleaned = blankToNull(rawRange);
        if (cleaned == null) {
            return null;
        }
        String[] entries = cleaned.split("[,;]");
        java.util.List<String> normalized = new java.util.ArrayList<>();
        for (String raw : entries) {
            String entry = raw.trim();
            if (entry.isEmpty()) {
                continue;
            }
            if (!isValidIpRule(entry)) {
                throw new IllegalArgumentException(
                        "Dải IP Wifi không hợp lệ: \"" + entry + "\". "
                        + "Hỗ trợ IPv4 đơn (192.168.1.10), wildcard (192.168.1.*) hoặc CIDR (192.168.1.0/24).");
            }
            normalized.add(entry);
        }
        return normalized.isEmpty() ? null : String.join(", ", normalized);
    }

    private boolean isValidIpRule(String entry) {
        if (entry.contains("/")) {
            String[] parts = entry.split("/", -1);
            if (parts.length != 2 || !isValidIpv4(parts[0])) {
                return false;
            }
            try {
                int prefix = Integer.parseInt(parts[1]);
                return prefix >= 0 && prefix <= 32;
            } catch (NumberFormatException ex) {
                return false;
            }
        }
        if (entry.contains("*")) {
            if (!entry.matches("^[0-9.*]+$")) {
                return false;
            }
            String[] octets = entry.split("\\.", -1);
            if (octets.length < 1 || octets.length > 4) {
                return false;
            }
            for (String oct : octets) {
                if (oct.isEmpty()) {
                    return false;
                }
                if (oct.contains("*")) {
                    continue;
                }
                if (!isValidOctet(oct)) {
                    return false;
                }
            }
            return true;
        }
        return isValidIpv4(entry);
    }

    private boolean isValidIpv4(String ip) {
        String[] octets = ip.split("\\.", -1);
        if (octets.length != 4) {
            return false;
        }
        for (String oct : octets) {
            if (!isValidOctet(oct)) {
                return false;
            }
        }
        return true;
    }

    private boolean isValidOctet(String oct) {
        if (!oct.matches("^[0-9]{1,3}$")) {
            return false;
        }
        int val = Integer.parseInt(oct);
        return val >= 0 && val <= 255;
    }

    private String validatePhone(String phone) {
        String p = blankToNull(phone);
        if (p == null) {
            return null;
        }
        // Cho phép định dạng SĐT Việt Nam: 09x, 03x, 05x, 07x, 08x (10 số) hoặc có tiền tố +84
        if (!p.matches("^(\\+84|0)[0-9]{9,10}$")) {
            throw new IllegalArgumentException("Số điện thoại không đúng định dạng (ví dụ: 0901234567 hoặc +84901234567).");
        }
        return p;
    }

    private String validateEmail(String email) {
        String e = blankToNull(email);
        if (e == null) {
            return null;
        }
        if (!e.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            throw new IllegalArgumentException("Địa chỉ email không hợp lệ (ví dụ: contact@dentalclinic.com).");
        }
        if (e.length() > 100) {
            throw new IllegalArgumentException("Email không được vượt quá 100 ký tự.");
        }
        return e.toLowerCase(Locale.ROOT);
    }

    private String validateTaxCode(String taxCode) {
        String t = blankToNull(taxCode);
        if (t == null) {
            return null;
        }
        t = t.trim();
        if (t.length() > 20) {
            throw new IllegalArgumentException("Mã số thuế không được vượt quá 20 ký tự.");
        }
        // Mã số thuế Việt Nam gồm 10 số (doanh nghiệp) hoặc 13 số / 10 số kèm gạch nối (chi nhánh)
        if (!t.matches("^[0-9]{10}(-[0-9]{3})?$") && !t.matches("^[0-9]{13}$")) {
            throw new IllegalArgumentException("Mã số thuế không hợp lệ. MST doanh nghiệp gồm 10 số, MST chi nhánh gồm 13 số (ví dụ: 0101234567 hoặc 0101234567-001).");
        }
        return t;
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }


    /**
     * Lấy danh sách chi nhánh người dùng được phép truy cập.
     */
    @Transactional(readOnly = true)
    public List<Branch> getAccessibleBranches(Long userId) {
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException(
                    "Tài khoản không hợp lệ."
            );
        }

        User user = userRepository.findById(userId).orElse(null);
        if (!com.cvdcms.security.RbacCatalog.isSystemAdmin(user)) {
            StaffProfile profile = staffProfileRepository.findByUser_UserId(userId).orElse(null);
            if (profile != null && profile.hasExplicitBranchAssignments()) {
                return getUserAccessibleBranches(userId);
            }
        }

        List<Branch> branches = branchRepository.findAccessibleBranchesByUserId(userId);
        List<Branch> extraManaged = getUserAccessibleBranches(userId);
        if (!extraManaged.isEmpty()) {
            Map<Long, Branch> merged = new LinkedHashMap<>();
            if (branches != null) {
                for (Branch b : branches) {
                    if (b != null && b.getBranchId() != null) {
                        merged.put(b.getBranchId(), b);
                    }
                }
            }
            for (Branch b : extraManaged) {
                if (b != null && b.getBranchId() != null) {
                    merged.putIfAbsent(b.getBranchId(), b);
                }
            }
            return new ArrayList<>(merged.values());
        }
        return branches != null ? branches : Collections.emptyList();
    }


    /**
     * Lấy danh sách chi nhánh người dùng được phép truy cập cho toàn hệ thống (Branch Switcher).
     * - ADMIN toàn hệ thống (primary_branch_id == null hoặc root 'admin'): toàn bộ các cơ sở đang hoạt động.
     * - Nhân sự đã có phân công chi nhánh (StaffProfile.branchAssignments): tuân theo đúng các phân công đang hiệu lực.
     * - Tài khoản không có hồ sơ nhân sự / chưa có bản ghi phân công: fallback theo user.branch + managedBranchIds.
     */
    @Transactional(readOnly = true)
    public List<Branch> getUserAccessibleBranches(Long userId) {
        if (userId == null || userId <= 0) {
            return Collections.emptyList();
        }
        User user = userRepository.findById(userId).orElse(null);
        if (com.cvdcms.security.RbacCatalog.isSystemAdmin(user)) {
            return branchRepository.findByIsActiveTrueOrderByBranchNameAsc();
        }

        List<Branch> allActive = branchRepository.findByIsActiveTrueOrderByBranchNameAsc();
        Map<Long, Branch> branchMap = new LinkedHashMap<>();

        Map<Long, Branch> activeById = allActive.stream()
                .collect(Collectors.toMap(Branch::getBranchId, b -> b, (a, b) -> a));

        StaffProfile profile = staffProfileRepository.findByUser_UserId(userId).orElse(null);
        if (profile != null && profile.hasExplicitBranchAssignments()) {
            for (Long bId : profile.getActiveBranchIds()) {
                Branch b = activeById.get(bId);
                if (b != null) {
                    branchMap.put(b.getBranchId(), b);
                }
            }
            return new ArrayList<>(branchMap.values());
        }

        if (profile != null) {
            for (Long bId : profile.getActiveBranchIds()) {
                Branch b = activeById.get(bId);
                if (b != null) {
                    branchMap.put(b.getBranchId(), b);
                }
            }
        }

        if (user != null) {
            if (user.getBranch() != null && Boolean.TRUE.equals(user.getBranch().getIsActive())) {
                branchMap.putIfAbsent(user.getBranch().getBranchId(), user.getBranch());
            }
            for (Long managedId : com.cvdcms.security.RbacCatalog.getManagedBranchIds(user)) {
                Branch b = activeById.get(managedId);
                if (b != null) {
                    branchMap.putIfAbsent(b.getBranchId(), b);
                }
            }
        }

        return new ArrayList<>(branchMap.values());
    }

    /**
     * Kiểm tra tài khoản có được phép truy cập/chuyển sang cơ sở cụ thể hay không.
     */
    @Transactional(readOnly = true)
    public boolean canUserAccessBranch(Long userId, Long branchId) {
        if (userId == null || branchId == null) {
            return false;
        }
        User user = userRepository.findById(userId).orElse(null);
        if (com.cvdcms.security.RbacCatalog.isSystemAdmin(user)) {
            return true;
        }
        return getUserAccessibleBranches(userId).stream()
                .anyMatch(b -> b.getBranchId().equals(branchId));
    }

    /**
     * Kiểm tra xem chi nhánh có thể xóa an toàn khi tạo nhầm hay không.
     * Chỉ cho phép xóa khi chưa phát sinh bất kỳ bản ghi nghiệp vụ nào.
     */
    @Transactional(readOnly = true)
    public boolean canDeleteBranch(Long branchId) {
        if (branchId == null) {
            return false;
        }
        return branchRepository.countOperationalReferences(branchId) == 0;
    }

    /**
     * Xóa chi nhánh tạo nhầm (chỉ cho phép khi chưa có bất kỳ dữ liệu nghiệp vụ nào).
     */
    @Transactional
    public void deleteBranch(Long branchId) {
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh cần xóa."));

        long refs = branchRepository.countOperationalReferences(branchId);
        if (refs > 0) {
            throw new IllegalArgumentException("Không thể xóa chi nhánh vì đã phát sinh dữ liệu (nhân sự, phòng khám, lịch hẹn, doanh thu...). Vui lòng chọn 'Ngừng hoạt động' để bảo toàn dữ liệu y tế.");
        }

        // Xóa chi nhánh
        branchRepository.delete(branch);
    }
}
