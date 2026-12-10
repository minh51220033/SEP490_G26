package com.cvdcms.service;

import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.AppointmentResourceStatus;
import com.cvdcms.entity.enums.AppointmentStatus;
import com.cvdcms.entity.enums.AssignmentStatus;
import com.cvdcms.entity.enums.LeaveStatus;
import com.cvdcms.entity.enums.LeaveType;
import com.cvdcms.entity.enums.NotificationType;
import com.cvdcms.entity.enums.ShiftCode;
import com.cvdcms.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class LeaveRequestService {

    private final LeaveRequestRepository leaveRequestRepository;
    private final StaffShiftRepository staffShiftRepository;
    private final AppointmentRepository appointmentRepository;
    private final StaffProfileRepository staffRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final SystemNotificationRepository notificationRepository;

    @Autowired(required = false)
    private SystemAuditLogRepository systemAuditLogRepository;

    @Autowired(required = false)
    private ApplicationEventPublisher eventPublisher;

    @Autowired(required = false)
    private WorkShiftService workShiftService;

    public LeaveRequestService(LeaveRequestRepository leaveRequestRepository,
                               StaffShiftRepository staffShiftRepository,
                               AppointmentRepository appointmentRepository,
                               StaffProfileRepository staffRepository,
                               BranchRepository branchRepository,
                               UserRepository userRepository,
                               SystemNotificationRepository notificationRepository) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.staffShiftRepository = staffShiftRepository;
        this.appointmentRepository = appointmentRepository;
        this.staffRepository = staffRepository;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
        this.notificationRepository = notificationRepository;
    }

    // =========================================================================
    // 1. DOCTOR: GỬI YÊU CẦU NGHỈ / KHÓA LỊCH (SCR-42.1)
    // =========================================================================

    @Transactional
    public LeaveRequest submitDoctorLeave(Long userId, Long branchId, LocalDate startDate, LocalDate endDate,
                                          Long shiftId, LeaveType leaveType, boolean isEmergency, String reason) {
        if (userId == null) {
            throw new IllegalArgumentException("Người dùng chưa đăng nhập.");
        }
        StaffProfile staff = staffRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new IllegalArgumentException("Tài khoản chưa được liên kết với hồ sơ bác sĩ/nhân viên."));

        if (branchId == null) {
            throw new IllegalArgumentException("Vui lòng chọn cơ sở/chi nhánh áp dụng.");
        }
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new IllegalArgumentException("Cơ sở không tồn tại trong hệ thống."));

        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Vui lòng chọn ngày bắt đầu và kết thúc.");
        }
        LocalDate today = LocalDate.now();
        if (startDate.isBefore(today)) {
            throw new IllegalArgumentException("Ngày bắt đầu nghỉ không được ở trong quá khứ.");
        }
        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("Ngày kết thúc không được trước ngày bắt đầu.");
        }

        ShiftCode shiftCode = null;
        if (shiftId != null && shiftId > 0) {
            WorkShiftService.WorkShiftView matchedShift = null;
            if (workShiftService != null) {
                for (WorkShiftService.WorkShiftView ws : workShiftService.getShiftsByBranch(branchId)) {
                    if (Objects.equals(ws.getShiftId(), shiftId)) {
                        matchedShift = ws;
                        break;
                    }
                }
            }
            shiftCode = matchedShift != null
                    ? ShiftCode.fromCodeOrName(matchedShift.getShiftCode(), matchedShift.getShiftName(),
                            matchedShift.getStartTime(), matchedShift.getEndTime())
                    : ShiftCode.fromLegacyShiftId(shiftId);
            LocalTime shiftEndTime = matchedShift != null && matchedShift.getEndTime() != null
                    ? matchedShift.getEndTime()
                    : shiftCode.getDefaultEndTime();
            if (!startDate.isEqual(endDate)) {
                throw new IllegalArgumentException("Nếu xin nghỉ theo ca làm việc cụ thể, ngày bắt đầu và kết thúc phải cùng một ngày.");
            }
            if (startDate.isEqual(today) && shiftEndTime != null && shiftEndTime.isBefore(LocalTime.now())) {
                throw new IllegalArgumentException("Ca làm việc này trong ngày hôm nay đã kết thúc (" + shiftEndTime + "). Không thể nộp đơn xin nghỉ cho ca đã qua.");
            }
        }

        if (leaveType == null) {
            leaveType = LeaveType.ANNUAL;
        }
        if (reason == null || reason.trim().length() < 5) {
            throw new IllegalArgumentException("Vui lòng nhập lý do xin nghỉ rõ ràng (tối thiểu 5 ký tự).");
        }

        long daysNotice = ChronoUnit.DAYS.between(today, startDate);
        if (daysNotice < 3) {
            if (!isEmergency) {
                throw new IllegalArgumentException("Theo quy định R8, đơn nghỉ phép phải gửi trước ít nhất 3 ngày (bạn đang gửi trước "
                        + daysNotice + " ngày). Nếu là trường hợp khẩn cấp/đột xuất, vui lòng đánh dấu chọn 'Nghỉ đột xuất' và giải trình rõ lý do.");
            }
            if (reason.trim().length() < 10) {
                throw new IllegalArgumentException("Trường hợp nghỉ đột xuất yêu cầu ghi rõ lý do chi tiết (tối thiểu 10 ký tự).");
            }
        }

        boolean isOverlapping = hasOverlappingLeave(
                staff.getStaffId(), startDate, endDate, shiftCode,
                List.of(LeaveStatus.PENDING, LeaveStatus.APPROVED), null
        );
        if (isOverlapping) {
            throw new IllegalArgumentException("Bạn đã có đơn nghỉ phép trùng lặp trong khoảng thời gian/ca làm việc này đang chờ duyệt hoặc đã được phê duyệt.");
        }

        LeaveRequest leave = new LeaveRequest();
        leave.setStaff(staff);
        leave.setBranch(branch);
        leave.setShiftCode(shiftCode);
        leave.setStartDate(startDate);
        leave.setEndDate(endDate);
        leave.setLeaveType(leaveType);
        leave.setIsEmergency(isEmergency);
        leave.setReason(reason.trim());
        leave.setStatus(LeaveStatus.PENDING);

        LeaveRequest saved = leaveRequestRepository.save(leave);

        List<User> admins = userRepository.findActiveAdminUsers();
        if (admins != null && !admins.isEmpty()) {
            String rawTitle = (isEmergency ? "[Khẩn cấp] " : "") + "Đơn xin nghỉ phép mới: " + staff.getFullName();
            String safeTitle = rawTitle.length() > 195 ? rawTitle.substring(0, 195) : rawTitle;
            String branchSuffix = branch.getBranchName() != null ? " (" + branch.getBranchName() + ")" : "";
            String msg = staff.getFullName() + " gửi đơn xin nghỉ từ " + startDate + " đến " + endDate
                    + branchSuffix + ". Lý do: " + reason.trim();
            for (User admin : admins) {
                if (admin == null || admin.getUserId() == null || admin.getUserId().equals(userId)) {
                    continue;
                }
                SystemNotification adminNotif = new SystemNotification();
                adminNotif.setUser(admin);
                adminNotif.setTitle(safeTitle);
                adminNotif.setMessage(msg);
                adminNotif.setNotificationType(NotificationType.LEAVE_APPROVAL);
                adminNotif.setIsRead(false);
                adminNotif.setBranchId(branch.getBranchId());
                adminNotif.setPriorityLevel(isEmergency ? "HIGH" : "NORMAL");
                adminNotif.setActionUrl("/admin/leave-requests");
                notificationRepository.save(adminNotif);
            }
        }

        return saved;
    }

    // =========================================================================
    // 2. DOCTOR: DANH SÁCH & TRẠNG THÁI YÊU CẦU NGHỈ (SCR-42.2)
    // =========================================================================

    @Transactional(readOnly = true)
    public List<LeaveRequest> getDoctorLeaveRequests(Long userId) {
        StaffProfile staff = staffRepository.findByUser_UserId(userId).orElse(null);
        if (staff == null) return Collections.emptyList();
        return leaveRequestRepository.findByStaffStaffIdOrderBySubmittedAtDesc(staff.getStaffId());
    }

    @Transactional(readOnly = true)
    public Map<String, Long> getDoctorSummaryCounts(Long userId) {
        StaffProfile staff = staffRepository.findByUser_UserId(userId).orElse(null);
        Map<String, Long> summary = new HashMap<>();
        if (staff == null) {
            summary.put("total", 0L);
            summary.put("pending", 0L);
            summary.put("approved", 0L);
            summary.put("rejected", 0L);
            return summary;
        }
        List<LeaveRequest> list = leaveRequestRepository.findByStaffStaffIdOrderBySubmittedAtDesc(staff.getStaffId());
        summary.put("total", (long) list.size());
        summary.put("pending", list.stream().filter(l -> l.getStatus() == LeaveStatus.PENDING).count());
        summary.put("approved", list.stream().filter(l -> l.getStatus() == LeaveStatus.APPROVED).count());
        summary.put("rejected", list.stream().filter(l -> l.getStatus() == LeaveStatus.REJECTED).count());
        return summary;
    }

    @Transactional
    public void cancelLeaveRequest(Long leaveId, Long userId) {
        LeaveRequest leave = leaveRequestRepository.findById(leaveId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn xin nghỉ."));
        StaffProfile staff = staffRepository.findByUser_UserId(userId).orElse(null);
        if (staff == null || !leave.getStaff().getStaffId().equals(staff.getStaffId())) {
            throw new IllegalArgumentException("Bạn không có quyền thao tác trên đơn nghỉ này.");
        }
        if (leave.getStatus() != LeaveStatus.PENDING) {
            throw new IllegalArgumentException("Chỉ có thể hủy đơn nghỉ phép khi đang ở trạng thái 'Chờ duyệt'.");
        }
        leave.setStatus(LeaveStatus.CANCELLED);
        leaveRequestRepository.save(leave);
    }

    // =========================================================================
    // 3. ADMIN: DANH SÁCH DUYỆT ĐƠN (SCR-42.3)
    // =========================================================================

    @Transactional(readOnly = true)
    public List<LeaveRequest> filterAdminLeaveRequests(Long branchId, LeaveStatus status, Long staffId,
                                                       LocalDate startDate, LocalDate endDate, String keyword) {
        String kw = (keyword != null && !keyword.isBlank()) ? keyword.trim() : null;
        return leaveRequestRepository.filterAdmin(branchId, status, staffId, startDate, endDate, kw);
    }

    @Transactional(readOnly = true)
    public Map<String, Long> getAdminSummaryCounts() {
        Map<String, Long> summary = new HashMap<>();
        summary.put("total", leaveRequestRepository.count());
        summary.put("pending", leaveRequestRepository.countByStatus(LeaveStatus.PENDING));
        summary.put("approved", leaveRequestRepository.countByStatus(LeaveStatus.APPROVED));
        summary.put("rejected", leaveRequestRepository.countByStatus(LeaveStatus.REJECTED));
        return summary;
    }

    @Transactional(readOnly = true)
    public LeaveRequest getLeaveRequestDetail(Long leaveId) {
        return leaveRequestRepository.findByIdWithDetails(leaveId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thông tin đơn nghỉ (#" + leaveId + ")."));
    }

    // =========================================================================
    // 4. ADMIN: PHÊ DUYỆT / TỪ CHỐI & TỰ ĐỘNG KHÓA LỊCH TRÊN staff_shifts (SCR-42.4)
    // =========================================================================

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public int approveLeaveRequest(Long leaveId, Long reviewerUserId, String reviewNote) {
        LeaveRequest leave = leaveRequestRepository.findByIdWithDetails(leaveId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn xin nghỉ."));

        if (leave.getStatus() != LeaveStatus.PENDING) {
            throw new IllegalArgumentException("Đơn nghỉ này đã được xử lý từ trước (Trạng thái: " + leave.getStatus() + ").");
        }
        if (leave.getStaff() != null && leave.getStaff().getUser() != null
                && leave.getStaff().getUser().getUserId().equals(reviewerUserId)) {
            throw new IllegalArgumentException("Bạn không thể tự phê duyệt đơn xin nghỉ của chính mình.");
        }

        User reviewer = userRepository.findById(reviewerUserId)
                .orElseThrow(() -> new IllegalArgumentException("Người duyệt không hợp lệ."));

        Long staffId = leave.getStaff() != null ? leave.getStaff().getStaffId() : null;
        List<StaffShift> lockedShifts = Collections.emptyList();
        if (staffId != null) {
            staffRepository.lockById(staffId);
            if (leave.getStartDate() != null && leave.getEndDate() != null
                    && !leave.getEndDate().isBefore(leave.getStartDate())) {
                lockedShifts = staffShiftRepository.lockByStaffAndDateRangeAndStatusOrderByIdAsc(
                        staffId, leave.getStartDate(), leave.getEndDate(), "ACTIVE");
            }
        }

        if (staffId != null
                && hasOverlappingLeave(staffId, leave.getStartDate(), leave.getEndDate(),
                leave.getShiftCode(), List.of(LeaveStatus.APPROVED), leave.getLeaveId())) {
            throw new IllegalStateException("Bác sĩ đã có đơn nghỉ phép được phê duyệt trùng khoảng thời gian/ca làm việc này.");
        }

        leave.setStatus(LeaveStatus.APPROVED);
        leave.setReviewedBy(reviewer);
        leave.setReviewedAt(LocalDateTime.now());
        leave.setReviewNote(reviewNote != null ? reviewNote.trim() : "Đã duyệt");
        leaveRequestRepository.save(leave);

        if (systemAuditLogRepository != null) {
            try {
                com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                Map<String, Object> oldVal = Map.of("status", "PENDING", "doctorName", leave.getStaff() != null ? leave.getStaff().getFullName() : "");
                Map<String, Object> newVal = Map.of("status", "APPROVED", "doctorName", leave.getStaff() != null ? leave.getStaff().getFullName() : "", "reviewNote", leave.getReviewNote() != null ? leave.getReviewNote() : "");
                SystemAuditLog audit = new SystemAuditLog();
                audit.setUser(reviewer);
                audit.setBranch(leave.getBranch());
                audit.setAction("APPROVE_LEAVE_REQUEST");
                audit.setEntityTable("leave_requests");
                audit.setEntityId(leave.getLeaveId());
                audit.setOldValuesJson(mapper.writeValueAsString(oldVal));
                audit.setNewValuesJson(mapper.writeValueAsString(newVal));
                audit.setIpAddress("127.0.0.1");
                systemAuditLogRepository.save(audit);
            } catch (Exception ignored) {
            }
        }

        // 1. TỰ ĐỘNG KHÓA CA TRỰC TRÊN staff_shifts
        Long leaveBranchId = leave.getBranch() != null ? leave.getBranch().getBranchId() : null;
        ShiftCode leaveShiftCode = leave.getShiftCode();

        List<StaffShift> shiftsToLock = new ArrayList<>();
        for (StaffShift ss : lockedShifts) {
            boolean branchMatches = leaveBranchId == null
                    || (ss.getBranch() != null && leaveBranchId.equals(ss.getBranch().getBranchId()));
            boolean shiftMatches = leaveShiftCode == null || leaveShiftCode == ss.getShiftCode();
            if (branchMatches && shiftMatches && "ACTIVE".equalsIgnoreCase(ss.getStatus())) {
                ss.setStatus("ON_LEAVE");
                ss.setAttendanceStatus("ON_LEAVE");
                String note = "Nghỉ phép #LR-" + leave.getLeaveId();
                if (reviewNote != null && !reviewNote.isBlank()) {
                    note += ": " + reviewNote.trim();
                }
                ss.setNotes(note.length() > 255 ? note.substring(0, 255) : note);
                shiftsToLock.add(ss);
            }
        }
        if (!shiftsToLock.isEmpty()) {
            staffShiftRepository.saveAll(shiftsToLock);
        }

        // 2. Đánh dấu lịch hẹn bị ảnh hưởng -> NEEDS_REASSIGNMENT
        List<Appointment> affectedAppointments = Collections.emptyList();
        if (staffId != null) {
            List<Appointment> potential = appointmentRepository.findAffectedAppointments(
                    staffId, leave.getStartDate(), leave.getEndDate(),
                    List.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED));
            if (potential != null && !potential.isEmpty()) {
                List<Appointment> sortedPotential = potential.stream()
                        .sorted(Comparator.comparing(Appointment::getAppointmentId, Comparator.nullsLast(Comparator.naturalOrder())))
                        .toList();
                affectedAppointments = new ArrayList<>();
                for (Appointment candidate : sortedPotential) {
                    Appointment lockedApp = candidate.getAppointmentId() != null
                            ? appointmentRepository.lockById(candidate.getAppointmentId()).orElse(candidate)
                            : candidate;
                    if ((lockedApp.getStatus() == AppointmentStatus.PENDING || lockedApp.getStatus() == AppointmentStatus.CONFIRMED)
                            && isAppointmentAffectedByLeave(lockedApp, leave)) {
                        affectedAppointments.add(lockedApp);
                    }
                }
            }
        }

        String doctorName = leave.getStaff() != null ? leave.getStaff().getFullName() : "Bác sĩ";
        List<SystemNotification> extraNotifications = new ArrayList<>();

        if (!affectedAppointments.isEmpty()) {
            for (Appointment app : affectedAppointments) {
                app.setResourceStatus(AppointmentResourceStatus.NEEDS_REASSIGNMENT);
                app.setResourceConflictNote("Bác sĩ " + doctorName + " nghỉ phép (#LR-" + leave.getLeaveId() + "); chờ điều phối thay thế.");
                appointmentRepository.save(app);
                if (systemAuditLogRepository != null && app.getAppointmentId() != null) {
                    String baseSnap = app.getAppointmentDate() + "|" + app.getPreferredSession()
                            + "|doctor=" + (app.getDoctor() != null ? app.getDoctor().getStaffId() : null)
                            + "|time=" + app.getExpectedTime() + "|status=" + app.getStatus();
                    systemAuditLogRepository.save(AuditService.buildAppointmentHistory(
                            app, reviewerUserId, "NEEDS_REASSIGNMENT", baseSnap, baseSnap + "|NEEDS_REASSIGNMENT",
                            "Bác sĩ " + doctorName + " nghỉ phép theo đơn #LR-" + leave.getLeaveId()
                                    + " — cần đổi bác sĩ hoặc đề xuất dời lịch."));
                }

                if (app.getPatientProfile() != null && app.getPatientProfile().getUser() != null) {
                    SystemNotification patientNotif = new SystemNotification();
                    patientNotif.setUser(app.getPatientProfile().getUser());
                    patientNotif.setTitle("Thông báo điều phối lại lịch hẹn #" + app.getAppointmentCode());
                    String timeStr = (app.getExpectedTime() != null ? " lúc " + app.getExpectedTime() : "");
                    patientNotif.setMessage("Lịch hẹn khám mã " + app.getAppointmentCode() + " ngày " + app.getAppointmentDate() + timeStr
                            + " với Bác sĩ " + doctorName + " chưa bị hủy nhưng đang chờ điều phối lại do bác sĩ có lịch nghỉ phép đột xuất. "
                            + "Lễ tân sẽ liên hệ hỗ trợ đổi bác sĩ phù hợp hoặc đề xuất khung giờ khám mới cho quý khách.");
                    patientNotif.setNotificationType(NotificationType.APPOINTMENT);
                    patientNotif.setActionUrl("/portal/appointments");
                    if (leave.getBranch() != null) {
                        patientNotif.setBranchId(leave.getBranch().getBranchId());
                    }
                    extraNotifications.add(patientNotif);
                }
            }

            if (leave.getBranch() != null && leave.getBranch().getBranchId() != null) {
                try {
                    List<User> receptionists = userRepository.findActiveReceptionistsAndAdminsByBranch(leave.getBranch().getBranchId());
                    if (receptionists != null) {
                        for (User rec : receptionists) {
                            if (rec.getUserId().equals(reviewerUserId)) continue;
                            SystemNotification recNotif = new SystemNotification();
                            recNotif.setUser(rec);
                            recNotif.setTitle("Cần điều phối (NEEDS_REASSIGNMENT): " + affectedAppointments.size() + " lịch hẹn trùng lịch nghỉ bác sĩ");
                            recNotif.setMessage("Bác sĩ " + doctorName + " vừa được duyệt nghỉ phép từ ngày "
                                    + leave.getStartDate() + " đến " + leave.getEndDate()
                                    + ". Có " + affectedAppointments.size()
                                    + " lịch hẹn vẫn đang được giữ (không tự động hủy) ở trạng thái cần điều phối. Vui lòng kiểm tra để đổi bác sĩ khác hoặc đề xuất dời lịch với bệnh nhân.");
                            recNotif.setNotificationType(NotificationType.SYSTEM);
                            extraNotifications.add(recNotif);
                        }
                    }
                } catch (Exception ignored) {
                }
            }
        }

        if (leave.getStaff() != null && leave.getStaff().getUser() != null) {
            SystemNotification notif = new SystemNotification();
            notif.setUser(leave.getStaff().getUser());
            notif.setTitle("Đơn nghỉ phép đã được phê duyệt");
            notif.setMessage("Yêu cầu nghỉ phép từ ngày " + leave.getStartDate() + " đến " + leave.getEndDate()
                    + " của bạn đã được phê duyệt bởi " + reviewer.getUsername() + ".");
            notif.setNotificationType(NotificationType.LEAVE_APPROVAL);
            notif.setActionUrl("/doctor/leave-requests");
            if (leave.getBranch() != null) {
                notif.setBranchId(leave.getBranch().getBranchId());
            }
            notificationRepository.save(notif);
        }

        for (SystemNotification extra : extraNotifications) {
            notificationRepository.save(extra);
        }

        if (eventPublisher != null) {
            eventPublisher.publishEvent(new com.cvdcms.event.ClinicQueueDomainEvent(
                    "DOCTOR_SCHEDULE_CHANGED",
                    leave.getBranch() != null ? leave.getBranch().getBranchId() : null,
                    leave.getStaff() != null ? leave.getStaff().getStaffId() : null,
                    null, null, "LEAVE_APPROVED",
                    "Bác sĩ " + doctorName + " nghỉ phép ngày " + leave.getStartDate() + " - " + leave.getEndDate(),
                    LocalDateTime.now()));
        }

        return affectedAppointments.size();
    }

    @Transactional
    public void rejectLeaveRequest(Long leaveId, Long reviewerUserId, String reviewNote) {
        LeaveRequest leave = leaveRequestRepository.findByIdWithDetails(leaveId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn xin nghỉ."));

        if (leave.getStatus() != LeaveStatus.PENDING) {
            throw new IllegalArgumentException("Đơn nghỉ này đã được xử lý từ trước.");
        }
        if (leave.getStaff() != null && leave.getStaff().getUser() != null
                && leave.getStaff().getUser().getUserId().equals(reviewerUserId)) {
            throw new IllegalArgumentException("Bạn không thể tự từ chối đơn xin nghỉ của chính mình.");
        }
        if (reviewNote == null || reviewNote.trim().isBlank()) {
            throw new IllegalArgumentException("Vui lòng nhập lý do từ chối đơn nghỉ phép.");
        }

        User reviewer = userRepository.findById(reviewerUserId)
                .orElseThrow(() -> new IllegalArgumentException("Người duyệt không hợp lệ."));

        leave.setStatus(LeaveStatus.REJECTED);
        leave.setReviewedBy(reviewer);
        leave.setReviewedAt(LocalDateTime.now());
        leave.setReviewNote(reviewNote.trim());
        leaveRequestRepository.save(leave);

        if (leave.getStaff() != null && leave.getStaff().getUser() != null) {
            SystemNotification notif = new SystemNotification();
            notif.setUser(leave.getStaff().getUser());
            notif.setTitle("Đơn nghỉ phép bị từ chối");
            notif.setMessage("Yêu cầu nghỉ phép từ ngày " + leave.getStartDate() + " đến " + leave.getEndDate()
                    + " của bạn đã bị từ chối. Lý do: " + reviewNote.trim());
            notif.setNotificationType(NotificationType.LEAVE_APPROVAL);
            notif.setActionUrl("/doctor/leave-requests");
            if (leave.getBranch() != null) {
                notif.setBranchId(leave.getBranch().getBranchId());
            }
            notificationRepository.save(notif);
        }
    }

    // =========================================================================
    // 5. DANH SÁCH LỊCH HẸN BỆNH NHÂN BỊ ẢNH HƯỞNG (SCR-42.5)
    // =========================================================================

    @Transactional(readOnly = true)
    public List<Appointment> getAffectedAppointments(Long leaveId) {
        LeaveRequest leave = leaveRequestRepository.findByIdWithDetails(leaveId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn xin nghỉ."));

        List<Appointment> allInDateRange = appointmentRepository.findAffectedAppointments(
                leave.getStaff().getStaffId(), leave.getStartDate(), leave.getEndDate(),
                List.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED));

        List<Appointment> affected = new ArrayList<>();
        if (allInDateRange != null) {
            for (Appointment a : allInDateRange) {
                if (isAppointmentAffectedByLeave(a, leave)) {
                    affected.add(a);
                }
            }
        }
        return affected;
    }

    private boolean hasOverlappingLeave(Long staffId, LocalDate startDate, LocalDate endDate,
                                        ShiftCode shiftCode, Collection<LeaveStatus> statuses, Long excludeLeaveId) {
        if (staffId == null || startDate == null || endDate == null || statuses == null || statuses.isEmpty()) {
            return false;
        }
        List<LeaveRequest> existingLeaves = leaveRequestRepository.findByStaffStaffIdOrderBySubmittedAtDesc(staffId);
        if (existingLeaves == null || existingLeaves.isEmpty()) {
            return false;
        }
        for (LeaveRequest other : existingLeaves) {
            if (other == null || (excludeLeaveId != null && excludeLeaveId.equals(other.getLeaveId()))) continue;
            if (other.getStatus() == null || !statuses.contains(other.getStatus())) continue;
            if (other.getStartDate() == null || other.getEndDate() == null) continue;
            if (other.getStartDate().isAfter(endDate) || other.getEndDate().isBefore(startDate)) continue;
            ShiftCode otherCode = other.getShiftCode();
            if (shiftCode == null || otherCode == null) return true;
            if (shiftCode == otherCode) return true;
            LocalTime s1 = shiftCode.getDefaultStartTime();
            LocalTime e1 = shiftCode.getDefaultEndTime();
            LocalTime s2 = otherCode.getDefaultStartTime();
            LocalTime e2 = otherCode.getDefaultEndTime();
            if (s1 != null && e1 != null && s2 != null && e2 != null && s1.isBefore(e2) && s2.isBefore(e1)) {
                return true;
            }
        }
        return false;
    }

    private boolean isAppointmentAffectedByLeave(Appointment app, LeaveRequest leave) {
        if (app == null || leave == null) return false;
        Long leaveBranchId = leave.getBranch() != null ? leave.getBranch().getBranchId() : null;
        if (leaveBranchId != null && app.getBranch() != null && app.getBranch().getBranchId() != null
                && !leaveBranchId.equals(app.getBranch().getBranchId())) {
            return false;
        }
        ShiftCode leaveShiftCode = leave.getShiftCode();
        if (leaveShiftCode == null || leaveShiftCode.getDefaultStartTime() == null || leaveShiftCode.getDefaultEndTime() == null) {
            return true;
        }
        LocalTime shiftStart = leaveShiftCode.getDefaultStartTime();
        LocalTime shiftEnd = leaveShiftCode.getDefaultEndTime();
        if (app.getExpectedTime() != null) {
            LocalTime apptStart = app.getExpectedTime();
            LocalTime apptEnd = app.getExpectedEndTime() != null
                    ? app.getExpectedEndTime()
                    : apptStart.plusMinutes(app.getDurationMinutes() != null ? app.getDurationMinutes() : 30);
            return apptStart.isBefore(shiftEnd) && apptEnd.isAfter(shiftStart);
        }
        com.cvdcms.entity.enums.PreferredSession session = app.getPreferredSession();
        if (session == null || session == com.cvdcms.entity.enums.PreferredSession.ANY) {
            return true;
        }
        LocalTime noon = LocalTime.of(12, 0);
        LocalTime evening = LocalTime.of(17, 30);
        return switch (session) {
            case MORNING -> shiftStart.isBefore(noon);
            case AFTERNOON -> shiftStart.isBefore(evening) && shiftEnd.isAfter(noon);
            case EVENING -> shiftEnd.isAfter(evening);
            case ANY -> true;
        };
    }

    // =========================================================================
    // HELPER METHODS: CHI NHÁNH, CA LÀM VIỆC, BÁC SĨ
    // =========================================================================

    @Transactional(readOnly = true)
    public List<Branch> getDoctorBranches(Long userId) {
        StaffProfile staff = staffRepository.findByUser_UserId(userId).orElse(null);
        if (staff == null) return Collections.emptyList();
        Set<Long> branchIds = staff.getActiveBranchIds();
        List<Branch> branches = branchIds.isEmpty()
                ? Collections.emptyList()
                : branchRepository.findAllById(branchIds);
        if (branches.isEmpty()) {
            return branchRepository.findByIsActiveTrueOrderByBranchNameAsc();
        }
        return branches;
    }

    @Transactional(readOnly = true)
    public List<WorkShiftService.WorkShiftView> getShiftsByBranch(Long branchId) {
        if (branchId == null) return Collections.emptyList();
        if (workShiftService != null) {
            return workShiftService.getShiftsByBranch(branchId).stream()
                    .filter(s -> Boolean.TRUE.equals(s.getIsActive()))
                    .toList();
        }
        Branch branch = branchRepository.findById(branchId).orElse(null);
        return List.of(
                buildShiftView(branch, ShiftCode.MORNING),
                buildShiftView(branch, ShiftCode.AFTERNOON),
                buildShiftView(branch, ShiftCode.EVENING)
        );
    }

    @Transactional(readOnly = true)
    public List<StaffProfile> getAllDoctors() {
        return staffRepository.findAllByOrderByStaffCodeAsc().stream()
                .filter(s -> s.getStaffCode() != null && s.getStaffCode().startsWith("BS"))
                .toList();
    }

    @Transactional(readOnly = true)
    public StaffProfile getStaffByUserId(Long userId) {
        return staffRepository.findByUser_UserId(userId).orElse(null);
    }

    @Transactional(readOnly = true)
    public LeaveRequest getLeaveRequestById(Long leaveId) {
        if (leaveId == null) return null;
        return leaveRequestRepository.findById(leaveId).orElse(null);
    }

    private static WorkShiftService.WorkShiftView buildShiftView(Branch branch, ShiftCode code) {
        WorkShiftService.WorkShiftView ws = new WorkShiftService.WorkShiftView();
        ws.setShiftId(code.getCanonicalId());
        ws.setBranch(branch);
        ws.setShiftCode(code.name());
        ws.setShiftName(code.getDefaultName());
        ws.setStartTime(code.getDefaultStartTime());
        ws.setEndTime(code.getDefaultEndTime());
        ws.setIsActive(true);
        return ws;
    }
}
