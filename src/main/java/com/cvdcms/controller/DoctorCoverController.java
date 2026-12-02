package com.cvdcms.controller;

import com.cvdcms.entity.SystemAuditLog;
import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.VisitStatus;
import com.cvdcms.entity.vo.VisitClinicalExamVO;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.SystemAuditLogRepository;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.repository.VisitRepository;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/doctor/visits/{visitId}/cover-grants")
@RequiredArgsConstructor
public class DoctorCoverController {
    private final VisitRepository visits;
    private final StaffProfileRepository staff;
    private final UserRepository users;
    private final SystemAuditLogRepository audits;

    public record GrantRequest(Long coveringDoctorId, String reason, Integer hours) {}

    /** Cấp quyền khám thay tạm thời (1–8 giờ) cho bác sĩ khác trên ca đang khám (lưu trong visits.clinical_exam_json). */
    @PostMapping
    @Transactional
    public Map<String, Long> grant(@PathVariable Long visitId, @RequestBody GrantRequest request, HttpSession session) {
        User actor = admin(session);
        if (request == null || request.coveringDoctorId() == null || request.reason() == null
                || request.reason().trim().length() < 10 || request.reason().trim().length() > 255
                || request.hours() == null || request.hours() < 1 || request.hours() > 8)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cần bác sĩ khám thay, lý do 10–255 ký tự và thời hạn 1–8 giờ.");
        var visit = visits.lockById(visitId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (visit.getStatus() != VisitStatus.IN_EXAM && visit.getStatus() != VisitStatus.IN_TREATMENT)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Chỉ cấp quyền khám thay cho ca đang khám.");
        if (visit.getBranch() == null)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ca khám chưa gắn chi nhánh hợp lệ.");
        var doctor = staff.findById(request.coveringDoctorId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy bác sĩ khám thay."));
        if (visit.getPrimaryDoctor() == null || doctor.getStaffId().equals(visit.getPrimaryDoctor().getStaffId()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Bác sĩ khám thay phải khác bác sĩ chính.");
        if (doctor.getUser() == null || !doctor.getActiveBranchIds().contains(visit.getBranch().getBranchId()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Bác sĩ khám thay chưa được phân công tại chi nhánh.");

        var exam = visit.clinicalExamOrCreate();
        long nextId = exam.getCoverGrants().stream()
                .map(VisitClinicalExamVO.CoverGrantVO::getId)
                .filter(Objects::nonNull)
                .mapToLong(Long::longValue)
                .max()
                .orElse(0L) + 1L;

        VisitClinicalExamVO.CoverGrantVO grant = new VisitClinicalExamVO.CoverGrantVO();
        grant.setId(nextId);
        grant.setCoveringDoctorId(doctor.getStaffId());
        grant.setCoveringDoctorName(doctor.getFullName());
        grant.setGrantedByUserId(actor.getUserId());
        grant.setGrantedByUsername(actor.getUsername());
        grant.setReason(request.reason().trim());
        grant.setGrantedAt(LocalDateTime.now());
        grant.setExpiresAt(grant.getGrantedAt().plusHours(request.hours()));
        exam.getCoverGrants().add(grant);
        visits.saveAndFlush(visit);

        audit(visitId, actor, "GRANT_DOCTOR_COVER", grant.getReason(), visit.getBranch());
        return Map.of("grantId", grant.getId());
    }

    /** Thu hồi quyền khám thay của một ca khám. */
    @DeleteMapping("/{grantId}")
    @Transactional
    public void revoke(@PathVariable Long visitId, @PathVariable Long grantId, HttpSession session) {
        User actor = admin(session);
        var visit = visits.lockById(visitId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var exam = visit.getClinicalExam();
        var grant = exam == null ? null : exam.getCoverGrants().stream()
                .filter(g -> Objects.equals(g.getId(), grantId))
                .findFirst()
                .orElse(null);
        if (grant == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        if (grant.getRevokedAt() != null) return;
        grant.setRevokedAt(LocalDateTime.now());
        visits.saveAndFlush(visit);
        audit(visitId, actor, "REVOKE_DOCTOR_COVER", "grantId=" + grantId, visit.getBranch());
    }

    private User admin(HttpSession session) {
        Object principal = session == null ? null : session.getAttribute("loggedInUser");
        if (!(principal instanceof User user) || user.getUserId() == null || !users.hasActiveAdminRole(user.getUserId()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Chỉ quản trị viên được cấp quyền khám thay.");
        return users.findById(user.getUserId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private void audit(Long visitId, User actor, String action, String reason, com.cvdcms.entity.Branch branch) {
        SystemAuditLog log = new SystemAuditLog();
        log.setUser(actor); log.setBranch(branch); log.setEntityTable("visits"); log.setEntityId(visitId);
        log.setAction(action);
        try { log.setNewValuesJson(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(Map.of("reason", reason))); }
        catch (Exception ex) { throw new IllegalStateException("Không thể ghi audit khám thay.", ex); }
        audits.save(log);
    }
}
