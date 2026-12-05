package com.cvdcms.controller;

import com.cvdcms.entity.enums.EmrRecordStatus;
import com.cvdcms.service.EmrModuleService;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.nio.charset.StandardCharsets;

@Controller
@RequestMapping("/emr/records")
public class EmrPageController {
    private final EmrModuleService service;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cvdcms.security.UrlIdCodec urlIdCodec;

    public EmrPageController(EmrModuleService service) {
        this.service = service;
    }

    @ModelAttribute("roleNames")
    public Collection<?> roleNames(HttpSession session) {
        Object names = session == null ? null : session.getAttribute("roleNames");
        return names instanceof Collection<?> collection ? collection : List.of();
    }

    @ModelAttribute("displayName")
    public Object displayName(HttpSession session) {
        return session == null ? null : session.getAttribute("displayName");
    }

    @GetMapping
    public String list(@RequestParam(required = false) String query, RedirectAttributes redirect) {
        if (query != null && !query.isBlank()) {
            redirect.addAttribute("query", query.trim());
        }
        return "redirect:/doctor/patient-records";
    }

    @GetMapping({"/list", "/all"})
    public String listView(HttpSession session, Model model,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) EmrRecordStatus status,
            @RequestParam(required = false) java.time.LocalDate fromDate,
            @RequestParam(required = false) java.time.LocalDate toDate,
            @RequestParam(required = false) String doctor,
            @RequestParam(required = false) String branch,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        if (size != 10 && size != 25 && size != 50 && size != 100) {
            size = 10;
        }
        var dashboard = service.dashboard(session, query, status, fromDate, toDate, doctor, branch);
        int totalItems = dashboard.records().size();
        int totalPages = totalItems == 0 ? 0 : (int) Math.ceil((double) totalItems / size);
        int currentPage = Math.max(0, Math.min(page, Math.max(0, totalPages - 1)));
        int fromIndex = totalItems == 0 ? 0 : currentPage * size;
        int toIndex = Math.min(fromIndex + size, totalItems);
        var pagedRecords = totalItems == 0 ? List.<EmrModuleService.RecordRow>of() : dashboard.records().subList(fromIndex, toIndex);

        long toItem = toIndex;
        long fromItem = totalItems == 0 ? 0 : Math.min(((long) currentPage * size) + 1, toItem);

        model.addAttribute("dashboard", dashboard);
        model.addAttribute("pagedRecords", pagedRecords);
        model.addAttribute("items", pagedRecords);
        model.addAttribute("totalItems", (long) totalItems);
        model.addAttribute("currentPage", currentPage);
        model.addAttribute("pageSize", size);
        model.addAttribute("totalPages", totalPages);
        model.addAttribute("fromItem", fromItem);
        model.addAttribute("toItem", toItem);
        model.addAttribute("keyword", query);
        model.addAttribute("query", query);
        model.addAttribute("selectedStatus", status);
        model.addAttribute("fromDate", fromDate);
        model.addAttribute("toDate", toDate);
        model.addAttribute("doctor", doctor);
        model.addAttribute("branch", branch);
        model.addAttribute("statuses", EmrRecordStatus.values());
        return "emr/list";
    }

    private Long decodeEmrRef(String recordRef) {
        com.cvdcms.security.UrlIdCodec codec = urlIdCodec != null ? urlIdCodec : com.cvdcms.security.UrlIdCodec.shared();
        return codec.decodeEmrOrThrow(recordRef);
    }

    private String encodeEmrRef(Long recordId) {
        com.cvdcms.security.UrlIdCodec codec = urlIdCodec != null ? urlIdCodec : com.cvdcms.security.UrlIdCodec.shared();
        return codec.encodeEmr(recordId);
    }

    private Long decodeVisitRefOrId(String visitRef) {
        if (visitRef != null && visitRef.startsWith("vid_")) {
            com.cvdcms.security.UrlIdCodec codec = urlIdCodec != null ? urlIdCodec : com.cvdcms.security.UrlIdCodec.shared();
            return codec.decodeVisitOrThrow(visitRef);
        }
        try {
            return Long.parseLong(visitRef);
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Đường dẫn không hợp lệ hoặc đã hết hạn.");
        }
    }

    @GetMapping("/{recordRef}")
    public String detail(HttpSession session, Model model, @PathVariable String recordRef) {
        Long recordId = decodeEmrRef(recordRef);
        model.addAttribute("detail", service.detail(session, recordId));
        return "emr/detail";
    }

    @PostMapping
    public String create(HttpSession session, @RequestParam Long visitId, RedirectAttributes redirect) {
        try {
            Long id = service.getOrCreate(session, visitId);
            redirect.addFlashAttribute("success", "Đã mở / tạo bản nháp bệnh án điện tử.");
            return "redirect:/emr/records/" + encodeEmrRef(id);
        } catch (RuntimeException ex) {
            redirect.addFlashAttribute("error", message(ex));
            redirect.addFlashAttribute("documentError", message(ex));
            return "redirect:/doctor/patient-records";
        }
    }

    @GetMapping("/from-visit/{visitRef}")
    public String fromVisitGet(HttpSession session, @PathVariable String visitRef, RedirectAttributes redirect) {
        try {
            Long id = service.getOrCreate(session, decodeVisitRefOrId(visitRef));
            return "redirect:/emr/records/" + encodeEmrRef(id);
        } catch (RuntimeException ex) {
            redirect.addFlashAttribute("error", message(ex));
            redirect.addFlashAttribute("documentError", message(ex));
            return "redirect:/doctor/patient-records";
        }
    }

    @PostMapping("/from-visit/{visitRef}")
    public String fromVisitPost(HttpSession session, @PathVariable String visitRef, RedirectAttributes redirect) {
        try {
            Long id = service.getOrCreate(session, decodeVisitRefOrId(visitRef));
            redirect.addFlashAttribute("success", "Đã mở / tạo bản nháp bệnh án điện tử từ ca khám.");
            return "redirect:/emr/records/" + encodeEmrRef(id);
        } catch (RuntimeException ex) {
            redirect.addFlashAttribute("error", message(ex));
            redirect.addFlashAttribute("documentError", message(ex));
            return "redirect:/doctor/patient-records";
        }
    }

    @PostMapping(path = {"/{recordRef}/refresh", "/{recordRef}/sync-examination", "/{recordRef}/sync"})
    public String refresh(HttpSession session, @PathVariable String recordRef, RedirectAttributes redirect) {
        Long recordId = decodeEmrRef(recordRef);
        return run(recordId, redirect, "Đã đồng bộ lại dữ liệu khám nguồn mới nhất.",
                () -> service.refresh(session, recordId));
    }

    @PostMapping("/{recordRef}/patient-demographics")
    public String updatePatientDemographics(HttpSession session, @PathVariable String recordRef,
            @RequestParam Map<String, String> fields, RedirectAttributes redirect) {
        Long recordId = decodeEmrRef(recordRef);
        return run(recordId, redirect, "Đã cập nhật thông tin hành chính bệnh nhân.",
                () -> service.updatePatientDemographics(session, recordId, fields));
    }

    @PostMapping(path = {"/{recordRef}/delete", "/{recordRef}/soft-delete"})
    public String deleteRecord(HttpSession session, @PathVariable String recordRef, RedirectAttributes redirect) {
        Long recordId = decodeEmrRef(recordRef);
        Long patientId = null;
        try {
            var d = service.detail(session, recordId);
            if (d != null && d.record() != null) {
                patientId = d.record().patientId();
            }
            service.deleteDraft(session, recordId);
            redirect.addFlashAttribute("success", "Đã xóa bản nháp bệnh án điện tử thành công.");
            redirect.addFlashAttribute("documentSuccess", "Đã xóa bản nháp bệnh án điện tử thành công.");
        } catch (RuntimeException ex) {
            redirect.addFlashAttribute("error", message(ex));
            redirect.addFlashAttribute("documentError", message(ex));
        }
        if (patientId != null) {
            String ref = urlIdCodec != null ? urlIdCodec.encodePatient(patientId) : String.valueOf(patientId);
            return "redirect:/doctor/patient-records/" + ref + "#medical";
        }
        return "redirect:/doctor/patient-records";
    }

    @PostMapping("/{recordRef}/validate")
    public String validate(HttpSession session, @PathVariable String recordRef, RedirectAttributes redirect) {
        Long recordId = decodeEmrRef(recordRef);
        try {
            var result = service.validate(session, recordId);
            if (result.ready()) redirect.addFlashAttribute("success", "Hồ sơ đầy đủ và sẵn sàng khóa.");
            else redirect.addFlashAttribute("error", "Hồ sơ còn thiếu: " + String.join("; ", result.missing()));
        } catch (RuntimeException ex) {
            redirect.addFlashAttribute("error", message(ex));
        }
        return "redirect:/emr/records/" + encodeEmrRef(recordId);
    }

    @PostMapping("/{recordRef}/lock")
    public String lock(HttpSession session, @PathVariable String recordRef, RedirectAttributes redirect) {
        Long recordId = decodeEmrRef(recordRef);
        return run(recordId, redirect, "Đã khóa phiên bản. Nội dung không còn được chỉnh sửa.",
                () -> service.lock(session, recordId));
    }

    @PostMapping(path = {"/{recordRef}/doctor-sign", "/{recordRef}/doctor-sign-test"})
    public String doctorSign(HttpSession session, @PathVariable String recordRef,
            @RequestParam(defaultValue = "false") boolean confirmed, RedirectAttributes redirect) {
        Long recordId = decodeEmrRef(recordRef);
        return run(recordId, redirect, "Đã hoàn tất chứng thực chữ ký số của bác sĩ điều trị.",
                () -> service.doctorSign(session, recordId, confirmed));
    }

    @PostMapping("/{recordRef}/amendments")
    public String amendment(HttpSession session, @PathVariable String recordRef,
            @RequestParam String reason, RedirectAttributes redirect) {
        Long recordId = decodeEmrRef(recordRef);
        return run(recordId, redirect, "Đã tạo phiên bản sửa đổi mới.",
                () -> service.createAmendment(session, recordId, reason));
    }

    @PostMapping("/{recordRef}/documents/{documentCode}")
    public String updateDocument(HttpSession session, @PathVariable String recordRef,
            @PathVariable String documentCode, @RequestParam Map<String, String> fields,
            RedirectAttributes redirect) {
        Long recordId = decodeEmrRef(recordRef);
        try {
            service.updateDocument(session, recordId, documentCode, fields);
            redirect.addFlashAttribute("success", "Đã lưu nội dung bổ sung của biểu mẫu.");
        } catch (RuntimeException ex) {
            redirect.addFlashAttribute("error", message(ex));
        }
        return "redirect:/emr/records/" + encodeEmrRef(recordId) + "?document=" + documentCode + "&mode=edit";
    }

    @GetMapping("/{recordRef}/attachments/{attachmentId}")
    @ResponseBody
    public ResponseEntity<byte[]> attachment(HttpSession session, @PathVariable String recordRef,
            @PathVariable Long attachmentId) {
        Long recordId = decodeEmrRef(recordRef);
        var file = service.downloadAttachment(session, recordId, attachmentId);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(file.mimeType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=emr-attachment-" + attachmentId)
                .header("X-Content-Type-Options", "nosniff")
                .contentLength(file.bytes().length).body(file.bytes());
    }

    private String run(Long recordId, RedirectAttributes redirect, String success, Runnable action) {
        try {
            action.run();
            redirect.addFlashAttribute("success", success);
        } catch (RuntimeException ex) {
            redirect.addFlashAttribute("error", message(ex));
        }
        return "redirect:/emr/records/" + encodeEmrRef(recordId);
    }

    private String message(RuntimeException ex) {
        if (ex instanceof ResponseStatusException response) {
            String reason = response.getReason();
            if (reason != null && !reason.isBlank()) return reason;
        }
        return ex.getMessage() == null ? "Không thể thực hiện thao tác." : ex.getMessage();
    }
}
