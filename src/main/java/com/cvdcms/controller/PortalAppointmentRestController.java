package com.cvdcms.controller;

import com.cvdcms.DTO.PortalProfileView;
import com.cvdcms.security.UrlIdCodec;
import com.cvdcms.service.PortalAppointmentService;
import com.cvdcms.service.PortalPatientService;

import com.cvdcms.entity.enums.PreferredSession;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/portal/appointments/api")
public class PortalAppointmentRestController {
    private final PortalAppointmentService appointments;
    private final PortalPatientService patients;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private UrlIdCodec urlIdCodec = UrlIdCodec.shared();

    private UrlIdCodec codec() {
        return urlIdCodec != null ? urlIdCodec : UrlIdCodec.shared();
    }

    private Long decodeOptionalAppointment(String ref) {
        return (ref == null || ref.isBlank()) ? null : codec().decodeAppointmentOrThrow(ref);
    }

    private Long decodeOptionalPatient(String ref) {
        return (ref == null || ref.isBlank()) ? null : codec().decodePatientOrThrow(ref);
    }

    public PortalAppointmentRestController(PortalAppointmentService appointments, PortalPatientService patients) {
        this.appointments = appointments; this.patients = patients;
    }

    private static String normalizeRelationshipLabel(String raw) {
        if (raw == null || raw.isBlank()) return "Người phụ thuộc";
        String trimmed = raw.trim();
        return switch (trimmed.toUpperCase(java.util.Locale.ROOT)) {
            case "CON", "CHILD" -> "Con";
            case "CHA", "FATHER" -> "Cha";
            case "BO", "BỐ" -> "Bố";
            case "ME", "MẸ", "MOTHER" -> "Mẹ";
            case "VO", "VỢ", "WIFE" -> "Vợ";
            case "CHONG", "CHỒNG", "HUSBAND" -> "Chồng";
            case "ANH_CHI_EM", "SIBLING" -> "Anh/Chị/Em";
            case "NGUOI_THAN", "RELATIVE" -> "Người thân";
            case "NGUOI_GIAM_HO", "GUARDIAN" -> "Người giám hộ";
            case "BAN_THAN", "SELF" -> "Bản thân";
            case "KHAC", "KHÁC", "OTHER" -> "Khác";
            default -> trimmed;
        };
    }

    @GetMapping("/options")
    public Options options(HttpSession session) {
        return new Options(patients.list(session).stream()
                .map(p -> new ProfileOption(p.id(), p.code(), p.fullName(), p.self(),
                        p.self() ? "Bản thân" : normalizeRelationshipLabel(p.guardianRelationship()),
                        p.phoneNumber(), p.avatarUrl())).toList(),
                appointments.branches(session).stream()
                        .map(b -> new BranchOption(b.getBranchId(), b.getBranchName())).toList(),
                appointments.bookableServices(session).stream()
                        .map(s -> new ServiceOption(s.getServiceId(), s.getServiceName(),
                                com.cvdcms.service.AppointmentSlotService.duration(s))).toList());
    }

    @GetMapping("/availability")
    public PortalAppointmentService.Availability availability(HttpSession session, @RequestParam Long branchId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam PreferredSession sessionPeriod,
            @RequestParam(name = "excludeAppointmentId", required = false) String excludeAppointmentRef,
            @RequestParam(name = "profileId", required = false) String profileRef) {
        return appointments.availability(session, branchId, date, sessionPeriod,
                decodeOptionalAppointment(excludeAppointmentRef), decodeOptionalPatient(profileRef));
    }
    @GetMapping("/slots")
    public List<PortalAppointmentService.SlotOption> slots(HttpSession session, @RequestParam Long branchId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) PreferredSession sessionPeriod,
            @RequestParam(required = false) Long doctorId,
            @RequestParam(required = false) Long serviceId,
            @RequestParam(name = "excludeAppointmentId", required = false) String excludeAppointmentRef,
            @RequestParam(defaultValue = "false") boolean includeOverlap) {
        return appointments.slots(session, branchId, date, sessionPeriod, doctorId, serviceId,
                decodeOptionalAppointment(excludeAppointmentRef), includeOverlap);
    }

    @GetMapping("/overlap-check")
    public com.cvdcms.service.AppointmentOverlapService.OverlapCheckResult overlapCheck(
            HttpSession session,
            @RequestParam Long branchId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam PreferredSession sessionPeriod,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) java.time.LocalTime expectedTime,
            @RequestParam(required = false) Long doctorId,
            @RequestParam(required = false) Long serviceId,
            @RequestParam(name = "excludeAppointmentId", required = false) String excludeAppointmentRef) {
        return appointments.overlapCheck(session, branchId, date, sessionPeriod, expectedTime, doctorId, serviceId,
                decodeOptionalAppointment(excludeAppointmentRef));
    }

    @GetMapping("/doctor-availability")
    public com.cvdcms.service.AppointmentSlotService.DoctorAvailabilityResult doctorAvailability(
            HttpSession session,
            @RequestParam Long branchId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam Long doctorId,
            @RequestParam(required = false) Long serviceId,
            @RequestParam(name = "excludeAppointmentId", required = false) String excludeAppointmentRef) {
        return appointments.doctorAvailability(session, branchId, date, doctorId, serviceId,
                decodeOptionalAppointment(excludeAppointmentRef));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PortalAppointmentService.AppointmentView book(HttpSession session,
            @Valid @RequestBody PortalAppointmentService.BookingRequest request) {
        return appointments.book(session, request);
    }

    @PostMapping("/multi-service")
    @ResponseStatus(HttpStatus.CREATED)
    public PortalAppointmentService.MultiServiceBookingResult bookMultiService(HttpSession session,
            @Valid @RequestBody PortalAppointmentService.MultiServiceBookingRequest request) {
        return appointments.bookMultiService(session, request);
    }

    @GetMapping
    public List<PortalAppointmentService.AppointmentView> list(HttpSession session,
            @RequestParam(name = "profileId", required = false) String profileRef) {
        Long profileId = decodeOptionalPatient(profileRef);
        if (profileId == null || profileId <= 0) {
            java.util.List<PortalProfileView> userProfiles = patients.list(session);
            java.util.List<PortalAppointmentService.AppointmentView> allAppointments = new java.util.ArrayList<>();
            for (PortalProfileView prof : userProfiles) {
                allAppointments.addAll(appointments.list(session, prof.id()));
            }
            allAppointments.sort(java.util.Comparator.comparing(PortalAppointmentService.AppointmentView::date).reversed()
                    .thenComparing(PortalAppointmentService.AppointmentView::id, java.util.Comparator.reverseOrder()));
            return allAppointments;
        }
        return appointments.list(session, profileId);
    }

    @GetMapping("/{appointmentRef}")
    public PortalAppointmentService.Detail detail(HttpSession session, @PathVariable String appointmentRef) {
        return appointments.detail(session, codec().decodeAppointmentOrThrow(appointmentRef));
    }

    @PutMapping("/{appointmentRef}/reschedule")
    public PortalAppointmentService.AppointmentView reschedule(HttpSession session, @PathVariable String appointmentRef,
            @Valid @RequestBody PortalAppointmentService.RescheduleRequest request) {
        return appointments.reschedule(session, codec().decodeAppointmentOrThrow(appointmentRef), request);
    }

    @PostMapping("/{appointmentRef}/cancel")
    public PortalAppointmentService.AppointmentView cancel(HttpSession session, @PathVariable String appointmentRef,
            @Valid @RequestBody PortalAppointmentService.CancelRequest request) {
        return appointments.cancel(session, codec().decodeAppointmentOrThrow(appointmentRef), request);
    }

    public record ProfileOption(Long id, String code, String name, boolean self, String relation, String phone, String avatarUrl) {
        public String getPatientToken() {
            return UrlIdCodec.shared().encodePatient(id);
        }
    }
    public record BranchOption(Long id, String name) {}
    public record ServiceOption(Long id, String name, int durationMinutes) {}
    public record Options(List<ProfileOption> profiles, List<BranchOption> branches, List<ServiceOption> services) {}
}
