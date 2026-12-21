package com.cvdcms.controller;

import com.cvdcms.DTO.ClinicalPhotoResponseDTO;
import com.cvdcms.DTO.DiagnosisResponseDTO;
import com.cvdcms.DTO.Icd10DiseaseDTO;
import com.cvdcms.DTO.MedicationDTO;
import com.cvdcms.DTO.PerformedServiceResponseDTO;
import com.cvdcms.DTO.PrescriptionItemResponseDTO;
import com.cvdcms.DTO.PrescriptionResponseDTO;
import com.cvdcms.DTO.ServiceDTO;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.repository.*;
import com.cvdcms.DTO.TreatmentPlanResponseDTO;
import com.cvdcms.service.DiagnosisService;
import com.cvdcms.service.ClinicalExaminationBootstrapService;
import com.cvdcms.service.Icd10DiseaseService;
import com.cvdcms.service.PerformedServiceService;
import com.cvdcms.service.PrescriptionService;
import com.cvdcms.service.TreatmentPlanService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * [Phân hệ]: Bàn khám bệnh lâm sàng, chẩn đoán, kế hoạch điều trị & điều hướng lượt khám (Chương 7)
 * [Vai trò]: Controller giao diện web (Thymeleaf) điều phối danh sách lượt khám hàng ngày của bác sĩ, màn hình khám bệnh hợp nhất (chẩn đoán, dịch vụ, quy trình, KHDT, đơn thuốc, X-quang, Labo, EMR) và màn hình lập kế hoạch điều trị.
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class DiagnosisController {

    private final DiagnosisService diagnosisService;
    private final ClinicalExaminationBootstrapService examinations;
    private final Icd10DiseaseService icd10DiseaseService;
    private final PerformedServiceService performedServiceService;
    private final PrescriptionService prescriptionService;
    private final TreatmentPlanService treatmentPlanService;
    private final com.cvdcms.service.ClinicalPhotoService clinicalPhotoService;
    private final com.cvdcms.service.ReExaminationService reExaminationService;
    private final com.cvdcms.service.ParaclinicalOrderService paraclinicalOrderService;
    private final com.cvdcms.service.LaboOrderService laboOrderService;
    private final SupplierRepository supplierRepository;
    private final VisitRepository visitRepository;
    private final PatientProfileRepository patientProfileRepository;
    private final BranchRepository branchRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final UserRepository userRepository;
    private final CrmTaskRepository crmTaskRepository;
    private final com.cvdcms.security.DoctorVisitAccess doctorVisitAccess;
    private final com.cvdcms.service.ClinicalWorkflowService clinicalWorkflowService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.repository.ClinicalQueueTicketRepository clinicalQueueTicketRepository;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.repository.SystemAuditLogRepository systemAuditLogRepository;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.service.PerformedParaclinicalStore paraclinicalOrderItemRepository;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.security.UrlIdCodec urlIdCodec = new com.cvdcms.security.UrlIdCodec();
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.context.ApplicationEventPublisher eventPublisher;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.service.OverdueVisitCleanupService overdueVisitCleanupService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.service.DoctorClinicalCapabilityService capabilityService;

    /**
     * [Hàm hỗ trợ]: Tiêm dependency tùy chọn `ClinicalQueueTicketRepository` (hỗ trợ kiểm thử và kiểm tra phiếu hàng chờ).
     */
    public void setClinicalQueueTicketRepository(
            com.cvdcms.repository.ClinicalQueueTicketRepository clinicalQueueTicketRepository) {
        this.clinicalQueueTicketRepository = clinicalQueueTicketRepository;
    }

    /**
     * [Hàm hỗ trợ]: Tiêm dependency tùy chọn `SystemAuditLogRepository` (hỗ trợ đồng bộ phim X-quang NanoPix).
     */
    public void setSystemAuditLogRepository(com.cvdcms.repository.SystemAuditLogRepository systemAuditLogRepository) {
        this.systemAuditLogRepository = systemAuditLogRepository;
    }

    /**
     * [Hàm hỗ trợ]: Mã hóa `visitId` thành token URL an toàn bằng `UrlIdCodec`.
     */
    private String encodeVisit(Long visitId) {
        return urlIdCodec != null ? urlIdCodec.encodeVisit(visitId) : "";
    }

    /**
     * [Hàm hỗ trợ]: Mã hóa `patientId` thành token URL an toàn bằng `UrlIdCodec`.
     */
    private String encodePatient(Long patientId) {
        return urlIdCodec != null ? urlIdCodec.encodePatient(patientId) : "";
    }

    /**
     * [Hàm hỗ trợ]: Giải mã tham chiếu `visitRef` trên URL thành `visitId`, ném HTTP 404 nếu không hợp lệ.
     */
    private Long decodeVisitRef(String visitRef) {
        if (urlIdCodec == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.NOT_FOUND);
        }
        return urlIdCodec.decodeVisitOrThrow(visitRef);
    }

    /**
     * [Hàm hỗ trợ]: Giải mã tham chiếu `patientRef` trên URL thành `profileId`, ném HTTP 404 nếu không hợp lệ.
     */
    private Long decodePatientRef(String patientRef) {
        if (urlIdCodec == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.NOT_FOUND);
        }
        return urlIdCodec.decodePatientOrThrow(patientRef);
    }

    /**
     * [Hàm hỗ trợ]: Tập hợp danh sách `branchId` mà tài khoản không phải Admin toàn hệ thống được phép truy cập.
     */
    private java.util.Set<Long> resolveAllowedBranchIds(User currentUser, StaffProfile currentDoctor) {
        java.util.Set<Long> allowedBranchIds = new java.util.LinkedHashSet<>();
        if (currentDoctor != null && currentDoctor.hasExplicitBranchAssignments()) {
            allowedBranchIds.addAll(currentDoctor.getActiveBranchIds());
            return allowedBranchIds;
        }
        if (currentUser != null && currentUser.getUserId() != null) {
            allowedBranchIds.addAll(userRepository.findManagedBranchIds(currentUser.getUserId()));
            if (currentDoctor != null) {
                allowedBranchIds.addAll(currentDoctor.getActiveBranchIds());
            }
            if (allowedBranchIds.isEmpty()) {
                Branch fallback = getDoctorAssignedBranch(currentUser);
                if (fallback != null && fallback.getBranchId() != null) {
                    allowedBranchIds.add(fallback.getBranchId());
                }
            }
        }
        return allowedBranchIds;
    }

    /**
     * [Hàm hỗ trợ]: Lọc danh sách chi nhánh hiển thị theo phạm vi công tác khi tài khoản bị giới hạn chi nhánh (bác sĩ hoặc Admin chi nhánh).
     */
    private List<Branch> filterAccessibleBranches(List<Branch> branches, boolean isSysAdmin,
            java.util.Set<Long> allowedBranchIds, boolean isDoctorRestricted, Branch assignedBranch) {
        if (isDoctorRestricted && assignedBranch != null) {
            return List.of(assignedBranch);
        }
        if (!isSysAdmin && allowedBranchIds != null && !allowedBranchIds.isEmpty()) {
            return branches.stream()
                    .filter(b -> b.getBranchId() != null && allowedBranchIds.contains(b.getBranchId()))
                    .toList();
        }
        return branches;
    }

    private List<Branch> filterAccessibleBranches(List<Branch> branches, boolean isDoctorRestricted,
            Branch assignedBranch) {
        if (isDoctorRestricted && assignedBranch != null) {
            return List.of(assignedBranch);
        }
        return branches;
    }

    /**
     * [Hàm hỗ trợ]: Lấy danh sách bác sĩ khả dụng theo chi nhánh của ca khám và luôn đảm bảo kèm bác sĩ chính cùng bác sĩ đang thao tác.
     */
    private List<StaffProfile> getDoctorsForVisitOrBranch(Visit visit, Long branchId, StaffProfile actingDoctor) {
        Long resolvedBranchId = branchId;
        if (resolvedBranchId == null && visit != null && visit.getBranch() != null) {
            resolvedBranchId = visit.getBranch().getBranchId();
        }
        List<StaffProfile> result = new ArrayList<>(
                performedServiceService.getAvailableDoctorsByBranch(resolvedBranchId));
        java.util.Set<Long> seenIds = new java.util.HashSet<>();
        for (StaffProfile doc : result) {
            if (doc != null && doc.getStaffId() != null) {
                seenIds.add(doc.getStaffId());
            }
        }
        if (visit != null && visit.getPrimaryDoctor() != null
                && visit.getPrimaryDoctor().getStaffId() != null
                && seenIds.add(visit.getPrimaryDoctor().getStaffId())) {
            result.add(0, visit.getPrimaryDoctor());
        }
        if (actingDoctor != null && actingDoctor.getStaffId() != null && seenIds.add(actingDoctor.getStaffId())) {
            result.add(0, actingDoctor);
        }
        return result;
    }

    /**
     * [Hàm hỗ trợ]: Lấy đối tượng `User` mới nhất từ cơ sở dữ liệu dựa trên thuộc tính `loggedInUser` trong `HttpSession`.
     */
    private User getLoggedInUser(jakarta.servlet.http.HttpSession session) {
        if (session == null)
            return null;
        Object principal = session.getAttribute("loggedInUser");
        if (principal instanceof User user && user.getUserId() != null) {
            return userRepository.findById(user.getUserId()).orElse(null);
        }
        return null;
    }

    /**
     * [Hàm hỗ trợ]: Xác định chi nhánh công tác được phân công cho tài khoản từ nhánh mặc định, bảng phân công nhân sự hoặc chi nhánh CSKH.
     */
    private Branch getDoctorAssignedBranch(User user) {
        if (user == null)
            return null;
        if (user.getBranch() != null) {
            return user.getBranch();
        }
        List<Long> activeBranchIds = staffProfileRepository.findByUserUserId(user.getUserId())
                .map(sp -> (List<Long>) new ArrayList<>(sp.getActiveBranchIds()))
                .orElse(Collections.emptyList());
        if (activeBranchIds != null && !activeBranchIds.isEmpty()) {
            return branchRepository.findById(activeBranchIds.get(0)).orElse(null);
        }
        List<Long> explicitIds = crmTaskRepository.findExplicitBranchIdsByUserId(user.getUserId());
        if (explicitIds != null && !explicitIds.isEmpty()) {
            return branchRepository.findById(explicitIds.get(0)).orElse(null);
        }
        return null;
    }

    /**
     * [Chức năng]: Hiển thị trang danh sách lượt khám hàng ngày của bác sĩ (`GET /doctor/daily-visits`, `/doctor/visits`).
     * [Mục đích]: Xác định quyền và chi nhánh làm việc của bác sĩ/admin, đồng bộ `doctorSelectedBranchId` trong session và truyền thông tin chi nhánh, hồ sơ bác sĩ sang view `doctor/daily-visits`.
     */
    @GetMapping({ "/doctor/daily-visits", "/doctor/visits" })
    public String dailyVisits(
            @RequestParam(value = "branchId", required = false) Long branchId,
            jakarta.servlet.http.HttpSession session,
            Model model) {
        User currentUser = getLoggedInUser(session);
        boolean isAdmin = currentUser != null && userRepository.hasActiveAdminRole(currentUser.getUserId());
        boolean isSysAdmin = currentUser != null && userRepository.isSystemAdmin(currentUser.getUserId());
        StaffProfile currentDoctor = currentUser != null
                ? staffProfileRepository.findByUser_UserId(currentUser.getUserId()).orElse(null)
                : null;
        boolean isDoctorAccount = currentDoctor != null && !isAdmin;

        List<Branch> allBranches = branchRepository.findByIsActiveTrueOrderByBranchNameAsc();
        if (allBranches.isEmpty()) {
            allBranches = branchRepository.findAll();
        }

        java.util.Set<Long> allowedBranchIds = isSysAdmin
                ? new java.util.LinkedHashSet<>()
                : resolveAllowedBranchIds(currentUser, currentDoctor);
        List<Branch> accessibleBranches = isSysAdmin
                ? allBranches
                : allBranches.stream().filter(b -> b.getBranchId() != null && allowedBranchIds.contains(b.getBranchId())).toList();

        // Nếu tài khoản bị giới hạn chi nhánh truy cập URL chứa branchId không được phân công -> ép chuyển về chi nhánh hợp lệ
        if (!isSysAdmin && branchId != null && !allowedBranchIds.contains(branchId) && !accessibleBranches.isEmpty()) {
            Long fallbackBranchId = accessibleBranches.get(0).getBranchId();
            if (session != null) {
                session.setAttribute("currentBranchId", fallbackBranchId);
                session.setAttribute("doctorSelectedBranchId", fallbackBranchId);
            }
            return "redirect:/doctor/daily-visits?branchId=" + fallbackBranchId;
        }

        Branch assignedBranch = !isSysAdmin && accessibleBranches.size() == 1 ? accessibleBranches.get(0) : null;
        boolean isDoctorRestricted = !isSysAdmin && assignedBranch != null;
        String assignedBranchFullName = assignedBranch != null
                ? ((assignedBranch.getBranchCode() != null && !assignedBranch.getBranchCode().isEmpty()
                        ? assignedBranch.getBranchCode() + " - "
                        : "") + assignedBranch.getBranchName())
                : "";

        if (isDoctorRestricted) {
            branchId = assignedBranch.getBranchId();
            if (session != null) {
                session.setAttribute("currentBranchId", branchId);
                session.setAttribute("doctorSelectedBranchId", branchId);
            }
        } else {
            Object modelBranchId = model.getAttribute("currentBranchId");
            if (branchId != null && !isSysAdmin && !allowedBranchIds.contains(branchId)) {
                branchId = null;
            }
            if (branchId != null && session != null) {
                session.setAttribute("currentBranchId", branchId);
                session.setAttribute("doctorSelectedBranchId", branchId);
            } else if (modelBranchId instanceof Long mBranchId && (isSysAdmin || allowedBranchIds.contains(mBranchId))) {
                branchId = mBranchId;
                if (session != null) {
                    session.setAttribute("doctorSelectedBranchId", branchId);
                }
            } else if (session != null && session.getAttribute("currentBranchId") instanceof Long sBranchId
                    && (isSysAdmin || allowedBranchIds.contains(sBranchId))) {
                branchId = sBranchId;
                session.setAttribute("doctorSelectedBranchId", branchId);
            } else if (!isSysAdmin && !accessibleBranches.isEmpty()) {
                branchId = accessibleBranches.get(0).getBranchId();
                if (session != null) {
                    session.setAttribute("currentBranchId", branchId);
                    session.setAttribute("doctorSelectedBranchId", branchId);
                }
            } else if (session != null) {
                session.removeAttribute("doctorSelectedBranchId");
            }
        }

        Branch resolvedBranch = null;
        if (branchId != null) {
            Long finalBranchId = branchId;
            resolvedBranch = accessibleBranches.stream()
                    .filter(b -> finalBranchId.equals(b.getBranchId()))
                    .findFirst()
                    .orElse(null);
        }

        model.addAttribute("activeMenu", "daily-visits");
        model.addAttribute("branches", accessibleBranches);
        model.addAttribute("accessibleBranches", accessibleBranches);
        model.addAttribute("selectedBranchId", branchId);
        model.addAttribute("currentBranchId", branchId);
        model.addAttribute("currentBranch", resolvedBranch);
        if (resolvedBranch != null) {
            String code = (resolvedBranch.getBranchCode() != null && !resolvedBranch.getBranchCode().isBlank())
                    ? resolvedBranch.getBranchCode()
                    : resolvedBranch.getBranchName();
            model.addAttribute("currentBranchCode", code);
            model.addAttribute("currentBranchName", resolvedBranch.getBranchName());
        }
        model.addAttribute("isDoctorRestricted", isDoctorRestricted);
        model.addAttribute("doctorAssignedBranchId", assignedBranch != null ? assignedBranch.getBranchId() : null);
        model.addAttribute("doctorAssignedBranchCode", assignedBranch != null ? assignedBranch.getBranchCode() : "");
        model.addAttribute("doctorAssignedBranchName", assignedBranch != null ? assignedBranch.getBranchName() : "");
        model.addAttribute("doctorAssignedBranchFullName", assignedBranchFullName);
        model.addAttribute("currentDoctorStaffId", currentDoctor != null ? currentDoctor.getStaffId() : null);
        model.addAttribute("currentDoctorName", currentDoctor != null ? currentDoctor.getFullName() : "");
        model.addAttribute("isDoctorAccount", isDoctorAccount);
        if (assignedBranch != null) {
            model.addAttribute("currentBranchName", assignedBranchFullName);
        }
        return "doctor/daily-visits";
    }

    /**
     * [Chức năng]: Chuyển hướng đường dẫn nhắc hẹn tái khám cũ của bác sĩ (`GET /doctor/recalls`, `/doctor/re-examinations`).
     * [Mục đích]: Nạp thống kê cơ bản rồi điều hướng hợp nhất sang phân hệ CSKH & Nhắc hẹn tái khám chuẩn (`/customer-care`).
     */
    @GetMapping({ "/doctor/recalls", "/doctor/re-examinations" })
    public String recallsView(Model model) {
        model.addAttribute("activeMenu", "recalls");
        model.addAttribute("doctors", performedServiceService.getAvailableDoctors());
        model.addAttribute("branches", branchRepository.findAll());
        model.addAttribute("stats", reExaminationService.getRecallsStatistics());
        model.addAttribute("pageTitle", "Nhắc hẹn tái khám sau điều trị");
        // Tinh gọn & Hợp nhất: Chuyển hướng sang phân hệ Quản lý CSKH & Nhắc hẹn tái
        // khám chuẩn
        return "redirect:/customer-care";
    }

    /**
     * [Chức năng]: Phiên bản nạp chồng rút gọn để điều hướng vào bàn khám với `readOnly=false`.
     * [Mục đích]: Ủy quyền cho hàm `index` đầy đủ nhằm giữ tương thích cho các lời gọi nội bộ hoặc bài kiểm thử.
     */
    public String index(
            Long visitId,
            Long branchId,
            jakarta.servlet.http.HttpSession session,
            RedirectAttributes redirectAttributes,
            Model model) {
        return index(visitId, branchId, false, null, session, redirectAttributes, model);
    }

    /**
     * [Chức năng]: Điều hướng vào bàn khám bệnh hiện tại (`GET /doctor/examination`, `/doctor/diagnoses`, `/doctor/treatment`).
     * [Mục đích]: Xác định chi nhánh làm việc, tự động chọn ca đang khám/điều trị trong ngày của bác sĩ (kể cả ca khám thay) nếu không truyền `visitId`, rồi chuyển hướng sang URL mã hóa `/doctor/examination/{visitRef}/diagnoses` hoặc hiển thị màn hình rỗng/quay về danh sách chờ.
     */
    @GetMapping({ "/doctor/examination", "/doctor/diagnoses", "/doctor/treatment" })
    public String index(
            @RequestParam(value = "visitId", required = false) Long visitId,
            @RequestParam(value = "branchId", required = false) Long branchId,
            @RequestParam(value = "readOnly", required = false, defaultValue = "false") boolean readOnly,
            @RequestParam(value = "fromPatientId", required = false) Long fromPatientId,
            jakarta.servlet.http.HttpSession session,
            RedirectAttributes redirectAttributes,
            Model model) {
        User currentUser = getLoggedInUser(session);
        boolean isAdmin = currentUser != null && userRepository.hasActiveAdminRole(currentUser.getUserId());
        boolean isSysAdmin = currentUser != null && userRepository.isSystemAdmin(currentUser.getUserId());
        StaffProfile currentDoctor = currentUser != null
                ? staffProfileRepository.findByUser_UserId(currentUser.getUserId()).orElse(null)
                : null;
        boolean isDoctorAccount = currentDoctor != null && !isAdmin;
        java.util.Set<Long> allowedBranchIds = isSysAdmin ? java.util.Set.of() : resolveAllowedBranchIds(currentUser, currentDoctor);
        Branch assignedBranch = null;
        if (!isSysAdmin) {
            if (allowedBranchIds.size() == 1) {
                assignedBranch = branchRepository.findById(allowedBranchIds.iterator().next()).orElse(null);
            } else if (allowedBranchIds.isEmpty()) {
                assignedBranch = getDoctorAssignedBranch(currentUser);
            }
        }
        boolean isDoctorRestricted = !isSysAdmin && assignedBranch != null;
        String assignedBranchFullName = assignedBranch != null
                ? ((assignedBranch.getBranchCode() != null && !assignedBranch.getBranchCode().isEmpty()
                        ? assignedBranch.getBranchCode() + " - "
                        : "") + assignedBranch.getBranchName())
                : "";

        if (isDoctorRestricted) {
            if (branchId != null && !branchId.equals(assignedBranch.getBranchId())) {
                redirectAttributes.addFlashAttribute("errorMessage",
                        "Cảnh báo: Tài khoản chỉ được phép tác nghiệp tại cơ sở được phân công (" + assignedBranchFullName
                                + ")!");
            }
            branchId = assignedBranch.getBranchId();
            if (session != null) {
                session.setAttribute("doctorSelectedBranchId", branchId);
            }
        } else {
            Object modelBranchId = model.getAttribute("currentBranchId");
            if (branchId != null && !isSysAdmin && !allowedBranchIds.contains(branchId)) {
                branchId = null;
            }
            if (branchId != null && session != null) {
                session.setAttribute("currentBranchId", branchId);
                session.setAttribute("doctorSelectedBranchId", branchId);
            } else if (modelBranchId instanceof Long mBranchId && (isSysAdmin || allowedBranchIds.contains(mBranchId))) {
                branchId = mBranchId;
                if (session != null) {
                    session.setAttribute("doctorSelectedBranchId", branchId);
                }
            } else if (session != null && session.getAttribute("currentBranchId") instanceof Long sBranchId
                    && (isSysAdmin || allowedBranchIds.contains(sBranchId))) {
                branchId = sBranchId;
                session.setAttribute("doctorSelectedBranchId", branchId);
            } else if (session != null) {
                session.removeAttribute("doctorSelectedBranchId");
            }
        }

        if (visitId == null) {
            LocalDate today = LocalDate.now(com.cvdcms.service.ClinicQueueCoordinatorService.CLINIC_ZONE);
            if (currentDoctor != null) {
                final Long docStaffId = currentDoctor.getStaffId();
                LocalDateTime nowDt = LocalDateTime.now();
                List<Visit> myActiveVisits = diagnosisService.getAvailableVisitsForDiagnosis(branchId).stream()
                        .filter(v -> v.getStatus() == VisitStatus.IN_EXAM || v.getStatus() == VisitStatus.IN_TREATMENT)
                        .filter(v -> v.getCheckInAt() != null && v.getCheckInAt().toLocalDate().equals(today))
                        .filter(v -> (v.getPrimaryDoctor() != null
                                && docStaffId.equals(v.getPrimaryDoctor().getStaffId()))
                                || v.hasActiveCoverGrantForDoctor(docStaffId, nowDt))
                        .toList();
                if (!myActiveVisits.isEmpty()) {
                    visitId = myActiveVisits.get(0).getVisitId();
                } else {
                    redirectAttributes.addFlashAttribute("infoMessage",
                            "Chưa có ca đang khám. Vui lòng dùng nút 'Vào khám' trên danh sách chờ để tiếp nhận đúng lượt được gọi.");
                    return branchId != null
                            ? "redirect:/doctor/daily-visits?branchId=" + branchId
                            : "redirect:/doctor/daily-visits";
                }
            } else {
                List<Visit> activeVisits = diagnosisService.getAvailableVisitsForDiagnosis(branchId).stream()
                        .filter(v -> v.getStatus() == VisitStatus.IN_EXAM || v.getStatus() == VisitStatus.IN_TREATMENT)
                        .filter(v -> v.getCheckInAt() != null && v.getCheckInAt().toLocalDate().equals(today))
                        .toList();
                if (!activeVisits.isEmpty()) {
                    visitId = activeVisits.get(0).getVisitId();
                }
            }
        }

        if (visitId != null) {
            String redirectUrl = "redirect:/doctor/examination/" + encodeVisit(visitId) + "/diagnoses";
            List<String> queryParams = new ArrayList<>();
            if (branchId != null) {
                queryParams.add("branchId=" + branchId);
            }
            if (readOnly) {
                queryParams.add("readOnly=true");
            }
            if (fromPatientId != null) {
                queryParams.add("fromPatientRef=" + encodePatient(fromPatientId));
            }
            if (!queryParams.isEmpty()) {
                redirectUrl += "?" + String.join("&", queryParams);
            }
            return redirectUrl;
        }

        // Nếu cơ sở chưa có ca khám nào -> hiển thị trực tiếp màn hình rỗng (không tự
        // tạo ca khám mẫu)
        return renderEmptyDiagnosisPage(branchId, session, model);
    }

    /**
     * [Hàm hỗ trợ]: Kiểm tra bác sĩ hiện tại (hoặc admin) có phải bác sĩ phụ trách chính hoặc đang có quyền khám thay còn hiệu lực cho ca khám hay không.
     */
    private boolean canDoctorAccessVisitForExam(boolean isAdmin, StaffProfile currentDoctor, Visit visit) {
        if (isAdmin) {
            return true;
        }
        if (currentDoctor == null || visit == null) {
            return false;
        }
        if (visit.getPrimaryDoctor() != null
                && currentDoctor.getStaffId().equals(visit.getPrimaryDoctor().getStaffId())) {
            return true;
        }
        return visit.hasActiveCoverGrantForDoctor(currentDoctor.getStaffId(), LocalDateTime.now());
    }

    /**
     * [Chức năng]: Điều hướng vào bàn khám từ hồ sơ bệnh nhân trên HTTP GET (chỉ đọc, không ghi DB).
     * [Mục đích]: Chặn vượt hàng chờ nếu đang có lượt `WAITING`/`WAITING_RESULT`, tái mở ca đang hoạt động (chỉnh sửa nếu có quyền) hoặc mở ca gần nhất ở chế độ chỉ xem; không tự tạo lượt khám mới trên GET.
     */
    @GetMapping("/doctor/examination/patient/{patientRef}")
    public String examinationByPatient(
            @PathVariable("patientRef") String patientRef,
            jakarta.servlet.http.HttpSession session,
            RedirectAttributes redirectAttributes) {
        Long patientId = decodePatientRef(patientRef);
        doctorVisitAccess.requirePatientRead(session, patientId);

        User currentUser = getLoggedInUser(session);
        boolean isAdmin = currentUser != null && userRepository.hasActiveAdminRole(currentUser.getUserId());
        boolean isSysAdmin = currentUser != null && userRepository.isSystemAdmin(currentUser.getUserId());
        StaffProfile currentDoctor = currentUser != null
                ? staffProfileRepository.findByUser_UserId(currentUser.getUserId()).orElse(null)
                : null;

        LocalDateTime nowClinic = LocalDateTime.now(com.cvdcms.service.ClinicQueueCoordinatorService.CLINIC_ZONE);
        LocalDateTime startOfToday = nowClinic.toLocalDate().atStartOfDay();

        Optional<Visit> queuedVisitOpt = visitRepository.findFirstByPatientProfile_ProfileIdAndStatusIn(
                patientId,
                List.of(VisitStatus.WAITING, VisitStatus.WAITING_RESULT))
                .filter(v -> v.getCheckInAt() == null || !v.getCheckInAt().isBefore(startOfToday));
        if (queuedVisitOpt.isPresent()) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Bệnh nhân đang có lượt chờ khám (" + queuedVisitOpt.get().getVisitCode()
                            + "). Không thể mở khám hoặc tạo lượt mới bỏ qua hàng chờ; vui lòng dùng nút 'Vào khám' khi đến lượt.");
            return "redirect:/doctor/daily-visits";
        }

        Optional<Visit> activeVisitOpt = visitRepository.findFirstByPatientProfile_ProfileIdAndStatusIn(
                patientId,
                List.of(VisitStatus.IN_EXAM, VisitStatus.IN_TREATMENT, VisitStatus.WAITING_PARACLINICAL,
                        VisitStatus.WAITING_PAYMENT))
                .filter(v -> v.getStatus() == VisitStatus.WAITING_PAYMENT
                        || v.getCheckInAt() == null
                        || !v.getCheckInAt().isBefore(startOfToday));
        if (activeVisitOpt.isPresent()) {
            Visit av = activeVisitOpt.get();
            Long avBranchId = av.getBranch() != null ? av.getBranch().getBranchId() : null;
            if (isSysAdmin || avBranchId == null || doctorVisitAccess.isBranchAllowed(currentUser, avBranchId)) {
                if (canDoctorAccessVisitForExam(isAdmin, currentDoctor, av)) {
                    return "redirect:/doctor/examination/" + encodeVisit(av.getVisitId()) + "/diagnoses";
                }
                String ownerName = av.getPrimaryDoctor() != null && av.getPrimaryDoctor().getFullName() != null
                        ? av.getPrimaryDoctor().getFullName()
                        : "bác sĩ khác";
                redirectAttributes.addFlashAttribute("errorMessage",
                        "Bệnh nhân đang có ca khám hoạt động (" + av.getVisitCode() + ") do " + ownerName
                                + " phụ trách và bạn chưa được ủy quyền khám thay.");
                return "redirect:/doctor/daily-visits";
            }
        }
        Optional<Visit> latestVisitOpt = visitRepository
                .findFirstByPatientProfile_ProfileIdOrderByCheckInAtDesc(patientId);
        if (latestVisitOpt.isPresent()) {
            Visit lv = latestVisitOpt.get();
            Long lvBranchId = lv.getBranch() != null ? lv.getBranch().getBranchId() : null;
            if (isSysAdmin || lvBranchId == null || doctorVisitAccess.isBranchAllowed(currentUser, lvBranchId)) {
                return "redirect:/doctor/examination/" + encodeVisit(lv.getVisitId())
                        + "/diagnoses?readOnly=true&fromPatientRef=" + patientRef;
            }
        }

        redirectAttributes.addFlashAttribute("errorMessage",
                "Bệnh nhân chưa có ca khám nào để mở. Vui lòng tiếp đón hoặc dùng thao tác Mở khám.");
        return "redirect:/doctor/daily-visits";
    }

    /**
     * [Chức năng]: Khởi tạo lượt khám walk-in mới hoặc mở lại ca đang hoạt động theo hồ sơ bệnh nhân qua HTTP POST có CSRF (`POST /doctor/examination/patient/{patientRef}`).
     */
    @org.springframework.web.bind.annotation.PostMapping("/doctor/examination/patient/{patientRef}")
    @org.springframework.transaction.annotation.Transactional
    public String openOrCreateExaminationByPatient(
            @PathVariable("patientRef") String patientRef,
            @RequestParam(value = "newVisit", defaultValue = "false") boolean forceNewVisit,
            jakarta.servlet.http.HttpSession session,
            RedirectAttributes redirectAttributes) {
        Long patientId = decodePatientRef(patientRef);
        doctorVisitAccess.requirePatientWrite(session, patientId);

        User currentUser = getLoggedInUser(session);
        boolean isAdmin = currentUser != null && userRepository.hasActiveAdminRole(currentUser.getUserId());
        boolean isSysAdmin = currentUser != null && userRepository.isSystemAdmin(currentUser.getUserId());
        StaffProfile currentDoctor = currentUser != null
                ? staffProfileRepository.findByUser_UserId(currentUser.getUserId()).orElse(null)
                : null;
        java.util.Set<Long> allowedBranchIds = isSysAdmin ? java.util.Set.of() : resolveAllowedBranchIds(currentUser, currentDoctor);
        Branch assignedBranch = !isSysAdmin
                ? (allowedBranchIds.size() == 1
                        ? branchRepository.findById(allowedBranchIds.iterator().next()).orElse(null)
                        : getDoctorAssignedBranch(currentUser))
                : null;

        LocalDateTime nowClinic = LocalDateTime.now(com.cvdcms.service.ClinicQueueCoordinatorService.CLINIC_ZONE);
        if (overdueVisitCleanupService != null) {
            overdueVisitCleanupService.closeOverdueVisitsForPatient(patientId, nowClinic);
        }
        LocalDateTime startOfToday = nowClinic.toLocalDate().atStartOfDay();

        Optional<Visit> queuedVisitOpt = visitRepository.findFirstByPatientProfile_ProfileIdAndStatusIn(
                patientId,
                List.of(VisitStatus.WAITING, VisitStatus.WAITING_RESULT))
                .filter(v -> v.getCheckInAt() == null || !v.getCheckInAt().isBefore(startOfToday));
        if (queuedVisitOpt.isPresent()) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Bệnh nhân đang có lượt chờ khám (" + queuedVisitOpt.get().getVisitCode()
                            + "). Không thể mở khám hoặc tạo lượt mới bỏ qua hàng chờ; vui lòng dùng nút 'Vào khám' khi đến lượt.");
            return "redirect:/doctor/daily-visits";
        }

        if (!forceNewVisit) {
            Optional<Visit> activeVisitOpt = visitRepository.findFirstByPatientProfile_ProfileIdAndStatusIn(
                    patientId,
                    List.of(VisitStatus.IN_EXAM, VisitStatus.IN_TREATMENT, VisitStatus.WAITING_PARACLINICAL,
                            VisitStatus.WAITING_PAYMENT))
                    .filter(v -> v.getStatus() == VisitStatus.WAITING_PAYMENT
                            || v.getCheckInAt() == null
                            || !v.getCheckInAt().isBefore(startOfToday));
            if (activeVisitOpt.isPresent()) {
                Visit av = activeVisitOpt.get();
                Long avBranchId = av.getBranch() != null ? av.getBranch().getBranchId() : null;
                if (isSysAdmin || avBranchId == null || doctorVisitAccess.isBranchAllowed(currentUser, avBranchId)) {
                    if (canDoctorAccessVisitForExam(isAdmin, currentDoctor, av)) {
                        return "redirect:/doctor/examination/" + encodeVisit(av.getVisitId()) + "/diagnoses";
                    }
                    String ownerName = av.getPrimaryDoctor() != null && av.getPrimaryDoctor().getFullName() != null
                            ? av.getPrimaryDoctor().getFullName()
                            : "bác sĩ khác";
                    redirectAttributes.addFlashAttribute("errorMessage",
                            "Bệnh nhân đang có ca khám hoạt động (" + av.getVisitCode() + ") do " + ownerName
                                    + " phụ trách và bạn chưa được ủy quyền khám thay.");
                    return "redirect:/doctor/daily-visits";
                }
            }
        }

        PatientProfile patient = patientProfileRepository.findById(patientId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "Không tìm thấy hồ sơ bệnh nhân phù hợp."));

        if (!isAdmin && currentDoctor == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN, "Chỉ tài khoản bác sĩ mới được mở ca khám mới.");
        }

        Visit newVisit = new Visit();
        newVisit.setPatientProfile(patient);
        newVisit.setCheckInAt(nowClinic);
        newVisit.setActualStartTime(nowClinic);
        newVisit.setStatus(VisitStatus.IN_EXAM);
        newVisit.setVisitType(com.cvdcms.entity.enums.VisitType.WALK_IN);
        newVisit.setInitialSymptoms("Khám và điều trị tại ghế theo yêu cầu");
        Branch resolvedBranch = (!isSysAdmin && assignedBranch != null)
                ? assignedBranch
                : (patient.getPreferredBranch() != null
                        && (isSysAdmin || allowedBranchIds.isEmpty() || allowedBranchIds.contains(patient.getPreferredBranch().getBranchId()))
                                ? patient.getPreferredBranch()
                                : (!isSysAdmin && !allowedBranchIds.isEmpty()
                                        ? branchRepository.findById(allowedBranchIds.iterator().next()).orElse(null)
                                        : branchRepository.findAll().stream().findFirst().orElse(null)));
        newVisit.setBranch(resolvedBranch);
        newVisit.setPrimaryDoctor(currentDoctor != null
                ? currentDoctor
                : staffProfileRepository.findAll().stream()
                        .filter(s -> s.getStaffCode() != null && s.getStaffCode().startsWith("BS")).findFirst()
                        .orElse(null));
        long count = visitRepository.count() + 1;
        String genCode = "VIS" + (10000 + count);
        if (visitRepository.findByVisitCode(genCode).isPresent()) {
            genCode = "VIS" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        }
        newVisit.setVisitCode(genCode);
        newVisit = visitRepository.save(newVisit);
        examinations.ensureForAssignedVisit(newVisit.getVisitId());

        return "redirect:/doctor/examination/" + encodeVisit(newVisit.getVisitId()) + "/diagnoses";
    }

    /**
     * [Chức năng]: Mở giao diện bàn khám hợp nhất theo token lượt khám (`GET /doctor/examination/{visitRef}/diagnoses`, `/treatment`).
     * [Mục đích]: Giải mã `visitRef` và `fromPatientRef`; nếu mở từ hàng chờ ở chế độ chỉ xem nhưng bác sĩ có quyền thao tác ca thì tự động chuyển sang chế độ chỉnh sửa, ngược lại ủy quyền cho `examinationDiagnosesInternal`.
     */
    @GetMapping({ "/doctor/examination/{visitRef}/diagnoses", "/doctor/examination/{visitRef}/treatment" })
    public String examinationDiagnoses(
            @PathVariable("visitRef") String visitRef,
            @RequestParam(value = "branchId", required = false) Long branchIdParam,
            @RequestParam(value = "readOnly", required = false, defaultValue = "false") boolean readOnly,
            @RequestParam(value = "fromQueue", required = false, defaultValue = "false") boolean fromQueue,
            @RequestParam(value = "fromPatientRef", required = false) String fromPatientRef,
            @RequestParam(value = "fromPatientId", required = false) Long fromPatientId,
            jakarta.servlet.http.HttpSession session,
            RedirectAttributes redirectAttributes,
            Model model) {
        Long visitId = decodeVisitRef(visitRef);
        Long resolvedFromPatientId = (fromPatientRef != null && !fromPatientRef.isBlank())
                ? decodePatientRef(fromPatientRef)
                : fromPatientId;
        if (readOnly && fromQueue && resolvedFromPatientId == null) {
            try {
                Visit queueVisit = diagnosisService.getVisitOrThrow(visitId);
                User currentUser = getLoggedInUser(session);
                boolean isAdmin = currentUser != null && userRepository.hasActiveAdminRole(currentUser.getUserId());
                boolean isSysAdmin = currentUser != null && userRepository.isSystemAdmin(currentUser.getUserId());
                StaffProfile currentDoctor = currentUser != null
                        ? staffProfileRepository.findByUser_UserId(currentUser.getUserId()).orElse(null)
                        : null;
                java.util.Set<Long> allowedBranchIds = isSysAdmin ? java.util.Set.of() : resolveAllowedBranchIds(currentUser, currentDoctor);
                Branch assignedBranch = !isSysAdmin && allowedBranchIds.size() == 1
                        ? branchRepository.findById(allowedBranchIds.iterator().next()).orElse(null)
                        : (!isSysAdmin && allowedBranchIds.isEmpty() ? getDoctorAssignedBranch(currentUser) : null);
                boolean isDoctorRestricted = !isSysAdmin && assignedBranch != null;
                if (canSwitchReadOnlyToEditMode(session, queueVisit, isAdmin, isDoctorRestricted, assignedBranch,
                        currentDoctor)) {
                    String target = "redirect:/doctor/examination/" + encodeVisit(visitId) + "/diagnoses";
                    return branchIdParam != null ? target + "?branchId=" + branchIdParam : target;
                }
            } catch (Exception ignored) {
                // Giữ nguyên chế độ chỉ xem an toàn cho lễ tân hoặc bác sĩ không phụ trách ca
            }
        }
        return examinationDiagnosesInternal(visitId, branchIdParam, readOnly, resolvedFromPatientId, session,
                redirectAttributes, model);
    }

    /**
     * [Hàm hỗ trợ]: Kiểm tra một lượt khám đang mở ở chế độ chỉ xem có đủ điều kiện trạng thái, chi nhánh và quyền `DoctorVisitAccess` để chuyển sang chế độ chỉnh sửa hay không.
     */
    private boolean canSwitchReadOnlyToEditMode(
            jakarta.servlet.http.HttpSession session,
            Visit visit,
            boolean isAdmin,
            boolean isDoctorRestricted,
            Branch assignedBranch,
            StaffProfile currentDoctor) {
        if (visit == null || visit.getVisitId() == null || visit.getPrimaryDoctor() == null) {
            return false;
        }
        VisitStatus st = visit.getStatus();
        if (st == VisitStatus.WAITING_PAYMENT || st == VisitStatus.COMPLETED || st == VisitStatus.CANCELLED) {
            return false;
        }
        if (isDoctorRestricted && visit.getBranch() != null
                && !visit.getBranch().getBranchId().equals(assignedBranch.getBranchId())) {
            return false;
        }
        if (!canDoctorAccessVisitForExam(isAdmin, currentDoctor, visit)) {
            return false;
        }
        try {
            doctorVisitAccess.require(session, visit.getVisitId());
            doctorVisitAccess.requireActiveClinicalExam(session, visit.getVisitId());
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    /**
     * [Chức năng]: Nạp toàn bộ dữ liệu lâm sàng và render trang bàn khám bệnh `doctor/diagnoses`.
     * [Mục đích]: Kiểm tra phân quyền chỉnh sửa/chỉ xem qua `DoctorVisitAccess`, tự đồng bộ dịch vụ đặt lịch vào KHDT mặc định khi mở khám, rồi nạp chẩn đoán, dịch vụ thực hiện, đơn thuốc, KHDT, ảnh lâm sàng, X-quang/NanoPix, Labo, CSKH, EMR, cảnh báo năng lực bác sĩ và đếm tab quy trình.
     */
    private String examinationDiagnosesInternal(
            Long visitId,
            Long branchIdParam,
            boolean readOnly,
            Long fromPatientId,
            jakarta.servlet.http.HttpSession session,
            RedirectAttributes redirectAttributes,
            Model model
    ) {
        User currentUser = getLoggedInUser(session);
        boolean isAdmin = currentUser != null && userRepository.hasActiveAdminRole(currentUser.getUserId());
        boolean isSysAdmin = currentUser != null && userRepository.isSystemAdmin(currentUser.getUserId());
        StaffProfile currentDoctor = currentUser != null
                ? staffProfileRepository.findByUser_UserId(currentUser.getUserId()).orElse(null)
                : null;
        boolean isDoctorAccount = currentDoctor != null && !isAdmin;
        java.util.Set<Long> allowedBranchIds = isSysAdmin ? java.util.Set.of() : resolveAllowedBranchIds(currentUser, currentDoctor);
        Branch assignedBranch = !isSysAdmin && allowedBranchIds.size() == 1
                ? branchRepository.findById(allowedBranchIds.iterator().next()).orElse(null)
                : (!isSysAdmin && allowedBranchIds.isEmpty() ? getDoctorAssignedBranch(currentUser) : null);
        boolean isDoctorRestricted = !isSysAdmin && assignedBranch != null;
        String assignedBranchFullName = assignedBranch != null
                ? ((assignedBranch.getBranchCode() != null && !assignedBranch.getBranchCode().isEmpty() ? assignedBranch.getBranchCode() + " - " : "") + assignedBranch.getBranchName())
                : "";

        Visit visit;
        try {
            visit = diagnosisService.getVisitOrThrow(visitId);
        } catch (IllegalArgumentException ex) {
            log.warn("Không tìm thấy ca khám ID={}: {}. Chuyển hướng về /doctor/daily-visits.", visitId, ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Không tìm thấy ca khám này (dữ liệu có thể đã được làm mới). Vui lòng chọn lại ca khám trong danh sách.");
            return "redirect:/doctor/daily-visits";
        }

        if (!readOnly) {
            doctorVisitAccess.require(session, visitId);

            if (visit.getPrimaryDoctor() == null) {
                redirectAttributes.addFlashAttribute("errorMessage",
                        "Ca khám " + visit.getVisitCode() + " chưa được phân công bác sĩ chính. Vui lòng phân công bác sĩ tại màn Điều phối trước khi mở bàn khám!");
                return "redirect:/doctor/daily-visits";
            }

            // Kiểm tra ca khám có thuộc các chi nhánh được phân công của bác sĩ không
            if (!isAdmin && visit.getBranch() != null
                    && !doctorVisitAccess.isBranchAllowed(currentUser, visit.getBranch().getBranchId())) {
                redirectAttributes.addFlashAttribute("errorMessage",
                        "Cảnh báo: Ca khám " + visit.getVisitCode() + " thuộc cơ sở khác (" +
                                (visit.getBranch().getBranchCode() != null ? visit.getBranch().getBranchCode() + " - " : "") + visit.getBranch().getBranchName() +
                                "). Bác sĩ chỉ được phép tác động vào các ca khám tại cơ sở đang phụ trách!");
                return "redirect:/doctor/daily-visits";
            }

            // Không tự động chuyển trạng thái trên GET và không cho phép mở bàn khám cho lượt còn Đang chờ / chưa bấm "Vào khám"
            try {
                doctorVisitAccess.requireActiveClinicalExam(session, visitId);
            } catch (org.springframework.web.server.ResponseStatusException ex) {
                redirectAttributes.addFlashAttribute("errorMessage",
                        ex.getReason() != null ? ex.getReason()
                                : "Bệnh nhân còn đang chờ khám hoặc chưa bấm 'Vào khám'. Không thể mở bàn khám cho lượt chưa tiếp nhận.");
                return "redirect:/doctor/daily-visits";
            }
        } else {
            doctorVisitAccess.requireVisitRead(session, visitId);
            if (fromPatientId != null && visit.getPatientProfile() != null
                    && !fromPatientId.equals(visit.getPatientProfile().getProfileId())) {
                throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.FORBIDDEN, "Thông tin ca khám không khớp hồ sơ bệnh nhân.");
            }
        }

        List<DiagnosisResponseDTO> diagnoses = diagnosisService.getDiagnosesByVisitId(visitId);
        List<Icd10DiseaseDTO> commonDiseases = icd10DiseaseService.getCommonDentalDiseases();
        //Tìm kiếm lần visit trước
        List<Visit> otherVisits = (isDoctorRestricted && assignedBranch != null)
                ? visitRepository.findRecentVisitsByStatusesAndBranch(List.of(VisitStatus.values()), assignedBranch.getBranchId())
                : visitRepository.findAll();
        if (!isAdmin && currentDoctor != null) {
            final Long docStaffId = currentDoctor.getStaffId();
            LocalDateTime nowDt = LocalDateTime.now();
            otherVisits = otherVisits.stream()
                    .filter(v -> v.getVisitId().equals(visitId)
                            || (v.getPrimaryDoctor() != null && docStaffId.equals(v.getPrimaryDoctor().getStaffId()))
                            || v.hasActiveCoverGrantForDoctor(docStaffId, nowDt))
                    .toList();
        }

        // FT16: Dịch vụ thực hiện thực tế
        List<PerformedServiceResponseDTO> performedServices = performedServiceService.getPerformedServicesByVisitId(visitId);
        List<ServiceDTO> activeServices = performedServiceService.getAllActiveServices();
        StaffProfile defaultActingDoctor = (!isAdmin && currentDoctor != null) ? currentDoctor : visit.getPrimaryDoctor();
        List<StaffProfile> doctors = getDoctorsForVisitOrBranch(visit, null, defaultActingDoctor);
        List<StaffProfile> assistants = performedServiceService.getAvailableAssistants();

        // Tính tổng tiền dịch vụ đã thực hiện
        BigDecimal totalPerformedAmount = performedServices.stream()
                .map(PerformedServiceResponseDTO::getFinalPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        model.addAttribute("visit", visit);
        model.addAttribute("patient", visit.getPatientProfile());
        model.addAttribute("diagnoses", diagnoses);
        model.addAttribute("commonDiseases", commonDiseases);
        model.addAttribute("diagnosisTypes", DiagnosisType.values());
        model.addAttribute("allVisits", otherVisits);

        // Khám tổng quát & Tiền sử
        com.cvdcms.DTO.GeneralExaminationRequestDTO generalExam = diagnosisService.getGeneralExamination(visitId);
        model.addAttribute("generalExam", generalExam);

        //  Attributes
        List<PerformedServiceResponseDTO> allPatientPerformedServices = (visit.getPatientProfile() != null && visit.getPatientProfile().getProfileId() != null)
                ? performedServiceService.getPerformedServicesByProfileId(visit.getPatientProfile().getProfileId())
                : performedServices;
        model.addAttribute("performedServices", performedServices);
        model.addAttribute("allPatientPerformedServices", allPatientPerformedServices);
        model.addAttribute("activeServices", activeServices);
        String activeServicesJson = "[]";
        try {
            activeServicesJson = new ObjectMapper().writeValueAsString(activeServices);
        } catch (Exception ignored) {}
        model.addAttribute("activeServicesJson", activeServicesJson);
        model.addAttribute("doctors", doctors);
        model.addAttribute("isDoctorSelectorEditable", isAdmin);
        model.addAttribute("defaultActingDoctor", defaultActingDoctor);
        model.addAttribute("assistants", assistants);
        model.addAttribute("totalPerformedAmount", totalPerformedAmount);

        // : Đơn thuốc & Dặn dò
        List<PrescriptionResponseDTO> prescriptions = prescriptionService.getPrescriptionsByVisit(visitId);
        List<MedicationDTO> activeMedications = prescriptionService.getActiveMedications();
        model.addAttribute("prescriptions", prescriptions);
        model.addAttribute("activeMedications", activeMedications);

        // Tính tổng tiền đơn thuốc & tổng hợp thanh toán (Dịch vụ khám + Đơn thuốc)
        BigDecimal totalPrescriptionAmount = BigDecimal.ZERO;
        if (prescriptions != null) {
            for (PrescriptionResponseDTO pr : prescriptions) {
                if (pr.getTotalAmount() != null) {
                    totalPrescriptionAmount = totalPrescriptionAmount.add(pr.getTotalAmount());
                } else if (pr.getItems() != null) {
                    for (PrescriptionItemResponseDTO it : pr.getItems()) {
                        if (it.getFinalPrice() != null) {
                            totalPrescriptionAmount = totalPrescriptionAmount.add(it.getFinalPrice());
                        }
                    }
                }
            }
        }
        model.addAttribute("totalPrescriptionAmount", totalPrescriptionAmount);

        BigDecimal grandTotalAmount = (totalPerformedAmount != null ? totalPerformedAmount : BigDecimal.ZERO)
                .add(totalPrescriptionAmount);
        model.addAttribute("grandTotalAmount", grandTotalAmount);

        // Kế hoạch điều trị & Lộ trình
        if (!readOnly && treatmentPlanService != null) {
            try {
                treatmentPlanService.ensureVisitDefaultPlanWithBookedService(
                        visitId,
                        defaultActingDoctor != null ? defaultActingDoctor.getStaffId() : null);
            } catch (Exception ex) {
                log.warn("Không thể tự đồng bộ dịch vụ đặt lịch vào KHDT cho visitId={}: {}", visitId, ex.getMessage());
            }
        }
        List<TreatmentPlanResponseDTO> treatmentPlans = (visit.getPatientProfile() != null)
                ? treatmentPlanService.getPlansByPatientId(visit.getPatientProfile().getProfileId())
                : Collections.emptyList();
        model.addAttribute("treatmentPlans", treatmentPlans);

        //  Kho ảnh chụp lâm sàng Trước / Sau
        Long profileId = (visit.getPatientProfile() != null) ? visit.getPatientProfile().getProfileId() : null;
        List<ClinicalPhotoResponseDTO> clinicalPhotos = clinicalPhotoService.getPhotosByProfile(profileId);
        Map<String, Object> photoStats = clinicalPhotoService.getPhotoStatistics(profileId);
        model.addAttribute("clinicalPhotos", clinicalPhotos);
        model.addAttribute("photoStats", photoStats);
        model.addAttribute("photoStages", com.cvdcms.entity.enums.PhotoStage.values());
        model.addAttribute("photoCategories", com.cvdcms.entity.enums.PhotoCategory.values());

        // (Phần Tái khám): Lịch hẹn tái khám của bệnh nhân
        List<com.cvdcms.DTO.ReExaminationResponseDTO> reExaminations = (profileId != null)
                ? reExaminationService.getReExaminationsByPatient(profileId)
                : Collections.emptyList();
        model.addAttribute("reExaminations", reExaminations);
        model.addAttribute("preferredSessions", com.cvdcms.entity.enums.PreferredSession.values());

        // Chỉ định cận lâm sàng & Chẩn đoán hình ảnh
        List<com.cvdcms.DTO.ParaclinicalOrderItemResponseDTO> paraclinicalOrders = paraclinicalOrderService.getOrdersByVisit(visitId);
        List<com.cvdcms.DTO.ServiceDTO> paraclinicalServices = paraclinicalOrderService.getParaclinicalServices();
        model.addAttribute("paraclinicalOrders", paraclinicalOrders);
        model.addAttribute("paraclinicalServices", paraclinicalServices);

        // Tổng hợp phim X-Quang / Cận lâm sàng hình ảnh (từ chỉ định ca khám + đồng bộ NanoPix của hồ sơ bệnh nhân)
        List<Map<String, Object>> xrayPhotos = buildXrayPhotoList(paraclinicalOrders, visit, profileId);
        java.util.Set<String> clinicalUrls = new java.util.HashSet<>();
        if (clinicalPhotos != null) {
            for (ClinicalPhotoResponseDTO cp : clinicalPhotos) {
                if (cp != null && cp.getImageUrl() != null && !cp.getImageUrl().isBlank()) {
                    clinicalUrls.add(cp.getImageUrl().trim());
                }
            }
        }
        List<Map<String, Object>> galleryXrayPhotos = new ArrayList<>();
        for (Map<String, Object> xr : xrayPhotos) {
            Object uObj = xr.get("imageUrl");
            String u = uObj != null ? uObj.toString().trim() : "";
            if (!u.isEmpty() && !clinicalUrls.contains(u)) {
                galleryXrayPhotos.add(xr);
            }
        }
        int clinicalXrayCount = 0;
        if (clinicalPhotos != null) {
            for (ClinicalPhotoResponseDTO cp : clinicalPhotos) {
                if (cp != null && cp.getPhotoCategory() == PhotoCategory.OTHER) {
                    clinicalXrayCount++;
                }
            }
        }
        model.addAttribute("xrayPhotos", xrayPhotos);
        model.addAttribute("xrayCount", xrayPhotos.size());
        model.addAttribute("galleryXrayPhotos", galleryXrayPhotos);
        model.addAttribute("xrayTabCount", galleryXrayPhotos.size() + clinicalXrayCount);

        //  Quản lý Đặt xưởng Labo & Mẫu xét nghiệm gửi ngoài (SCR-15.3, SCR-13.1)
        List<com.cvdcms.DTO.LaboOrderResponseDTO> laboOrders = laboOrderService.getOrdersByVisit(visitId);
        Map<String, Object> laboStats = laboOrderService.getLaboStatistics(visitId, profileId);
        List<Supplier> laboSuppliers = supplierRepository.findAll();
        model.addAttribute("laboOrders", laboOrders);
        model.addAttribute("laboStats", laboStats);
        model.addAttribute("laboSuppliers", laboSuppliers);

        // Lịch sử chăm sóc bệnh nhân sau điều trị (SCR-44.6 & doctor/fragments/patient-care-tab)
        populateCareTabAttributes(model, profileId);

        com.cvdcms.DTO.EmrRecordSummaryView visitEmrRecord = visitId != null
                ? visitRepository.findWithDetailsById(visitId)
                        .map(com.cvdcms.DTO.EmrRecordSummaryView::fromVisit)
                        .orElse(null)
                : null;
        List<com.cvdcms.DTO.EmrRecordSummaryView> patientEmrRecords = profileId != null
                ? visitRepository.findAllWithDetailsByPatientProfileId(profileId).stream()
                        .map(com.cvdcms.DTO.EmrRecordSummaryView::fromVisit)
                        .filter(java.util.Objects::nonNull)
                        .toList()
                : Collections.emptyList();
        model.addAttribute("visitEmrRecord", visitEmrRecord);
        model.addAttribute("patientEmrRecords", patientEmrRecords);

        boolean isClinicalLocked = readOnly || (visit.getStatus() != null &&
                (visit.getStatus() == VisitStatus.WAITING_PAYMENT || visit.getStatus() == VisitStatus.COMPLETED));
        boolean canSwitchToEditMode = readOnly && canSwitchReadOnlyToEditMode(session, visit, isAdmin, isDoctorRestricted, assignedBranch, currentDoctor);
        model.addAttribute("isClinicalLocked", isClinicalLocked);
        model.addAttribute("isReadOnlyView", readOnly);
        model.addAttribute("canSwitchToEditMode", canSwitchToEditMode);
        Long resolvedFromPatientId = fromPatientId != null ? fromPatientId
                : (visit.getPatientProfile() != null ? visit.getPatientProfile().getProfileId() : null);
        model.addAttribute("fromPatientId", resolvedFromPatientId);

        boolean useReceptionPath = false;
        if (session != null && session.getAttribute("permissionCodes") instanceof List<?> perms) {
            boolean hasMedRecordView = perms.stream().anyMatch(p -> "MEDICAL_RECORD_VIEW".equalsIgnoreCase(String.valueOf(p)));
            boolean hasPatientManage = perms.stream().anyMatch(p -> "PATIENT_PROFILE_MANAGE".equalsIgnoreCase(String.valueOf(p)));
            if (!isAdmin && !hasMedRecordView && hasPatientManage) {
                useReceptionPath = true;
            }
        }
        String patientRecordBackUrl = useReceptionPath
                ? (resolvedFromPatientId != null ? "/reception/patients/" + encodePatient(resolvedFromPatientId) : "/reception/patients") + "#tab-treatment"
                : (resolvedFromPatientId != null ? "/doctor/patient-records/" + encodePatient(resolvedFromPatientId) : "/doctor/patient-records") + "#tab-treatment";
        model.addAttribute("patientRecordBackUrl", patientRecordBackUrl);
        model.addAttribute("readonlySidebarMenu", useReceptionPath ? "patients" : "doctor-records");
        model.addAttribute("visitToken", encodeVisit(visitId));
        model.addAttribute("patientToken", visit.getPatientProfile() != null ? encodePatient(visit.getPatientProfile().getProfileId()) : "");

        com.cvdcms.DTO.ClinicalCompletionCheckDTO clinicalCheck = null;
        try {
            clinicalCheck = diagnosisService.checkClinicalCompletionReadiness(visitId);
        } catch (Exception ex) {
            log.warn("Không thể kiểm tra điều kiện lâm sàng cho visitId={}: {}", visitId, ex.getMessage());
        }
        model.addAttribute("clinicalCheck", clinicalCheck);
        model.addAttribute("bookedService", doctorVisitAccess != null ? doctorVisitAccess.resolveBookedServiceSummary(visit) : null);
        model.addAttribute("deskWaitingCount", doctorVisitAccess != null ? doctorVisitAccess.countWaitingPatientsForVisitDoctor(visit) : 0);
        model.addAttribute("workflowNavCount", resolveWorkflowNavCount(visitId));
        model.addAttribute("doctorCapabilityIssues", buildDoctorCapabilityIssues(visit, readOnly, defaultActingDoctor, activeServices, treatmentPlans));

        if (!model.containsAttribute("preselectedDiagId")) {
            model.addAttribute("preselectedDiagId", null);
        }
        List<com.cvdcms.DTO.WorkflowTemplateResponseDTO> workflowTemplates = (!readOnly && clinicalWorkflowService != null)
                ? clinicalWorkflowService.getAllTemplates().stream()
                        .filter(w -> w.getStatus() == null || "ACTIVE".equalsIgnoreCase(w.getStatus()))
                        .toList()
                : List.of();
        model.addAttribute("workflowTemplates", workflowTemplates);
        List<com.cvdcms.DTO.ServiceComboDTO> workflowCombos = (!readOnly && clinicalWorkflowService != null)
                ? clinicalWorkflowService.getAllCombos(true)
                : List.of();
        model.addAttribute("workflowCombos", workflowCombos);

        model.addAttribute("pageTitle", "Khám & Điều trị - Chẩn đoán , Kế hoạch, Dịch vụ thực hiện , Ảnh lâm sàng  & Đơn thuốc ");
        model.addAttribute("activeMenu", "examination");

        List<Branch> branches = branchRepository.findByIsActiveTrueOrderByBranchNameAsc();
        if (branches.isEmpty()) {
            branches = branchRepository.findAll();
        }

        Long selectedBranchId = branchIdParam;
        if (isDoctorRestricted) {
            selectedBranchId = assignedBranch.getBranchId();
        } else {
            if (selectedBranchId == null && visit.getBranch() != null) {
                selectedBranchId = visit.getBranch().getBranchId();
            }
            if (selectedBranchId == null && session != null && session.getAttribute("doctorSelectedBranchId") != null) {
                selectedBranchId = (Long) session.getAttribute("doctorSelectedBranchId");
            }
            if (selectedBranchId == null && !branches.isEmpty()) {
                selectedBranchId = branches.get(0).getBranchId();
            }
        }
        if (selectedBranchId != null && session != null) {
            session.setAttribute("doctorSelectedBranchId", selectedBranchId);
        }

        Branch selectedBranch = null;
        if (selectedBranchId != null) {
            for (Branch b : branches) {
                if (b.getBranchId().equals(selectedBranchId)) {
                    selectedBranch = b;
                    break;
                }
            }
        }
        if (selectedBranch == null && !branches.isEmpty()) {
            selectedBranch = branches.get(0);
        }

        branches = filterAccessibleBranches(branches, isSysAdmin, allowedBranchIds, isDoctorRestricted, assignedBranch);
        model.addAttribute("branches", branches);
        model.addAttribute("selectedBranchId", selectedBranchId);
        model.addAttribute("selectedBranch", selectedBranch);
        model.addAttribute("isDoctorRestricted", isDoctorRestricted);
        model.addAttribute("doctorAssignedBranchId", assignedBranch != null ? assignedBranch.getBranchId() : null);
        model.addAttribute("doctorAssignedBranchCode", assignedBranch != null ? assignedBranch.getBranchCode() : "");
        model.addAttribute("doctorAssignedBranchName", assignedBranch != null ? assignedBranch.getBranchName() : "");
        model.addAttribute("doctorAssignedBranchFullName", assignedBranchFullName);
        model.addAttribute("currentBranchName", selectedBranch != null ? (selectedBranch.getBranchCode() != null && !selectedBranch.getBranchCode().isEmpty() ? selectedBranch.getBranchCode() : selectedBranch.getBranchName()) : (assignedBranch != null ? assignedBranch.getBranchName() : ""));

        return "doctor/diagnoses";
    }

    /**
     * [Chức năng]: Mở trang chuyên dụng lập Kế hoạch & Lộ trình điều trị theo token ca khám (`GET /doctor/examination/{visitRef}/treatment-plans/create`).
     * [Mục đích]: Giải mã `visitRef`, xác thực quyền thao tác ca khám qua `doctorVisitAccess.require` và ủy quyền sang `showCreateTreatmentPlanPage`.
     */
    @GetMapping("/doctor/examination/{visitRef}/treatment-plans/create")
    public String showCreateTreatmentPlanPageByRef(
            @PathVariable("visitRef") String visitRef,
            @RequestParam(value = "diagId", required = false) Long preselectedDiagId,
            jakarta.servlet.http.HttpSession session,
            RedirectAttributes redirectAttributes,
            Model model) {
        Long visitId = decodeVisitRef(visitRef);
        doctorVisitAccess.require(session, visitId);
        model.addAttribute("preselectedDiagId", preselectedDiagId);
        model.addAttribute("initialMainTab", "tab-treatment-plan-create");
        return examinationDiagnosesInternal(visitId, null, false, null, session, redirectAttributes, model);
    }

    /**
     * [Chức năng]: Phiên bản nạp chồng rút gọn mở trang lập Kế hoạch điều trị không truyền `RedirectAttributes`.
     * [Mục đích]: Ủy quyền sang hàm `showCreateTreatmentPlanPage` 4 tham số để giữ tương thích nội bộ và kiểm thử.
     */
    public String showCreateTreatmentPlanPage(
            Long visitId,
            Long preselectedDiagId,
            Model model) {
        return showCreateTreatmentPlanPage(visitId, preselectedDiagId, model, null);
    }

    /**
     * [Chức năng]: Chuẩn bị dữ liệu và render trang lập Kế hoạch & Lộ trình điều trị `doctor/treatment-plan-create`.
     * [Mục đích]: Kiểm tra ca khám đã phân bác sĩ, đang mở khám hợp lệ và đúng chi nhánh; nạp chẩn đoán, dịch vụ, mẫu quy trình, combo, ICD-10, KHDT hiện có và ngữ cảnh lâm sàng liên quan vào model.
     */
    public String showCreateTreatmentPlanPage(
            Long visitId,
            Long preselectedDiagId,
            Model model,
            RedirectAttributes redirectAttributes) {
        jakarta.servlet.http.HttpServletRequest request = null;
        try {
            org.springframework.web.context.request.RequestAttributes attrs = org.springframework.web.context.request.RequestContextHolder
                    .getRequestAttributes();
            if (attrs instanceof org.springframework.web.context.request.ServletRequestAttributes sra) {
                request = sra.getRequest();
            }
        } catch (Exception ignored) {
        }
        jakarta.servlet.http.HttpSession session = request != null ? request.getSession(false) : null;
        if (request != null && doctorVisitAccess != null) {
            doctorVisitAccess.require(session, visitId);
        }

        User currentUser = getLoggedInUser(session);
        boolean isAdmin = currentUser != null && userRepository.hasActiveAdminRole(currentUser.getUserId());
        boolean isSysAdmin = currentUser != null && userRepository.isSystemAdmin(currentUser.getUserId());
        StaffProfile currentDoctor = currentUser != null
                ? staffProfileRepository.findByUser_UserId(currentUser.getUserId()).orElse(null)
                : null;
        boolean isDoctorAccount = currentDoctor != null && !isAdmin;
        java.util.Set<Long> allowedBranchIds = isSysAdmin ? java.util.Set.of() : resolveAllowedBranchIds(currentUser, currentDoctor);
        Branch assignedBranch = !isSysAdmin && allowedBranchIds.size() == 1
                ? branchRepository.findById(allowedBranchIds.iterator().next()).orElse(null)
                : (!isSysAdmin && allowedBranchIds.isEmpty() ? getDoctorAssignedBranch(currentUser) : null);
        boolean isDoctorRestricted = !isSysAdmin && assignedBranch != null;
        String assignedBranchFullName = assignedBranch != null
                ? ((assignedBranch.getBranchCode() != null && !assignedBranch.getBranchCode().isEmpty()
                        ? assignedBranch.getBranchCode() + " - "
                        : "") + assignedBranch.getBranchName())
                : "";

        Visit visit;
        try {
            visit = diagnosisService.getVisitOrThrow(visitId);
        } catch (IllegalArgumentException ex) {
            log.warn("Không tìm thấy ca khám phù hợp ({}). Tự động chuyển hướng về trang ca khám.", ex.getMessage());
            return "redirect:/doctor/diagnoses";
        }

        if (visit.getPrimaryDoctor() == null) {
            if (redirectAttributes != null) {
                redirectAttributes.addFlashAttribute("errorMessage",
                        "Ca khám " + visit.getVisitCode()
                                + " chưa được phân công bác sĩ phụ trách, không thể lập phác đồ điều trị.");
            }
            return "redirect:/doctor/daily-visits";
        }

        try {
            doctorVisitAccess.requireActiveClinicalExam(session, visitId);
        } catch (org.springframework.web.server.ResponseStatusException ex) {
            if (redirectAttributes != null) {
                redirectAttributes.addFlashAttribute("errorMessage",
                        "Không thể lập phác đồ điều trị khi chưa gọi bệnh nhân vào khám. "
                                + (ex.getReason() != null ? ex.getReason()
                                        : "Vui lòng bấm 'Vào khám' cho đúng lượt Đang gọi."));
            }
            return "redirect:/doctor/daily-visits";
        }

        if (!isAdmin && visit.getBranch() != null
                && !doctorVisitAccess.isBranchAllowed(currentUser, visit.getBranch().getBranchId())) {
            return "redirect:/doctor/daily-visits";
        }

        List<DiagnosisResponseDTO> diagnoses = diagnosisService.getDiagnosesByVisitId(visitId);
        List<ServiceDTO> activeServices = performedServiceService.getAllActiveServices();
        StaffProfile defaultActingDoctor = (!isAdmin && currentDoctor != null) ? currentDoctor
                : visit.getPrimaryDoctor();
        List<StaffProfile> doctors = getDoctorsForVisitOrBranch(visit, null, defaultActingDoctor);
        List<Visit> allVisits = (isDoctorRestricted && assignedBranch != null)
                ? visitRepository.findRecentVisitsByStatusesAndBranch(List.of(VisitStatus.values()),
                        assignedBranch.getBranchId())
                : visitRepository.findAll();
        if (!isAdmin && currentDoctor != null) {
            final Long docStaffId = currentDoctor.getStaffId();
            LocalDateTime nowDt = LocalDateTime.now();
            allVisits = allVisits.stream()
                    .filter(v -> v.getVisitId().equals(visitId)
                            || (v.getPrimaryDoctor() != null && docStaffId.equals(v.getPrimaryDoctor().getStaffId()))
                            || v.hasActiveCoverGrantForDoctor(docStaffId, nowDt))
                    .toList();
        }

        model.addAttribute("visit", visit);
        model.addAttribute("visitToken", encodeVisit(visitId));
        model.addAttribute("patient", visit.getPatientProfile());
        model.addAttribute("patientToken",
                visit.getPatientProfile() != null ? encodePatient(visit.getPatientProfile().getProfileId()) : "");
        model.addAttribute("diagnoses", diagnoses);
        model.addAttribute("preselectedDiagId", preselectedDiagId);
        model.addAttribute("activeServices", activeServices);
        model.addAttribute("doctors", doctors);
        model.addAttribute("isDoctorSelectorEditable", isAdmin);
        model.addAttribute("defaultActingDoctor", defaultActingDoctor);
        model.addAttribute("allVisits", allVisits);
        model.addAttribute("bookedService",
                doctorVisitAccess != null ? doctorVisitAccess.resolveBookedServiceSummary(visit) : null);
        model.addAttribute("deskWaitingCount",
                doctorVisitAccess != null ? doctorVisitAccess.countWaitingPatientsForVisitDoctor(visit) : 0);

        List<com.cvdcms.DTO.WorkflowTemplateResponseDTO> workflowTemplates = (clinicalWorkflowService != null)
                ? clinicalWorkflowService.getAllTemplates().stream()
                        .filter(w -> w.getStatus() == null || "ACTIVE".equalsIgnoreCase(w.getStatus()))
                        .toList()
                : List.of();
        model.addAttribute("workflowTemplates", workflowTemplates);
        List<com.cvdcms.DTO.ServiceComboDTO> workflowCombos = (clinicalWorkflowService != null)
                ? clinicalWorkflowService.getAllCombos(true)
                : List.of();
        model.addAttribute("workflowCombos", workflowCombos);
        String workflowTemplatesJson = "[]";
        try {
            workflowTemplatesJson = new ObjectMapper().writeValueAsString(workflowTemplates);
        } catch (Exception ignored) {
        }
        model.addAttribute("workflowTemplatesJson", workflowTemplatesJson);

        String activeServicesJson = "[]";
        try {
            activeServicesJson = new ObjectMapper().writeValueAsString(activeServices);
        } catch (Exception ignored) {
        }
        model.addAttribute("activeServicesJson", activeServicesJson);

        String diagnosesJson = "[]";
        try {
            diagnosesJson = new ObjectMapper().writeValueAsString(diagnoses);
        } catch (Exception ignored) {
        }
        model.addAttribute("diagnosesJson", diagnosesJson);

        boolean isClinicalLocked = visit.getStatus() != null &&
                (visit.getStatus() == VisitStatus.WAITING_PAYMENT || visit.getStatus() == VisitStatus.COMPLETED);
        model.addAttribute("isClinicalLocked", isClinicalLocked);
        model.addAttribute("isReadOnlyView", false);

        Long profileId = (visit.getPatientProfile() != null) ? visit.getPatientProfile().getProfileId() : null;
        if (treatmentPlanService != null) {
            try {
                treatmentPlanService.ensureVisitDefaultPlanWithBookedService(
                        visitId,
                        defaultActingDoctor != null ? defaultActingDoctor.getStaffId() : null);
            } catch (Exception ex) {
                log.warn("Không thể tự đồng bộ dịch vụ đặt lịch vào KHDT cho visitId={}: {}", visitId, ex.getMessage());
            }
        }
        List<TreatmentPlanResponseDTO> treatmentPlans = (profileId != null)
                ? treatmentPlanService.getPlansByPatientId(profileId)
                : Collections.emptyList();
        model.addAttribute("treatmentPlans", treatmentPlans);

        List<com.cvdcms.DTO.ParaclinicalOrderItemResponseDTO> paraclinicalOrders = paraclinicalOrderService
                .getOrdersByVisit(visitId);
        model.addAttribute("paraclinicalOrders", paraclinicalOrders);

        List<com.cvdcms.DTO.EmrRecordSummaryView> patientEmrRecords = profileId != null
                ? visitRepository.findAllWithDetailsByPatientProfileId(profileId).stream()
                        .map(com.cvdcms.DTO.EmrRecordSummaryView::fromVisit)
                        .filter(java.util.Objects::nonNull)
                        .toList()
                : Collections.emptyList();
        model.addAttribute("patientEmrRecords", patientEmrRecords);

        List<PrescriptionResponseDTO> prescriptions = prescriptionService.getPrescriptionsByVisit(visitId);
        model.addAttribute("prescriptions", prescriptions);

        List<com.cvdcms.DTO.ReExaminationResponseDTO> reExaminations = (profileId != null)
                ? reExaminationService.getReExaminationsByPatient(profileId)
                : Collections.emptyList();
        model.addAttribute("reExaminations", reExaminations);

        populateCareTabAttributes(model, profileId);

        List<PerformedServiceResponseDTO> performedServices = performedServiceService
                .getPerformedServicesByVisitId(visitId);
        model.addAttribute("performedServices", performedServices);

        List<com.cvdcms.DTO.LaboOrderResponseDTO> laboOrders = laboOrderService.getOrdersByVisit(visitId);
        model.addAttribute("laboOrders", laboOrders);

        List<ClinicalPhotoResponseDTO> clinicalPhotos = clinicalPhotoService.getPhotosByProfile(profileId);
        model.addAttribute("clinicalPhotos", clinicalPhotos);
        List<Map<String, Object>> xrayPhotos = buildXrayPhotoList(paraclinicalOrders, visit, profileId);
        java.util.Set<String> clinicalUrls = new java.util.HashSet<>();
        if (clinicalPhotos != null) {
            for (ClinicalPhotoResponseDTO cp : clinicalPhotos) {
                if (cp != null && cp.getImageUrl() != null && !cp.getImageUrl().isBlank()) {
                    clinicalUrls.add(cp.getImageUrl().trim());
                }
            }
        }
        List<Map<String, Object>> galleryXrayPhotos = new ArrayList<>();
        for (Map<String, Object> xr : xrayPhotos) {
            Object uObj = xr.get("imageUrl");
            String u = uObj != null ? uObj.toString().trim() : "";
            if (!u.isEmpty() && !clinicalUrls.contains(u)) {
                galleryXrayPhotos.add(xr);
            }
        }
        model.addAttribute("galleryXrayPhotos", galleryXrayPhotos);
        model.addAttribute("workflowNavCount", resolveWorkflowNavCount(visitId));

        List<Branch> branches = branchRepository.findByIsActiveTrueOrderByBranchNameAsc();
        if (branches.isEmpty()) {
            branches = branchRepository.findAll();
        }
        Long selectedBranchId = null;
        if (isDoctorRestricted) {
            selectedBranchId = assignedBranch.getBranchId();
        } else {
            if (visit.getBranch() != null) {
                selectedBranchId = visit.getBranch().getBranchId();
            }
            if (selectedBranchId == null && session != null && session.getAttribute("doctorSelectedBranchId") != null) {
                selectedBranchId = (Long) session.getAttribute("doctorSelectedBranchId");
            }
            if (selectedBranchId == null && !branches.isEmpty()) {
                selectedBranchId = branches.get(0).getBranchId();
            }
        }
        if (selectedBranchId != null && session != null) {
            session.setAttribute("doctorSelectedBranchId", selectedBranchId);
        }
        Branch selectedBranch = null;
        if (selectedBranchId != null) {
            for (Branch b : branches) {
                if (b.getBranchId().equals(selectedBranchId)) {
                    selectedBranch = b;
                    break;
                }
            }
        }
        if (selectedBranch == null && !branches.isEmpty()) {
            selectedBranch = branches.get(0);
        }
        branches = filterAccessibleBranches(branches, isSysAdmin, allowedBranchIds, isDoctorRestricted, assignedBranch);
        model.addAttribute("branches", branches);
        model.addAttribute("selectedBranchId", selectedBranchId);
        model.addAttribute("selectedBranch", selectedBranch);
        model.addAttribute("isDoctorRestricted", isDoctorRestricted);
        model.addAttribute("doctorAssignedBranchId", assignedBranch != null ? assignedBranch.getBranchId() : null);
        model.addAttribute("doctorAssignedBranchCode", assignedBranch != null ? assignedBranch.getBranchCode() : "");
        model.addAttribute("doctorAssignedBranchName", assignedBranch != null ? assignedBranch.getBranchName() : "");
        model.addAttribute("doctorAssignedBranchFullName", assignedBranchFullName);
        model.addAttribute("currentBranchName",
                selectedBranch != null
                        ? (selectedBranch.getBranchCode() != null && !selectedBranch.getBranchCode().isEmpty()
                                ? selectedBranch.getBranchCode()
                                : selectedBranch.getBranchName())
                        : (assignedBranch != null ? assignedBranch.getBranchName() : ""));

        model.addAttribute("pageTitle", "Lập Kế hoạch & Lộ trình điều trị");
        model.addAttribute("activeMenu", "examination");

        return "doctor/treatment-plan-create";
    }

    /**
     * [Hàm hỗ trợ]: Render trang bàn khám ở trạng thái rỗng an toàn khi chưa có ca khám hợp lệ hoặc không tìm thấy `visitId`.
     */
    private String renderEmptyDiagnosisPage(Long branchIdParam, jakarta.servlet.http.HttpSession session, Model model) {
        User currentUser = getLoggedInUser(session);
        boolean isAdmin = currentUser != null && userRepository.hasActiveAdminRole(currentUser.getUserId());
        boolean isSysAdmin = currentUser != null && userRepository.isSystemAdmin(currentUser.getUserId());
        StaffProfile currentDoctor = currentUser != null
                ? staffProfileRepository.findByUser_UserId(currentUser.getUserId()).orElse(null)
                : null;
        boolean isDoctorAccount = currentDoctor != null && !isAdmin;
        java.util.Set<Long> allowedBranchIds = isSysAdmin ? java.util.Set.of() : resolveAllowedBranchIds(currentUser, currentDoctor);
        Branch assignedBranch = !isSysAdmin && allowedBranchIds.size() == 1
                ? branchRepository.findById(allowedBranchIds.iterator().next()).orElse(null)
                : (!isSysAdmin && allowedBranchIds.isEmpty() ? getDoctorAssignedBranch(currentUser) : null);
        boolean isDoctorRestricted = !isSysAdmin && assignedBranch != null;
        String assignedBranchFullName = assignedBranch != null
                ? ((assignedBranch.getBranchCode() != null && !assignedBranch.getBranchCode().isEmpty()
                        ? assignedBranch.getBranchCode() + " - "
                        : "") + assignedBranch.getBranchName())
                : "";

        List<Branch> branches = branchRepository.findByIsActiveTrueOrderByBranchNameAsc();
        if (branches.isEmpty()) {
            branches = branchRepository.findAll();
        }
        branches = filterAccessibleBranches(branches, isSysAdmin, allowedBranchIds, isDoctorRestricted, assignedBranch);

        Long selectedBranchId = branchIdParam;
        if (isDoctorRestricted) {
            selectedBranchId = assignedBranch.getBranchId();
        } else {
            if (selectedBranchId != null && !isSysAdmin && !allowedBranchIds.contains(selectedBranchId)) {
                selectedBranchId = null;
            }
            if (selectedBranchId == null && session != null && session.getAttribute("doctorSelectedBranchId") instanceof Long sBranchId
                    && (isSysAdmin || allowedBranchIds.contains(sBranchId))) {
                selectedBranchId = sBranchId;
            }
            if (selectedBranchId == null && !branches.isEmpty()) {
                selectedBranchId = branches.get(0).getBranchId();
            }
        }
        if (selectedBranchId != null && session != null) {
            session.setAttribute("doctorSelectedBranchId", selectedBranchId);
        }

        Branch selectedBranch = null;
        if (selectedBranchId != null) {
            for (Branch b : branches) {
                if (b.getBranchId().equals(selectedBranchId)) {
                    selectedBranch = b;
                    break;
                }
            }
        }
        if (selectedBranch == null && !branches.isEmpty()) {
            selectedBranch = branches.get(0);
        }

        model.addAttribute("visit", null);
        model.addAttribute("patient", null);
        model.addAttribute("diagnoses", Collections.emptyList());
        model.addAttribute("commonDiseases", Collections.emptyList());
        model.addAttribute("otherVisits", Collections.emptyList());
        model.addAttribute("performedServices", Collections.emptyList());
        model.addAttribute("activeServices", Collections.emptyList());
        model.addAttribute("doctors", getDoctorsForVisitOrBranch(null,
                selectedBranch != null ? selectedBranch.getBranchId() : selectedBranchId, currentDoctor));
        model.addAttribute("isDoctorSelectorEditable", isAdmin);
        model.addAttribute("defaultActingDoctor", currentDoctor);
        model.addAttribute("assistants", performedServiceService.getAvailableAssistants());
        model.addAttribute("totalPerformedAmount", BigDecimal.ZERO);
        model.addAttribute("treatmentPlans", Collections.emptyList());
        model.addAttribute("prescription", null);
        model.addAttribute("medications", Collections.emptyList());
        model.addAttribute("appointments", Collections.emptyList());
        model.addAttribute("laboOrders", Collections.emptyList());
        model.addAttribute("laboStats", Collections.emptyMap());
        model.addAttribute("laboSuppliers", Collections.emptyList());
        model.addAttribute("careInteractions", Collections.emptyList());
        model.addAttribute("careTasks", Collections.emptyList());
        model.addAttribute("isClinicalLocked", false);
        model.addAttribute("clinicalCheck", null);
        model.addAttribute("pageTitle", "Bàn khám bệnh");
        model.addAttribute("activeMenu", "examination");
        branches = filterAccessibleBranches(branches, isDoctorRestricted, assignedBranch);
        model.addAttribute("branches", branches);
        model.addAttribute("selectedBranchId", selectedBranchId);
        model.addAttribute("selectedBranch", selectedBranch);
        model.addAttribute("isDoctorRestricted", isDoctorRestricted);
        model.addAttribute("doctorAssignedBranchId", assignedBranch != null ? assignedBranch.getBranchId() : null);
        model.addAttribute("doctorAssignedBranchCode", assignedBranch != null ? assignedBranch.getBranchCode() : "");
        model.addAttribute("doctorAssignedBranchName", assignedBranch != null ? assignedBranch.getBranchName() : "");
        model.addAttribute("doctorAssignedBranchFullName", assignedBranchFullName);
        model.addAttribute("currentBranchName",
                selectedBranch != null
                        ? (selectedBranch.getBranchCode() != null && !selectedBranch.getBranchCode().isEmpty()
                                ? selectedBranch.getBranchCode()
                                : selectedBranch.getBranchName())
                        : (assignedBranch != null ? assignedBranch.getBranchName() : ""));
        model.addAttribute("activeServicesJson", "[]");

        return "doctor/diagnoses";
    }

    /**
     * [Hàm hỗ trợ]: Tổng hợp và khử trùng lặp danh sách phim X-quang/hình ảnh chẩn đoán từ các chỉ định cận lâm sàng trong ca và log đồng bộ máy NanoPix của bệnh nhân.
     */
    private List<Map<String, Object>> buildXrayPhotoList(
            List<com.cvdcms.DTO.ParaclinicalOrderItemResponseDTO> paraclinicalOrders,
            Visit visit,
            Long profileId) {
        List<Map<String, Object>> result = new ArrayList<>();
        java.util.Set<String> seenUrls = new java.util.HashSet<>();

        if (paraclinicalOrders != null) {
            for (com.cvdcms.DTO.ParaclinicalOrderItemResponseDTO ord : paraclinicalOrders) {
                if (ord == null)
                    continue;
                String baseCaption = ord.getServiceName() != null ? ord.getServiceName() : "Phim chẩn đoán";
                String refCode = (ord.getExternalRefId() != null && !ord.getExternalRefId().isBlank())
                        ? ord.getExternalRefId()
                        : ord.getOrderCode();
                String timeText = (ord.getPerformedAt() != null && !ord.getPerformedAt().isBlank())
                        ? ord.getPerformedAt()
                        : (ord.getOrderTime() != null ? ord.getOrderTime() : "");

                List<String> urls = new ArrayList<>();
                if (ord.getPrimaryImageUrl() != null && !ord.getPrimaryImageUrl().isBlank()) {
                    urls.add(ord.getPrimaryImageUrl().trim());
                }
                if (ord.getImageUrl() != null && !ord.getImageUrl().isBlank()) {
                    urls.add(ord.getImageUrl().trim());
                }
                if (ord.getAttachments() != null) {
                    for (com.cvdcms.DTO.ParaclinicalOrderItemResponseDTO.AttachmentDTO att : ord.getAttachments()) {
                        if (att != null && att.getFileUrl() != null && !att.getFileUrl().isBlank()) {
                            urls.add(att.getFileUrl().trim());
                        }
                    }
                }
                for (String u : urls) {
                    if (!seenUrls.add(u))
                        continue;
                    Map<String, Object> item = new java.util.LinkedHashMap<>();
                    item.put("id", "pco-" + ord.getOrderItemId() + "-" + result.size());
                    item.put("imageUrl", u);
                    item.put("serviceName", baseCaption);
                    item.put("serviceType", ord.getServiceType() != null ? ord.getServiceType() : "XRAY");
                    item.put("refCode", refCode != null ? refCode : "");
                    item.put("toothNumbers", ord.getToothNumbers() != null ? ord.getToothNumbers() : "Toàn hàm");
                    item.put("resultSummary", ord.getResultSummary() != null ? ord.getResultSummary() : "");
                    item.put("capturedAtFormatted", timeText);
                    item.put("visitId", visit != null ? visit.getVisitId() : null);
                    item.put("visitCode", visit != null ? visit.getVisitCode() : "");
                    item.put("source", "PARACLINICAL");
                    result.add(item);
                }
            }
        }

        if (systemAuditLogRepository != null && profileId != null) {
            try {
                java.time.format.DateTimeFormatter dtf = java.time.format.DateTimeFormatter
                        .ofPattern("dd/MM/yyyy HH:mm");
                List<SystemAuditLog> synced = systemAuditLogRepository
                        .findByEntityTableAndEntityIdOrderByCreatedAtDescLogIdDesc("NANOPIX_XRAY_SYNC", profileId);
                for (SystemAuditLog entry : synced) {
                    if (entry == null)
                        continue;
                    com.cvdcms.entity.vo.NanopixSyncMetaVO meta = com.cvdcms.service.AuditService
                            .deserialize(entry.getMetadataJson(), com.cvdcms.entity.vo.NanopixSyncMetaVO.class);
                    if (meta == null || meta.getImageUrl() == null || meta.getImageUrl().isBlank())
                        continue;
                    String u = meta.getImageUrl().trim();
                    if (!seenUrls.add(u))
                        continue;

                    Map<String, Object> item = new java.util.LinkedHashMap<>();
                    item.put("id", "npx-" + entry.getLogId());
                    item.put("imageUrl", u);
                    PerformedService matchedItem = (meta.getMatchedItemId() != null && paraclinicalOrderItemRepository != null)
                            ? paraclinicalOrderItemRepository.findById(meta.getMatchedItemId()).orElse(null)
                            : null;
                    Visit matchedVisit = (meta.getMatchedVisitId() != null && visitRepository != null)
                            ? visitRepository.findById(meta.getMatchedVisitId()).orElse(null)
                            : null;
                    String svcName = (matchedItem != null && matchedItem.getService() != null)
                            ? matchedItem.getService().getServiceName()
                            : ("Phim X-quang "
                                    + (meta.getDeviceModel() != null ? meta.getDeviceModel() : "NanoPix"));
                    item.put("serviceName", svcName);
                    item.put("serviceType", "XRAY");
                    item.put("refCode", meta.getExternalStudyUid() != null ? meta.getExternalStudyUid() : "");
                    item.put("toothNumbers", meta.getToothNumbers() != null && !meta.getToothNumbers().isBlank()
                            ? meta.getToothNumbers()
                            : "Toàn hàm");
                    item.put("resultSummary", meta.getNotes() != null ? meta.getNotes() : "");
                    item.put("capturedAtFormatted",
                            meta.getCapturedAt() != null ? meta.getCapturedAt().format(dtf) : "");
                    item.put("visitId",
                            matchedVisit != null ? matchedVisit.getVisitId() : meta.getMatchedVisitId());
                    item.put("visitCode",
                            matchedVisit != null ? matchedVisit.getVisitCode() : "");
                    item.put("source", "NANOPIX");
                    result.add(item);
                }
            } catch (Exception ex) {
                log.warn("Không thể tải ảnh NanoPix cho profileId={}: {}", profileId, ex.getMessage());
            }
        }
        return result;
    }

    /**
     * [Hàm hỗ trợ]: Đếm tổng số mục quy trình đang chạy và hạng mục KHDT chờ khởi tạo để hiển thị badge trên tab Quy trình của bàn khám.
     */
    private int resolveWorkflowNavCount(Long visitId) {
        if (clinicalWorkflowService == null || visitId == null) {
            return 0;
        }
        try {
            var overview = clinicalWorkflowService.getVisitOverview(visitId);
            if (overview == null) {
                return 0;
            }
            var execs = overview.getExecutions() != null ? overview.getExecutions() : List.<com.cvdcms.DTO.WorkflowExecutionDTO>of();
            java.util.Set<Long> activePlanItemIds = new java.util.HashSet<>();
            for (var ex : execs) {
                if (ex != null && ex.getPlanItemId() != null) {
                    activePlanItemIds.add(ex.getPlanItemId());
                }
            }
            int pendingCount = 0;
            if (overview.getAvailableServices() != null) {
                for (var opt : overview.getAvailableServices()) {
                    if (opt == null) continue;
                    boolean isPlanItem = opt.getPlanItemId() != null || opt.getPlanStageId() != null;
                    if (!isPlanItem) continue;
                    if (opt.getPlanItemId() != null && activePlanItemIds.contains(opt.getPlanItemId())) continue;
                    pendingCount++;
                }
            }
            return execs.size() + pendingCount;
        } catch (Exception ex) {
            return 0;
        }
    }

    /**
     * [Hàm hỗ trợ]: Kiểm tra năng lực bác sĩ và thiết bị phòng khám trên các dịch vụ hoạt động/KHDT để xây dựng bản đồ cảnh báo `serviceId -> lý do` hiển thị trên bàn khám.
     */
    private Map<String, String> buildDoctorCapabilityIssues(
            Visit visit,
            boolean readOnly,
            StaffProfile defaultActingDoctor,
            List<ServiceDTO> activeServices,
            List<TreatmentPlanResponseDTO> treatmentPlans) {
        if (readOnly || capabilityService == null || visit == null) {
            return Collections.emptyMap();
        }
        Long doctorId = defaultActingDoctor != null
                ? defaultActingDoctor.getStaffId()
                : (visit.getPrimaryDoctor() != null ? visit.getPrimaryDoctor().getStaffId() : null);
        if (doctorId == null) {
            return Collections.emptyMap();
        }
        Long branchId = visit.getBranch() != null ? visit.getBranch().getBranchId() : null;
        Long roomId = visit.getRoomId();
        java.util.Set<Long> serviceIds = new java.util.LinkedHashSet<>();
        if (activeServices != null) {
            for (ServiceDTO s : activeServices) {
                if (s != null && s.getServiceId() != null) {
                    serviceIds.add(s.getServiceId());
                }
            }
        }
        if (treatmentPlans != null) {
            for (TreatmentPlanResponseDTO p : treatmentPlans) {
                if (p == null || p.getStages() == null) continue;
                for (var st : p.getStages()) {
                    if (st == null || st.getItems() == null) continue;
                    for (var it : st.getItems()) {
                        if (it != null && it.getServiceId() != null) {
                            serviceIds.add(it.getServiceId());
                        }
                    }
                }
            }
        }
        Map<String, String> issues = new java.util.LinkedHashMap<>();
        for (Long svcId : serviceIds) {
            if (capabilityService.isParaclinicalOrLabService(svcId)) {
                continue;
            }
            var check = capabilityService.checkDoctorAndRoomCapability(branchId, doctorId, roomId, svcId);
            if (!check.allowed() && check.message() != null) {
                issues.put(String.valueOf(svcId), check.message());
            }
        }
        return issues;
    }

    /**
     * [Chức năng]: Xử lý ngoại lệ `IllegalArgumentException` khi ca khám không tồn tại trong `DiagnosisController`.
     * [Mục đích]: Ghi log cảnh báo, đính kèm thông báo lỗi flash và chuyển hướng bác sĩ về trang `/doctor/daily-visits`.
     */
    private void populateCareTabAttributes(Model model, Long profileId) {
        if (profileId == null) {
            model.addAttribute("careTasks", Collections.emptyList());
            model.addAttribute("careInteractions", Collections.emptyList());
            return;
        }
        List<CrmTask> rawTasks = crmTaskRepository.findByPatientProfileIdAndTypesWithDetails(
                profileId, CrmTaskRepository.CUSTOMER_CARE_TYPES);
        if (rawTasks == null || rawTasks.isEmpty()) {
            model.addAttribute("careTasks", Collections.emptyList());
            model.addAttribute("careInteractions", Collections.emptyList());
            return;
        }
        List<DoctorCareTaskView> careTasks = new ArrayList<>();
        List<DoctorCareInteractionView> careInteractions = new ArrayList<>();
        for (CrmTask t : rawTasks) {
            DoctorCareTaskView tv = new DoctorCareTaskView(
                    t.getTaskCode(),
                    t.getCareStatus(),
                    t.getCareTaskType(),
                    t.getDueDate(),
                    t.getAssignedStaff(),
                    t.getNotes(),
                    t.getDoctorResponse()
            );
            careTasks.add(tv);
            if (t.getInteractionsLog() != null) {
                for (com.cvdcms.entity.vo.CrmInteractionVO ci : t.getInteractionsLog()) {
                    InteractionChannel ch = null;
                    if (ci.getChannel() != null) {
                        try { ch = InteractionChannel.valueOf(ci.getChannel()); } catch (IllegalArgumentException ignored) {}
                    }
                    ContactResult res = null;
                    if (ci.getContactResult() != null) {
                        try { res = ContactResult.valueOf(ci.getContactResult()); } catch (IllegalArgumentException ignored) {}
                    }
                    DoctorCareStaffView staffView = ci.getStaffName() != null && !ci.getStaffName().isBlank()
                            ? new DoctorCareStaffView(ci.getStaffName())
                            : (t.getAssignedStaff() != null ? new DoctorCareStaffView(t.getAssignedStaff().getFullName()) : null);
                    careInteractions.add(new DoctorCareInteractionView(
                            ci.getCreatedAt(),
                            ch,
                            staffView,
                            tv,
                            ci.getNotes(),
                            ci.getNextRetryAt(),
                            res
                    ));
                }
            }
        }
        careInteractions.sort(java.util.Comparator.comparing(
                DoctorCareInteractionView::getCreatedAt,
                java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())));
        model.addAttribute("careTasks", careTasks);
        model.addAttribute("careInteractions", careInteractions);
    }

    @lombok.Getter
    @lombok.AllArgsConstructor
    public static class DoctorCareStaffView {
        private final String fullName;
    }

    @lombok.Getter
    @lombok.AllArgsConstructor
    public static class DoctorCareTaskView {
        private final String taskCode;
        private final CustomerCareTaskStatus status;
        private final CustomerCareTaskType taskType;
        private final LocalDate dueDate;
        private final StaffProfile assignedStaff;
        private final String notes;
        private final String doctorResponse;
    }

    @lombok.Getter
    @lombok.AllArgsConstructor
    public static class DoctorCareInteractionView {
        private final LocalDateTime createdAt;
        private final InteractionChannel channel;
        private final DoctorCareStaffView staff;
        private final DoctorCareTaskView task;
        private final String notes;
        private final LocalDateTime nextRetryAt;
        private final ContactResult contactResult;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public String handleVisitNotFound(IllegalArgumentException ex, RedirectAttributes redirectAttributes) {
        log.warn("Lỗi ca khám không tồn tại trong DiagnosisController: {}", ex.getMessage());
        redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        return "redirect:/doctor/daily-visits";
    }
}
