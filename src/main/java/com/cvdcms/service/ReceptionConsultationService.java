package com.cvdcms.service;

import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.entity.vo.CrmInteractionVO;
import com.cvdcms.entity.vo.CrmTaskPayloadVO;
import com.cvdcms.repository.*;
import com.cvdcms.security.PatientAccess;
import com.cvdcms.security.ReceptionAccess;
import com.cvdcms.util.PatientSearchPolicy;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.*;

/**
 * Nghiệp vụ quản lý yêu cầu tư vấn Guest booking tại Lễ tân (Đợt 2B) sử dụng bảng hợp nhất crm_tasks.
 */
@Service
public class ReceptionConsultationService {

    public static final ZoneId CLINIC_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final ReceptionAccess receptionAccess;
    private final PatientAccess patientAccess;
    private final UserRepository users;
    private final BranchRepository branches;
    private final ServiceRepository services;
    private final CrmTaskRepository crmTasks;
    private final ReceptionAppointmentPatientRepository patients;
    private final ReceptionAppointmentRepository appointments;
    private final ReceptionAppointmentService receptionAppointmentService;
    private final AppointmentPolicyService appointmentPolicyService;

    @Autowired(required = false)
    private SystemAuditLogService systemAuditLogService;

    @Autowired(required = false)
    private ApplicationEventPublisher eventPublisher;

    @Autowired(required = false)
    private StaffProfileRepository staffProfiles;

    @Autowired
    public ReceptionConsultationService(
            ReceptionAccess receptionAccess,
            PatientAccess patientAccess,
            UserRepository users,
            BranchRepository branches,
            ServiceRepository services,
            CrmTaskRepository crmTasks,
            ReceptionAppointmentPatientRepository patients,
            ReceptionAppointmentRepository appointments,
            ReceptionAppointmentService receptionAppointmentService,
            AppointmentPolicyService appointmentPolicyService
    ) {
        this.receptionAccess = receptionAccess;
        this.patientAccess = patientAccess;
        this.users = users;
        this.branches = branches;
        this.services = services;
        this.crmTasks = crmTasks;
        this.patients = patients;
        this.appointments = appointments;
        this.receptionAppointmentService = receptionAppointmentService;
        this.appointmentPolicyService = appointmentPolicyService;
    }

    public record ConsultationConvertedEvent(Long requestId, Long appointmentId) {}

    public record ClaimRequest(String note) {}

    public record ContactRequest(ConsultationContactResult contactResult, String notes) {}

    public record HandoverRequest(Long targetUserId, String reason) {}

    public record CloseRequest(String reason) {}

    public record ConvertRequest(
            String requestKey,
            Long branchId,
            Long profileId,
            Boolean createNewPatient,
            String patientName,
            String patientPhone,
            LocalDate patientDob,
            String patientGender,
            String patientAddress,
            String idCardNumber,
            String guardianName,
            String guardianPhone,
            String guardianRelationship,
            Boolean confirmDuplicate,
            LocalDate date,
            PreferredSession session,
            LocalTime expectedTime,
            Boolean flexibleSessionTime,
            Long serviceId,
            Boolean clearService,
            Long doctorId,
            String symptoms,
            Boolean isTentative,
            String note
    ) {}

    public record ConsultationSummary(
            long newCount,
            long unclaimedNewCount,
            long contactedCount,
            long openCount,
            long convertedCount,
            long closedCount,
            LocalDateTime latestUpdatedAt,
            LocalDateTime serverTime
    ) {}

    public record ConsultationItem(
            Long requestId,
            String requestCode,
            String guestName,
            String guestPhone,
            Long branchId,
            String branchName,
            Long serviceId,
            String serviceName,
            Long preferredDoctorId,
            String preferredDoctorName,
            LocalDate preferredDate,
            PreferredSession preferredSession,
            LocalTime preferredTime,
            String notes,
            String status,
            Long handledByUserId,
            String handledByName,
            Long convertedAppointmentId,
            String convertedAppointmentCode,
            LocalDateTime claimedAt,
            LocalDateTime lastContactedAt,
            LocalDateTime convertedAt,
            LocalDateTime closedAt,
            String closeReason,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}

    public record LogItem(
            Long logId,
            ConsultationLogAction action,
            String oldStatus,
            String newStatus,
            ConsultationContactResult contactResult,
            String notes,
            Long actorUserId,
            String actorName,
            Long targetUserId,
            String targetName,
            LocalDateTime createdAt
    ) {}

    public record ConsultationPage(
            List<ConsultationItem> items,
            int page,
            int size,
            long totalElements,
            int totalPages,
            ConsultationSummary summary
    ) {}

    public record ConsultationDetail(
            ConsultationItem item,
            List<LogItem> logs,
            Boolean preferredDoctorEligible,
            boolean canManage,
            boolean canAssignDoctor
    ) {}

    public record CandidateProfile(
            Long profileId,
            String patientCode,
            String fullName,
            String phoneNumber,
            LocalDate dob,
            String gender,
            Long branchId,
            String branchName,
            boolean crossBranch
    ) {}

    public record VerificationResult(
            String status,
            String query,
            String message,
            List<CandidateProfile> candidates
    ) {}

    public record AssigneeOption(
            Long userId,
            String fullName,
            String username
    ) {}

    public record BranchOption(Long id, String name) {}

    public record ServiceOption(Long id, String name, int durationMinutes, boolean bookableOnline) {}

    public record DoctorOption(Long id, String name, String specialty) {}

    public record ReferenceOptions(
            List<BranchOption> branches,
            List<ServiceOption> services,
            boolean canManage,
            boolean canAssignDoctor
    ) {}

    public record ConvertResult(
            boolean replayed,
            String message,
            ConsultationDetail detail,
            ReceptionAppointmentService.AppointmentView appointment
    ) {}

    @Transactional(readOnly = true)
    public ReferenceOptions options(HttpSession session) {
        ReceptionAccess.Scope scope = requireViewScope(session);
        List<Branch> allowedBranches = scope.admin()
                ? branches.findByIsActiveTrueOrderByBranchNameAsc()
                : branches.findAllById(scope.branchIds()).stream()
                .filter(b -> Boolean.TRUE.equals(b.getIsActive()))
                .sorted(Comparator.comparing(Branch::getBranchName))
                .toList();

        List<BranchOption> branchOptions = allowedBranches.stream()
                .map(b -> new BranchOption(b.getBranchId(), b.getBranchName()))
                .toList();

        List<ServiceOption> serviceOptions = services.findByStatusOrderByCategory_DisplayOrderAscServiceNameAsc(ServiceStatus.ACTIVE)
                .stream()
                .filter(s -> s.getCategory() != null
                        && Boolean.TRUE.equals(s.getCategory().getIsActive())
                        && Boolean.TRUE.equals(s.getIsBookableOnline())
                        && s.getServiceType() != com.cvdcms.entity.enums.ServiceType.PRODUCT)
                .map(s -> new ServiceOption(
                        s.getServiceId(),
                        s.getServiceName(),
                        AppointmentSlotService.duration(s),
                        Boolean.TRUE.equals(s.getIsBookableOnline())
                ))
                .toList();

        return new ReferenceOptions(branchOptions, serviceOptions, scope.canManage(), canAssignDoctor(scope));
    }

    @Transactional(readOnly = true)
    public ConsultationPage list(
            HttpSession session,
            Long branchId,
            String status,
            String keyword,
            LocalDate createdFrom,
            LocalDate createdTo,
            int page,
            int size
    ) {
        ReceptionAccess.Scope scope = requireViewScope(session);
        List<Long> scopedBranches = resolveScopedBranchIds(scope, branchId);
        boolean filterByBranches = scopedBranches != null;
        List<Long> branchQueryList = filterByBranches ? scopedBranches : List.of(-1L);

        List<ConsultationRequestStatus> targetStatuses = parseFilterStatuses(status);
        Set<ConsultationRequestStatus> statusSet = new HashSet<>(targetStatuses);
        boolean filterByStatuses = !statusSet.isEmpty();

        String cleanKeyword = keyword != null && !keyword.isBlank() ? keyword.trim().toLowerCase(Locale.ROOT) : null;
        LocalDateTime fromDt = createdFrom != null ? createdFrom.atStartOfDay() : null;
        LocalDateTime toDt = createdTo != null ? createdTo.plusDays(1).atStartOfDay().minusNanos(1) : null;
        if (fromDt != null && toDt != null && toDt.isBefore(fromDt)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Khoảng ngày tạo không hợp lệ.");
        }

        int safePage = Math.max(0, page);
        int safeSize = Math.min(50, Math.max(1, size));

        List<CrmTask> scopedTasks = crmTasks.findByTaskTypeAndBranchesWithDetails(
                CrmTaskType.BOOKING_CONSULTATION, filterByBranches, branchQueryList);
        if (scopedTasks == null) {
            scopedTasks = List.of();
        }

        List<CrmTask> filtered = scopedTasks.stream()
                .filter(t -> !filterByStatuses || statusSet.contains(resolveConsultationStatus(t)))
                .filter(t -> {
                    if (cleanKeyword == null) return true;
                    CrmTaskPayloadVO p = t.getTaskPayload();
                    String gName = p != null && p.getGuestName() != null ? p.getGuestName().toLowerCase(Locale.ROOT) : "";
                    String gPhone = p != null && p.getGuestPhone() != null ? p.getGuestPhone() : "";
                    String code = t.getTaskCode() != null ? t.getTaskCode().toLowerCase(Locale.ROOT) : "";
                    return gName.contains(cleanKeyword)
                            || gPhone.contains(keyword.trim())
                            || code.contains(cleanKeyword);
                })
                .filter(t -> fromDt == null || (t.getCreatedAt() != null && !t.getCreatedAt().isBefore(fromDt)))
                .filter(t -> toDt == null || (t.getCreatedAt() != null && !t.getCreatedAt().isAfter(toDt)))
                .sorted(Comparator
                        .comparingInt((CrmTask t) -> statusOrder(resolveConsultationStatus(t)))
                        .thenComparing(CrmTask::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(CrmTask::getTaskId, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();

        long totalElements = filtered.size();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / safeSize);
        int fromIdx = safePage * safeSize;
        List<ConsultationItem> items = fromIdx >= filtered.size()
                ? List.of()
                : filtered.subList(fromIdx, Math.min(fromIdx + safeSize, filtered.size()))
                        .stream()
                        .map(this::toItem)
                        .toList();

        ConsultationSummary summary = buildSummaryFromList(scopedTasks);
        return new ConsultationPage(items, safePage, safeSize, totalElements, totalPages, summary);
    }

    @Transactional(readOnly = true)
    public ConsultationSummary summary(HttpSession session, Long branchId) {
        ReceptionAccess.Scope scope = requireViewScope(session);
        List<Long> scopedBranches = resolveScopedBranchIds(scope, branchId);
        boolean filterByBranches = scopedBranches != null;
        List<Long> branchQueryList = filterByBranches ? scopedBranches : List.of(-1L);
        List<CrmTask> scopedTasks = crmTasks.findByTaskTypeAndBranchesWithDetails(
                CrmTaskType.BOOKING_CONSULTATION, filterByBranches, branchQueryList);
        return buildSummaryFromList(scopedTasks != null ? scopedTasks : List.of());
    }

    @Transactional(readOnly = true)
    public ConsultationDetail detail(HttpSession session, Long requestId) {
        ReceptionAccess.Scope scope = requireViewScope(session);
        CrmTask r = crmTasks.findByIdAndTaskTypeWithDetails(requestId, CrmTaskType.BOOKING_CONSULTATION)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy yêu cầu tư vấn."));
        if (r.getBranch() == null || !scope.permits(r.getBranch().getBranchId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền truy cập yêu cầu tư vấn của chi nhánh khác.");
        }
        return toDetail(r, scope.canManage(), canAssignDoctor(scope));
    }

    @Transactional(readOnly = true)
    public List<AssigneeOption> assignees(HttpSession session, Long requestId) {
        ReceptionAccess.Scope scope = requireViewScope(session);
        CrmTask r = crmTasks.findByIdAndTaskTypeWithDetails(requestId, CrmTaskType.BOOKING_CONSULTATION)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy yêu cầu tư vấn."));
        Long branchId = r.getBranch().getBranchId();
        if (!scope.permits(branchId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền truy cập chi nhánh này.");
        }
        List<User> candidates = users.findActiveReceptionistsAndAdminsByBranch(branchId);
        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }
        return candidates.stream()
                .filter(u -> isEligibleAssignee(u, branchId))
                .sorted(Comparator.comparing(this::userDisplayName, String.CASE_INSENSITIVE_ORDER))
                .map(u -> new AssigneeOption(u.getUserId(), userDisplayName(u), u.getUsername()))
                .toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ConsultationDetail claim(HttpSession session, Long requestId, ClaimRequest req, HttpServletRequest httpRequest) {
        ReceptionAccess.Scope scope = requireManageScope(session);
        CrmTask r = lockAndAuthorizeConsultation(scope, requestId);
        ConsultationRequestStatus currentStatus = resolveConsultationStatus(r);
        CrmTaskPayloadVO payload = r.getOrCreatePayload();

        if (currentStatus.isTerminal()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Yêu cầu tư vấn đã kết thúc (" + displayStatus(currentStatus) + "), không thể nhận xử lý.");
        }
        if (payload.getHandledByUserId() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Yêu cầu này đã có " + resolveHandlerName(payload) + " nhận phụ trách. Không thể ghi đè người phụ trách.");
        }

        LocalDateTime now = LocalDateTime.now(CLINIC_ZONE);
        String note = req != null ? cleanNote(req.note(), 1000) : null;

        Map<String, Object> oldAudit = snapshotForAudit(r);
        payload.setHandledByUserId(scope.user().getUserId());
        payload.setHandledByUserName(userDisplayName(scope.user()));
        payload.setClaimedAt(now);
        payload.setUpdatedAt(now);
        r.setTaskPayload(payload);

        appendLog(r, ConsultationLogAction.CLAIM, currentStatus, currentStatus, null,
                note != null ? note : "Nhận xử lý yêu cầu tư vấn", scope.user(), null, now);
        crmTasks.saveAndFlush(r);
        writeAuditLog(scope.user(), r.getBranch(), "CONSULTATION_CLAIM", r.getTaskId(), httpRequest,
                oldAudit, snapshotForAudit(r));

        return toDetail(r, scope.canManage(), canAssignDoctor(scope));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ConsultationDetail contact(HttpSession session, Long requestId, ContactRequest req, HttpServletRequest httpRequest) {
        ReceptionAccess.Scope scope = requireManageScope(session);
        if (req == null || req.contactResult() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vui lòng chọn kết quả liên hệ.");
        }
        String notes = cleanNote(req.notes(), 1000);
        if (notes == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vui lòng nhập ghi chú nội dung liên hệ.");
        }

        CrmTask r = lockAndAuthorizeConsultation(scope, requestId);
        ConsultationRequestStatus oldStatus = resolveConsultationStatus(r);
        CrmTaskPayloadVO payload = r.getOrCreatePayload();

        if (oldStatus.isTerminal()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Yêu cầu tư vấn đã kết thúc (" + displayStatus(oldStatus) + "), không thể cập nhật liên hệ.");
        }
        if (payload.getHandledByUserId() != null && !scope.admin()
                && !Objects.equals(payload.getHandledByUserId(), scope.user().getUserId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Yêu cầu đang do " + resolveHandlerName(payload) + " phụ trách. Vui lòng bàn giao trước khi thao tác.");
        }

        LocalDateTime now = LocalDateTime.now(CLINIC_ZONE);
        Map<String, Object> oldAudit = snapshotForAudit(r);
        ConsultationRequestStatus nextStatus = oldStatus == ConsultationRequestStatus.NEW
                ? ConsultationRequestStatus.CONTACTED
                : oldStatus;

        if (payload.getHandledByUserId() == null) {
            payload.setHandledByUserId(scope.user().getUserId());
            payload.setHandledByUserName(userDisplayName(scope.user()));
            payload.setClaimedAt(now);
        }
        r.setStatus(nextStatus.name());
        payload.setLastContactedAt(now);
        payload.setUpdatedAt(now);
        r.setTaskPayload(payload);

        appendLog(r, ConsultationLogAction.CONTACT, oldStatus, nextStatus, req.contactResult(),
                notes, scope.user(), null, now);
        crmTasks.saveAndFlush(r);
        writeAuditLog(scope.user(), r.getBranch(), "CONSULTATION_CONTACT", r.getTaskId(), httpRequest,
                oldAudit, snapshotForAudit(r));

        return toDetail(r, scope.canManage(), canAssignDoctor(scope));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ConsultationDetail handover(HttpSession session, Long requestId, HandoverRequest req, HttpServletRequest httpRequest) {
        ReceptionAccess.Scope scope = requireManageScope(session);
        if (req == null || req.targetUserId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vui lòng chọn nhân sự nhận bàn giao.");
        }
        String reason = cleanNote(req.reason(), 1000);
        if (reason == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vui lòng nhập lý do bàn giao.");
        }

        CrmTask r = lockAndAuthorizeConsultation(scope, requestId);
        ConsultationRequestStatus currentStatus = resolveConsultationStatus(r);
        CrmTaskPayloadVO payload = r.getOrCreatePayload();

        if (currentStatus.isTerminal()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Yêu cầu tư vấn đã kết thúc (" + displayStatus(currentStatus) + "), không thể bàn giao.");
        }
        if (payload.getHandledByUserId() != null && !scope.admin()
                && !Objects.equals(payload.getHandledByUserId(), scope.user().getUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Chỉ người đang phụ trách (" + resolveHandlerName(payload) + ") hoặc Quản trị viên mới được phép bàn giao.");
        }

        User targetUser = users.findById(req.targetUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy nhân sự nhận bàn giao."));
        Long branchId = r.getBranch().getBranchId();
        if (!isEligibleAssignee(targetUser, branchId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Nhân sự nhận bàn giao không hoạt động hoặc không thuộc phạm vi chi nhánh của yêu cầu này.");
        }
        if (payload.getHandledByUserId() != null && Objects.equals(payload.getHandledByUserId(), targetUser.getUserId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Nhân sự này hiện đã là người phụ trách yêu cầu.");
        }

        LocalDateTime now = LocalDateTime.now(CLINIC_ZONE);
        Map<String, Object> oldAudit = snapshotForAudit(r);
        payload.setHandledByUserId(targetUser.getUserId());
        payload.setHandledByUserName(userDisplayName(targetUser));
        if (payload.getClaimedAt() == null) {
            payload.setClaimedAt(now);
        }
        payload.setUpdatedAt(now);
        r.setTaskPayload(payload);

        appendLog(r, ConsultationLogAction.HANDOVER, currentStatus, currentStatus, null,
                reason, scope.user(), targetUser, now);
        crmTasks.saveAndFlush(r);
        writeAuditLog(scope.user(), r.getBranch(), "CONSULTATION_HANDOVER", r.getTaskId(), httpRequest,
                oldAudit, snapshotForAudit(r));

        return toDetail(r, scope.canManage(), canAssignDoctor(scope));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ConsultationDetail close(HttpSession session, Long requestId, CloseRequest req, HttpServletRequest httpRequest) {
        ReceptionAccess.Scope scope = requireManageScope(session);
        String reason = req != null ? cleanNote(req.reason(), 500) : null;
        if (reason == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vui lòng nhập lý do đóng yêu cầu tư vấn.");
        }

        CrmTask r = lockAndAuthorizeConsultation(scope, requestId);
        ConsultationRequestStatus oldStatus = resolveConsultationStatus(r);
        CrmTaskPayloadVO payload = r.getOrCreatePayload();

        if (oldStatus == ConsultationRequestStatus.CONVERTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Yêu cầu đã chuyển thành lịch hẹn, không thể đóng.");
        }
        if (oldStatus.isClosedEquivalent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Yêu cầu tư vấn này đã được đóng trước đó.");
        }
        if (payload.getHandledByUserId() != null && !scope.admin()
                && !Objects.equals(payload.getHandledByUserId(), scope.user().getUserId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Yêu cầu đang do " + resolveHandlerName(payload) + " phụ trách. Vui lòng bàn giao trước khi đóng.");
        }

        LocalDateTime now = LocalDateTime.now(CLINIC_ZONE);
        Map<String, Object> oldAudit = snapshotForAudit(r);

        if (payload.getHandledByUserId() == null) {
            payload.setHandledByUserId(scope.user().getUserId());
            payload.setHandledByUserName(userDisplayName(scope.user()));
            payload.setClaimedAt(now);
        }
        r.setStatus(ConsultationRequestStatus.CLOSED.name());
        r.setCompletedAt(now);
        payload.setCloseReason(reason);
        payload.setClosedAt(now);
        payload.setUpdatedAt(now);
        r.setTaskPayload(payload);

        appendLog(r, ConsultationLogAction.CLOSE, oldStatus, ConsultationRequestStatus.CLOSED, null,
                reason, scope.user(), null, now);
        crmTasks.saveAndFlush(r);
        writeAuditLog(scope.user(), r.getBranch(), "CONSULTATION_CLOSE", r.getTaskId(), httpRequest,
                oldAudit, snapshotForAudit(r));

        return toDetail(r, scope.canManage(), canAssignDoctor(scope));
    }

    @Transactional(readOnly = true)
    public VerificationResult verifyPatientCandidates(HttpSession session, Long requestId, String queryOverride) {
        ReceptionAccess.Scope scope = requireViewScope(session);
        CrmTask r = crmTasks.findByIdAndTaskTypeWithDetails(requestId, CrmTaskType.BOOKING_CONSULTATION)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy yêu cầu tư vấn."));
        Long consultationBranchId = r.getBranch().getBranchId();
        if (!scope.permits(consultationBranchId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền truy cập yêu cầu tư vấn của chi nhánh khác.");
        }

        String guestPhone = r.getTaskPayload() != null ? r.getTaskPayload().getGuestPhone() : null;
        String rawQuery = (queryOverride != null && !queryOverride.isBlank()) ? queryOverride.trim() : guestPhone;
        String normalizedPhone = PublicConsultationService.normalizeVietnamPhone(rawQuery);
        PatientSearchPolicy.ExactIdentifierType idType = PatientSearchPolicy.classifyExactIdentifier(
                PublicConsultationService.isValidVietnamPhone(normalizedPhone) ? normalizedPhone : rawQuery
        );

        List<PatientProfile> found;
        if (idType == PatientSearchPolicy.ExactIdentifierType.PHONE) {
            found = patients.findExactActiveByPhones(PublicConsultationService.phoneVariants(normalizedPhone));
        } else if (idType == PatientSearchPolicy.ExactIdentifierType.ID_CARD) {
            found = patients.findExactActiveByIdCard(PatientSearchPolicy.normalize(rawQuery));
        } else if (idType == PatientSearchPolicy.ExactIdentifierType.PATIENT_CODE) {
            found = patients.findExactActiveByPatientCode(PatientSearchPolicy.normalize(rawQuery));
        } else {
            return new VerificationResult(
                    "INVALID_IDENTIFIER",
                    rawQuery,
                    "Vui lòng nhập chính xác Số điện thoại (10-11 số), CCCD (9 hoặc 12 số) hoặc Mã bệnh nhân (BN...) để xác minh.",
                    List.of()
            );
        }

        if (found == null || found.isEmpty()) {
            return new VerificationResult(
                    "NOT_FOUND",
                    rawQuery,
                    "Chưa tìm thấy hồ sơ bệnh nhân khớp định danh. Lễ tân xác minh đầy đủ thông tin trước khi tạo hồ sơ mới.",
                    List.of()
            );
        }

        List<CandidateProfile> candidates = found.stream()
                .map(p -> toCandidateProfile(p, scope))
                .toList();

        try {
            Optional<PatientProfile> single = PatientSearchPolicy.resolveSingleConsistentExactMatch(
                    idType,
                    idType == PatientSearchPolicy.ExactIdentifierType.PHONE ? normalizedPhone : rawQuery,
                    found
            );
            if (single.isPresent()) {
                return new VerificationResult(
                        "SINGLE_MATCH",
                        rawQuery,
                        "Tìm thấy 1 hồ sơ khớp định danh. Lễ tân vui lòng đối chiếu lại họ tên/ngày sinh và xác nhận chọn hồ sơ.",
                        candidates
                );
            }
        } catch (ResponseStatusException conflictEx) {
            return new VerificationResult(
                    "AMBIGUOUS_CONFLICT",
                    rawQuery,
                    PatientSearchPolicy.VERIFICATION_CONFLICT_MESSAGE,
                    candidates
            );
        }

        return new VerificationResult(
                "AMBIGUOUS_CONFLICT",
                rawQuery,
                PatientSearchPolicy.VERIFICATION_CONFLICT_MESSAGE,
                candidates
        );
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ConvertResult convertToAppointment(
            HttpSession session,
            Long requestId,
            ConvertRequest req,
            HttpServletRequest httpRequest
    ) {
        ReceptionAccess.Scope scope = requireManageScope(session);
        if (req == null || !PublicConsultationService.isValidRequestKey(req.requestKey())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Mã yêu cầu chuyển đổi (requestKey) hợp lệ là bắt buộc để chống trùng.");
        }
        String convertKey = req.requestKey().trim();

        if (req.branchId() != null && !scope.permits(req.branchId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Không có quyền thao tác chuyển đổi sang chi nhánh này.");
        }

        CrmTask r = lockAndAuthorizeConsultation(scope, requestId);
        Long consultationBranchId = r.getBranch().getBranchId();
        CrmTaskPayloadVO payload = r.getOrCreatePayload();

        if (req.branchId() != null && !Objects.equals(req.branchId(), consultationBranchId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Không được phép thay đổi chi nhánh của yêu cầu tư vấn.");
        }

        Optional<CrmTask> existingByKey = findByConvertRequestKey(convertKey);
        if (existingByKey.isPresent()) {
            CrmTask matched = existingByKey.get();
            if (!Objects.equals(matched.getTaskId(), r.getTaskId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Mã chuyển đổi đã được sử dụng cho yêu cầu tư vấn khác.");
            }
            if (matched.getAppointment() != null) {
                ReceptionAppointmentService.AppointmentView existingAppt =
                        receptionAppointmentService.detail(session, matched.getAppointment().getAppointmentId()).appointment();
                PatientAccess.Scope pScope = patientAccess.require(session);
                return new ConvertResult(
                        true,
                        "Yêu cầu đã được chuyển đổi thành lịch hẹn #" + existingAppt.code() + " trước đó.",
                        toDetail(matched, scope.canManage(), patientAccess.canAssignDoctor(pScope)),
                        existingAppt
                );
            }
        }

        ConsultationRequestStatus currentStatus = resolveConsultationStatus(r);
        if (currentStatus == ConsultationRequestStatus.CONVERTED || r.getAppointment() != null) {
            String code = r.getAppointment() != null ? r.getAppointment().getAppointmentCode() : "";
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Yêu cầu tư vấn này đã được chuyển đổi thành lịch hẹn"
                            + (code.isBlank() ? "." : " #" + code + "."));
        }
        if (currentStatus.isClosedEquivalent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Yêu cầu tư vấn đã đóng (" + currentStatus.name() + "), không thể chuyển đổi thành lịch hẹn.");
        }
        if (payload.getHandledByUserId() != null && !scope.admin()
                && !Objects.equals(payload.getHandledByUserId(), scope.user().getUserId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Yêu cầu đang do " + resolveHandlerName(payload) + " phụ trách. Vui lòng thực hiện bàn giao trước khi chuyển đổi.");
        }

        boolean creatingNew = Boolean.TRUE.equals(req.createNewPatient());
        if (req.profileId() == null && !creatingNew) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Vui lòng chọn hồ sơ bệnh nhân đã xác minh hoặc thực hiện tạo hồ sơ mới sau khi xác minh.");
        }
        if (req.profileId() != null && creatingNew) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Chỉ được chọn hồ sơ có sẵn hoặc tạo hồ sơ mới, không truyền đồng thời cả hai.");
        }
        if (req.profileId() != null && patients.findBookable(req.profileId()).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Hồ sơ bệnh nhân đã chọn không tồn tại hoặc đang ngừng hoạt động.");
        }

        PatientAccess.Scope pScope = patientAccess.require(session);
        if (req.doctorId() != null && !patientAccess.canAssignDoctor(pScope)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Lễ tân không được tự ý gán bác sĩ thủ công. Hệ thống sẽ tự động phân bổ bác sĩ.");
        }

        Long targetServiceId = req.serviceId() != null
                ? req.serviceId()
                : (Boolean.TRUE.equals(req.clearService()) ? null : payload.getServiceId());
        LocalDate targetDate = req.date() != null ? req.date() : payload.getPreferredDate();
        PreferredSession targetSession = req.session() != null ? req.session() : parsePreferredSession(payload.getPreferredSession());
        LocalTime targetExpectedTime = req.expectedTime() != null
                ? req.expectedTime()
                : (Boolean.TRUE.equals(req.flexibleSessionTime()) ? null : payload.getPreferredTime());

        String normalizedNewPhone = creatingNew
                ? PublicConsultationService.normalizeVietnamPhone(req.patientPhone())
                : null;
        String baseSymptoms = cleanNote(req.symptoms(), 500);
        if (baseSymptoms == null) {
            baseSymptoms = cleanNote(r.getOutcomeNotes(), 500);
        }
        if (baseSymptoms == null) {
            baseSymptoms = "Khám tư vấn theo yêu cầu " + r.getTaskCode();
        }
        String extraNote = cleanNote(req.note(), 250);

        ReceptionAppointmentService.CreateRequest createRequest = new ReceptionAppointmentService.CreateRequest(
                consultationBranchId,
                req.profileId(),
                targetDate,
                targetSession,
                req.doctorId(),
                targetServiceId,
                baseSymptoms,
                targetExpectedTime,
                creatingNew ? cleanNote(req.patientName(), 100) : null,
                normalizedNewPhone,
                creatingNew ? (cleanNote(req.patientAddress(), 255) != null ? cleanNote(req.patientAddress(), 255) : "Chưa cập nhật") : null,
                "GUEST_CONSULTATION",
                Boolean.TRUE.equals(req.isTentative()),
                extraNote,
                creatingNew ? req.patientDob() : null,
                creatingNew ? cleanNote(req.patientGender(), 20) : null,
                creatingNew ? cleanNote(req.guardianName(), 100) : null,
                creatingNew ? PublicConsultationService.normalizeVietnamPhone(req.guardianPhone()) : null,
                creatingNew ? cleanNote(req.guardianRelationship(), 50) : null,
                creatingNew ? cleanNote(req.idCardNumber(), 20) : null,
                creatingNew ? Boolean.TRUE.equals(req.confirmDuplicate()) : Boolean.FALSE
        );

        ReceptionAppointmentService.AppointmentView createdAppointment =
                receptionAppointmentService.create(session, createRequest);

        Appointment savedAppointment = appointments.findById(createdAppointment.id())
                .orElseThrow(() -> new IllegalStateException("Không tải được lịch hẹn vừa tạo."));

        LocalDateTime now = LocalDateTime.now(CLINIC_ZONE);
        Map<String, Object> oldAudit = snapshotForAudit(r);

        if (payload.getHandledByUserId() == null) {
            payload.setHandledByUserId(scope.user().getUserId());
            payload.setHandledByUserName(userDisplayName(scope.user()));
            payload.setClaimedAt(now);
        }
        r.setStatus(ConsultationRequestStatus.CONVERTED.name());
        r.setAppointment(savedAppointment);
        r.setPatientProfile(savedAppointment.getPatientProfile());
        r.setCompletedAt(now);
        payload.setConvertedAt(now);
        payload.setConvertRequestKey(convertKey);
        payload.setUpdatedAt(now);
        r.setTaskPayload(payload);

        String convertLogNote = "Chuyển thành lịch hẹn #" + createdAppointment.code()
                + (extraNote != null ? " — " + extraNote : "");
        appendLog(r, ConsultationLogAction.CONVERT, currentStatus, ConsultationRequestStatus.CONVERTED, null,
                cleanNote(convertLogNote, 1000), scope.user(), null, now);
        crmTasks.saveAndFlush(r);
        writeAuditLog(scope.user(), r.getBranch(), "CONSULTATION_CONVERT", r.getTaskId(), httpRequest,
                oldAudit, snapshotForAudit(r));

        if (eventPublisher != null) {
            eventPublisher.publishEvent(new ConsultationConvertedEvent(r.getTaskId(), savedAppointment.getAppointmentId()));
        }

        return new ConvertResult(
                false,
                "Đã chuyển yêu cầu " + r.getTaskCode() + " thành lịch hẹn #" + createdAppointment.code() + ".",
                toDetail(r, scope.canManage(), patientAccess.canAssignDoctor(pScope)),
                createdAppointment
        );
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    public ReceptionAccess.Scope requireViewScope(HttpSession session) {
        ReceptionAccess.Scope scope = receptionAccess.require(session);
        boolean pureDoctorWithoutReception = !scope.admin()
                && !scope.canManage()
                && hasRole(scope.user(), "BAC_SI")
                && !hasRole(scope.user(), "LE_TAN");
        if (pureDoctorWithoutReception) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Bác sĩ không có quyền tiếp đón không được truy cập quản lý yêu cầu tư vấn.");
        }
        if (scope.admin() || scope.canManage()
                || users.hasActivePermission(scope.user().getUserId(), "APPOINTMENT_VIEW")) {
            return scope;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Tài khoản không có quyền xem danh sách yêu cầu tư vấn.");
    }

    private ReceptionAccess.Scope requireManageScope(HttpSession session) {
        ReceptionAccess.Scope scope = requireViewScope(session);
        if (scope.admin() || scope.canManage()) {
            return scope;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Tài khoản chỉ có quyền xem, không được phép xử lý hoặc chuyển đổi yêu cầu tư vấn.");
    }

    private CrmTask lockAndAuthorizeConsultation(ReceptionAccess.Scope scope, Long requestId) {
        CrmTask r = crmTasks.lockByIdAndTaskType(requestId, CrmTaskType.BOOKING_CONSULTATION)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy yêu cầu tư vấn."));
        if (r.getBranch() == null || !scope.permits(r.getBranch().getBranchId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Bạn không có quyền thao tác trên yêu cầu tư vấn của chi nhánh khác.");
        }
        return r;
    }

    private Optional<CrmTask> findByConvertRequestKey(String convertKey) {
        List<CrmTask> all = crmTasks.findByTaskType(CrmTaskType.BOOKING_CONSULTATION);
        if (all == null) {
            return Optional.empty();
        }
        return all.stream()
                .filter(t -> t.getTaskPayload() != null && Objects.equals(convertKey, t.getTaskPayload().getConvertRequestKey()))
                .findFirst();
    }

    private List<Long> resolveScopedBranchIds(ReceptionAccess.Scope scope, Long requestedBranchId) {
        if (requestedBranchId != null) {
            if (!scope.permits(requestedBranchId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Bạn không có quyền truy cập chi nhánh đã chọn.");
            }
            branches.findById(requestedBranchId)
                    .filter(b -> Boolean.TRUE.equals(b.getIsActive()))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Chi nhánh không tồn tại hoặc đã ngừng hoạt động."));
            return List.of(requestedBranchId);
        }
        if (scope.admin()) {
            return null;
        }
        if (scope.branchIds() == null || scope.branchIds().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Tài khoản chưa được phân công chi nhánh tiếp đón hợp lệ.");
        }
        return scope.branchIds();
    }

    private ConsultationSummary buildSummaryFromList(List<CrmTask> tasks) {
        long newCount = 0;
        long unclaimedNewCount = 0;
        long contactedCount = 0;
        long convertedCount = 0;
        long closedCount = 0;
        LocalDateTime latestUpdatedAt = null;

        for (CrmTask t : tasks) {
            ConsultationRequestStatus st = resolveConsultationStatus(t);
            CrmTaskPayloadVO p = t.getTaskPayload();
            switch (st) {
                case NEW -> {
                    newCount++;
                    if (p == null || p.getHandledByUserId() == null) {
                        unclaimedNewCount++;
                    }
                }
                case CONTACTED -> contactedCount++;
                case CONVERTED -> convertedCount++;
                case CLOSED, CANCELLED -> closedCount++;
            }
            LocalDateTime updated = resolveUpdatedAt(t);
            if (updated != null && (latestUpdatedAt == null || updated.isAfter(latestUpdatedAt))) {
                latestUpdatedAt = updated;
            }
        }
        long openCount = newCount + contactedCount;
        return new ConsultationSummary(
                newCount, unclaimedNewCount, contactedCount, openCount, convertedCount, closedCount,
                latestUpdatedAt, LocalDateTime.now(CLINIC_ZONE)
        );
    }

    private boolean canAssignDoctor(ReceptionAccess.Scope scope) {
        if (scope == null || scope.user() == null) {
            return false;
        }
        return scope.admin() || users.hasActivePermission(scope.user().getUserId(), "CLINICAL_DISPATCH");
    }

    private List<ConsultationRequestStatus> parseFilterStatuses(String rawStatus) {
        if (rawStatus == null || rawStatus.isBlank() || "ALL".equalsIgnoreCase(rawStatus.trim())) {
            return List.of();
        }
        String norm = rawStatus.trim().toUpperCase(Locale.ROOT);
        if ("OPEN".equals(norm)) {
            return List.of(ConsultationRequestStatus.NEW, ConsultationRequestStatus.CONTACTED);
        }
        if ("CLOSED".equals(norm) || "CANCELLED".equals(norm)) {
            return List.of(ConsultationRequestStatus.CLOSED, ConsultationRequestStatus.CANCELLED);
        }
        try {
            return List.of(ConsultationRequestStatus.valueOf(norm));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Trạng thái lọc không hợp lệ: " + rawStatus);
        }
    }

    private boolean isEligibleAssignee(User candidate, Long branchId) {
        if (candidate == null || candidate.getUserId() == null) {
            return false;
        }
        if (!Boolean.TRUE.equals(candidate.getIsActive()) || !"ACTIVE".equalsIgnoreCase(candidate.getStatus())) {
            return false;
        }
        if (candidate.getUserType() == UserType.PATIENT) {
            return false;
        }
        Long uid = candidate.getUserId();
        boolean isAdmin = hasRole(candidate, "ADMIN") || users.hasActiveAdminRole(uid);
        if (isAdmin) {
            return true;
        }
        if (!users.hasActivePermission(uid, "APPOINTMENT_MANAGE")) {
            return false;
        }
        if (candidate.getBranch() != null && Objects.equals(candidate.getBranch().getBranchId(), branchId)
                && !Boolean.FALSE.equals(candidate.getBranch().getIsActive())) {
            return true;
        }
        Set<Long> activeBranches = staffProfiles != null
                ? staffProfiles.findByUser_UserId(uid)
                        .map(sp -> sp.getActiveBranchIds(LocalDate.now(CLINIC_ZONE)))
                        .orElse(Collections.emptySet())
                : Collections.emptySet();
        return activeBranches.contains(branchId);
    }

    private boolean hasRole(User user, String name) {
        if (user.getRoles() == null) {
            return false;
        }
        for (com.cvdcms.security.RbacCatalog.RoleView role : user.getRoles()) {
            if (role != null && Boolean.TRUE.equals(role.getIsActive()) && role.getRoleName() != null) {
                String actual = role.getRoleName().toUpperCase(Locale.ROOT);
                if (actual.equals(name) || actual.equals("ROLE_" + name)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void appendLog(
            CrmTask task,
            ConsultationLogAction action,
            ConsultationRequestStatus oldStatus,
            ConsultationRequestStatus newStatus,
            ConsultationContactResult contactResult,
            String notes,
            User actor,
            User target,
            LocalDateTime now
    ) {
        List<CrmInteractionVO> logList = new ArrayList<>(task.getOrCreateInteractionsLog());
        long nextId = logList.size() + 1L;
        logList.add(CrmInteractionVO.builder()
                .interactionId(nextId)
                .action(action != null ? action.name() : null)
                .oldStatus(oldStatus != null ? oldStatus.name() : null)
                .newStatus(newStatus != null ? newStatus.name() : null)
                .contactResult(contactResult != null ? contactResult.name() : null)
                .notes(cleanNote(notes, 1000))
                .actorUserId(actor != null ? actor.getUserId() : null)
                .actorName(actor != null ? userDisplayName(actor) : null)
                .targetUserId(target != null ? target.getUserId() : null)
                .targetName(target != null ? userDisplayName(target) : null)
                .createdAt(now)
                .build());
        task.setInteractionsLog(logList);
    }

    private void writeAuditLog(
            User actor,
            Branch branch,
            String action,
            Long entityId,
            HttpServletRequest httpRequest,
            Object oldVal,
            Object newVal
    ) {
        if (systemAuditLogService == null) {
            return;
        }
        String ip = httpRequest != null ? httpRequest.getRemoteAddr() : null;
        systemAuditLogService.logAction(actor, branch, action, "crm_tasks", entityId, ip, oldVal, newVal);
    }

    private Map<String, Object> snapshotForAudit(CrmTask r) {
        CrmTaskPayloadVO p = r.getTaskPayload();
        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("requestCode", r.getTaskCode());
        snap.put("status", r.getStatus());
        snap.put("branchId", r.getBranch() != null ? r.getBranch().getBranchId() : null);
        snap.put("handledByUserId", p != null ? p.getHandledByUserId() : null);
        snap.put("convertedAppointmentId", r.getAppointment() != null ? r.getAppointment().getAppointmentId() : null);
        snap.put("closeReason", p != null ? p.getCloseReason() : null);
        return snap;
    }

    private ConsultationDetail toDetail(CrmTask r, boolean canManage, boolean canAssignDoctor) {
        List<CrmInteractionVO> rawLogs = r.getInteractionsLog() != null ? r.getInteractionsLog() : List.of();
        List<LogItem> logs = rawLogs.stream()
                .sorted(Comparator
                        .comparing(CrmInteractionVO::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(CrmInteractionVO::getInteractionId, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(l -> new LogItem(
                        l.getInteractionId(),
                        parseLogAction(l.getAction()),
                        l.getOldStatus(),
                        l.getNewStatus(),
                        parseContactResult(l.getContactResult()),
                        l.getNotes(),
                        l.getActorUserId(),
                        l.getActorName() != null ? l.getActorName() : resolveUserDisplayNameById(l.getActorUserId()),
                        l.getTargetUserId(),
                        l.getTargetName() != null ? l.getTargetName() : resolveUserDisplayNameById(l.getTargetUserId()),
                        l.getCreatedAt()
                ))
                .toList();

        CrmTaskPayloadVO p = r.getTaskPayload();
        Boolean doctorEligible = null;
        if (p != null && p.getPreferredDoctorId() != null && r.getBranch() != null
                && p.getPreferredDate() != null && parsePreferredSession(p.getPreferredSession()) != null) {
            try {
                doctorEligible = appointmentPolicyService.doctorAvailable(
                        r.getBranch(), p.getPreferredDate(), parsePreferredSession(p.getPreferredSession()), p.getPreferredDoctorId());
            } catch (Exception ex) {
                doctorEligible = false;
            }
        }
        return new ConsultationDetail(toItem(r), logs, doctorEligible, canManage, canAssignDoctor);
    }

    private ConsultationItem toItem(CrmTask r) {
        ConsultationRequestStatus st = resolveConsultationStatus(r);
        ConsultationRequestStatus effectiveStatus = st == ConsultationRequestStatus.CANCELLED
                ? ConsultationRequestStatus.CLOSED
                : st;
        CrmTaskPayloadVO p = r.getTaskPayload();

        Long serviceId = p != null ? p.getServiceId() : null;
        String serviceName = p != null ? p.getServiceName() : null;
        if (serviceName == null && serviceId != null) {
            serviceName = services.findById(serviceId).map(com.cvdcms.entity.Service::getServiceName).orElse(null);
        }

        Long preferredDoctorId = p != null ? p.getPreferredDoctorId() : null;
        String preferredDoctorName = p != null ? p.getPreferredDoctorName() : null;
        if (preferredDoctorName == null && preferredDoctorId != null && staffProfiles != null) {
            preferredDoctorName = staffProfiles.findById(preferredDoctorId).map(StaffProfile::getFullName).orElse(null);
        }

        Long handledByUserId = p != null ? p.getHandledByUserId() : null;
        String handledByName = handledByUserId != null ? resolveHandlerName(p) : null;

        return new ConsultationItem(
                r.getTaskId(),
                r.getTaskCode(),
                p != null ? p.getGuestName() : null,
                p != null ? p.getGuestPhone() : null,
                r.getBranch() != null ? r.getBranch().getBranchId() : null,
                r.getBranch() != null ? r.getBranch().getBranchName() : null,
                serviceId,
                serviceName,
                preferredDoctorId,
                preferredDoctorName,
                p != null ? p.getPreferredDate() : null,
                p != null ? parsePreferredSession(p.getPreferredSession()) : null,
                p != null ? p.getPreferredTime() : null,
                r.getOutcomeNotes(),
                effectiveStatus != null ? effectiveStatus.name() : "NEW",
                handledByUserId,
                handledByName,
                r.getAppointment() != null ? r.getAppointment().getAppointmentId() : null,
                r.getAppointment() != null ? r.getAppointment().getAppointmentCode() : null,
                p != null ? p.getClaimedAt() : null,
                p != null ? p.getLastContactedAt() : null,
                p != null ? p.getConvertedAt() : null,
                p != null ? p.getClosedAt() : null,
                p != null ? p.getCloseReason() : null,
                r.getCreatedAt(),
                resolveUpdatedAt(r)
        );
    }

    private CandidateProfile toCandidateProfile(PatientProfile p, ReceptionAccess.Scope scope) {
        Long bId = p.getPreferredBranch() != null ? p.getPreferredBranch().getBranchId() : null;
        String bName = p.getPreferredBranch() != null ? p.getPreferredBranch().getBranchName() : null;
        boolean inScope = scope.admin() || (bId != null && scope.permits(bId))
                || (p.getProfileId() != null && patients.isProfileAccessibleInBranches(p.getProfileId(), scope.branchIds()));
        return new CandidateProfile(
                p.getProfileId(),
                p.getPatientCode(),
                p.getFullName(),
                p.getPhoneNumber(),
                p.getDob(),
                p.getGender(),
                bId,
                bName,
                !inScope
        );
    }

    private String resolveHandlerName(CrmTaskPayloadVO p) {
        if (p == null || p.getHandledByUserId() == null) return "";
        if (p.getHandledByUserName() != null && !p.getHandledByUserName().isBlank()) {
            return p.getHandledByUserName();
        }
        return resolveUserDisplayNameById(p.getHandledByUserId());
    }

    private String resolveUserDisplayNameById(Long userId) {
        if (userId == null) return null;
        return users.findById(userId).map(this::userDisplayName).orElse("User#" + userId);
    }

    private String userDisplayName(User user) {
        if (user == null) {
            return "";
        }
        if (staffProfiles != null && user.getUserId() != null) {
            String staffName = staffProfiles.findByUser_UserId(user.getUserId())
                    .map(StaffProfile::getFullName)
                    .filter(n -> !n.isBlank())
                    .orElse(null);
            if (staffName != null) {
                return staffName.trim();
            }
        }
        return user.getUsername() != null ? user.getUsername() : ("User#" + user.getUserId());
    }

    private static ConsultationRequestStatus resolveConsultationStatus(CrmTask t) {
        if (t == null || t.getStatus() == null || t.getStatus().isBlank()) {
            return ConsultationRequestStatus.NEW;
        }
        try {
            return ConsultationRequestStatus.valueOf(t.getStatus());
        } catch (IllegalArgumentException ex) {
            return ConsultationRequestStatus.NEW;
        }
    }

    private static int statusOrder(ConsultationRequestStatus st) {
        if (st == null) return 3;
        return switch (st) {
            case NEW -> 0;
            case CONTACTED -> 1;
            case CONVERTED -> 2;
            case CLOSED, CANCELLED -> 3;
        };
    }

    private static LocalDateTime resolveUpdatedAt(CrmTask t) {
        if (t == null) return null;
        if (t.getTaskPayload() != null && t.getTaskPayload().getUpdatedAt() != null) {
            return t.getTaskPayload().getUpdatedAt();
        }
        return t.getCreatedAt();
    }

    private static PreferredSession parsePreferredSession(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return PreferredSession.valueOf(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static ConsultationLogAction parseLogAction(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return ConsultationLogAction.valueOf(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static ConsultationContactResult parseContactResult(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return ConsultationContactResult.valueOf(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static String displayStatus(ConsultationRequestStatus status) {
        if (status == null) return "";
        return status.isClosedEquivalent() ? "CLOSED" : status.name();
    }

    private static String cleanNote(String raw, int maxLen) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > maxLen) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nội dung nhập vượt quá " + maxLen + " ký tự.");
        }
        return trimmed;
    }
}
