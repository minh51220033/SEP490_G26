package com.cvdcms.service.impl;

import com.cvdcms.DTO.*;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.entity.vo.CrmInteractionVO;
import com.cvdcms.repository.*;
import com.cvdcms.service.CustomerCareService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * Triển khai nghiệp vụ Quản lý Chăm sóc khách hàng (FT44 - UC-26):
 * - Phân quyền chặt chẽ theo Vai trò (ADMIN, LE_TAN, BAC_SI) và theo Cơ sở (Branch):
 *   + ADMIN: Quản lý toàn bộ các cơ sở đang hoạt động.
 *   + LE_TAN / BAC_SI: Chỉ được xem và tiếp nhận chăm sóc bệnh nhân thuộc đúng cơ sở mình đang công tác.
 *   + Các vai trò khác (BENH_NHAN, QUAN_LY_KHO, Y_TA...): Từ chối truy cập (403 FORBIDDEN).
 * - SCR-44.1: Tổng quan Dashboard KPI Cards & Danh sách công việc CSKH.
 * - SCR-44.2: Bộ lọc & Phân nhóm bệnh nhân (Sau điều trị, Nhắc lịch hẹn, Nhắc trả góp, Lịch hẹn lỡ, Không làm dịch vụ, Phản ánh).
 * - SCR-44.3: Lập lịch / Phân công chăm sóc thủ công (chống tạo trùng) và Tự động tổng hợp công việc từ Ca khám / Đơn thuốc / Lịch hẹn.
 * - SCR-44.4: Chi tiết công việc & Ghi kết quả liên hệ (kiểm tra bắt buộc next_retry_at khi NO_ANSWER hoặc BUSY) + Kết nối dữ liệu Khám lâm sàng, Chẩn đoán, Lời dặn (#tab-instructions) & Đơn thuốc.
 * - SCR-44.5: Chuyển Bác sĩ hỗ trợ chuyên môn (ESCALATED_TO_DOCTOR) và Bác sĩ nhập phản hồi chuyên môn (doctor_response).
 * - SCR-44.6: Timeline lịch sử chăm sóc bệnh nhân.
 */
@Service
public class CustomerCareServiceImpl implements CustomerCareService {

    // Nhãn tiền tố lưu trong trường notes để phân biệt các nhóm nghiệp vụ mở rộng (SCR-44.2)
    // mà không làm thay đổi kiểu cột ENUM task_type của MySQL.
    private static final String TAG_INSTALLMENT = "[TRA_GOP] ";
    private static final String TAG_NO_SERVICE = "[KHONG_DICH_VU] ";
    private static final String TAG_FEEDBACK = "[PHAN_ANH] ";
    private static final ZoneId CLINIC_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    // Bộ đếm tuần tự đảm bảo sinh mã công việc (task_code <= 20 ký tự) không bị trùng lặp
    private static final AtomicLong TASK_CODE_SEQ = new AtomicLong(System.currentTimeMillis() % 100000000L);

    @Autowired(required = false)
    private com.cvdcms.service.CustomerCareNotificationService notificationService;

    @Autowired(required = false)
    private com.cvdcms.service.SystemAuditLogService systemAuditLogService;

    @Autowired(required = false)
    private LeaveRequestRepository leaveRequestRepository;

    @Autowired(required = false)
    private com.cvdcms.service.TreatmentPlanStore installmentRepository;

    @Autowired(required = false)
    @org.springframework.context.annotation.Lazy
    private com.cvdcms.service.ReceptionAppointmentService receptionAppointmentService;

    private final CrmTaskRepository taskRepository;
    private final PatientProfileRepository patientRepository;
    private final BranchRepository branchRepository;
    private final StaffProfileRepository staffRepository;
    private final VisitRepository visitRepository;
    private final AppointmentRepository appointmentRepository;
    private final com.cvdcms.service.VisitPrescriptionStore prescriptionRepository;
    private final UserRepository userRepository;
    private final ExaminationDiagnosisRepository examinationDiagnosisRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.security.UrlIdCodec urlIdCodec = new com.cvdcms.security.UrlIdCodec();

    private String buildExaminationDetailUrl(Long visitId) {
        String ref = urlIdCodec != null ? urlIdCodec.encodeVisit(visitId) : "";
        return "/doctor/examination/" + ref + "/diagnoses?readOnly=true#tab-instructions";
    }

    public CustomerCareServiceImpl(
            CrmTaskRepository taskRepository,
            PatientProfileRepository patientRepository,
            BranchRepository branchRepository,
            StaffProfileRepository staffRepository,
            VisitRepository visitRepository,
            AppointmentRepository appointmentRepository,
            com.cvdcms.service.VisitPrescriptionStore prescriptionRepository,
            UserRepository userRepository) {
        this(
                taskRepository,
                patientRepository,
                branchRepository,
                staffRepository,
                visitRepository,
                appointmentRepository,
                prescriptionRepository,
                userRepository,
                null
        );
    }

    @Autowired
    public CustomerCareServiceImpl(
            CrmTaskRepository taskRepository,
            PatientProfileRepository patientRepository,
            BranchRepository branchRepository,
            StaffProfileRepository staffRepository,
            VisitRepository visitRepository,
            AppointmentRepository appointmentRepository,
            com.cvdcms.service.VisitPrescriptionStore prescriptionRepository,
            UserRepository userRepository,
            ExaminationDiagnosisRepository examinationDiagnosisRepository) {
        this.taskRepository = taskRepository;
        this.patientRepository = patientRepository;
        this.branchRepository = branchRepository;
        this.staffRepository = staffRepository;
        this.visitRepository = visitRepository;
        this.appointmentRepository = appointmentRepository;
        this.prescriptionRepository = prescriptionRepository;
        this.userRepository = userRepository;
        this.examinationDiagnosisRepository = examinationDiagnosisRepository;
    }

    // =========================================================================
    // 0. KIỂM TRA PHÂN QUYỀN VAI TRÒ & CƠ SỞ (ROLE & BRANCH AUTHORIZATION)
    // =========================================================================

    /**
     * Xác thực phiên và trả về vai trò CSKH hợp lệ của người dùng ({@code ADMIN}, {@code LE_TAN} hoặc {@code BAC_SI}).
     * Kiểm tra lần lượt quyền ADMIN, quyền {@code CUSTOMER_CARE_MANAGE}, danh sách role đang hoạt động và hồ sơ nhân sự;
     * ném 401/403 nếu tài khoản bị khóa hoặc không thuộc nhóm vai trò được phép.
     */
    @Override
    @Transactional(readOnly = true)
    public String requireCareRole(Long userId) {
        if (userId == null || userId <= 0) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Phiên đăng nhập không hợp lệ. Vui lòng đăng nhập lại.");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Không tìm thấy tài khoản đăng nhập."));

        if (Boolean.FALSE.equals(user.getIsActive())
                || (user.getStatus() != null && !"ACTIVE".equalsIgnoreCase(user.getStatus()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản của bạn đã bị khóa hoặc ngưng hoạt động.");
        }

        if (userRepository.hasActiveAdminRole(userId)) {
            return "ADMIN";
        }

        if (userRepository.hasActivePermission(userId, "CUSTOMER_CARE_MANAGE")) {
            List<String> userRoles = taskRepository.findActiveRoleNamesByUserId(userId);
            if (userRoles != null) {
                for (String r : userRoles) {
                    if ("BAC_SI".equalsIgnoreCase(r) || "ROLE_BAC_SI".equalsIgnoreCase(r) || "DOCTOR".equalsIgnoreCase(r)) {
                        return "BAC_SI";
                    }
                }
            }
            return "LE_TAN";
        }

        List<String> activeRoles = taskRepository.findActiveRoleNamesByUserId(userId);
        if (activeRoles != null && !activeRoles.isEmpty()) {
            for (String role : activeRoles) {
                if ("ADMIN".equalsIgnoreCase(role) || "ROLE_ADMIN".equalsIgnoreCase(role)) {
                    return "ADMIN";
                }
            }
            for (String role : activeRoles) {
                if ("BAC_SI".equalsIgnoreCase(role) || "ROLE_BAC_SI".equalsIgnoreCase(role) || "DOCTOR".equalsIgnoreCase(role)) {
                    return "BAC_SI";
                }
            }
            for (String role : activeRoles) {
                if ("LE_TAN".equalsIgnoreCase(role) || "ROLE_LE_TAN".equalsIgnoreCase(role)
                        || "CSKH".equalsIgnoreCase(role) || "RECEPTIONIST".equalsIgnoreCase(role)) {
                    return "LE_TAN";
                }
            }
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Bạn không có quyền truy cập trang Quản lý Chăm sóc khách hàng. Chức năng này chỉ dành cho Admin, Lễ tân và Bác sĩ."
            );
        }

        Optional<StaffProfile> staffOpt = staffRepository.findByUser_UserId(userId);
        if (staffOpt.isPresent() && staffOpt.get().getStatus() == StaffStatus.ACTIVE) {
            StaffProfile sp = staffOpt.get();
            if (isDoctorStaff(sp)) {
                return "BAC_SI";
            }
            if (isReceptionistStaff(sp)) {
                return "LE_TAN";
            }
        }

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Bạn không có quyền truy cập trang Quản lý Chăm sóc khách hàng. Chức năng này chỉ dành cho Admin, Lễ tân và Bác sĩ."
        );
    }

    /**
     * Xác định người dùng có phải Quản trị viên toàn hệ thống (không bị giới hạn theo chi nhánh cụ thể) hay không.
     * Admin phạm vi chi nhánh (có {@code primary_branch_id} hoặc {@code managedBranchIds} và không phải root {@code admin})
     * sẽ trả về {@code false} và phải tuân thủ phạm vi chi nhánh được phân công.
     */
    private boolean isSystemWideAdmin(Long userId, String careRole) {
        if (!"ADMIN".equals(careRole) || userId == null) {
            return false;
        }
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            return true;
        }
        if (com.cvdcms.security.RbacCatalog.isRootAdmin(user)) {
            return true;
        }
        if (user.getBranch() != null && user.getBranch().getBranchId() != null) {
            return false;
        }
        com.cvdcms.entity.vo.UserAccessControlVO ac = user.getAccessControl();
        if (ac != null && ac.getManagedBranchIds() != null) {
            for (Long bId : ac.getManagedBranchIds()) {
                if (bId != null && bId > 0) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Trả về danh sách chi nhánh người dùng được phép truy cập ({@code ADMIN} toàn hệ thống thấy tất cả chi nhánh đang hoạt động;
     * Admin phạm vi chi nhánh, {@code LE_TAN} và {@code BAC_SI} chỉ thấy chi nhánh được phân công chính thức).
     */
    private List<Branch> resolveAllowedBranches(Long userId, String careRole) {
        List<Branch> allActive = branchRepository.findByIsActiveTrueOrderByBranchNameAsc();
        if (allActive.isEmpty()) {
            allActive = branchRepository.findAll();
        }

        if (isSystemWideAdmin(userId, careRole)) {
            return allActive;
        }

        Set<Long> allowedSet = new LinkedHashSet<>();
        Set<Long> repoManaged = userRepository.findManagedBranchIds(userId);
        if (repoManaged != null) {
            allowedSet.addAll(repoManaged);
        }
        userRepository.findById(userId).ifPresent(u -> {
            if (u.getBranch() != null && u.getBranch().getBranchId() != null) {
                allowedSet.add(u.getBranch().getBranchId());
            }
            com.cvdcms.entity.vo.UserAccessControlVO ac = u.getAccessControl();
            if (ac != null && ac.getManagedBranchIds() != null) {
                for (Long bId : ac.getManagedBranchIds()) {
                    if (bId != null && bId > 0) {
                        allowedSet.add(bId);
                    }
                }
            }
        });
        List<Long> explicitIds = taskRepository.findExplicitBranchIdsByUserId(userId);
        if (explicitIds != null) {
            allowedSet.addAll(explicitIds);
        }
        if (allowedSet.isEmpty()) {
            return List.of();
        }

        return allActive.stream()
                .filter(b -> b.getBranchId() != null
                        && !Boolean.FALSE.equals(b.getIsActive())
                        && allowedSet.contains(b.getBranchId()))
                .toList();
    }

    /**
     * Xác thực quyền truy cập vào {@code requestedBranchId} theo vai trò; tự động chọn chi nhánh đầu tiên cho nhân viên
     * nếu không truyền {@code requestedBranchId}, và chặn 403 nếu truy cập chéo chi nhánh.
     */
    private Long resolveAndAuthorizeBranchId(Long requestedBranchId, Long userId, boolean requireSpecificBranch) {
        String careRole = requireCareRole(userId);
        validateBranchIdIfPresent(requestedBranchId);

        if (isSystemWideAdmin(userId, careRole)) {
            if (requireSpecificBranch && requestedBranchId == null) {
                bad("Vui lòng chọn một cơ sở / chi nhánh cụ thể để thực hiện thao tác này.");
            }
            return requestedBranchId;
        }

        List<Branch> allowedBranches = resolveAllowedBranches(userId, careRole);
        if (allowedBranches.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Tài khoản của bạn chưa được phân công cơ sở làm việc nên không thể tiếp nhận chăm sóc khách hàng."
            );
        }

        Set<Long> allowedIds = allowedBranches.stream()
                .map(Branch::getBranchId)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        if (requestedBranchId == null) {
            return allowedIds.iterator().next();
        }

        if (!allowedIds.contains(requestedBranchId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Bạn chỉ có quyền xem và tiếp nhận chăm sóc bệnh nhân tại cơ sở mình đang công tác."
            );
        }

        return requestedBranchId;
    }

    /**
     * Kiểm tra người dùng hiện tại có quyền truy cập vào công việc {@code task} hay không (đối chiếu chi nhánh đối với non-system-ADMIN).
     */
    private String assertCanAccessTask(CrmTask task, Long userId) {
        String careRole = requireCareRole(userId);
        if (isSystemWideAdmin(userId, careRole)) {
            return careRole;
        }
        Long taskBranchId = task.getBranch() != null ? task.getBranch().getBranchId() : null;
        List<Branch> allowedBranches = resolveAllowedBranches(userId, careRole);
        boolean canAccess = taskBranchId != null && allowedBranches.stream()
                .anyMatch(b -> taskBranchId.equals(b.getBranchId()));
        if (!canAccess) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Công việc CSKH này thuộc cơ sở khác. Bạn chỉ được xem và tiếp nhận chăm sóc bệnh nhân tại cơ sở của mình."
            );
        }
        return careRole;
    }

    // =========================================================================
    // 1. CHI NHÁNH & DANH MỤC TRA CỨU (LOOKUPS)
    // =========================================================================

    /**
     * Lấy danh sách chi nhánh khả dụng, vai trò CSKH, {@code branchSelectionAllowed} và thông tin nhân viên hiện tại
     * cho bước khởi tạo giao diện {@code /customer-care}.
     */
    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getAccessibleBranches(Long userId) {
        String careRole = requireCareRole(userId);
        List<Branch> allowedBranches = resolveAllowedBranches(userId, careRole);
        if (!"ADMIN".equals(careRole) && allowedBranches.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Tài khoản của bạn chưa được phân công cơ sở làm việc nên không thể tiếp nhận chăm sóc khách hàng."
            );
        }

        List<BranchOptionDTO> options = allowedBranches.stream()
                .map(b -> new BranchOptionDTO(b.getBranchId(), b.getBranchCode(), b.getBranchName()))
                .toList();

        StaffProfile currentStaff = staffRepository.findByUser_UserId(userId).orElse(null);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("careRole", careRole);
        res.put("isAdmin", "ADMIN".equals(careRole));
        res.put("branchSelectionAllowed", isSystemWideAdmin(userId, careRole) || options.size() > 1);
        res.put("currentStaffId", currentStaff != null ? currentStaff.getStaffId() : null);
        res.put("currentStaffName", currentStaff != null ? currentStaff.getFullName() : null);
        res.put("branches", options);
        return res;
    }

    /**
     * Lấy danh mục nhân viên CSKH, bác sĩ, bệnh nhân, lịch hẹn, lượt khám và đơn thuốc hợp lệ thuộc chi nhánh được phân quyền
     * để đổ dữ liệu vào bộ lọc và các modal tạo/sửa/chuyển bác sĩ.
     */
    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getLookups(Long branchId, Long userId) {
        Long effectiveBranchId = resolveAndAuthorizeBranchId(branchId, userId, false);

        List<StaffProfile> allStaff = staffRepository.findByStatus(StaffStatus.ACTIVE);
        if (allStaff.isEmpty()) {
            allStaff = staffRepository.findAll();
        }

        List<StaffProfile> branchStaff = allStaff;
        if (effectiveBranchId != null) {
            List<Long> staffIdsAtBranch = taskRepository.findActiveStaffIdsByBranch(effectiveBranchId);
            if (staffIdsAtBranch != null && !staffIdsAtBranch.isEmpty()) {
                Set<Long> idSet = new HashSet<>(staffIdsAtBranch);
                List<StaffProfile> filteredStaff = allStaff.stream()
                        .filter(s -> idSet.contains(s.getStaffId()))
                        .toList();
                if (!filteredStaff.isEmpty()) {
                    branchStaff = filteredStaff;
                }
            }
        }

        List<Map<String, Object>> staffOptions = new ArrayList<>();
        List<Map<String, Object>> doctorOptions = new ArrayList<>();

        for (StaffProfile s : branchStaff) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("staffId", s.getStaffId());
            item.put("staffCode", s.getStaffCode());
            item.put("fullName", s.getFullName());
            item.put("department", s.getDepartment());
            item.put("positionTitle", s.getPositionTitle());
            boolean isDoc = isDoctorStaff(s);
            item.put("isDoctor", isDoc);
            staffOptions.add(item);
            if (isDoc) {
                doctorOptions.add(item);
            }
        }
        if (doctorOptions.isEmpty()) {
            doctorOptions.addAll(staffOptions);
        }

        List<Appointment> appointments = appointmentRepository.findByBranchWithDetails(effectiveBranchId);
        List<Visit> visits = taskRepository.findValidVisitsByBranchForLookup(effectiveBranchId);
        List<com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionEntryVO> prescriptions = prescriptionRepository != null
                ? prescriptionRepository.findByBranchOrderByCreatedAtDesc(effectiveBranchId)
                : List.of();

        List<PatientProfile> allPatients = patientRepository.findAll();
        Set<Long> branchPatientIds = new HashSet<>();
        if (effectiveBranchId != null) {
            for (Appointment a : appointments) {
                if (a.getPatientProfile() != null) branchPatientIds.add(a.getPatientProfile().getProfileId());
            }
            for (Visit v : visits) {
                if (v.getPatientProfile() != null) branchPatientIds.add(v.getPatientProfile().getProfileId());
            }
            for (com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionEntryVO pr : prescriptions) {
                if (pr.getPatientProfile() != null) branchPatientIds.add(pr.getPatientProfile().getProfileId());
            }
            for (CrmTask t : taskRepository.findAllByBranchAndTypesWithDetails(effectiveBranchId, CrmTaskRepository.CUSTOMER_CARE_TYPES)) {
                if (t.getPatientProfile() != null) branchPatientIds.add(t.getPatientProfile().getProfileId());
            }
        }

        List<Map<String, Object>> patientOptions = allPatients.stream()
                .filter(p -> effectiveBranchId == null
                        || (p.getPreferredBranch() != null && effectiveBranchId.equals(p.getPreferredBranch().getBranchId()))
                        || branchPatientIds.contains(p.getProfileId()))
                .sorted(Comparator.comparing(PatientProfile::getProfileId).reversed())
                .map(p -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("profileId", p.getProfileId());
                    m.put("patientCode", p.getPatientCode());
                    m.put("fullName", p.getFullName());
                    m.put("phoneNumber", p.getPhoneNumber());
                    m.put("gender", p.getGender());
                    m.put("dob", p.getDob());
                    m.put("preferredBranchId", p.getPreferredBranch() != null ? p.getPreferredBranch().getBranchId() : null);
                    return m;
                })
                .toList();

        List<Map<String, Object>> appointmentOptions = appointments.stream()
                .limit(200)
                .map(a -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("appointmentId", a.getAppointmentId());
                    m.put("appointmentCode", a.getAppointmentCode());
                    m.put("profileId", a.getPatientProfile().getProfileId());
                    m.put("patientName", a.getPatientProfile().getFullName());
                    m.put("appointmentDate", a.getAppointmentDate());
                    m.put("expectedTime", a.getExpectedTime());
                    m.put("status", a.getStatus() != null ? a.getStatus().name() : null);
                    m.put("serviceName", a.getService() != null ? a.getService().getServiceName() : null);
                    return m;
                })
                .toList();

        // Map prescriptions by visitId for quick lookup enrichment
        Map<Long, com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionEntryVO> latestPrescByVisit = new HashMap<>();
        for (com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionEntryVO pr : prescriptions) {
            if (pr.getVisit() != null && pr.getVisit().getVisitId() != null) {
                latestPrescByVisit.putIfAbsent(pr.getVisit().getVisitId(), pr);
            }
        }

        List<Map<String, Object>> visitOptions = visits.stream()
                .limit(200)
                .map(v -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("visitId", v.getVisitId());
                    m.put("visitCode", v.getVisitCode());
                    m.put("profileId", v.getPatientProfile().getProfileId());
                    m.put("patientName", v.getPatientProfile().getFullName());
                    m.put("checkInAt", v.getCheckInAt());
                    m.put("status", v.getStatus() != null ? v.getStatus().name() : null);
                    m.put("doctorName", v.getPrimaryDoctor() != null ? v.getPrimaryDoctor().getFullName() : null);
                    m.put("initialSymptoms", v.getInitialSymptoms());
                    m.put("notes", v.getNotes());
                    com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionEntryVO pr = latestPrescByVisit.get(v.getVisitId());
                    if (pr != null) {
                        m.put("prescriptionId", pr.getPrescriptionId());
                        m.put("prescriptionCode", pr.getPrescriptionCode());
                        m.put("diagnosisText", pr.getDiagnosisText());
                        m.put("adviceNotes", pr.getAdviceNotes());
                    }
                    m.put("examinationDetailUrl", buildExaminationDetailUrl(v.getVisitId()));
                    return m;
                })
                .toList();

        List<Map<String, Object>> prescriptionOptions = prescriptions.stream()
                .limit(200)
                .map(pr -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("prescriptionId", pr.getPrescriptionId());
                    m.put("prescriptionCode", pr.getPrescriptionCode());
                    m.put("profileId", pr.getPatientProfile().getProfileId());
                    m.put("visitId", pr.getVisit() != null ? pr.getVisit().getVisitId() : null);
                    m.put("diagnosisText", pr.getDiagnosisText());
                    m.put("adviceNotes", pr.getAdviceNotes());
                    m.put("followupDate", pr.getFollowupDate());
                    return m;
                })
                .toList();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("staffList", staffOptions);
        res.put("doctorList", doctorOptions);
        res.put("patients", patientOptions);
        res.put("appointments", appointmentOptions);
        res.put("visits", visitOptions);
        res.put("prescriptions", prescriptionOptions);
        return res;
    }

    // =========================================================================
    // 2. THỐNG KÊ KPI SUMMARY CARDS & ĐẾM SỐ LƯỢNG THEO NHÓM (SCR-44.1 & SCR-44.2)
    // =========================================================================

    /**
     * Tính toán các chỉ số KPI tổng quan (tổng công việc, đến hạn hôm nay, quá hạn, sắp tới, chờ bác sĩ phản hồi,
     * bác sĩ đã phản hồi, hoàn thành, tỷ lệ hoàn thành) và bộ đếm {@code groupCounts} cho từng tab/nhóm CSKH.
     */
    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getSummary(Long branchId, Long userId) {
        Long effectiveBranchId = resolveAndAuthorizeBranchId(branchId, userId, false);

        List<CrmTask> tasks = taskRepository.findAllByBranchAndTypesWithDetails(effectiveBranchId, CrmTaskRepository.CUSTOMER_CARE_TYPES);
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        Long currentStaffId = userId != null
                ? staffRepository.findByUser_UserId(userId).map(StaffProfile::getStaffId).orElse(null)
                : null;

        long totalTasks = tasks.size();
        long pendingCount = 0L;
        long inProgressCount = 0L;
        long dueTodayCount = 0L;
        long overdueCount = 0L;
        long upcomingCount = 0L;
        long actionableOverdueCount = 0L;
        long actionableTodayCount = 0L;
        long actionableUpcomingCount = 0L;
        long myTasksCount = 0L;
        long retryPendingCount = 0L;
        long escalatedCount = 0L;
        long waitingDoctorResponseCount = 0L;
        long doctorRespondedCount = 0L;
        long completedCount = 0L;
        long cancelledCount = 0L;

        Map<String, Long> groupCounts = new LinkedHashMap<>();
        List<String> groups = List.of(
                "ALL", "ACTIONABLE", "TODAY", "OVERDUE", "POST_TREATMENT", "APPOINTMENT_REMINDER",
                "INSTALLMENT_REMINDER", "NO_SHOW_RECALL", "NO_SERVICE_FOLLOWUP",
                "FEEDBACK_COMPLAINT", "ESCALATED", "COMPLETED", "CANCELLED", "MY_TASKS"
        );
        groups.forEach(g -> groupCounts.put(g, 0L));

        for (CrmTask t : tasks) {
            List<CrmInteractionVO> taskInteractions = getSortedInteractions(t);
            CrmInteractionVO latest = taskInteractions.isEmpty() ? null : taskInteractions.get(0);

            CustomerCareTaskStatus st = t.getCareStatus();
            boolean isActionable = st == CustomerCareTaskStatus.PENDING || st == CustomerCareTaskStatus.IN_PROGRESS;
            boolean isActive = isActionable || st == CustomerCareTaskStatus.ESCALATED_TO_DOCTOR;

            if (st == CustomerCareTaskStatus.PENDING) pendingCount++;
            if (st == CustomerCareTaskStatus.IN_PROGRESS) inProgressCount++;
            if (st == CustomerCareTaskStatus.COMPLETED) completedCount++;
            if (st == CustomerCareTaskStatus.CANCELLED) cancelledCount++;

            if (st == CustomerCareTaskStatus.ESCALATED_TO_DOCTOR) {
                escalatedCount++;
                if (t.getDoctorResponse() != null && !t.getDoctorResponse().isBlank()) {
                    doctorRespondedCount++;
                } else {
                    waitingDoctorResponseCount++;
                }
            }

            if (isActive && t.getDueDate() != null) {
                if (t.getDueDate().isEqual(today)) {
                    dueTodayCount++;
                    if (isActionable) actionableTodayCount++;
                } else if (t.getDueDate().isBefore(today)) {
                    overdueCount++;
                    if (isActionable) actionableOverdueCount++;
                } else {
                    upcomingCount++;
                    if (isActionable) actionableUpcomingCount++;
                }
            }

            if (isActive && currentStaffId != null && isTaskAssignedToStaff(t, currentStaffId)) {
                myTasksCount++;
            }

            if (isActive && latest != null && latest.getNextRetryAt() != null) {
                retryPendingCount++;
            }

            for (String grp : groups) {
                if ("MY_TASKS".equals(grp)) {
                    if (isActive && currentStaffId != null && isTaskAssignedToStaff(t, currentStaffId)) {
                        groupCounts.put(grp, groupCounts.get(grp) + 1L);
                    }
                } else if (matchesTabGroup(t, latest, grp, today)) {
                    groupCounts.put(grp, groupCounts.get(grp) + 1L);
                }
            }
        }

        long dueOrOverdueTotal = dueTodayCount + overdueCount;
        long openAllCount = pendingCount + inProgressCount + escalatedCount;
        int completionRate = totalTasks > 0
                ? (int) Math.round((completedCount * 100.0) / totalTasks)
                : 0;

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("branchId", effectiveBranchId);
        summary.put("totalTasks", totalTasks);
        summary.put("pendingCount", pendingCount);
        summary.put("inProgressCount", inProgressCount);
        summary.put("activeTasks", pendingCount + inProgressCount);
        summary.put("openAllCount", openAllCount);
        summary.put("dueOrOverdueTasks", dueOrOverdueTotal);
        summary.put("dueTodayTasks", dueTodayCount);
        summary.put("overdueTasks", overdueCount);
        summary.put("upcomingTasks", upcomingCount);
        summary.put("actionableOverdueCount", actionableOverdueCount);
        summary.put("actionableTodayCount", actionableTodayCount);
        summary.put("actionableUpcomingCount", actionableUpcomingCount);
        summary.put("myTasksCount", myTasksCount);
        summary.put("retryPendingCount", retryPendingCount);
        summary.put("escalatedTasks", escalatedCount);
        summary.put("waitingDoctorResponseCount", waitingDoctorResponseCount);
        summary.put("doctorRespondedCount", doctorRespondedCount);
        summary.put("completedTasks", completedCount);
        summary.put("cancelledTasks", cancelledCount);
        summary.put("completionRate", completionRate);
        summary.put("groupCounts", groupCounts);
        return summary;
    }

    // =========================================================================
    // 3. TÌM KIẾM, LỌC PHÂN NHÓM VÀ PHÂN TRANG CÔNG VIỆC CSKH (SCR-44.1, SCR-44.2, SCR-44.5)
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public Page<CustomerCareTaskDTO> searchTasks(
            Long branchId,
            String tabGroup,
            String status,
            Long assignedStaffId,
            Long escalatedToDoctorId,
            LocalDate fromDate,
            LocalDate toDate,
            String keyword,
            Pageable pageable,
            Long userId) {
        return searchTasks(branchId, tabGroup, status, assignedStaffId, escalatedToDoctorId,
                fromDate, toDate, keyword, null, null, null, false, pageable, userId);
    }

    /**
     * Tìm kiếm, lọc đa tiêu chí (tab Today/All/Overdue/Escalated/Actionable/Completed, trạng thái, nhân viên, bác sĩ,
     * hạn xử lý, nhóm CSKH, phản hồi bác sĩ, công việc của tôi, từ khóa), sắp xếp ưu tiên (Quá hạn -> Hôm nay -> Sắp tới)
     * và phân trang danh sách công việc CSKH.
     */
    @Override
    @Transactional(readOnly = true)
    public Page<CustomerCareTaskDTO> searchTasks(
            Long branchId,
            String tabGroup,
            String status,
            Long assignedStaffId,
            Long escalatedToDoctorId,
            LocalDate fromDate,
            LocalDate toDate,
            String keyword,
            String dueFilter,
            String careGroupFilter,
            String doctorResponseFilter,
            Boolean myTasksOnly,
            Pageable pageable,
            Long userId) {

        Long effectiveBranchId = resolveAndAuthorizeBranchId(branchId, userId, false);
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            bad("Từ ngày không được lớn hơn Đến ngày.");
        }

        List<CrmTask> allTasks = taskRepository.findAllByBranchAndTypesWithDetails(effectiveBranchId, CrmTaskRepository.CUSTOMER_CARE_TYPES);

        LocalDate today = LocalDate.now(CLINIC_ZONE);
        Long currentStaffId = Boolean.TRUE.equals(myTasksOnly) || "MY_TASKS".equalsIgnoreCase(tabGroup)
                ? (userId != null ? staffRepository.findByUser_UserId(userId).map(StaffProfile::getStaffId).orElse(null) : null)
                : null;

        List<CrmTask> matchedTasks = filterTasks(
                allTasks, today,
                tabGroup, status, assignedStaffId, escalatedToDoctorId,
                fromDate, toDate, keyword, dueFilter, careGroupFilter,
                doctorResponseFilter, myTasksOnly, currentStaffId
        );

        // Sắp xếp ưu tiên: Quá hạn lên đầu, đến Hôm nay, rồi Sắp tới; sau đó theo taskId desc
        matchedTasks.sort((a, b) -> {
            int pA = resolveSortPriority(a, today);
            int pB = resolveSortPriority(b, today);
            if (pA != pB) return Integer.compare(pA, pB);
            if (a.getDueDate() != null && b.getDueDate() != null && !a.getDueDate().equals(b.getDueDate())) {
                return a.getDueDate().compareTo(b.getDueDate());
            }
            return Long.compare(b.getTaskId() != null ? b.getTaskId() : 0L, a.getTaskId() != null ? a.getTaskId() : 0L);
        });

        int total = matchedTasks.size();
        int start = (int) pageable.getOffset();
        if (start >= total) {
            return new PageImpl<>(List.of(), pageable, total);
        }
        int end = Math.min(start + pageable.getPageSize(), total);
        List<CustomerCareTaskDTO> pageContent = matchedTasks.subList(start, end).stream()
                .map(task -> toTaskDTO(task, getSortedInteractions(task), false))
                .toList();
        return new PageImpl<>(pageContent, pageable, total);
    }

    /**
     * Lấy toàn bộ công việc CSKH trong khoảng ngày {@code startDate..endDate} theo bộ lọc để hiển thị trên lưới Lịch (Calendar).
     */
    @Override
    @Transactional(readOnly = true)
    public List<CustomerCareTaskDTO> getCalendarTasks(
            Long branchId,
            LocalDate startDate,
            LocalDate endDate,
            Long assignedStaffId,
            Long escalatedToDoctorId,
            String careGroupFilter,
            String status,
            Boolean myTasksOnly,
            Long userId) {

        Long effectiveBranchId = resolveAndAuthorizeBranchId(branchId, userId, false);
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            bad("Ngày bắt đầu không được lớn hơn ngày kết thúc.");
        }

        List<CrmTask> allTasks = taskRepository.findAllByBranchAndTypesWithDetails(effectiveBranchId, CrmTaskRepository.CUSTOMER_CARE_TYPES);
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        Long currentStaffId = Boolean.TRUE.equals(myTasksOnly)
                ? (userId != null ? staffRepository.findByUser_UserId(userId).map(StaffProfile::getStaffId).orElse(null) : null)
                : null;

        List<CrmTask> matched = filterTasks(
                allTasks, today,
                "ALL", status, assignedStaffId, escalatedToDoctorId,
                startDate, endDate, null, null, careGroupFilter,
                null, myTasksOnly, currentStaffId
        );

        return matched.stream()
                .map(task -> toTaskDTO(task, getSortedInteractions(task), false))
                .toList();
    }

    /**
     * Áp dụng toàn bộ điều kiện lọc (tabGroup, myTasksOnly, careGroupFilter, dueFilter, doctorResponseFilter,
     * status, assignedStaffId, escalatedToDoctorId, khoảng ngày và từ khóa) lên danh sách công việc tại chi nhánh.
     */
    private List<CrmTask> filterTasks(
            List<CrmTask> allTasks,
            LocalDate today,
            String tabGroup,
            String status,
            Long assignedStaffId,
            Long escalatedToDoctorId,
            LocalDate fromDate,
            LocalDate toDate,
            String keyword,
            String dueFilter,
            String careGroupFilter,
            String doctorResponseFilter,
            Boolean myTasksOnly,
            Long currentStaffId) {

        String normGroup = trimToNull(tabGroup) == null ? "ALL" : tabGroup.trim().toUpperCase(Locale.ROOT);
        String normStatus = trimToNull(status) == null ? null : status.trim().toUpperCase(Locale.ROOT);
        String normKeyword = trimToNull(keyword) == null ? null : keyword.trim().toLowerCase(Locale.ROOT);
        String normDue = trimToNull(dueFilter) == null ? null : dueFilter.trim().toUpperCase(Locale.ROOT);
        String normCareGroup = trimToNull(careGroupFilter) == null ? null : careGroupFilter.trim().toUpperCase(Locale.ROOT);
        String normDocResp = trimToNull(doctorResponseFilter) == null ? null : doctorResponseFilter.trim().toUpperCase(Locale.ROOT);

        List<CrmTask> matchedTasks = new ArrayList<>();
        for (CrmTask task : allTasks) {
            List<CrmInteractionVO> taskInteractions = getSortedInteractions(task);
            CrmInteractionVO latest = taskInteractions.isEmpty() ? null : taskInteractions.get(0);

            if ("MY_TASKS".equals(normGroup)) {
                boolean isActive = task.getCareStatus() != CustomerCareTaskStatus.COMPLETED
                        && task.getCareStatus() != CustomerCareTaskStatus.CANCELLED;
                if (!isActive || currentStaffId == null || !isTaskAssignedToStaff(task, currentStaffId)) {
                    continue;
                }
            } else if (!matchesTabGroup(task, latest, normGroup, today)) {
                continue;
            }

            if (Boolean.TRUE.equals(myTasksOnly)) {
                if (currentStaffId == null || !isTaskAssignedToStaff(task, currentStaffId)) {
                    continue;
                }
            }
            if (normCareGroup != null && !"ALL".equals(normCareGroup)) {
                if (!matchesTabGroup(task, latest, normCareGroup, today)) {
                    continue;
                }
            }
            if (normDue != null && !"ALL".equals(normDue)) {
                String bucket = resolveDueBucket(task, today);
                if (!normDue.equals(bucket)) {
                    continue;
                }
            }
            if (normDocResp != null && !"ALL".equals(normDocResp)) {
                boolean hasResp = task.getDoctorResponse() != null && !task.getDoctorResponse().isBlank();
                if ("WAITING".equals(normDocResp) && hasResp) continue;
                if ("RESPONDED".equals(normDocResp) && !hasResp) continue;
            }
            if (normStatus != null && !task.getCareStatus().name().equalsIgnoreCase(normStatus)) {
                continue;
            }
            if (assignedStaffId != null && assignedStaffId > 0) {
                if (task.getAssignedStaff() == null || !assignedStaffId.equals(task.getAssignedStaff().getStaffId())) {
                    continue;
                }
            }
            if (escalatedToDoctorId != null && escalatedToDoctorId > 0) {
                if (task.getEscalatedToDoctorId() == null || !escalatedToDoctorId.equals(task.getEscalatedToDoctorId())) {
                    continue;
                }
            }
            if (fromDate != null && (task.getDueDate() == null || task.getDueDate().isBefore(fromDate))) {
                continue;
            }
            if (toDate != null && (task.getDueDate() == null || task.getDueDate().isAfter(toDate))) {
                continue;
            }
            if (normKeyword != null && !matchesKeyword(task, normKeyword)) {
                continue;
            }

            matchedTasks.add(task);
        }
        return matchedTasks;
    }

    private boolean isTaskAssignedToStaff(CrmTask t, Long staffId) {
        if (staffId == null) return false;
        boolean isAssignee = t.getAssignedStaff() != null && staffId.equals(t.getAssignedStaff().getStaffId());
        boolean isEscalatedDoc = t.getEscalatedToDoctorId() != null && staffId.equals(t.getEscalatedToDoctorId());
        return isAssignee || isEscalatedDoc;
    }

    private String resolveDueBucket(CrmTask t, LocalDate today) {
        if (t.getCareStatus() == CustomerCareTaskStatus.COMPLETED) return "COMPLETED";
        if (t.getCareStatus() == CustomerCareTaskStatus.CANCELLED) return "CANCELLED";
        if (t.getDueDate() == null) return "TODAY";
        if (t.getDueDate().isBefore(today)) return "OVERDUE";
        if (t.getDueDate().isEqual(today)) return "TODAY";
        return "UPCOMING";
    }

    private int resolveSortPriority(CrmTask t, LocalDate today) {
        return switch (resolveDueBucket(t, today)) {
            case "OVERDUE" -> 1;
            case "TODAY" -> 2;
            case "UPCOMING" -> 3;
            case "COMPLETED" -> 4;
            default -> 5;
        };
    }

    /**
     * Lấy chi tiết đầy đủ một công việc CSKH kèm lịch sử tương tác, thông tin khám lâm sàng, chẩn đoán và đơn thuốc.
     */
    @Override
    @Transactional(readOnly = true)
    public CustomerCareTaskDTO getTaskDetail(Long taskId, Long userId) {
        if (taskId == null || taskId <= 0) {
            bad("Mã công việc CSKH không hợp lệ.");
        }
        CrmTask task = taskRepository.findByIdWithDetails(taskId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy công việc CSKH."));
        assertCanAccessTask(task, userId);

        List<CrmInteractionVO> interactions = getSortedInteractions(task);
        CustomerCareTaskDTO resultDto = toTaskDTO(task, interactions, true);
        enrichAppointmentCapabilities(resultDto, task, userId);
        return resultDto;
    }

    // =========================================================================
    // 4. LẬP LỊCH / PHÂN CÔNG THỦ CÔNG & TỰ ĐỘNG TỔNG HỢP CÔNG VIỆC (SCR-44.3)
    // =========================================================================

    /**
     * Tạo mới một công việc CSKH thủ công: kiểm tra quyền chi nhánh, chống tạo trùng task đang mở cho cùng bệnh nhân/hồ sơ,
     * gán nhân viên phụ trách (mặc định là người tạo nếu không chỉ định), đính kèm liên kết khám/hẹn/đơn thuốc và gửi thông báo.
     */
    @Override
    @Transactional
    public CustomerCareTaskDTO createTask(CustomerCareCreateDTO dto, Long userId) {
        if (dto == null) {
            bad("Dữ liệu lập lịch CSKH không được để trống.");
        }
        Long effectiveBranchId = resolveAndAuthorizeBranchId(dto.getBranchId(), userId, true);

        if (dto.getProfileId() == null || dto.getProfileId() <= 0) {
            bad("Vui lòng chọn hồ sơ bệnh nhân cần chăm sóc.");
        }
        if (dto.getDueDate() == null) {
            bad("Vui lòng chọn hạn hoàn thành (due_date) cho công việc CSKH.");
        }

        Branch branch = branchRepository.findById(effectiveBranchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy chi nhánh."));
        PatientProfile patient = patientRepository.findById(dto.getProfileId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy hồ sơ bệnh nhân."));

        String requestedGroup = trimToNull(dto.getCareGroup());
        if (requestedGroup == null) {
            requestedGroup = trimToNull(dto.getTaskType());
        }
        if (requestedGroup == null) {
            bad("Vui lòng chọn phân nhóm / loại công việc chăm sóc khách hàng.");
        }

        CustomerCareTaskType resolvedType = mapCareGroupToDbType(requestedGroup);
        String formattedNotes = formatNotesWithGroupTag(requestedGroup, dto.getNotes());

        // Kiểm tra chống tạo trùng công việc CSKH đang hoạt động (PENDING, IN_PROGRESS, ESCALATED_TO_DOCTOR)
        assertNoActiveDuplicateTask(effectiveBranchId, dto.getProfileId(), requestedGroup, resolvedType,
                dto.getVisitId(), dto.getAppointmentId(), dto.getPrescriptionId(), dto.getDueDate());

        CrmTask task = new CrmTask();
        task.setTaskCode(generateUniqueTaskCode());
        task.setBranch(branch);
        task.setPatientProfile(patient);
        task.setNotes(formattedNotes);
        task.setCareTaskType(resolvedType);
        task.setDueDate(dto.getDueDate());
        task.setCareStatus(CustomerCareTaskStatus.PENDING);

        if (dto.getAssignedStaffId() != null && dto.getAssignedStaffId() > 0) {
            StaffProfile staff = staffRepository.findById(dto.getAssignedStaffId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy nhân viên được phân công."));
            task.setAssignedStaff(staff);
        } else {
            staffRepository.findByUser_UserId(userId).ifPresent(task::setAssignedStaff);
        }

        attachOptionalLinks(task, dto.getVisitId(), dto.getAppointmentId(), dto.getPrescriptionId());

        CrmTask saved = taskRepository.save(task);
        CrmTask resultTask = saved != null ? saved : task;
        if (notificationService != null) {
            String actorName = resolveActorDisplayName(userId);
            notificationService.notifyTaskCreated(resultTask, userId, actorName, false);
        }
        return toTaskDTO(resultTask, List.of(), true);
    }

    /**
     * Kiểm tra chống trùng lặp công việc CSKH đang hoạt động ({@code PENDING / IN_PROGRESS / ESCALATED_TO_DOCTOR})
     * cho cùng bệnh nhân, cùng chi nhánh, cùng nhóm/loại và cùng ca khám / lịch hẹn / đơn thuốc / ngày hạn.
     */
    private void assertNoActiveDuplicateTask(
            Long branchId,
            Long profileId,
            String requestedGroup,
            CustomerCareTaskType resolvedType,
            Long visitId,
            Long appointmentId,
            Long prescriptionId,
            LocalDate dueDate) {

        List<CrmTask> existingForPatient = taskRepository.findByPatientProfileIdAndTypesWithDetails(
                profileId, CrmTaskRepository.CUSTOMER_CARE_TYPES);
        if (existingForPatient == null || existingForPatient.isEmpty()) {
            return;
        }

        String normGroup = requestedGroup.trim().toUpperCase(Locale.ROOT);
        if ("POST_TREATMENT".equals(normGroup)) {
            normGroup = "POST_TREATMENT_FOLLOWUP";
        }

        for (CrmTask ex : existingForPatient) {
            if (ex.getCareStatus() == CustomerCareTaskStatus.COMPLETED || ex.getCareStatus() == CustomerCareTaskStatus.CANCELLED) {
                continue;
            }
            if (ex.getBranch() != null && branchId != null && !branchId.equals(ex.getBranch().getBranchId())) {
                continue;
            }
            String exGroup = resolveCareGroup(ex);
            boolean sameGroupOrType = normGroup.equalsIgnoreCase(exGroup) || resolvedType == ex.getCareTaskType();
            if (!sameGroupOrType) {
                continue;
            }

            if (visitId != null && visitId > 0 && visitId.equals(ex.getVisitId())) {
                bad("Bệnh nhân đã có công việc CSKH đang hoạt động (" + ex.getTaskCode() + ") cho ca khám này. Không thể tạo trùng.");
            }
            if (appointmentId != null && appointmentId > 0 && ex.getAppointment() != null && appointmentId.equals(ex.getAppointment().getAppointmentId())) {
                bad("Bệnh nhân đã có công việc CSKH đang hoạt động (" + ex.getTaskCode() + ") cho lịch hẹn này. Không thể tạo trùng.");
            }
            if (prescriptionId != null && prescriptionId > 0 && prescriptionId.equals(ex.getPrescriptionId())) {
                bad("Bệnh nhân đã có công việc CSKH đang hoạt động (" + ex.getTaskCode() + ") cho đơn thuốc này. Không thể tạo trùng.");
            }
            if ((visitId == null || visitId <= 0)
                    && (appointmentId == null || appointmentId <= 0)
                    && (prescriptionId == null || prescriptionId <= 0)
                    && dueDate != null && dueDate.equals(ex.getDueDate())
                    && normGroup.equalsIgnoreCase(exGroup)) {
                bad("Bệnh nhân đã có công việc CSKH cùng phân nhóm và cùng hạn hoàn thành (" + ex.getTaskCode() + "). Không thể tạo trùng.");
            }
        }
    }

    /**
     * Cập nhật thông tin/phân công lại một công việc CSKH đang mở (chặn sửa nếu đã {@code COMPLETED} hoặc {@code CANCELLED})
     * và phát sự kiện realtime cập nhật bảng/KPI.
     */
    @Override
    @Transactional
    public CustomerCareTaskDTO updateTask(Long taskId, CustomerCareCreateDTO dto, Long userId) {
        if (taskId == null || taskId <= 0) {
            bad("ID công việc không hợp lệ.");
        }
        CrmTask task = taskRepository.findByIdWithDetails(taskId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy công việc CSKH."));
        assertCanAccessTask(task, userId);
        assertTaskOpenForProcessing(task, "chỉnh sửa / phân công lại");

        if (dto.getProfileId() != null && dto.getProfileId() > 0) {
            PatientProfile patient = patientRepository.findById(dto.getProfileId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy hồ sơ bệnh nhân."));
            task.setPatientProfile(patient);
        }
        if (dto.getDueDate() != null) {
            task.setDueDate(dto.getDueDate());
        }
        String requestedGroup = trimToNull(dto.getCareGroup());
        if (requestedGroup == null) {
            requestedGroup = trimToNull(dto.getTaskType());
        }
        if (requestedGroup != null) {
            task.setNotes(formatNotesWithGroupTag(requestedGroup, dto.getNotes()));
            task.setCareTaskType(mapCareGroupToDbType(requestedGroup));
        } else if (dto.getNotes() != null) {
            task.setNotes(dto.getNotes().trim());
        }

        if (dto.getAssignedStaffId() != null) {
            if (dto.getAssignedStaffId() > 0) {
                StaffProfile staff = staffRepository.findById(dto.getAssignedStaffId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy nhân viên phụ trách."));
                task.setAssignedStaff(staff);
            } else {
                task.setAssignedStaff(null);
            }
        }

        attachOptionalLinks(task, dto.getVisitId(), dto.getAppointmentId(), dto.getPrescriptionId());

        CrmTask saved = taskRepository.save(task);
        CrmTask resultTask = saved != null ? saved : task;
        if (notificationService != null) {
            notificationService.notifyTaskUpdated(resultTask, userId, resolveActorDisplayName(userId));
        }
        return toTaskDTO(resultTask, getSortedInteractions(resultTask), true);
    }

    /**
     * Quét thủ công toàn bộ lượt khám đã hoàn thành, đơn thuốc hợp lệ và lịch hẹn (PENDING/CONFIRMED/NO_SHOW) tại chi nhánh
     * để sinh bù các công việc CSKH còn thiếu và trả về thống kê chi tiết số lượng tạo mới.
     */
    @Override
    @Transactional
    public Map<String, Object> autoGenerateTasks(Long branchId, Long userId) {
        Long effectiveBranchId = resolveAndAuthorizeBranchId(branchId, userId, true);

        Branch branch = branchRepository.findById(effectiveBranchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy chi nhánh."));

        StaffProfile defaultStaff = resolveDefaultCareStaff(userId, effectiveBranchId);
        LocalDate today = LocalDate.now();
        int createdPostTreatment = 0;
        int createdMedication = 0;
        int createdAppointment = 0;
        int createdNoShow = 0;

        // Không tự động sinh POST_TREATMENT_FOLLOWUP / MEDICATION_REMINDER khi bác sĩ không chủ động chọn chăm sóc.
        // 3. Quét các lịch hẹn hợp lệ tại cơ sở để tạo nhắc hẹn (APPOINTMENT_REMINDER) hoặc gọi lại lịch hẹn lỡ (NO_SHOW_RECALL)
        List<Appointment> appointments = appointmentRepository.findByBranchWithDetails(effectiveBranchId);
        for (Appointment a : appointments) {
            if (a.getPatientProfile() == null || a.getPatientProfile().getProfileId() == null || a.getStatus() == null) {
                continue;
            }
            if (a.getStatus() == AppointmentStatus.CONFIRMED || a.getStatus() == AppointmentStatus.PENDING) {
                if (!existsByAppointmentAndCareType(a.getAppointmentId(), CustomerCareTaskType.APPOINTMENT_REMINDER)) {
                    CrmTask t = new CrmTask();
                    t.setTaskCode(generateUniqueTaskCode());
                    t.setBranch(branch);
                    t.setPatientProfile(a.getPatientProfile());
                    t.setCareTaskType(CustomerCareTaskType.APPOINTMENT_REMINDER);
                    t.setAppointment(a);
                    t.setAssignedStaff(defaultStaff);
                    LocalDate due = a.getAppointmentDate() != null ? a.getAppointmentDate().minusDays(1) : today;
                    t.setDueDate(due);
                    t.setCareStatus(CustomerCareTaskStatus.PENDING);
                    t.setNotes("Nhắc lịch hẹn khám mã " + a.getAppointmentCode()
                            + " ngày " + a.getAppointmentDate()
                            + (a.getService() != null ? " (" + a.getService().getServiceName() + ")" : ""));
                    taskRepository.save(t);
                    createdAppointment++;
                }
            } else if (a.getStatus() == AppointmentStatus.NO_SHOW) {
                if (!existsByAppointmentAndCareType(a.getAppointmentId(), CustomerCareTaskType.NO_SHOW_RECALL)) {
                    CrmTask t = new CrmTask();
                    t.setTaskCode(generateUniqueTaskCode());
                    t.setBranch(branch);
                    t.setPatientProfile(a.getPatientProfile());
                    t.setCareTaskType(CustomerCareTaskType.NO_SHOW_RECALL);
                    t.setAppointment(a);
                    t.setAssignedStaff(defaultStaff);
                    t.setDueDate(today);
                    t.setCareStatus(CustomerCareTaskStatus.PENDING);
                    t.setNotes("Liên hệ đặt lại lịch cho bệnh nhân lỡ hẹn mã " + a.getAppointmentCode());
                    taskRepository.save(t);
                    createdNoShow++;
                }
            }
        }

        int totalCreated = createdPostTreatment + createdMedication + createdAppointment + createdNoShow;
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalCreated", totalCreated);
        result.put("createdPostTreatment", createdPostTreatment);
        result.put("createdMedication", createdMedication);
        result.put("createdAppointment", createdAppointment);
        result.put("createdNoShow", createdNoShow);
        result.put("message", totalCreated > 0
                ? "Đã tự động tổng hợp và tạo mới " + totalCreated + " công việc CSKH tại cơ sở " + branch.getBranchName() + "."
                : "Tất cả ca khám, đơn thuốc và lịch hẹn hợp lệ tại cơ sở " + branch.getBranchName() + " đã có đầy đủ công việc CSKH.");
        return result;
    }

    // =========================================================================
    // 5. GHI KẾT QUẢ LIÊN HỆ & HẸN GỌI LẠI (SCR-44.4)
    // =========================================================================

    /**
     * Ghi nhận một lần liên hệ/tương tác CSKH cho công việc đang mở:
     * <ul>
     *   <li>Bắt buộc nhập {@code nextRetryAt} khi kết quả là {@code NO_ANSWER} hoặc {@code BUSY}.</li>
     *   <li>Tự động cập nhật trạng thái công việc theo {@code nextStatus} hoặc theo kết quả liên hệ
     *       ({@code NO_ANSWER/BUSY/FAILED -> IN_PROGRESS} và dời {@code dueDate}; {@code CONNECTED/SCHEDULED_APPOINTMENT -> COMPLETED}).</li>
     *   <li>Phát sự kiện WebSocket cập nhật realtime.</li>
     * </ul>
     */
    @Override
    @Transactional
    public CustomerCareTaskDTO recordInteraction(Long taskId, CustomerCareInteractionCreateDTO dto, Long userId) {
        if (taskId == null || taskId <= 0) {
            bad("Mã công việc CSKH không hợp lệ.");
        }
        if (dto == null) {
            bad("Dữ liệu kết quả liên hệ không được để trống.");
        }

        CrmTask task = taskRepository.findByIdWithDetails(taskId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy công việc CSKH."));
        assertCanAccessTask(task, userId);
        assertTaskOpenForProcessing(task, "ghi nhận thêm kết quả liên hệ");

        InteractionChannel channel = parseChannel(dto.getChannel());
        ContactResult contactResult = parseContactResult(dto.getContactResult());

        String notes = trimToNull(dto.getNotes());
        if (notes == null || notes.length() < 3) {
            bad("Nội dung ghi chú kết quả liên hệ phải có ít nhất 3 ký tự.");
        }
        if (notes.length() > 2000) {
            bad("Nội dung ghi chú kết quả liên hệ tối đa 2000 ký tự.");
        }

        if (contactResult == ContactResult.NO_ANSWER || contactResult == ContactResult.BUSY) {
            if (dto.getNextRetryAt() == null) {
                bad("Khi kết quả liên hệ là Không bắt máy (NO_ANSWER) hoặc Máy bận (BUSY), bắt buộc phải nhập Thời gian hẹn gọi lại (next_retry_at).");
            }
        }

        StaffProfile performer = null;
        if (dto.getStaffId() != null && dto.getStaffId() > 0) {
            performer = staffRepository.findById(dto.getStaffId()).orElse(null);
        }
        if (performer == null && userId != null) {
            performer = staffRepository.findByUser_UserId(userId).orElse(null);
        }
        if (performer == null && task.getAssignedStaff() != null) {
            performer = task.getAssignedStaff();
        }
        if (performer == null) {
            performer = resolveDefaultCareStaff(userId, task.getBranch().getBranchId());
        }

        appendInteraction(task, performer, channel, contactResult, notes, dto.getNextRetryAt());

        String requestedStatus = trimToNull(dto.getNextStatus());
        if (requestedStatus != null) {
            task.setCareStatus(parseTaskStatus(requestedStatus));
        } else {
            if (contactResult == ContactResult.NO_ANSWER
                    || contactResult == ContactResult.BUSY
                    || contactResult == ContactResult.FAILED) {
                task.setCareStatus(CustomerCareTaskStatus.IN_PROGRESS);
                if (dto.getNextRetryAt() != null) {
                    task.setDueDate(dto.getNextRetryAt().toLocalDate());
                }
            } else if (contactResult == ContactResult.CONNECTED || contactResult == ContactResult.SCHEDULED_APPOINTMENT) {
                task.setCareStatus(CustomerCareTaskStatus.COMPLETED);
            }
        }

        if (task.getAssignedStaff() == null && performer != null) {
            task.setAssignedStaff(performer);
        }

        taskRepository.save(task);

        if (notificationService != null) {
            notificationService.notifyTaskUpdated(task, userId, resolveActorDisplayName(userId));
        }

        return toTaskDTO(task, getSortedInteractions(task), true);
    }

    // =========================================================================
    // 6. CHUYỂN BÁC SĨ HỖ TRỢ CHUYÊN MÔN & NHẬP PHẢN HỒI BÁC SĨ (SCR-44.5)
    // =========================================================================

    /**
     * Chuyển công việc CSKH lên Bác sĩ hỗ trợ chuyên môn ({@code ESCALATED_TO_DOCTOR}):
     * lưu bác sĩ tiếp nhận, lý do chuyển (bảo toàn {@code task.notes} gốc), ghi thêm 1 mốc vào bảng tương tác
     * và gửi thông báo ưu tiên cao (HIGH) + WebSocket cho Bác sĩ.
     */
    @Override
    @Transactional
    public CustomerCareTaskDTO escalateToDoctor(Long taskId, CustomerCareEscalateDTO dto, Long userId) {
        if (taskId == null || taskId <= 0) {
            bad("Mã công việc CSKH không hợp lệ.");
        }
        if (dto == null || dto.getEscalatedToDoctorId() == null || dto.getEscalatedToDoctorId() <= 0) {
            bad("Vui lòng chọn Bác sĩ tiếp nhận hỗ trợ chuyên môn.");
        }

        String reason = trimToNull(dto.getEscalationReason());
        if (reason == null || reason.length() < 5) {
            bad("Vui lòng nhập triệu chứng / lý do cần Bác sĩ tư vấn chuyên môn (ít nhất 5 ký tự).");
        }
        if (reason.length() > 2000) {
            bad("Lý do chuyển Bác sĩ tối đa 2000 ký tự.");
        }

        CrmTask task = taskRepository.findByIdWithDetails(taskId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy công việc CSKH."));
        assertCanAccessTask(task, userId);
        assertTaskOpenForProcessing(task, "chuyển Bác sĩ");
        if (!canEscalateToDoctor(task)) {
            bad("Loại công việc CSKH này không hỗ trợ chuyển Bác sĩ hỗ trợ chuyên môn.");
        }

        StaffProfile doctor = staffRepository.findById(dto.getEscalatedToDoctorId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy hồ sơ Bác sĩ được chọn."));
        if (doctor.getStatus() != StaffStatus.ACTIVE) {
            bad("Bác sĩ được chọn hiện không ở trạng thái hoạt động (ACTIVE).");
        }

        task.getOrCreatePayload().setEscalatedToDoctorId(doctor.getStaffId());
        task.getOrCreatePayload().setEscalatedToDoctorName(doctor.getFullName());
        task.getOrCreatePayload().setEscalatedAt(LocalDateTime.now(CLINIC_ZONE));
        task.getOrCreatePayload().setEscalationReason(reason);
        task.getOrCreatePayload().setEscalatedByUserId(userId);
        task.setCareStatus(CustomerCareTaskStatus.ESCALATED_TO_DOCTOR);

        StaffProfile performer = userId != null ? staffRepository.findByUser_UserId(userId).orElse(null) : null;
        if (performer == null) {
            performer = task.getAssignedStaff() != null ? task.getAssignedStaff() : resolveDefaultCareStaff(userId, task.getBranch().getBranchId());
        }
        if (performer != null) {
            appendInteraction(task, performer, InteractionChannel.IN_PERSON, ContactResult.CONNECTED,
                    "[Chuyển BS: " + doctor.getFullName() + "] " + reason, null);
        }

        taskRepository.save(task);

        if (notificationService != null) {
            notificationService.notifyEscalatedToDoctor(task, doctor, userId, resolveActorDisplayName(userId));
        }

        CustomerCareTaskDTO resultDto = toTaskDTO(task, getSortedInteractions(task), true);
        enrichAppointmentCapabilities(resultDto, task, userId);
        return resultDto;
    }

    /**
     * Bác sĩ (hoặc Admin) nhập phản hồi / chỉ định chuyên môn cho công việc CSKH:
     * chặn vai trò {@code LE_TAN} (403), cập nhật {@code doctorResponse}, chuyển trạng thái theo {@code nextStatus}
     * (ví dụ {@code IN_PROGRESS} để chuyển lại lễ tân gọi báo bệnh nhân hoặc {@code COMPLETED} để hoàn tất),
     * lưu log vào lịch sử tương tác và gửi thông báo cho lễ tân/nhân viên phụ trách.
     */
    @Override
    @Transactional
    public CustomerCareTaskDTO submitDoctorResponse(Long taskId, CustomerCareEscalateDTO dto, Long userId) {
        if (taskId == null || taskId <= 0) {
            bad("Mã công việc CSKH không hợp lệ.");
        }
        if (dto == null) {
            bad("Dữ liệu phản hồi chuyên môn không hợp lệ.");
        }

        String responseText = trimToNull(dto.getDoctorResponse());
        if (responseText == null || responseText.length() < 5) {
            bad("Vui lòng nhập nội dung phản hồi / chỉ định chuyên môn của Bác sĩ (ít nhất 5 ký tự).");
        }
        if (responseText.length() > 2000) {
            bad("Nội dung phản hồi chuyên môn tối đa 2000 ký tự.");
        }

        CrmTask task = taskRepository.findByIdWithDetails(taskId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy công việc CSKH."));

        String careRole = assertCanAccessTask(task, userId);
        if ("LE_TAN".equals(careRole)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Chỉ Bác sĩ hoặc Admin tại cơ sở mới có quyền nhập phản hồi / chỉ định chuyên môn (doctor_response)."
            );
        }
        assertTaskOpenForProcessing(task, "cập nhật phản hồi chuyên môn");

        task.getOrCreatePayload().setDoctorResponse(responseText);
        if (task.getEscalatedAt() == null) {
            task.getOrCreatePayload().setEscalatedAt(LocalDateTime.now());
        }
        if (task.getEscalatedToDoctorId() == null) {
            if (dto.getEscalatedToDoctorId() != null && dto.getEscalatedToDoctorId() > 0) {
                staffRepository.findById(dto.getEscalatedToDoctorId()).ifPresent(doc -> {
                    task.getOrCreatePayload().setEscalatedToDoctorId(doc.getStaffId());
                    task.getOrCreatePayload().setEscalatedToDoctorName(doc.getFullName());
                });
            } else {
                staffRepository.findByUser_UserId(userId).ifPresent(doc -> {
                    task.getOrCreatePayload().setEscalatedToDoctorId(doc.getStaffId());
                    task.getOrCreatePayload().setEscalatedToDoctorName(doc.getFullName());
                });
            }
        }

        String nextStatus = trimToNull(dto.getNextStatus());
        if (nextStatus != null) {
            task.setCareStatus(parseTaskStatus(nextStatus));
        }

        StaffProfile responder = userId != null ? staffRepository.findByUser_UserId(userId).orElse(null) : null;
        if (responder == null && task.getEscalatedToDoctorId() != null) {
            responder = staffRepository.findById(task.getEscalatedToDoctorId()).orElse(null);
        }
        if (responder == null) {
            responder = resolveDefaultCareStaff(userId, task.getBranch().getBranchId());
        }
        if (responder != null) {
            appendInteraction(task, responder, InteractionChannel.IN_PERSON, ContactResult.CONNECTED,
                    "[Phản hồi BS - " + formatStatusLabel(task.getCareStatus()) + "] " + responseText, null);
        }

        taskRepository.save(task);

        if (notificationService != null) {
            String docName = responder != null ? responder.getFullName() : resolveActorDisplayName(userId);
            notificationService.notifyDoctorResponded(task, userId, docName);
        }

        CustomerCareTaskDTO resultDto = toTaskDTO(task, getSortedInteractions(task), true);
        enrichAppointmentCapabilities(resultDto, task, userId);
        return resultDto;
    }

    /**
     * Khóa xử lý đối với công việc đã đóng (COMPLETED / CANCELLED).
     * Chỉ chặn đúng công việc có taskId tương ứng, không ảnh hưởng các công việc khác của cùng bệnh nhân.
     */
    private void assertTaskOpenForProcessing(CrmTask task, String actionLabel) {
        if (task == null || task.getStatus() == null) return;
        CustomerCareTaskStatus st = task.getCareStatus();
        if (st == CustomerCareTaskStatus.COMPLETED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Công việc " + task.getTaskCode() + " đã hoàn thành và được đóng, không thể " + actionLabel
                            + ". Nếu thực sự cần, vui lòng liên hệ Quản trị viên để mở lại công việc.");
        }
        if (st == CustomerCareTaskStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Công việc " + task.getTaskCode() + " đã bị hủy, không thể " + actionLabel + ".");
        }
    }

    // =========================================================================
    // 6B. MỞ LẠI CÔNG VIỆC ĐÃ HOÀN THÀNH (CHỈ ADMIN) - CÓ LÝ DO & AUDIT LOG
    // =========================================================================

    @Override
    @Transactional
    public CustomerCareTaskDTO reopenTask(Long taskId, String reason, Long userId, String ipAddress) {
        if (taskId == null || taskId <= 0) {
            bad("Mã công việc CSKH không hợp lệ.");
        }
        String safeReason = trimToNull(reason);
        if (safeReason == null || safeReason.length() < 5) {
            bad("Vui lòng nhập lý do mở lại công việc (ít nhất 5 ký tự).");
        }
        if (safeReason.length() > 1000) {
            bad("Lý do mở lại công việc tối đa 1000 ký tự.");
        }

        CrmTask task = taskRepository.findByIdWithDetails(taskId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy công việc CSKH."));
        String careRole = assertCanAccessTask(task, userId);
        if (!"ADMIN".equals(careRole)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Chỉ Quản trị viên (Admin) mới có quyền mở lại công việc CSKH đã hoàn thành.");
        }
        if (task.getCareStatus() != CustomerCareTaskStatus.COMPLETED) {
            bad("Chỉ có thể mở lại công việc đang ở trạng thái Đã hoàn thành.");
        }

        String oldStatus = task.getCareStatus().name();
        LocalDateTime reopenedAt = LocalDateTime.now(CLINIC_ZONE);
        task.setCareStatus(CustomerCareTaskStatus.IN_PROGRESS);

        String actorName = resolveActorDisplayName(userId);

        StaffProfile performer = userId != null ? staffRepository.findByUser_UserId(userId).orElse(null) : null;
        if (performer == null) {
            performer = task.getAssignedStaff();
        }
        if (performer != null) {
            appendInteraction(task, performer, InteractionChannel.IN_PERSON, ContactResult.CONNECTED,
                    "[Mở lại công việc - " + actorName + "] " + safeReason, null);
        }

        taskRepository.save(task);

        if (systemAuditLogService != null) {
            User actor = userId != null ? userRepository.findById(userId).orElse(null) : null;
            Map<String, Object> oldVal = new LinkedHashMap<>();
            oldVal.put("taskCode", task.getTaskCode());
            oldVal.put("status", oldStatus);
            Map<String, Object> newVal = new LinkedHashMap<>();
            newVal.put("taskCode", task.getTaskCode());
            newVal.put("status", task.getCareStatus().name());
            newVal.put("reopenReason", safeReason);
            newVal.put("reopenedBy", actorName);
            newVal.put("reopenedAt", reopenedAt.toString());
            systemAuditLogService.logAction(actor, task.getBranch(), "CUSTOMER_CARE_TASK_REOPEN",
                    "crm_tasks", task.getTaskId(), ipAddress, oldVal, newVal);
        }

        if (notificationService != null) {
            notificationService.notifyTaskReopened(task, safeReason, userId, actorName);
        }

        CustomerCareTaskDTO resultDto = toTaskDTO(task, getSortedInteractions(task), true);
        enrichAppointmentCapabilities(resultDto, task, userId);
        return resultDto;
    }

    // =========================================================================
    // 7. LỊCH SỬ CHĂM SÓC BỆNH NHÂN TIMELINE (SCR-44.6) & TÓM TẮT CA KHÁM LÂM SÀNG
    // =========================================================================

    /**
     * Tìm kiếm và phân trang lịch sử tương tác CSKH chung theo chi nhánh, bệnh nhân, khoảng thời gian (theo múi giờ VN),
     * nhân viên thực hiện, bác sĩ liên quan, kênh liên hệ, kết quả, nhóm CSKH và từ khóa.
     */
    @Override
    @Transactional(readOnly = true)
    public Page<CustomerCareInteractionDTO> searchInteractions(
            Long branchId,
            Long profileId,
            String keyword,
            String timeRange,
            LocalDate fromDate,
            LocalDate toDate,
            Long staffId,
            Long doctorId,
            String channel,
            String contactResult,
            String careGroupFilter,
            Pageable pageable,
            Long userId) {

        String careRole = requireCareRole(userId);
        Long effectiveBranchId = resolveAndAuthorizeBranchId(branchId, userId, false);

        List<CrmTask> scopedTasks = (profileId != null)
                ? taskRepository.findByPatientProfileIdAndTypesWithDetails(profileId, CrmTaskRepository.CUSTOMER_CARE_TYPES)
                : taskRepository.findAllByBranchAndTypesWithDetails(effectiveBranchId, CrmTaskRepository.CUSTOMER_CARE_TYPES);
        if (scopedTasks == null) {
            scopedTasks = List.of();
        }
        if (profileId != null && effectiveBranchId != null) {
            scopedTasks = scopedTasks.stream()
                    .filter(t -> t.getBranch() != null && effectiveBranchId.equals(t.getBranch().getBranchId()))
                    .toList();
        }

        if (!isSystemWideAdmin(userId, careRole)) {
            Set<Long> allowedBranchIds = resolveAllowedBranches(userId, careRole).stream()
                    .map(Branch::getBranchId)
                    .collect(Collectors.toSet());
            scopedTasks = scopedTasks.stream()
                    .filter(t -> t.getBranch() != null && allowedBranchIds.contains(t.getBranch().getBranchId()))
                    .toList();
        }

        List<TaskInteractionEntry> list = new ArrayList<>();
        for (CrmTask t : scopedTasks) {
            for (CrmInteractionVO vo : getSortedInteractions(t)) {
                list.add(new TaskInteractionEntry(t, vo));
            }
        }
        list.sort(Comparator
                .comparing((TaskInteractionEntry e) -> e.vo().getCreatedAt(), Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(e -> e.vo().getInteractionId(), Comparator.nullsLast(Comparator.reverseOrder())));

        // Tính toán khoảng thời gian theo múi giờ Việt Nam (Asia/Ho_Chi_Minh)
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        LocalDate rangeStart = null;
        LocalDate rangeEnd = null;

        String tr = timeRange != null ? timeRange.trim().toUpperCase(Locale.ROOT) : "ALL";
        switch (tr) {
            case "TODAY" -> {
                rangeStart = today;
                rangeEnd = today;
            }
            case "YESTERDAY" -> {
                rangeStart = today.minusDays(1);
                rangeEnd = today.minusDays(1);
            }
            case "THIS_WEEK" -> {
                int daysFromMon = (today.getDayOfWeek().getValue() + 6) % 7;
                rangeStart = today.minusDays(daysFromMon);
                rangeEnd = rangeStart.plusDays(6);
            }
            case "LAST_WEEK" -> {
                int daysFromMon = (today.getDayOfWeek().getValue() + 6) % 7;
                rangeStart = today.minusDays(daysFromMon + 7);
                rangeEnd = rangeStart.plusDays(6);
            }
            case "THIS_MONTH" -> {
                rangeStart = today.withDayOfMonth(1);
                rangeEnd = today.withDayOfMonth(today.lengthOfMonth());
            }
            case "LAST_MONTH" -> {
                LocalDate lastMonth = today.minusMonths(1);
                rangeStart = lastMonth.withDayOfMonth(1);
                rangeEnd = lastMonth.withDayOfMonth(lastMonth.lengthOfMonth());
            }
            case "CUSTOM" -> {
                rangeStart = fromDate;
                rangeEnd = toDate;
            }
            default -> {
                rangeStart = fromDate;
                rangeEnd = toDate;
            }
        }

        if (rangeStart != null && rangeEnd != null && rangeStart.isAfter(rangeEnd)) {
            LocalDate temp = rangeStart;
            rangeStart = rangeEnd;
            rangeEnd = temp;
        }

        final LocalDate finalStart = rangeStart;
        final LocalDate finalEnd = rangeEnd;
        final String normKeyword = keyword != null && !keyword.isBlank() ? keyword.trim().toLowerCase(Locale.ROOT) : null;
        final String normChannel = channel != null && !channel.isBlank() && !"ALL".equalsIgnoreCase(channel) ? channel.trim() : null;
        final String normResult = contactResult != null && !contactResult.isBlank() && !"ALL".equalsIgnoreCase(contactResult) ? contactResult.trim() : null;
        final String normCareGroup = careGroupFilter != null && !careGroupFilter.isBlank() && !"ALL".equalsIgnoreCase(careGroupFilter) ? careGroupFilter.trim() : null;

        List<TaskInteractionEntry> matched = list.stream().filter(entry -> {
            CrmTask t = entry.task();
            CrmInteractionVO i = entry.vo();
            // Lọc ngày
            if (i.getCreatedAt() != null) {
                LocalDate createdDate = i.getCreatedAt().atZone(ZoneId.systemDefault())
                        .withZoneSameInstant(CLINIC_ZONE).toLocalDate();
                if (finalStart != null && createdDate.isBefore(finalStart)) return false;
                if (finalEnd != null && createdDate.isAfter(finalEnd)) return false;
            }

            // Lọc nhân viên thực hiện
            if (staffId != null && staffId > 0) {
                if (!staffId.equals(i.getStaffId())) return false;
            }

            // Lọc Bác sĩ (Bác sĩ nhận chuyển giao hoặc Bác sĩ điều trị/kê đơn/lịch hẹn liên kết với ca)
            if (doctorId != null && doctorId > 0) {
                boolean isDoctor = t != null && (
                        doctorId.equals(t.getEscalatedToDoctorId())
                        || (t.getAppointment() != null && t.getAppointment().getDoctor() != null && doctorId.equals(t.getAppointment().getDoctor().getStaffId()))
                        || (t.getVisitId() != null && visitRepository != null && visitRepository.findWithDetailsById(t.getVisitId())
                                .map(v -> v.getPrimaryDoctor() != null && doctorId.equals(v.getPrimaryDoctor().getStaffId())).orElse(false))
                        || (t.getPrescriptionId() != null && prescriptionRepository != null && prescriptionRepository.findById(t.getPrescriptionId())
                                .map(pr -> pr.getDoctor() != null && doctorId.equals(pr.getDoctor().getStaffId())).orElse(false))
                );
                if (!isDoctor) return false;
            }

            // Lọc Kênh / Hình thức
            if (normChannel != null) {
                if (i.getChannel() == null || !i.getChannel().equalsIgnoreCase(normChannel)) return false;
            }

            // Lọc Kết quả
            if (normResult != null) {
                if (i.getContactResult() == null || !i.getContactResult().equalsIgnoreCase(normResult)) return false;
            }

            // Lọc Nhóm CSKH
            if (normCareGroup != null) {
                if (t == null) return false;
                String group = resolveCareGroup(t);
                if (!group.equalsIgnoreCase(normCareGroup)) {
                    if ("POST_TREATMENT".equalsIgnoreCase(normCareGroup) && !"POST_TREATMENT_FOLLOWUP".equalsIgnoreCase(group)) return false;
                    else if (!group.equalsIgnoreCase(normCareGroup)) return false;
                }
            }

            // Lọc từ khóa: Tên BN, Mã BN, SĐT, Mã công việc, Ghi chú
            if (normKeyword != null) {
                boolean hit = false;
                PatientProfile p = t != null ? t.getPatientProfile() : null;
                if (p != null) {
                    if (p.getFullName() != null && p.getFullName().toLowerCase(Locale.ROOT).contains(normKeyword)) hit = true;
                    else if (p.getPatientCode() != null && p.getPatientCode().toLowerCase(Locale.ROOT).contains(normKeyword)) hit = true;
                    else if (p.getPhoneNumber() != null && p.getPhoneNumber().toLowerCase(Locale.ROOT).contains(normKeyword)) hit = true;
                }
                if (!hit && t != null && t.getTaskCode() != null
                        && t.getTaskCode().toLowerCase(Locale.ROOT).contains(normKeyword)) {
                    hit = true;
                }
                if (!hit && i.getNotes() != null && i.getNotes().toLowerCase(Locale.ROOT).contains(normKeyword)) {
                    hit = true;
                }
                if (!hit && i.getStaffName() != null
                        && i.getStaffName().toLowerCase(Locale.ROOT).contains(normKeyword)) {
                    hit = true;
                }
                if (!hit) return false;
            }

            return true;
        }).toList();

        int total = matched.size();
        int page = pageable != null ? pageable.getPageNumber() : 0;
        int size = pageable != null ? pageable.getPageSize() : 10;
        int fromIndex = Math.min(page * size, total);
        int toIndex = Math.min(fromIndex + size, total);

        List<CustomerCareInteractionDTO> dtos = matched.subList(fromIndex, toIndex).stream()
                .map(e -> toInteractionDTO(e.task(), e.vo()))
                .toList();

        return new PageImpl<>(dtos, pageable != null ? pageable : PageRequest.of(page, size), total);
    }

    /**
     * Lấy dòng thời gian (Timeline) toàn bộ công việc CSKH và lịch sử tương tác của một bệnh nhân cụ thể
     * trong phạm vi chi nhánh được phân quyền.
     */
    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getPatientCareHistory(Long profileId, Long branchId, Long userId) {
        if (profileId == null || profileId <= 0) {
            bad("Vui lòng chọn bệnh nhân để xem lịch sử chăm sóc.");
        }

        String careRole = requireCareRole(userId);
        Long effectiveBranchId = resolveAndAuthorizeBranchId(branchId, userId, false);

        PatientProfile patient = patientRepository.findById(profileId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy hồ sơ bệnh nhân."));

        List<CrmTask> patientTasks = taskRepository.findByPatientProfileIdAndTypesWithDetails(
                profileId, CrmTaskRepository.CUSTOMER_CARE_TYPES);
        if (patientTasks == null) {
            patientTasks = List.of();
        }

        if (!isSystemWideAdmin(userId, careRole)) {
            Set<Long> allowedBranchIds = resolveAllowedBranches(userId, careRole).stream()
                    .map(Branch::getBranchId)
                    .collect(Collectors.toSet());
            patientTasks = patientTasks.stream()
                    .filter(t -> t.getBranch() != null && allowedBranchIds.contains(t.getBranch().getBranchId()))
                    .toList();
            boolean preferredInScope = patient.getPreferredBranch() != null
                    && allowedBranchIds.contains(patient.getPreferredBranch().getBranchId());
            boolean hasVisitInScope = visitRepository.findByPatientProfile_ProfileIdOrderByCheckInAtDesc(profileId).stream()
                    .anyMatch(v -> v.getBranch() != null && allowedBranchIds.contains(v.getBranch().getBranchId()));
            if (!preferredInScope && !hasVisitInScope && patientTasks.isEmpty()) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Không có quyền xem lịch sử chăm sóc bệnh nhân của cơ sở khác."
                );
            }
        } else if (effectiveBranchId != null) {
            patientTasks = patientTasks.stream()
                    .filter(t -> t.getBranch() != null && effectiveBranchId.equals(t.getBranch().getBranchId()))
                    .toList();
        }

        List<CustomerCareTaskDTO> taskDTOs = patientTasks.stream()
                .map(t -> toTaskDTO(t, getSortedInteractions(t), true))
                .toList();

        List<TaskInteractionEntry> allEntries = new ArrayList<>();
        for (CrmTask t : patientTasks) {
            for (CrmInteractionVO vo : getSortedInteractions(t)) {
                allEntries.add(new TaskInteractionEntry(t, vo));
            }
        }
        allEntries.sort(Comparator
                .comparing((TaskInteractionEntry e) -> e.vo().getCreatedAt(), Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(e -> e.vo().getInteractionId(), Comparator.nullsLast(Comparator.reverseOrder())));

        List<CustomerCareInteractionDTO> timelineDTOs = allEntries.stream()
                .map(e -> toInteractionDTO(e.task(), e.vo()))
                .toList();

        Map<String, Object> patientInfo = new LinkedHashMap<>();
        patientInfo.put("profileId", patient.getProfileId());
        patientInfo.put("patientCode", patient.getPatientCode());
        patientInfo.put("fullName", patient.getFullName());
        patientInfo.put("phoneNumber", patient.getPhoneNumber());
        patientInfo.put("gender", patient.getGender());
        patientInfo.put("dob", patient.getDob());
        patientInfo.put("address", patient.getAddress());
        patientInfo.put("hasAllergies", patient.getHasAllergies());
        patientInfo.put("allergyDetails", patient.getAllergyDetails());
        patientInfo.put("underlyingDiseaseDetails", patient.getUnderlyingDiseaseDetails());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("patient", patientInfo);
        result.put("tasks", taskDTOs);
        result.put("interactions", timelineDTOs);
        result.put("totalTasks", taskDTOs.size());
        result.put("totalInteractions", timelineDTOs.size());
        return result;
    }

    /**
     * Tổng hợp thông tin khám lâm sàng, chẩn đoán ICD-10, đơn thuốc, lời dặn bác sĩ và ngày tái khám của một lượt khám (chỉ đọc)
     * để nhân viên CSKH tra cứu chính xác khi gọi điện chăm sóc bệnh nhân.
     */
    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getVisitExaminationSummary(Long visitId, Long userId) {
        if (visitId == null || visitId <= 0) {
            bad("Mã lượt khám (visitId) không hợp lệ.");
        }
        String careRole = requireCareRole(userId);
        Visit visit = visitRepository.findWithDetailsById(visitId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy lượt khám phù hợp."));

        if (!isSystemWideAdmin(userId, careRole)) {
            Set<Long> allowedBranchIds = resolveAllowedBranches(userId, careRole).stream()
                    .map(Branch::getBranchId)
                    .collect(Collectors.toSet());
            Long visitBranchId = visit.getBranch() != null ? visit.getBranch().getBranchId() : null;
            if (visitBranchId == null || !allowedBranchIds.contains(visitBranchId)) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Lượt khám này thuộc cơ sở khác. Bạn chỉ được xem thông tin khám của bệnh nhân tại cơ sở mình đang công tác."
                );
            }
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("visitId", visit.getVisitId());
        summary.put("visitCode", visit.getVisitCode());
        summary.put("visitStatus", visit.getStatus() != null ? visit.getStatus().name() : null);
        summary.put("checkInAt", visit.getCheckInAt());
        summary.put("completedAt", visit.getCompletedAt());
        summary.put("initialSymptoms", visit.getInitialSymptoms());
        summary.put("visitNotes", visit.getNotes());
        summary.put("examinationDetailUrl", buildExaminationDetailUrl(visit.getVisitId()));

        if (visit.getPatientProfile() != null) {
            PatientProfile p = visit.getPatientProfile();
            Map<String, Object> pMap = new LinkedHashMap<>();
            pMap.put("profileId", p.getProfileId());
            pMap.put("patientCode", p.getPatientCode());
            pMap.put("fullName", p.getFullName());
            pMap.put("phoneNumber", p.getPhoneNumber());
            pMap.put("gender", p.getGender());
            pMap.put("dob", p.getDob());
            summary.put("patient", pMap);
        }

        if (visit.getPrimaryDoctor() != null) {
            StaffProfile d = visit.getPrimaryDoctor();
            Map<String, Object> dMap = new LinkedHashMap<>();
            dMap.put("staffId", d.getStaffId());
            dMap.put("staffCode", d.getStaffCode());
            dMap.put("fullName", d.getFullName());
            dMap.put("positionTitle", d.getPositionTitle());
            summary.put("doctor", dMap);
        }

        com.cvdcms.entity.vo.VisitClinicalExamVO exam = visit.getClinicalExam() != null && Boolean.TRUE.equals(visit.getClinicalExam().getExamInitialized())
                ? visit.getClinicalExam() : null;
        if (exam != null) {
            summary.put("examId", visit.getVisitId());
            summary.put("examTime", exam.getExamTime());
            summary.put("chiefComplaint", exam.getChiefComplaint());
            summary.put("historyIllness", exam.getHistoryIllness());
            summary.put("extraoralExam", exam.getExtraoralExam());
            summary.put("intraoralExam", exam.getIntraoralExam());
            summary.put("periodontalStatus", exam.getPeriodontalStatus());
            summary.put("summaryAssessment", exam.getSummaryAssessment());
        }

        List<ExaminationDiagnosis> diagEntities = examinationDiagnosisRepository != null
                ? examinationDiagnosisRepository.findByVisitIdWithDetails(visitId)
                : List.of();
        List<Map<String, Object>> diagnoses = new ArrayList<>();
        List<String> diagTexts = new ArrayList<>();
        for (ExaminationDiagnosis ed : diagEntities) {
            Map<String, Object> dm = new LinkedHashMap<>();
            dm.put("diagnosisId", ed.getDiagnosisId());
            dm.put("diagnosisType", ed.getDiagnosisType() != null ? ed.getDiagnosisType().name() : "MAIN");
            String icdCode = ed.getIcd10Code();
            dm.put("icd10Code", icdCode);
            dm.put("diagnosisText", ed.getDiagnosisText());
            dm.put("toothNumbers", ed.getToothNumbers());
            dm.put("notes", ed.getNotes());
            diagnoses.add(dm);

            String line = (icdCode != null ? "[" + icdCode + "] " : "")
                    + (ed.getDiagnosisText() != null ? ed.getDiagnosisText() : "")
                    + (ed.getToothNumbers() != null && !ed.getToothNumbers().isBlank() ? " (Răng: " + ed.getToothNumbers() + ")" : "");
            if (!line.isBlank()) {
                diagTexts.add(line.trim());
            }
        }
        summary.put("diagnoses", diagnoses);

        List<com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionEntryVO> prescriptions = prescriptionRepository != null
                ? prescriptionRepository.findByVisitId(visitId)
                : List.of();
        List<Map<String, Object>> prescItems = new ArrayList<>();
        List<String> adviceParts = new ArrayList<>();
        LocalDate followupDate = null;

        if (!prescriptions.isEmpty()) {
            com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionEntryVO latestPresc = prescriptions.get(0);
            summary.put("prescriptionId", latestPresc.getPrescriptionId());
            summary.put("prescriptionCode", latestPresc.getPrescriptionCode());
            summary.put("prescriptionDiagnosis", latestPresc.getDiagnosisText());
            summary.put("prescriptionAdvice", latestPresc.getAdviceNotes());
            followupDate = latestPresc.getFollowupDate();

            if (diagTexts.isEmpty() && latestPresc.getDiagnosisText() != null && !latestPresc.getDiagnosisText().isBlank()) {
                diagTexts.add(latestPresc.getDiagnosisText().trim());
            }
            if (latestPresc.getAdviceNotes() != null && !latestPresc.getAdviceNotes().isBlank()) {
                adviceParts.add(latestPresc.getAdviceNotes().trim());
            }
            if (latestPresc.getItems() != null) {
                for (com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionItemVO item : latestPresc.getItems()) {
                    Map<String, Object> im = new LinkedHashMap<>();
                    im.put("itemId", item.getItemId());
                    im.put("drugName", item.getDrugName());
                    im.put("dosage", item.getDosage());
                    im.put("durationDays", item.getDurationDays());
                    im.put("quantity", item.getQuantity());
                    im.put("unit", item.getUnit());
                    im.put("usageInstruction", item.getUsageInstruction());
                    prescItems.add(im);
                }
            }
        }

        if (visit.getNotes() != null && !visit.getNotes().isBlank()) {
            String vn = visit.getNotes().trim();
            if (adviceParts.stream().noneMatch(a -> a.contains(vn))) {
                adviceParts.add("Ghi chú bác sĩ: " + vn);
            }
        }
        if (exam != null && exam.getSummaryAssessment() != null && !exam.getSummaryAssessment().isBlank()) {
            String sa = exam.getSummaryAssessment().trim();
            if (adviceParts.stream().noneMatch(a -> a.contains(sa))) {
                adviceParts.add("Kết luận khám: " + sa);
            }
        }

        summary.put("diagnosisSummary", diagTexts.isEmpty() ? null : String.join("; ", diagTexts));
        summary.put("treatmentInstructions", adviceParts.isEmpty() ? null : String.join(" | ", adviceParts));
        summary.put("prescriptionItems", prescItems);
        summary.put("followupDate", followupDate);
        return summary;
    }

    /**
     * Ghi nhận tương tác CSKH trực tiếp từ màn hình ca khám của Bác sĩ:
     * ưu tiên gắn vào task đang mở của ca khám/bệnh nhân, nếu chưa có sẽ tự tạo 1 task {@code POST_TREATMENT_FOLLOWUP}
     * rồi gọi {@link #recordInteraction(Long, CustomerCareInteractionCreateDTO, Long)}.
     */
    @Override
    @Transactional
    public CustomerCareTaskDTO recordVisitInteraction(Long visitId, CustomerCareInteractionCreateDTO dto, Long userId) {
        if (visitId == null || visitId <= 0) {
            bad("Mã ca khám không hợp lệ.");
        }
        if (dto == null) {
            bad("Dữ liệu kết quả liên hệ không được để trống.");
        }

        String careRole = requireCareRole(userId);

        Visit visit = visitRepository.findWithDetailsById(visitId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy ca khám phù hợp."));

        if (!isSystemWideAdmin(userId, careRole)) {
            Set<Long> allowedBranchIds = resolveAllowedBranches(userId, careRole).stream()
                    .map(Branch::getBranchId)
                    .collect(Collectors.toSet());
            Long visitBranchId = visit.getBranch() != null ? visit.getBranch().getBranchId() : null;
            if (visitBranchId == null || !allowedBranchIds.contains(visitBranchId)) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Không có quyền ghi nhận tương tác cho ca khám của cơ sở khác."
                );
            }
        }

        if (visit.getPatientProfile() == null) {
            bad("Ca khám không có thông tin hồ sơ bệnh nhân tương ứng.");
        }

        // 1. Tìm task CSKH đang mở gắn trực tiếp với ca khám này hoặc bệnh nhân tại cùng cơ sở
        Long visitBranchId = visit.getBranch() != null ? visit.getBranch().getBranchId() : null;
        List<CrmTask> pTasks = taskRepository.findByPatientProfileIdAndTypesWithDetails(
                visit.getPatientProfile().getProfileId(), CrmTaskRepository.CUSTOMER_CARE_TYPES);
        if (pTasks == null) {
            pTasks = List.of();
        }
        CrmTask task = pTasks.stream()
                .filter(t -> visitId.equals(t.getVisitId()))
                .filter(t -> t.getCareStatus() != CustomerCareTaskStatus.COMPLETED && t.getCareStatus() != CustomerCareTaskStatus.CANCELLED)
                .findFirst().orElse(null);

        if (task == null) {
            task = pTasks.stream()
                    .filter(t -> t.getCareStatus() != CustomerCareTaskStatus.COMPLETED && t.getCareStatus() != CustomerCareTaskStatus.CANCELLED)
                    .filter(t -> visitBranchId == null || (t.getBranch() != null && visitBranchId.equals(t.getBranch().getBranchId())))
                    .findFirst().orElse(null);
        }

        // 3. Nếu vẫn chưa có task nào, tự động khởi tạo 1 task sau điều trị gắn với ca khám này
        if (task == null) {
            task = new CrmTask();
            task.setTaskCode(generateUniqueTaskCode());
            task.setPatientProfile(visit.getPatientProfile());
            task.setBranch(visit.getBranch());
            task.getOrCreatePayload().setVisitId(visit.getVisitId());
            task.setCareTaskType(CustomerCareTaskType.POST_TREATMENT_FOLLOWUP);
            task.setDueDate(LocalDate.now());
            task.setCareStatus(CustomerCareTaskStatus.IN_PROGRESS);
            task.setNotes("Tương tác CSKH trực tiếp tại ca khám " + (visit.getVisitCode() != null ? visit.getVisitCode() : ""));
            task.setAssignedStaff(visit.getPrimaryDoctor());
            task = taskRepository.save(task);
        }

        // 4. Ghi nhận tương tác thông qua hàm recordInteraction chuẩn
        return recordInteraction(task.getTaskId(), dto, userId);
    }

    // =========================================================================
    // CÁC HÀM BỔ TRỢ NGHIỆP VỤ & CHUYỂN ĐỔI DTO
    // =========================================================================

    private record TaskInteractionEntry(CrmTask task, CrmInteractionVO vo) {}

    private List<CrmInteractionVO> getSortedInteractions(CrmTask task) {
        if (task == null || task.getInteractionsLog() == null || task.getInteractionsLog().isEmpty()) {
            return List.of();
        }
        return task.getInteractionsLog().stream()
                .sorted(Comparator
                        .comparing(CrmInteractionVO::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(CrmInteractionVO::getInteractionId, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    private void appendInteraction(
            CrmTask task,
            StaffProfile performer,
            InteractionChannel channel,
            ContactResult contactResult,
            String notes,
            LocalDateTime nextRetryAt) {
        List<CrmInteractionVO> list = new ArrayList<>(task.getOrCreateInteractionsLog());
        long nextId = list.size() + 1L;
        list.add(CrmInteractionVO.builder()
                .interactionId(nextId)
                .staffId(performer != null ? performer.getStaffId() : null)
                .staffName(performer != null ? performer.getFullName() : null)
                .channel(channel != null ? channel.name() : InteractionChannel.PHONE_CALL.name())
                .contactResult(contactResult != null ? contactResult.name() : null)
                .notes(notes)
                .nextRetryAt(nextRetryAt)
                .createdAt(LocalDateTime.now(CLINIC_ZONE))
                .build());
        task.setInteractionsLog(list);
    }

    private boolean existsByAppointmentAndCareType(Long appointmentId, CustomerCareTaskType careType) {
        List<CrmTask> list = taskRepository.findByAppointment_AppointmentIdAndTaskTypeIn(
                appointmentId, CrmTaskRepository.CUSTOMER_CARE_TYPES);
        return list != null && list.stream().anyMatch(t -> t.getCareTaskType() == careType);
    }

    private String resolveCareGroup(CrmTask task) {
        CustomerCareTaskType careType = task.getCareTaskType();
        if (careType == CustomerCareTaskType.DOCTOR_LEAVE_RESCHEDULE) {
            return "DOCTOR_LEAVE_RESCHEDULE";
        }
        if (careType == CustomerCareTaskType.PAYMENT_REMINDER) {
            return "PAYMENT_REMINDER";
        }
        String rawNotes = task.getNotes() != null ? task.getNotes() : "";
        String lowerNotes = rawNotes.toLowerCase(Locale.ROOT);

        if (rawNotes.startsWith(TAG_INSTALLMENT) || lowerNotes.contains("[tra_gop]") || lowerNotes.contains("trả góp")) {
            return "INSTALLMENT_REMINDER";
        }
        if (rawNotes.startsWith(TAG_NO_SERVICE) || lowerNotes.contains("[khong_dich_vu]") || lowerNotes.contains("không làm dịch vụ")) {
            return "NO_SERVICE_FOLLOWUP";
        }
        if (rawNotes.startsWith(TAG_FEEDBACK) || lowerNotes.contains("[phan_anh]") || lowerNotes.contains("phản ánh") || lowerNotes.contains("khiếu nại")) {
            return "FEEDBACK_COMPLAINT";
        }
        if (careType == null) {
            return "POST_TREATMENT_FOLLOWUP";
        }
        return careType.name();
    }

    private String resolveCareGroupLabel(String careGroup, CustomerCareTaskType taskType) {
        if (taskType == CustomerCareTaskType.DOCTOR_LEAVE_RESCHEDULE || "DOCTOR_LEAVE_RESCHEDULE".equals(careGroup)) {
            return "Bác sĩ nghỉ – Cần liên hệ bệnh nhân";
        }
        if (taskType == CustomerCareTaskType.PAYMENT_REMINDER || "PAYMENT_REMINDER".equals(careGroup)) {
            return "Nhắc thanh toán";
        }
        if ("INSTALLMENT_REMINDER".equals(careGroup)) return "Nhắc trả góp";
        if ("NO_SERVICE_FOLLOWUP".equals(careGroup)) return "Không làm dịch vụ";
        if ("FEEDBACK_COMPLAINT".equals(careGroup)) return "Phản ánh / Khiếu nại";
        if (taskType == CustomerCareTaskType.MEDICATION_REMINDER) return "Nhắc dùng thuốc (Sau ĐT)";
        if (taskType == CustomerCareTaskType.POST_TREATMENT_FOLLOWUP) return "Chăm sóc sau điều trị";
        if (taskType == CustomerCareTaskType.APPOINTMENT_REMINDER) return "Nhắc lịch hẹn";
        if (taskType == CustomerCareTaskType.NO_SHOW_RECALL) return "Lịch hẹn lỡ (Gọi lại)";
        return careGroup;
    }

    /**
     * Kiểm tra một công việc CSKH có khớp với nhóm tab/bộ lọc ({@code ALL}, {@code ACTIONABLE}, {@code TODAY},
     * {@code OVERDUE}, {@code ESCALATED}, {@code COMPLETED}, {@code DOCTOR_LEAVE}, {@code PAYMENT_REMINDER}...) hay không.
     */
    private boolean matchesTabGroup(CrmTask task, CrmInteractionVO latest, String tabGroup, LocalDate today) {
        if (tabGroup == null || "ALL".equalsIgnoreCase(tabGroup)) {
            return true;
        }
        String careGroup = resolveCareGroup(task);
        String upperTab = tabGroup.toUpperCase(Locale.ROOT);
        CustomerCareTaskStatus st = task.getCareStatus();

        return switch (upperTab) {
            case "ACTIONABLE" -> st == CustomerCareTaskStatus.PENDING
                    || st == CustomerCareTaskStatus.IN_PROGRESS;
            case "COMPLETED" -> st == CustomerCareTaskStatus.COMPLETED;
            case "CANCELLED" -> st == CustomerCareTaskStatus.CANCELLED;
            case "TODAY" -> {
                boolean active = st != CustomerCareTaskStatus.COMPLETED
                        && st != CustomerCareTaskStatus.CANCELLED;
                boolean dueTodayOrOverdue = task.getDueDate() == null || !task.getDueDate().isAfter(today);
                boolean retryTodayOrOverdue = latest != null && latest.getNextRetryAt() != null
                        && !latest.getNextRetryAt().toLocalDate().isAfter(today);
                yield active && (dueTodayOrOverdue || retryTodayOrOverdue);
            }
            case "OVERDUE" -> {
                boolean active = st != CustomerCareTaskStatus.COMPLETED
                        && st != CustomerCareTaskStatus.CANCELLED;
                boolean isOverdue = task.getDueDate() != null && task.getDueDate().isBefore(today);
                boolean retryOverdue = latest != null && latest.getNextRetryAt() != null
                        && latest.getNextRetryAt().toLocalDate().isBefore(today);
                yield active && (isOverdue || retryOverdue);
            }
            case "POST_TREATMENT" -> "POST_TREATMENT_FOLLOWUP".equals(careGroup)
                    || "MEDICATION_REMINDER".equals(careGroup);
            case "APPOINTMENT_REMINDER" -> "APPOINTMENT_REMINDER".equals(careGroup);
            case "INSTALLMENT_REMINDER", "PAYMENT_REMINDER" -> "PAYMENT_REMINDER".equals(careGroup) || "INSTALLMENT_REMINDER".equals(careGroup);
            case "DOCTOR_LEAVE", "DOCTOR_LEAVE_RESCHEDULE" -> "DOCTOR_LEAVE_RESCHEDULE".equals(careGroup);
            case "NO_SHOW_RECALL" -> "NO_SHOW_RECALL".equals(careGroup);
            case "NO_SERVICE_FOLLOWUP" -> "NO_SERVICE_FOLLOWUP".equals(careGroup);
            case "FEEDBACK_COMPLAINT" -> "FEEDBACK_COMPLAINT".equals(careGroup)
                    || st == CustomerCareTaskStatus.ESCALATED_TO_DOCTOR;
            case "ESCALATED" -> st == CustomerCareTaskStatus.ESCALATED_TO_DOCTOR;
            default -> careGroup.equalsIgnoreCase(upperTab);
        };
    }

    private boolean matchesKeyword(CrmTask task, String kw) {
        PatientProfile p = task.getPatientProfile();
        if (task.getTaskCode() != null && task.getTaskCode().toLowerCase(Locale.ROOT).contains(kw)) return true;
        if (p != null) {
            if (p.getFullName() != null && p.getFullName().toLowerCase(Locale.ROOT).contains(kw)) return true;
            if (p.getPatientCode() != null && p.getPatientCode().toLowerCase(Locale.ROOT).contains(kw)) return true;
            if (p.getPhoneNumber() != null && p.getPhoneNumber().toLowerCase(Locale.ROOT).contains(kw)) return true;
        }
        if (task.getAppointment() != null && task.getAppointment().getAppointmentCode() != null
                && task.getAppointment().getAppointmentCode().toLowerCase(Locale.ROOT).contains(kw)) return true;
        if (task.getNotes() != null && task.getNotes().toLowerCase(Locale.ROOT).contains(kw)) return true;
        if (task.getDoctorResponse() != null && task.getDoctorResponse().toLowerCase(Locale.ROOT).contains(kw)) return true;
        if (task.getAssignedStaff() != null && task.getAssignedStaff().getFullName() != null
                && task.getAssignedStaff().getFullName().toLowerCase(Locale.ROOT).contains(kw)) return true;
        if (task.getTaskPayload() != null && task.getTaskPayload().getEscalatedToDoctorName() != null
                && task.getTaskPayload().getEscalatedToDoctorName().toLowerCase(Locale.ROOT).contains(kw)) return true;
        if (task.getVisitId() != null && visitRepository != null) {
            Visit v = visitRepository.findById(task.getVisitId()).orElse(null);
            if (v != null && v.getVisitCode() != null && v.getVisitCode().toLowerCase(Locale.ROOT).contains(kw)) return true;
        }
        if (task.getPrescriptionId() != null && prescriptionRepository != null) {
            com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionEntryVO pr = prescriptionRepository.findById(task.getPrescriptionId()).orElse(null);
            if (pr != null && pr.getPrescriptionCode() != null && pr.getPrescriptionCode().toLowerCase(Locale.ROOT).contains(kw)) return true;
        }
        return false;
    }

    private CustomerCareTaskType mapCareGroupToDbType(String careGroup) {
        String upper = careGroup.trim().toUpperCase(Locale.ROOT);
        return switch (upper) {
            case "APPOINTMENT_REMINDER", "INSTALLMENT_REMINDER" -> CustomerCareTaskType.APPOINTMENT_REMINDER;
            case "PAYMENT_REMINDER" -> CustomerCareTaskType.PAYMENT_REMINDER;
            case "DOCTOR_LEAVE", "DOCTOR_LEAVE_RESCHEDULE" -> CustomerCareTaskType.DOCTOR_LEAVE_RESCHEDULE;
            case "MEDICATION_REMINDER" -> CustomerCareTaskType.MEDICATION_REMINDER;
            case "NO_SHOW_RECALL", "NO_SERVICE_FOLLOWUP" -> CustomerCareTaskType.NO_SHOW_RECALL;
            case "POST_TREATMENT", "POST_TREATMENT_FOLLOWUP", "FEEDBACK_COMPLAINT" -> CustomerCareTaskType.POST_TREATMENT_FOLLOWUP;
            default -> {
                bad("Loại công việc CSKH không hợp lệ: " + careGroup);
                yield CustomerCareTaskType.POST_TREATMENT_FOLLOWUP;
            }
        };
    }

    private String formatNotesWithGroupTag(String careGroup, String rawNotes) {
        String clean = stripGroupTag(rawNotes);
        String upper = careGroup != null ? careGroup.trim().toUpperCase(Locale.ROOT) : "";
        if ("INSTALLMENT_REMINDER".equals(upper)) {
            return TAG_INSTALLMENT + (clean.isEmpty() ? "Nhắc lịch thanh toán trả góp định kỳ" : clean);
        }
        if ("NO_SERVICE_FOLLOWUP".equals(upper)) {
            return TAG_NO_SERVICE + (clean.isEmpty() ? "Chăm sóc khách hàng thăm khám nhưng chưa thực hiện dịch vụ" : clean);
        }
        if ("FEEDBACK_COMPLAINT".equals(upper)) {
            return TAG_FEEDBACK + (clean.isEmpty() ? "Tiếp nhận và xử lý phản ánh của khách hàng" : clean);
        }
        return clean.isEmpty() ? null : clean;
    }

    private String stripGroupTag(String notes) {
        if (notes == null) return "";
        String s = notes.trim();
        if (s.startsWith(TAG_INSTALLMENT.trim())) {
            return s.substring(TAG_INSTALLMENT.trim().length()).trim();
        }
        if (s.startsWith(TAG_NO_SERVICE.trim())) {
            return s.substring(TAG_NO_SERVICE.trim().length()).trim();
        }
        if (s.startsWith(TAG_FEEDBACK.trim())) {
            return s.substring(TAG_FEEDBACK.trim().length()).trim();
        }
        return s;
    }

    private void attachOptionalLinks(CrmTask task, Long visitId, Long appointmentId, Long prescriptionId) {
        if (visitId != null && visitId > 0) {
            visitRepository.findWithDetailsById(visitId)
                    .filter(v -> v.getPatientProfile() != null)
                    .ifPresent(v -> task.getOrCreatePayload().setVisitId(v.getVisitId()));
        }
        if (appointmentId != null && appointmentId > 0) {
            appointmentRepository.findById(appointmentId).ifPresent(task::setAppointment);
        }
        if (prescriptionId != null && prescriptionId > 0) {
            prescriptionRepository.findById(prescriptionId)
                    .ifPresent(pr -> task.getOrCreatePayload().setPrescriptionId(pr.getPrescriptionId()));
        }
    }

    private String generateUniqueTaskCode() {
        String code;
        do {
            long seq = TASK_CODE_SEQ.incrementAndGet();
            code = "TASK" + seq;
            if (code.length() > 20) {
                code = code.substring(0, 20);
            }
        } while (taskRepository.existsByTaskCode(code));
        return code;
    }

    private StaffProfile resolveDefaultCareStaff(Long userId, Long branchId) {
        if (userId != null) {
            Optional<StaffProfile> byUser = staffRepository.findByUser_UserId(userId);
            if (byUser.isPresent()) {
                return byUser.get();
            }
        }
        if (branchId != null) {
            List<Long> staffIds = taskRepository.findActiveStaffIdsByBranch(branchId);
            if (staffIds != null && !staffIds.isEmpty()) {
                for (Long id : staffIds) {
                    Optional<StaffProfile> sp = staffRepository.findById(id);
                    if (sp.isPresent() && !isDoctorStaff(sp.get())) {
                        return sp.get();
                    }
                }
                Optional<StaffProfile> firstAtBranch = staffRepository.findById(staffIds.get(0));
                if (firstAtBranch.isPresent()) {
                    return firstAtBranch.get();
                }
            }
        }
        List<StaffProfile> active = staffRepository.findByStatus(StaffStatus.ACTIVE);
        if (!active.isEmpty()) {
            return active.get(0);
        }
        return staffRepository.findAll().stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Chưa có hồ sơ nhân viên trong hệ thống để thực hiện CSKH."));
    }

    private boolean isDoctorStaff(StaffProfile s) {
        String pos = (s.getPositionTitle() != null ? s.getPositionTitle() : "").toLowerCase(Locale.ROOT);
        String dept = (s.getDepartment() != null ? s.getDepartment() : "").toLowerCase(Locale.ROOT);
        String code = (s.getStaffCode() != null ? s.getStaffCode() : "").toLowerCase(Locale.ROOT);
        return pos.contains("bác sĩ") || pos.contains("doctor") || pos.contains("bs")
                || dept.contains("lâm sàng") || dept.contains("bác sĩ") || dept.contains("điều trị")
                || code.startsWith("bs");
    }

    private boolean isReceptionistStaff(StaffProfile s) {
        String pos = (s.getPositionTitle() != null ? s.getPositionTitle() : "").toLowerCase(Locale.ROOT);
        String dept = (s.getDepartment() != null ? s.getDepartment() : "").toLowerCase(Locale.ROOT);
        String code = (s.getStaffCode() != null ? s.getStaffCode() : "").toLowerCase(Locale.ROOT);
        return pos.contains("lễ tân") || pos.contains("cskh") || pos.contains("chăm sóc") || pos.contains("tiếp đón")
                || dept.contains("lễ tân") || dept.contains("cskh") || dept.contains("chăm sóc")
                || code.startsWith("lt") || code.startsWith("nv");
    }

    /**
     * Chuyển đổi thực thể {@link CrmTask} cùng danh sách tương tác sang {@link CustomerCareTaskDTO},
     * tự động làm giàu ngữ cảnh khám lâm sàng, chẩn đoán, đơn thuốc, thông tin bác sĩ nghỉ phép (FT01) và công nợ từng đợt (FT02).
     */
    private CustomerCareTaskDTO toTaskDTO(
            CrmTask t,
            List<CrmInteractionVO> interactions,
            boolean includeFullInteractions) {

        CustomerCareTaskDTO dto = new CustomerCareTaskDTO();
        dto.setTaskId(t.getTaskId());
        dto.setTaskCode(t.getTaskCode());

        PatientProfile p = t.getPatientProfile();
        if (p != null) {
            dto.setProfileId(p.getProfileId());
            dto.setPatientCode(p.getPatientCode());
            dto.setPatientName(p.getFullName());
            dto.setPatientPhone(p.getPhoneNumber());
            dto.setPatientGender(p.getGender());
            dto.setPatientDob(p.getDob());
            dto.setPatientAddress(p.getAddress());
        }

        Branch b = t.getBranch();
        if (b != null) {
            dto.setBranchId(b.getBranchId());
            dto.setBranchCode(b.getBranchCode());
            dto.setBranchName(b.getBranchName());
        }

        CustomerCareTaskType careType = t.getCareTaskType();
        String careGroup = resolveCareGroup(t);
        dto.setTaskType(careType != null ? careType.name() : null);
        dto.setCareGroup(careGroup);
        dto.setCareGroupLabel(resolveCareGroupLabel(careGroup, careType));

        com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionEntryVO linkedPresc = (t.getPrescriptionId() != null && prescriptionRepository != null)
                ? prescriptionRepository.findById(t.getPrescriptionId()).orElse(null)
                : null;
        Visit visit = (t.getVisitId() != null && visitRepository != null)
                ? visitRepository.findWithDetailsById(t.getVisitId()).orElse(null)
                : null;
        if (visit == null && linkedPresc != null && linkedPresc.getVisit() != null) {
            visit = linkedPresc.getVisit();
        }

        if (visit != null) {
            dto.setVisitId(visit.getVisitId());
            dto.setVisitCode(visit.getVisitCode());
            dto.setVisitCheckInAt(visit.getCheckInAt());
            dto.setVisitSymptoms(visit.getInitialSymptoms());
            dto.setVisitStatus(visit.getStatus() != null ? visit.getStatus().name() : null);
            dto.setVisitNotes(visit.getNotes());
            dto.setExaminationDetailUrl(buildExaminationDetailUrl(visit.getVisitId()));
            if (visit.getPrimaryDoctor() != null) {
                dto.setDoctorId(visit.getPrimaryDoctor().getStaffId());
                dto.setDoctorCode(visit.getPrimaryDoctor().getStaffCode());
                dto.setDoctorName(visit.getPrimaryDoctor().getFullName());
            }
        }

        if (t.getAppointment() != null) {
            dto.setAppointmentId(t.getAppointment().getAppointmentId());
            dto.setAppointmentCode(t.getAppointment().getAppointmentCode());
            dto.setAppointmentDate(t.getAppointment().getAppointmentDate());
            if (t.getAppointment().getService() != null) {
                dto.setAppointmentServiceName(t.getAppointment().getService().getServiceName());
            }
        }

        if (linkedPresc == null && visit != null && visit.getVisitId() != null && prescriptionRepository != null) {
            List<com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionEntryVO> visitPrescs = prescriptionRepository.findByVisitId(visit.getVisitId());
            if (visitPrescs != null && !visitPrescs.isEmpty()) {
                linkedPresc = visitPrescs.get(0);
            }
        }

        if (linkedPresc != null) {
            dto.setPrescriptionId(linkedPresc.getPrescriptionId());
            dto.setPrescriptionCode(linkedPresc.getPrescriptionCode());
            dto.setPrescriptionDiagnosis(linkedPresc.getDiagnosisText());
            dto.setPrescriptionAdvice(linkedPresc.getAdviceNotes());
            dto.setFollowupDate(linkedPresc.getFollowupDate());
            if (dto.getDoctorName() == null && linkedPresc.getDoctor() != null) {
                dto.setDoctorId(linkedPresc.getDoctor().getStaffId());
                dto.setDoctorCode(linkedPresc.getDoctor().getStaffCode());
                dto.setDoctorName(linkedPresc.getDoctor().getFullName());
            }
        }

        populateClinicalExaminationContext(dto, visit, linkedPresc, includeFullInteractions);

        if (t.getAssignedStaff() != null) {
            dto.setAssignedStaffId(t.getAssignedStaff().getStaffId());
            dto.setAssignedStaffCode(t.getAssignedStaff().getStaffCode());
            dto.setAssignedStaffName(t.getAssignedStaff().getFullName());
        }

        if (t.getEscalatedToDoctorId() != null) {
            dto.setEscalatedToDoctorId(t.getEscalatedToDoctorId());
            StaffProfile escalatedDoc = staffRepository != null
                    ? staffRepository.findById(t.getEscalatedToDoctorId()).orElse(null)
                    : null;
            if (escalatedDoc != null) {
                dto.setEscalatedToDoctorCode(escalatedDoc.getStaffCode());
                dto.setEscalatedToDoctorName(escalatedDoc.getFullName());
            } else if (t.getTaskPayload() != null) {
                dto.setEscalatedToDoctorName(t.getTaskPayload().getEscalatedToDoctorName());
            }
        }
        dto.setEscalatedAt(t.getEscalatedAt());
        dto.setDoctorResponse(t.getDoctorResponse());
        dto.setEscalationReason(t.getEscalationReason());
        dto.setEscalatedByUserId(t.getEscalatedByUserId());
        if (t.getEscalatedByUserId() != null) {
            dto.setEscalatedByName(resolveActorDisplayName(t.getEscalatedByUserId()));
        }

        LocalDate today = LocalDate.now(CLINIC_ZONE);
        dto.setDueDate(t.getDueDate());
        CustomerCareTaskStatus careStatus = t.getCareStatus();
        boolean isActive = careStatus != CustomerCareTaskStatus.COMPLETED
                && careStatus != CustomerCareTaskStatus.CANCELLED;
        dto.setOverdue(isActive && t.getDueDate() != null && t.getDueDate().isBefore(today));
        dto.setDueToday(isActive && t.getDueDate() != null && t.getDueDate().isEqual(today));
        dto.setDueBucket(resolveDueBucket(t, today));

        dto.setStatus(careStatus != null ? careStatus.name() : "PENDING");
        dto.setStatusLabel(formatStatusLabel(careStatus));
        dto.setNotes(stripGroupTag(t.getNotes()));

        List<CrmInteractionVO> safeList = interactions != null ? interactions : List.of();
        dto.setInteractionCount(safeList.size());
        if (!safeList.isEmpty()) {
            CrmInteractionVO latest = safeList.get(0);
            dto.setLastChannel(latest.getChannel());
            dto.setLastContactResult(latest.getContactResult());
            dto.setLastInteractionNotes(latest.getNotes());
            dto.setLastContactAt(latest.getCreatedAt());
            dto.setNextRetryAt(latest.getNextRetryAt());
        }

        // FT01 — Metadata Bác sĩ nghỉ phép
        dto.setLeaveRequestId(t.getLeaveRequestId());
        if (t.getAppointment() != null) {
            Appointment a = t.getAppointment();
            dto.setAppointmentExpectedTime(a.getExpectedTime() != null ? a.getExpectedTime().toString() : null);
            dto.setAppointmentStatus(a.getStatus() != null ? a.getStatus().name() : null);
            if (a.getBranch() != null) {
                dto.setAppointmentBranchId(a.getBranch().getBranchId());
                dto.setAppointmentBranchName(a.getBranch().getBranchName());
            }
            if (dto.getDoctorName() == null && a.getDoctor() != null) {
                dto.setDoctorId(a.getDoctor().getStaffId());
                dto.setDoctorName(a.getDoctor().getFullName());
            }
        }
        boolean closed = careStatus == CustomerCareTaskStatus.COMPLETED || careStatus == CustomerCareTaskStatus.CANCELLED;
        dto.setCanEscalateToDoctor(!closed && canEscalateToDoctor(t));
        if (t.getLeaveRequestId() != null && leaveRequestRepository != null) {
            leaveRequestRepository.findByIdWithDetails(t.getLeaveRequestId()).ifPresent(lr -> {
                dto.setLeaveStartDate(lr.getStartDate());
                dto.setLeaveEndDate(lr.getEndDate());
                if (lr.getStaff() != null) {
                    dto.setLeaveDoctorName(lr.getStaff().getFullName());
                }
                if (lr.getShiftCode() != null) {
                    dto.setLeaveShiftName(lr.getShiftCode().getDefaultName());
                }
            });
        }

        // FT02 — 8 chỉ số công nợ kế hoạch & từng đợt
        dto.setInstallmentId(t.getInstallmentId());
        dto.setReminderStage(t.getReminderStage());
        dto.setLastRemindedAt(t.getLastRemindedAt());
        if (t.getInstallmentId() != null && installmentRepository != null) {
            installmentRepository.findInstallmentById(t.getInstallmentId()).ifPresent(inst -> {
                dto.setInstallmentOrder(inst.getInstallmentOrder());
                dto.setInstallmentPhaseName(inst.getPhaseName());
                dto.setInstallmentExpectedDate(inst.getExpectedDate());
                dto.setInstallmentExpectedAmount(inst.getExpectedAmount());
                dto.setInstallmentPaidAmount(inst.getPaidAmount());
                dto.setInstallmentRemainingAmount(inst.getRemainingAmount());
                if (inst.getPlan() != null) {
                    TreatmentPlan plan = inst.getPlan();
                    dto.setTreatmentPlanId(plan.getPlanId());
                    dto.setTreatmentPlanCode(plan.getPlanCode());
                    dto.setTreatmentPlanName(plan.getPlanName());
                    dto.setPlanTotalCost(plan.getEstimatedCost());
                    dto.setPlanPaidAmount(plan.getTotalPaidAmount());
                    dto.setPlanRemainingAmount(plan.getRemainingCost());
                }
            });
        }

        if (includeFullInteractions) {
            dto.setInteractions(safeList.stream().map(vo -> toInteractionDTO(t, vo)).toList());
        }
        return dto;
    }

    private void populateClinicalExaminationContext(
            CustomerCareTaskDTO dto,
            Visit visit,
            com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionEntryVO linkedPresc,
            boolean includeFullDetails) {

        List<String> diagParts = new ArrayList<>();
        List<String> instructionParts = new ArrayList<>();
        List<String> medParts = new ArrayList<>();

        if (visit != null && visit.getVisitId() != null) {
            Long visitId = visit.getVisitId();
            com.cvdcms.entity.vo.VisitClinicalExamVO exam = visit.getClinicalExam() != null && Boolean.TRUE.equals(visit.getClinicalExam().getExamInitialized())
                    ? visit.getClinicalExam() : null;
            if (exam != null) {
                dto.setExamId(visitId);
                dto.setExamTime(exam.getExamTime());
                dto.setChiefComplaint(exam.getChiefComplaint());
                dto.setSummaryAssessment(exam.getSummaryAssessment());
                if (dto.getDoctorName() == null && visit.getPrimaryDoctor() != null) {
                    dto.setDoctorId(visit.getPrimaryDoctor().getStaffId());
                    dto.setDoctorCode(visit.getPrimaryDoctor().getStaffCode());
                    dto.setDoctorName(visit.getPrimaryDoctor().getFullName());
                }
            }

            if (examinationDiagnosisRepository != null) {
                List<ExaminationDiagnosis> diagEntities = examinationDiagnosisRepository.findByVisitIdWithDetails(visitId);
                if (diagEntities != null && !diagEntities.isEmpty()) {
                    List<Map<String, Object>> diagMaps = new ArrayList<>();
                    for (ExaminationDiagnosis ed : diagEntities) {
                        String icd = ed.getIcd10Code();
                        String text = ed.getDiagnosisText() != null ? ed.getDiagnosisText().trim() : "";
                        String teeth = ed.getToothNumbers() != null && !ed.getToothNumbers().isBlank()
                                ? " (Răng: " + ed.getToothNumbers().trim() + ")"
                                : "";
                        String line = (icd != null ? "[" + icd + "] " : "") + text + teeth;
                        if (!line.isBlank()) {
                            diagParts.add(line.trim());
                        }
                        if (includeFullDetails) {
                            Map<String, Object> dm = new LinkedHashMap<>();
                            dm.put("diagnosisId", ed.getDiagnosisId());
                            dm.put("diagnosisType", ed.getDiagnosisType() != null ? ed.getDiagnosisType().name() : "MAIN");
                            dm.put("icd10Code", icd);
                            dm.put("diagnosisText", ed.getDiagnosisText());
                            dm.put("toothNumbers", ed.getToothNumbers());
                            dm.put("notes", ed.getNotes());
                            diagMaps.add(dm);
                        }
                    }
                    if (includeFullDetails) {
                        dto.setDiagnoses(diagMaps);
                    }
                }
            }
        }

        if (linkedPresc != null) {
            if (diagParts.isEmpty() && linkedPresc.getDiagnosisText() != null && !linkedPresc.getDiagnosisText().isBlank()) {
                diagParts.add(linkedPresc.getDiagnosisText().trim());
            }
            if (linkedPresc.getAdviceNotes() != null && !linkedPresc.getAdviceNotes().isBlank()) {
                instructionParts.add(linkedPresc.getAdviceNotes().trim());
            }

            com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionEntryVO detailedPresc = linkedPresc;
            if (includeFullDetails && linkedPresc.getPrescriptionId() != null && prescriptionRepository != null) {
                detailedPresc = prescriptionRepository.findById(linkedPresc.getPrescriptionId()).orElse(linkedPresc);
            }
            if (detailedPresc.getItems() != null && !detailedPresc.getItems().isEmpty()) {
                List<Map<String, Object>> itemMaps = new ArrayList<>();
                for (com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionItemVO item : detailedPresc.getItems()) {
                    String medStr = item.getDrugName()
                            + (item.getQuantity() != null ? " x" + item.getQuantity().stripTrailingZeros().toPlainString() : "")
                            + (item.getUnit() != null ? " " + item.getUnit() : "")
                            + (item.getDosage() != null ? " (" + item.getDosage() + ")" : "");
                    medParts.add(medStr);
                    if (includeFullDetails) {
                        Map<String, Object> im = new LinkedHashMap<>();
                        im.put("itemId", item.getItemId());
                        im.put("drugName", item.getDrugName());
                        im.put("dosage", item.getDosage());
                        im.put("durationDays", item.getDurationDays());
                        im.put("quantity", item.getQuantity());
                        im.put("unit", item.getUnit());
                        im.put("usageInstruction", item.getUsageInstruction());
                        itemMaps.add(im);
                    }
                }
                if (includeFullDetails) {
                    dto.setPrescriptionItems(itemMaps);
                }
            }
        }

        if (visit != null && visit.getNotes() != null && !visit.getNotes().isBlank()) {
            String vn = visit.getNotes().trim();
            if (instructionParts.stream().noneMatch(s -> s.contains(vn))) {
                instructionParts.add(vn);
            }
        }
        if (dto.getSummaryAssessment() != null && !dto.getSummaryAssessment().isBlank()) {
            String sa = dto.getSummaryAssessment().trim();
            if (instructionParts.stream().noneMatch(s -> s.contains(sa))) {
                instructionParts.add(sa);
            }
        }

        dto.setDiagnosisSummary(diagParts.isEmpty() ? dto.getPrescriptionDiagnosis() : String.join("; ", diagParts));
        dto.setTreatmentInstructions(instructionParts.isEmpty() ? dto.getPrescriptionAdvice() : String.join(" | ", instructionParts));
        dto.setPrescriptionSummary(medParts.isEmpty() ? null : String.join(", ", medParts));
    }

    private CustomerCareInteractionDTO toInteractionDTO(CrmTask task, CrmInteractionVO i) {
        CustomerCareInteractionDTO dto = new CustomerCareInteractionDTO();
        dto.setInteractionId(i.getInteractionId());
        if (task != null) {
            dto.setTaskId(task.getTaskId());
            dto.setTaskCode(task.getTaskCode());
            CustomerCareTaskType ct = task.getCareTaskType();
            dto.setTaskType(ct != null ? ct.name() : null);
            String grp = resolveCareGroup(task);
            dto.setCareGroupLabel(resolveCareGroupLabel(grp, ct));
            dto.setTaskStatus(task.getCareStatus() != null ? task.getCareStatus().name() : null);
            if (task.getBranch() != null) {
                dto.setBranchId(task.getBranch().getBranchId());
                dto.setBranchName(task.getBranch().getBranchName());
            }
            if (task.getPatientProfile() != null) {
                dto.setProfileId(task.getPatientProfile().getProfileId());
                dto.setPatientCode(task.getPatientProfile().getPatientCode());
                dto.setPatientName(task.getPatientProfile().getFullName());
                dto.setPatientPhone(task.getPatientProfile().getPhoneNumber());
            }
        }
        dto.setStaffId(i.getStaffId());
        dto.setStaffName(i.getStaffName());
        if (i.getStaffId() != null && staffRepository != null) {
            staffRepository.findById(i.getStaffId()).ifPresent(sp -> {
                dto.setStaffCode(sp.getStaffCode());
                if (dto.getStaffName() == null || dto.getStaffName().isBlank()) {
                    dto.setStaffName(sp.getFullName());
                }
                dto.setStaffPosition(sp.getPositionTitle());
            });
        }
        InteractionChannel ch = null;
        if (i.getChannel() != null) {
            try { ch = InteractionChannel.valueOf(i.getChannel()); } catch (IllegalArgumentException ignored) {}
        }
        ContactResult cr = null;
        if (i.getContactResult() != null) {
            try { cr = ContactResult.valueOf(i.getContactResult()); } catch (IllegalArgumentException ignored) {}
        }
        dto.setChannel(ch != null ? ch.name() : "PHONE_CALL");
        dto.setChannelLabel(formatChannelLabel(ch));
        dto.setContactResult(cr != null ? cr.name() : i.getContactResult());
        dto.setContactResultLabel(formatContactResultLabel(cr));
        dto.setNotes(i.getNotes());
        dto.setNextRetryAt(i.getNextRetryAt());
        dto.setCreatedAt(i.getCreatedAt());
        return dto;
    }

    private static String formatStatusLabel(CustomerCareTaskStatus status) {
        if (status == null) return "Chờ liên hệ";
        return switch (status) {
            case PENDING -> "Chờ liên hệ";
            case IN_PROGRESS -> "Đang chăm sóc / Hẹn gọi lại";
            case ESCALATED_TO_DOCTOR -> "Chuyển Bác sĩ chuyên môn";
            case COMPLETED -> "Đã hoàn thành";
            case CANCELLED -> "Đã hủy";
        };
    }

    private static String formatChannelLabel(InteractionChannel ch) {
        if (ch == null) return "Gọi điện thoại";
        return switch (ch) {
            case PHONE_CALL -> "Gọi điện thoại";
            case ZALO -> "Nhắn tin Zalo";
            case SMS -> "Tin nhắn SMS";
            case IN_PERSON -> "Trực tiếp tại PK";
        };
    }

    private static String formatContactResultLabel(ContactResult r) {
        if (r == null) return "—";
        return switch (r) {
            case CONNECTED -> "Đã kết nối thành công";
            case NO_ANSWER -> "Không bắt máy";
            case BUSY -> "Máy bận";
            case SCHEDULED_APPOINTMENT -> "Đã đặt / đổi lịch hẹn";
            case FAILED -> "Không liên lạc được / Sai số";
        };
    }

    private InteractionChannel parseChannel(String value) {
        if (value == null || value.isBlank()) {
            return InteractionChannel.PHONE_CALL;
        }
        try {
            return InteractionChannel.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            bad("Kênh liên hệ không hợp lệ (chỉ chấp nhận PHONE_CALL, ZALO, SMS, IN_PERSON).");
            return InteractionChannel.PHONE_CALL;
        }
    }

    private ContactResult parseContactResult(String value) {
        if (value == null || value.isBlank()) {
            bad("Vui lòng chọn kết quả liên hệ.");
        }
        try {
            return ContactResult.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            bad("Kết quả liên hệ không hợp lệ (chỉ chấp nhận CONNECTED, NO_ANSWER, BUSY, SCHEDULED_APPOINTMENT, FAILED).");
            return ContactResult.CONNECTED;
        }
    }

    private CustomerCareTaskStatus parseTaskStatus(String value) {
        try {
            return CustomerCareTaskStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            bad("Trạng thái công việc không hợp lệ.");
            return CustomerCareTaskStatus.PENDING;
        }
    }

    private void validateBranchIdIfPresent(Long branchId) {
        if (branchId != null && branchId <= 0) {
            bad("Chi nhánh không hợp lệ.");
        }
    }

    private static String trimToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private String resolveActorDisplayName(Long userId) {
        if (userId == null) return "Hệ thống";
        return staffRepository.findByUser_UserId(userId)
                .map(StaffProfile::getFullName)
                .orElseGet(() -> userRepository.findById(userId).map(User::getUsername).orElse("Nhân viên #" + userId));
    }

    /**
     * Chỉ cho phép chuyển Bác sĩ hỗ trợ chuyên môn đối với các nhóm chăm sóc lâm sàng / phản ánh
     * (POST_TREATMENT_FOLLOWUP, MEDICATION_REMINDER, FEEDBACK_COMPLAINT).
     * Cấm chuyển bác sĩ với Nhắc lịch hẹn, Nhắc trả góp / thanh toán, Lịch lỡ hẹn, Bác sĩ nghỉ phép.
     */
    private boolean canEscalateToDoctor(CrmTask task) {
        if (task == null) {
            return false;
        }
        String group = resolveCareGroup(task);
        return "POST_TREATMENT_FOLLOWUP".equals(group)
                || "MEDICATION_REMINDER".equals(group)
                || "FEEDBACK_COMPLAINT".equals(group);
    }

    private boolean userCanManageAppointment(Long userId) {
        if (userId == null) {
            return false;
        }
        return userRepository.hasActiveAdminRole(userId)
                || userRepository.hasActivePermission(userId, "APPOINTMENT_MANAGE");
    }

    private boolean isAppointmentActionCareGroup(CrmTask task) {
        if (task == null) {
            return false;
        }
        String group = resolveCareGroup(task);
        return "APPOINTMENT_REMINDER".equals(group)
                || "NO_SHOW_RECALL".equals(group)
                || "DOCTOR_LEAVE_RESCHEDULE".equals(group);
    }

    private boolean hasNewerActiveAppointment(CrmTask task) {
        if (task == null || task.getPatientProfile() == null || task.getBranch() == null) {
            return false;
        }
        Long profileId = task.getPatientProfile().getProfileId();
        Long branchId = task.getBranch().getBranchId();
        Long currentApptId = task.getAppointment() != null ? task.getAppointment().getAppointmentId() : null;
        LocalDate today = LocalDate.now(CLINIC_ZONE);
        return appointmentRepository.findByBranchWithDetails(branchId).stream()
                .anyMatch(a -> a.getPatientProfile() != null
                        && profileId.equals(a.getPatientProfile().getProfileId())
                        && (currentApptId == null || !currentApptId.equals(a.getAppointmentId()))
                        && (a.getStatus() == AppointmentStatus.PENDING || a.getStatus() == AppointmentStatus.CONFIRMED)
                        && (a.getAppointmentDate() == null || !a.getAppointmentDate().isBefore(today)));
    }

    private void enrichAppointmentCapabilities(CustomerCareTaskDTO dto, CrmTask task, Long userId) {
        if (dto == null || task == null) {
            return;
        }
        boolean canManage = userCanManageAppointment(userId);
        dto.setCanManageAppointment(canManage);
        dto.setCanRescheduleAppointment(false);
        dto.setCanRebookMissedAppointment(false);
        dto.setCanCancelAppointment(false);
        dto.setAppointmentActionNote(null);

        if (!isAppointmentActionCareGroup(task)) {
            return;
        }

        CustomerCareTaskStatus careStatus = task.getCareStatus();
        boolean taskClosed = careStatus == CustomerCareTaskStatus.COMPLETED
                || careStatus == CustomerCareTaskStatus.CANCELLED;
        Appointment appt = task.getAppointment();
        if (appt == null) {
            dto.setAppointmentActionNote("Công việc này chưa gắn lịch hẹn cụ thể.");
            return;
        }

        Long taskBranchId = task.getBranch() != null ? task.getBranch().getBranchId() : null;
        Long apptBranchId = appt.getBranch() != null ? appt.getBranch().getBranchId() : null;
        if (taskBranchId != null && apptBranchId != null && !taskBranchId.equals(apptBranchId)) {
            dto.setAppointmentActionNote("Lịch hẹn thuộc chi nhánh khác — không được phép thao tác từ công việc này.");
            return;
        }

        if (taskClosed) {
            dto.setAppointmentActionNote("Công việc CSKH đã đóng (" + careStatus.name() + ") — chỉ xem lịch sử.");
            return;
        }

        if (!canManage) {
            dto.setAppointmentActionNote("Tài khoản chưa được cấp quyền Quản lý lịch hẹn (APPOINTMENT_MANAGE) để đổi hoặc hủy lịch.");
            return;
        }

        AppointmentStatus st = appt.getStatus();
        if (st == AppointmentStatus.PENDING || st == AppointmentStatus.CONFIRMED) {
            dto.setCanRescheduleAppointment(true);
            dto.setCanCancelAppointment(true);
            return;
        }

        if (st == AppointmentStatus.NO_SHOW) {
            if (hasNewerActiveAppointment(task)) {
                dto.setAppointmentActionNote("Bệnh nhân đã có lịch hẹn mới đang hoạt động — không cần đặt lịch trùng.");
            } else {
                dto.setCanRebookMissedAppointment(true);
                dto.setAppointmentActionNote("Lịch hẹn đã lỡ (NO_SHOW) — nhân viên CSKH có thể hỗ trợ đặt lại lịch mới theo đúng quy trình đặt lịch.");
            }
            return;
        }

        if (st == AppointmentStatus.CHECKED_IN) {
            dto.setAppointmentActionNote("Lịch hẹn đã check-in (CHECKED_IN) — không thể đổi hoặc hủy trực tiếp từ CSKH.");
        } else if (st == AppointmentStatus.COMPLETED) {
            dto.setAppointmentActionNote("Lịch hẹn đã hoàn tất (COMPLETED) — không thể thay đổi.");
        } else if (st == AppointmentStatus.CANCELLED) {
            dto.setAppointmentActionNote("Lịch hẹn này đã bị hủy (CANCELLED).");
        }
    }

    @Override
    @Transactional
    public CustomerCareTaskDTO cancelLinkedAppointment(
            Long taskId,
            String reasonCode,
            String note,
            jakarta.servlet.http.HttpSession session,
            Long userId) {
        if (taskId == null || taskId <= 0) {
            bad("Mã công việc CSKH không hợp lệ.");
        }
        CrmTask task = taskRepository.findByIdWithDetails(taskId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy công việc CSKH."));
        assertCanAccessTask(task, userId);

        if (!userCanManageAppointment(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Tài khoản không có quyền Quản lý lịch hẹn (APPOINTMENT_MANAGE) để hủy lịch khám.");
        }
        if (!isAppointmentActionCareGroup(task)) {
            bad("Công việc CSKH này không hỗ trợ thao tác hủy lịch khám.");
        }
        assertTaskOpenForProcessing(task, "hủy lịch hẹn");

        Appointment appt = task.getAppointment();
        if (appt == null) {
            bad("Công việc CSKH này chưa liên kết với lịch hẹn nào.");
        }
        Long taskBranchId = task.getBranch() != null ? task.getBranch().getBranchId() : null;
        Long apptBranchId = appt.getBranch() != null ? appt.getBranch().getBranchId() : null;
        if (taskBranchId != null && apptBranchId != null && !taskBranchId.equals(apptBranchId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Không được phép hủy lịch hẹn thuộc chi nhánh khác.");
        }
        if (appt.getStatus() != AppointmentStatus.PENDING && appt.getStatus() != AppointmentStatus.CONFIRMED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Lịch hẹn đang ở trạng thái " + (appt.getStatus() != null ? appt.getStatus().name() : "N/A")
                            + " — không thể hủy.");
        }
        if (receptionAppointmentService == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Dịch vụ quản lý lịch hẹn chưa sẵn sàng.");
        }

        String trimmedNote = trimToNull(note);
        String effectiveReasonCode = trimToNull(reasonCode);
        if (effectiveReasonCode == null) {
            effectiveReasonCode = "Khác";
        }
        if ("Khác".equals(effectiveReasonCode) && trimmedNote == null) {
            bad("Vui lòng nhập lý do hủy lịch hẹn.");
        }
        String effectiveNote = trimmedNote != null ? trimmedNote : effectiveReasonCode;

        receptionAppointmentService.cancel(
                session,
                appt.getAppointmentId(),
                new com.cvdcms.service.ReceptionAppointmentService.CancelRequest(effectiveReasonCode, effectiveNote));

        CrmTask reloaded = taskRepository.findByIdWithDetails(taskId).orElse(task);
        StaffProfile performer = userId != null ? staffRepository.findByUser_UserId(userId).orElse(null) : null;
        if (performer == null) {
            performer = reloaded.getAssignedStaff() != null
                    ? reloaded.getAssignedStaff()
                    : resolveDefaultCareStaff(userId, reloaded.getBranch().getBranchId());
        }
        if (performer != null) {
            appendInteraction(reloaded, performer, InteractionChannel.PHONE_CALL, ContactResult.CONNECTED,
                    "Đã hủy lịch hẹn " + appt.getAppointmentCode()
                            + " từ màn hình CSKH. Lý do: " + effectiveNote,
                    null);
        }
        if (reloaded.getCareStatus() != CustomerCareTaskStatus.COMPLETED
                && reloaded.getCareStatus() != CustomerCareTaskStatus.CANCELLED) {
            reloaded.setCareStatus(CustomerCareTaskStatus.COMPLETED);
        }
        taskRepository.save(reloaded);
        if (notificationService != null) {
            notificationService.notifyTaskUpdated(reloaded, userId, resolveActorDisplayName(userId));
        }
        return getTaskDetail(taskId, userId);
    }

    private static void bad(String message) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
