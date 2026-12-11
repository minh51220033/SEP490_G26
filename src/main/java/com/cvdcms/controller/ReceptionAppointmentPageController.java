package com.cvdcms.controller;

import com.cvdcms.service.ReceptionAppointmentService;

import com.cvdcms.security.PatientAccess;
import com.cvdcms.service.ReceptionService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/reception/appointments")
public class ReceptionAppointmentPageController {
    private final PatientAccess access;
    private final ReceptionAppointmentService appointments;
    private final ReceptionService receptionService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.repository.BranchRepository branches;

    public ReceptionAppointmentPageController(PatientAccess access,
                                              ReceptionAppointmentService appointments,
                                              ReceptionService receptionService) {
        this.access = access;
        this.appointments = appointments;
        this.receptionService = receptionService;
    }
    @ModelAttribute
    public void validateAccess(HttpSession session, Model model) {
        PatientAccess.Scope scope = access.require(session);
        model.addAttribute("canAssignDoctor", access.canAssignDoctor(scope));
    }
    @GetMapping
    public String dashboard(@RequestParam(required = false) Long branchId,
                            @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate date,
                            HttpSession session) {
        if (session != null) {
            if (branchId != null) {
                PatientAccess.Scope scope = access.require(session);
                boolean validActiveBranch = scope.permits(branchId)
                        && (branches == null || branches.findById(branchId)
                                .filter(b -> Boolean.TRUE.equals(b.getIsActive()))
                                .isPresent());
                if (validActiveBranch) {
                    session.setAttribute("currentBranchId", branchId);
                }
            }
            if (date != null) {
                session.setAttribute("currentWorkflowDay", date);
            }
        }
        return "reception/appointments/dashboard";
    }
    @GetMapping("/calendar")
    public String calendar() { return "reception/appointments/calendar"; }
    @GetMapping("/new")
    public String create(Model model) {
        model.addAttribute("appointmentId", null);
        return "reception/appointments/form";
    }
    @GetMapping("/no-shows")
    public String noShows() { return "reception/appointments/no-shows"; }
    @GetMapping("/{id}")
    public String detail(HttpSession session, @PathVariable Long id, Model model) {
        appointments.detail(session, id);
        model.addAttribute("appointmentId", id);
        return "reception/appointments/detail";
    }
    @GetMapping("/{id}/edit")
    public String edit(HttpSession session, @PathVariable Long id, Model model) {
        appointments.detail(session, id);
        model.addAttribute("appointmentId", id);
        return "reception/appointments/form";
    }

    @PostMapping("/{id}/revert")
    public String revertCheckIn(@PathVariable Long id,
                                @RequestParam(required = false) Long branchId,
                                @RequestParam(required = false) String returnUrl,
                                HttpSession session,
                                RedirectAttributes redirect) {
        try {
            var r = receptionService.revertCheckIn(session, id);
            redirect.addFlashAttribute("notice", "Đã hoàn tác check-in thành công cho " + r.patientName() + " – Lịch hẹn trở về trạng thái Đã xác nhận.");
        } catch (ResponseStatusException e) {
            redirect.addFlashAttribute("error", e.getReason());
        }
        if (returnUrl != null && !returnUrl.isBlank()) {
            String trimmed = returnUrl.trim();
            if (trimmed.startsWith("/") && !trimmed.startsWith("//") && !trimmed.contains("\\")) {
                return "redirect:" + trimmed;
            }
        }
        return "redirect:/reception/appointments/" + id;
    }
}
