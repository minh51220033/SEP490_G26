package com.cvdcms.service;

import com.cvdcms.entity.Branch;
import com.cvdcms.entity.CrmTask;
import com.cvdcms.entity.Service;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.enums.ConsultationRequestStatus;
import com.cvdcms.entity.enums.CrmTaskType;
import com.cvdcms.entity.enums.PreferredSession;
import com.cvdcms.entity.vo.CrmTaskPayloadVO;
import com.cvdcms.repository.AppointmentBookingLockRepository;
import com.cvdcms.repository.CrmTaskRepository;
import com.cvdcms.repository.PatientProfileRepository;
import com.cvdcms.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Xử lý an toàn yêu cầu tư vấn đặt lịch của khách chưa đăng nhập (Guest Booking P0).
 */
@org.springframework.stereotype.Service
public class PublicConsultationService {

    public static final String NEUTRAL_GUEST_RESPONSE_MESSAGE =
            "Đã tiếp nhận thông tin đặt lịch của Quý khách. Nếu số điện thoại đã có tài khoản trên hệ thống, "
                    + "vui lòng đăng nhập để chọn đúng hồ sơ và giữ lịch trực tiếp; nếu là khách hàng mới, "
                    + "lễ tân cơ sở sẽ liên hệ xác minh và đặt lịch cho Quý khách.";

    public static final String REQUEST_KEY_CONFLICT_MESSAGE =
            "Mã yêu cầu đã được sử dụng cho thông tin khác.";

    private static final ZoneId CLINIC_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Pattern VIETNAM_PHONE_PATTERN = Pattern.compile("^0\\d{9,10}$");
    private static final Pattern REQUEST_KEY_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{16,64}$");
    private static final List<String> OPEN_STATUS_NAMES =
            List.of(ConsultationRequestStatus.NEW.name(), ConsultationRequestStatus.CONTACTED.name());

    private final UserRepository userRepository;
    private final PatientProfileRepository patientProfileRepository;
    private final CrmTaskRepository crmTaskRepository;
    private final AppointmentBookingLockRepository lockedBranches;
    private final TransactionTemplate writeTx;
    private final TransactionTemplate readTx;

    @Autowired(required = false)
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    public PublicConsultationService(
            UserRepository userRepository,
            PatientProfileRepository patientProfileRepository,
            CrmTaskRepository crmTaskRepository,
            AppointmentBookingLockRepository lockedBranches,
            @Autowired(required = false) PlatformTransactionManager transactionManager) {
        this.userRepository = userRepository;
        this.patientProfileRepository = patientProfileRepository;
        this.crmTaskRepository = crmTaskRepository;
        this.lockedBranches = lockedBranches;
        if (transactionManager != null) {
            this.writeTx = new TransactionTemplate(transactionManager);
            this.writeTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            this.writeTx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);

            this.readTx = new TransactionTemplate(transactionManager);
            this.readTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            this.readTx.setReadOnly(true);
        } else {
            this.writeTx = null;
            this.readTx = null;
        }
    }

    public record ConsultationCommand(
            String requestKey,
            Branch branch,
            StaffProfile preferredDoctor,
            Service service,
            String guestName,
            String guestPhone,
            LocalDate preferredDate,
            PreferredSession preferredSession,
            LocalTime preferredTime,
            String notes
    ) {}

    public record GuestSubmissionOutcome(
            boolean consultationMode,
            String loginUrl,
            String message,
            boolean createdNewConsultation
    ) {}

    public record ConsultationCreatedEvent(Long requestId, Long branchId) {}

    public static String normalizeVietnamPhone(String rawPhone) {
        if (rawPhone == null) {
            return "";
        }
        String digits = rawPhone.trim().replaceAll("[^0-9]", "");
        if (digits.startsWith("84") && (digits.length() == 11 || digits.length() == 12)) {
            digits = "0" + digits.substring(2);
        }
        return digits;
    }

    public static boolean isValidVietnamPhone(String normalizedPhone) {
        return normalizedPhone != null && VIETNAM_PHONE_PATTERN.matcher(normalizedPhone).matches();
    }

    public static boolean isValidRequestKey(String requestKey) {
        return requestKey != null && REQUEST_KEY_PATTERN.matcher(requestKey.trim()).matches();
    }

    public static List<String> phoneVariants(String normalizedPhone) {
        if (!isValidVietnamPhone(normalizedPhone)) {
            return List.of();
        }
        String withoutLeadingZero = normalizedPhone.substring(1);
        return List.of(normalizedPhone, "84" + withoutLeadingZero, "+84" + withoutLeadingZero);
    }

    public GuestSubmissionOutcome submitGuestConsultation(ConsultationCommand command) {
        if (command == null || !isValidRequestKey(command.requestKey())
                || command.branch() == null || command.branch().getBranchId() == null
                || !isValidVietnamPhone(command.guestPhone())
                || command.guestName() == null || command.guestName().isBlank()
                || command.preferredDate() == null || command.preferredSession() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thông tin yêu cầu tư vấn không hợp lệ.");
        }

        String normalizedKey = command.requestKey().trim();
        try {
            if (writeTx != null) {
                return writeTx.execute(status -> persistOrReuseInTransaction(normalizedKey, command));
            }
            return persistOrReuseInTransaction(normalizedKey, command);
        } catch (DataIntegrityViolationException raceEx) {
            return resolveConcurrentKeyReplay(normalizedKey, command);
        }
    }

    private GuestSubmissionOutcome persistOrReuseInTransaction(String requestKey, ConsultationCommand cmd) {
        if (lockedBranches != null) {
            lockedBranches.findByIdForBooking(cmd.branch().getBranchId());
        }

        Optional<CrmTask> byKey = findByRequestKey(requestKey);
        if (byKey.isPresent()) {
            CrmTask existing = byKey.get();
            if (!matchesPayload(existing, cmd)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, REQUEST_KEY_CONFLICT_MESSAGE);
            }
            return neutralOutcome(false);
        }

        if (phoneExistsInSystem(cmd.guestPhone())) {
            return neutralOutcome(false);
        }

        List<CrmTask> openConsultations = crmTaskRepository.findByTaskTypeAndStatusIn(
                CrmTaskType.BOOKING_CONSULTATION, OPEN_STATUS_NAMES);
        boolean hasExistingOpen = openConsultations != null && openConsultations.stream().anyMatch(t -> {
            CrmTaskPayloadVO p = t.getTaskPayload();
            return p != null
                    && Objects.equals(p.getGuestPhone(), cmd.guestPhone())
                    && t.getBranch() != null && Objects.equals(t.getBranch().getBranchId(), cmd.branch().getBranchId())
                    && Objects.equals(p.getPreferredDate(), cmd.preferredDate())
                    && Objects.equals(p.getPreferredSession(), cmd.preferredSession().name());
        });
        if (hasExistingOpen) {
            return neutralOutcome(false);
        }

        LocalDateTime now = LocalDateTime.now(CLINIC_ZONE);
        CrmTask task = new CrmTask();
        task.setTaskCode("TV" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        task.setTaskType(CrmTaskType.BOOKING_CONSULTATION);
        task.setBranch(cmd.branch());
        task.setStatus(ConsultationRequestStatus.NEW.name());
        task.setOutcomeNotes(cmd.notes());
        task.setDueAt(cmd.preferredDate().atTime(cmd.preferredTime() != null ? cmd.preferredTime() : LocalTime.MIDNIGHT));
        task.setTaskPayload(CrmTaskPayloadVO.builder()
                .requestKey(requestKey)
                .guestName(cmd.guestName().trim())
                .guestPhone(cmd.guestPhone())
                .preferredDoctorId(cmd.preferredDoctor() != null ? cmd.preferredDoctor().getStaffId() : null)
                .preferredDoctorName(cmd.preferredDoctor() != null ? cmd.preferredDoctor().getFullName() : null)
                .serviceId(cmd.service() != null ? cmd.service().getServiceId() : null)
                .serviceName(cmd.service() != null ? cmd.service().getServiceName() : null)
                .preferredDate(cmd.preferredDate())
                .preferredSession(cmd.preferredSession().name())
                .preferredTime(cmd.preferredTime())
                .updatedAt(now)
                .build());

        CrmTask saved = crmTaskRepository.saveAndFlush(task);
        if (eventPublisher != null) {
            eventPublisher.publishEvent(new ConsultationCreatedEvent(saved.getTaskId(), cmd.branch().getBranchId()));
        }
        return neutralOutcome(true);
    }

    private Optional<CrmTask> findByRequestKey(String requestKey) {
        List<CrmTask> all = crmTaskRepository.findByTaskType(CrmTaskType.BOOKING_CONSULTATION);
        if (all == null) {
            return Optional.empty();
        }
        return all.stream()
                .filter(t -> t.getTaskPayload() != null && Objects.equals(requestKey, t.getTaskPayload().getRequestKey()))
                .findFirst();
    }

    private GuestSubmissionOutcome resolveConcurrentKeyReplay(String requestKey, ConsultationCommand cmd) {
        Optional<CrmTask> existingOpt = readTx != null
                ? readTx.execute(status -> findByRequestKey(requestKey))
                : findByRequestKey(requestKey);
        if (existingOpt != null && existingOpt.isPresent()) {
            if (!matchesPayload(existingOpt.get(), cmd)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, REQUEST_KEY_CONFLICT_MESSAGE);
            }
            return neutralOutcome(false);
        }
        throw new ResponseStatusException(HttpStatus.CONFLICT, REQUEST_KEY_CONFLICT_MESSAGE);
    }

    private boolean phoneExistsInSystem(String normalizedPhone) {
        List<String> variants = phoneVariants(normalizedPhone);
        if (variants.isEmpty()) {
            return false;
        }
        return userRepository.existsByPhoneNumberIn(variants)
                || patientProfileRepository.existsByPhoneNumberIn(variants);
    }

    private boolean matchesPayload(CrmTask existing, ConsultationCommand cmd) {
        CrmTaskPayloadVO p = existing.getTaskPayload();
        if (p == null) {
            return false;
        }
        Long existingBranchId = existing.getBranch() != null ? existing.getBranch().getBranchId() : null;
        Long cmdDoctorId = cmd.preferredDoctor() != null ? cmd.preferredDoctor().getStaffId() : null;
        Long cmdServiceId = cmd.service() != null ? cmd.service().getServiceId() : null;

        return Objects.equals(existingBranchId, cmd.branch().getBranchId())
                && Objects.equals(p.getPreferredDoctorId(), cmdDoctorId)
                && Objects.equals(p.getServiceId(), cmdServiceId)
                && Objects.equals(p.getGuestName(), cmd.guestName().trim())
                && Objects.equals(p.getGuestPhone(), cmd.guestPhone())
                && Objects.equals(p.getPreferredDate(), cmd.preferredDate())
                && Objects.equals(p.getPreferredSession(), cmd.preferredSession().name())
                && Objects.equals(p.getPreferredTime(), cmd.preferredTime())
                && Objects.equals(existing.getOutcomeNotes(), cmd.notes());
    }

    private static GuestSubmissionOutcome neutralOutcome(boolean createdNewConsultation) {
        return new GuestSubmissionOutcome(true, "/login", NEUTRAL_GUEST_RESPONSE_MESSAGE, createdNewConsultation);
    }
}
