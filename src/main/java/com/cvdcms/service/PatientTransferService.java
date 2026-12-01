package com.cvdcms.service;

import com.cvdcms.DTO.TransferConfirmForm;
import com.cvdcms.DTO.TransferStartForm;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.CrmTaskType;
import com.cvdcms.entity.enums.UserType;
import com.cvdcms.entity.vo.CrmTaskPayloadVO;
import com.cvdcms.repository.*;
import com.cvdcms.security.PortalAccess;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
@Transactional
public class PatientTransferService {
    private final PortalAccess access;
    private final CrmTaskRepository crmTasks;
    private final AccountPatientProfileRepository links;
    private final PatientProfileRepository profiles;
    private final UserRepository users;
    private final EmailService email;
    private final PasswordEncoder encoder;
    private final PatientAuditRepository audit;
    private final ObjectMapper mapper;
    private final EntityManager entityManager;
    private final SecureRandom random = new SecureRandom();

    public PatientTransferService(PortalAccess access, CrmTaskRepository crmTasks,
            AccountPatientProfileRepository links, PatientProfileRepository profiles,
            UserRepository users, EmailService email,
            PasswordEncoder encoder, PatientAuditRepository audit, ObjectMapper mapper,
            EntityManager entityManager) {
        this.access = access; this.crmTasks = crmTasks; this.links = links;
        this.profiles = profiles; this.users = users;
        this.email = email; this.encoder = encoder; this.audit = audit;
        this.mapper = mapper; this.entityManager = entityManager;
    }

    public TransferStarted start(HttpSession session, Long profileId, TransferStartForm form) {
        User owner = access.requireUser(session);
        PatientProfile profile = entityManager.find(PatientProfile.class, profileId, LockModeType.PESSIMISTIC_WRITE);
        if (profile == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        access.requireProfile(owner, profileId);
        if (!isDependent(profile))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Chỉ có thể tách hồ sơ người phụ thuộc.");
        String targetEmail = form.targetEmail().trim().toLowerCase(Locale.ROOT);
        if (targetEmail.equalsIgnoreCase(owner.getEmail()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tài khoản nhận phải khác tài khoản hiện tại.");
        User target = users.findByEmail(targetEmail).orElse(null);
        if (target != null && !validPatientAccount(target))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tài khoản nhận không hợp lệ.");
        CrmTask prior = crmTasks
                .findFirstByPatientProfile_ProfileIdAndTaskTypeAndCompletedAtIsNullOrderByTaskIdDesc(
                        profileId, CrmTaskType.PROFILE_TRANSFER)
                .orElse(null);
        if (prior != null && prior.getCreatedAt() != null
                && prior.getCreatedAt().isAfter(LocalDateTime.now().minusMinutes(1)))
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Vui lòng chờ trước khi gửi lại mã.");
        if (prior != null) {
            prior.setCompletedAt(LocalDateTime.now());
            prior.setStatus("CANCELLED");
            crmTasks.save(prior);
        }

        String ownerCode = code();
        String targetCode = code();
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(10);

        CrmTask request = new CrmTask();
        request.setTaskCode("TRF" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        request.setTaskType(CrmTaskType.PROFILE_TRANSFER);
        request.setPatientProfile(profile);
        request.setBranch(profile.getPreferredBranch());
        request.setStatus("OPEN");
        request.setDueAt(expiresAt);
        request.setTaskPayload(CrmTaskPayloadVO.builder()
                .fromAccountId(owner.getUserId())
                .targetEmail(targetEmail)
                .targetAccountId(target != null ? target.getUserId() : null)
                .ownerCodeHash(encoder.encode(ownerCode))
                .targetCodeHash(encoder.encode(targetCode))
                .expiresAt(expiresAt)
                .attemptCount(0)
                .build());
        crmTasks.saveAndFlush(request);

        email.sendSimpleMail(owner.getEmail(), "Xác nhận tách hồ sơ bệnh nhân",
                "Mã xác nhận của tài khoản đang quản lý: " + ownerCode + ". Có hiệu lực 10 phút.");
        email.sendSimpleMail(targetEmail, "Xác nhận nhận hồ sơ bệnh nhân",
                "Mã xác nhận của tài khoản nhận: " + targetCode + ". Có hiệu lực 10 phút.");
        return new TransferStarted(request.getTaskId(), targetEmail, target != null);
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public TransferCompleted confirm(HttpSession session, Long profileId, Long requestId,
                                     TransferConfirmForm form) {
        User owner = access.requireUser(session);
        // Lock the profile and request so a concurrent confirmation cannot transfer it twice.
        PatientProfile profile = entityManager.find(PatientProfile.class, profileId, LockModeType.PESSIMISTIC_WRITE);
        if (profile == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        access.requireProfile(owner, profileId);
        CrmTask request = crmTasks.lockByIdAndTaskType(requestId, CrmTaskType.PROFILE_TRANSFER)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        CrmTaskPayloadVO payload = request.getOrCreatePayload();
        LocalDateTime expiresAt = payload.getExpiresAt() != null ? payload.getExpiresAt() : request.getDueAt();
        if (request.getPatientProfile() == null
                || !request.getPatientProfile().getProfileId().equals(profileId)
                || !Objects.equals(payload.getFromAccountId(), owner.getUserId())
                || request.getCompletedAt() != null
                || expiresAt == null || !expiresAt.isAfter(LocalDateTime.now()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Yêu cầu đã hết hiệu lực.");
        int attempts = payload.getAttemptCount() != null ? payload.getAttemptCount() : 0;
        if (attempts >= 5)
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Đã vượt số lần xác minh.");
        payload.setAttemptCount(attempts + 1);
        request.setTaskPayload(payload);
        crmTasks.saveAndFlush(request);
        if (!encoder.matches(form.ownerCode(), payload.getOwnerCodeHash())
                || !encoder.matches(form.targetCode(), payload.getTargetCodeHash()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mã xác minh không đúng.");
        if (!isDependent(profile))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Hồ sơ không còn là người phụ thuộc.");

        User target = payload.getTargetAccountId() != null
                ? entityManager.find(User.class, payload.getTargetAccountId(), LockModeType.PESSIMISTIC_WRITE)
                : createTarget(payload.getTargetEmail(), form);
        if (target == null || !validPatientAccount(target)
                || !payload.getTargetEmail().equalsIgnoreCase(target.getEmail()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Tài khoản nhận không còn hợp lệ.");
        if (target.getUserId().equals(owner.getUserId()))
            throw new ResponseStatusException(HttpStatus.CONFLICT);

        AccountPatientProfile link = links.findByProfile_ProfileId(profileId).orElse(null);
        if (link == null) {
            link = new AccountPatientProfile();
            link.setProfile(profile);
        }
        boolean firstProfile = links.findByAccount_UserIdOrderByProfile_ProfileIdDesc(target.getUserId()).isEmpty()
                && profiles.findByUser_UserIdOrderByIsDefaultDescProfileIdDesc(target.getUserId()).isEmpty();
        boolean wasDefault = Boolean.TRUE.equals(profile.getIsDefault());
        link.setAccount(target);
        link.setAccessType(firstProfile ? AccountPatientProfile.AccessType.SELF
                : AccountPatientProfile.AccessType.DEPENDENT);
        links.saveAndFlush(link);
        profile.setUser(target);
        profile.setPreviousUser(owner);
        profile.setSeparatedAt(LocalDateTime.now());
        profile.setIsDefault(firstProfile);
        profiles.saveAndFlush(profile);
        if (wasDefault) {
            profiles.findByUser_UserIdOrderByIsDefaultDescProfileIdDesc(owner.getUserId()).stream()
                    .filter(p -> !p.getProfileId().equals(profileId)).findFirst()
                    .ifPresent(p -> { p.setIsDefault(true); profiles.save(p); });
        }
        request.setCompletedAt(LocalDateTime.now());
        request.setStatus("COMPLETED");
        payload.setTargetAccountId(target.getUserId());
        request.setTaskPayload(payload);
        crmTasks.save(request);
        audit(owner, profile, target);
        return new TransferCompleted(profileId, target.getUserId(), payload.getTargetEmail());
    }

    @Transactional(readOnly = true)
    public TransferStarted inspect(HttpSession session, Long profileId, Long requestId) {
        User owner = access.requireUser(session);
        access.requireProfile(owner, profileId);
        CrmTask request = crmTasks.findByIdAndTaskTypeWithDetails(requestId, CrmTaskType.PROFILE_TRANSFER)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        CrmTaskPayloadVO payload = request.getTaskPayload();
        LocalDateTime expiresAt = payload != null && payload.getExpiresAt() != null
                ? payload.getExpiresAt()
                : request.getDueAt();
        if (request.getPatientProfile() == null
                || !request.getPatientProfile().getProfileId().equals(profileId)
                || payload == null
                || !Objects.equals(payload.getFromAccountId(), owner.getUserId())
                || request.getCompletedAt() != null
                || expiresAt == null || !expiresAt.isAfter(LocalDateTime.now()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return new TransferStarted(requestId, payload.getTargetEmail(), payload.getTargetAccountId() != null);
    }

    private User createTarget(String targetEmail, TransferConfirmForm form) {
        String username = form.username() == null ? "" : form.username().trim();
        String phone = form.phoneNumber() == null ? "" : form.phoneNumber().trim();
        if (!username.matches("[A-Za-z0-9][A-Za-z0-9._-]{3,49}")
                || !phone.matches("0\\d{9,10}")
                || form.password() == null || form.password().length() < 8
                || users.existsByUsername(username) || users.existsByPhoneNumber(phone)
                || users.existsByEmail(targetEmail))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thông tin tài khoản mới không hợp lệ hoặc đã tồn tại.");
        User target = new User();
        target.setUsername(username); target.setPhoneNumber(phone);
        target.setEmail(targetEmail);
        target.setPassword(encoder.encode(form.password()));
        target.setUserType(UserType.PATIENT);
        target.setPrimaryRole(com.cvdcms.entity.enums.PrimaryRole.PATIENT);
        target.setStatus("ACTIVE"); target.setIsActive(true);
        return users.saveAndFlush(target);
    }

    private String code() { return String.format("%06d", random.nextInt(1_000_000)); }

    private boolean isDependent(PatientProfile profile) {
        return links.findByProfile_ProfileId(profile.getProfileId())
                .map(link -> link.getAccessType() == AccountPatientProfile.AccessType.DEPENDENT)
                .orElse(!Boolean.TRUE.equals(profile.getIsDefault()));
    }

    private boolean validPatientAccount(User user) {
        return user.getUserType() == UserType.PATIENT
                && Boolean.TRUE.equals(user.getIsActive())
                && "ACTIVE".equalsIgnoreCase(user.getStatus())
                && com.cvdcms.security.RbacCatalog.isPatient(user);
    }

    private void audit(User owner, PatientProfile profile, User target) {
        SystemAuditLog log = new SystemAuditLog();
        log.setUser(owner); log.setBranch(profile.getPreferredBranch());
        log.setAction("TRANSFER_ACCOUNT"); log.setEntityTable("patient_profiles");
        log.setEntityId(profile.getProfileId());
        try {
            log.setOldValuesJson(mapper.writeValueAsString(Map.of("accountId", owner.getUserId())));
            log.setNewValuesJson(mapper.writeValueAsString(Map.of("accountId", target.getUserId(),
                    "profileId", profile.getProfileId())));
        } catch (JsonProcessingException ex) { throw new IllegalStateException("Không thể ghi audit.", ex); }
        audit.save(log);
    }

    public record TransferStarted(Long requestId, String targetEmail, boolean existingAccount) {}
    public record TransferCompleted(Long profileId, Long targetAccountId, String targetEmail) {}
}
