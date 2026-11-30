package com.cvdcms.controller;

import com.cvdcms.DTO.PortalProfileForm;
import com.cvdcms.DTO.PortalProfileView;
import com.cvdcms.DTO.PortalRecordOverviewDTO;
import com.cvdcms.DTO.TransferConfirmForm;
import com.cvdcms.DTO.TransferStartForm;
import com.cvdcms.entity.enums.DocumentType;
import com.cvdcms.service.PatientDocumentStorageService;
import com.cvdcms.service.PatientTransferService;
import com.cvdcms.service.PortalPatientService;

import com.cvdcms.DTO.VisitView;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/portal/patients")
public class PortalPatientRestController {
    private final PortalPatientService patients;
    private final PatientTransferService transfers;

    public PortalPatientRestController(PortalPatientService patients, PatientTransferService transfers) {
        this.patients = patients; this.transfers = transfers;
    }

    @GetMapping
    public List<PortalProfileView> list(HttpSession session) { return patients.list(session); }

    @GetMapping("/duplicate-candidates")
    public DuplicateCheck candidates(HttpSession session,
            @RequestParam(required = false) String fullName,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dob,
            @RequestParam(required = false) String phoneNumber,
            @RequestParam(required = false) Long excludeId) {
        return new DuplicateCheck(patients.hasDuplicateCandidates(session, fullName, dob, phoneNumber, excludeId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PortalProfileView create(HttpSession session, @Valid @RequestBody PortalProfileForm form) {
        return patients.create(session, form);
    }

    @GetMapping("/{id}")
    public PortalProfileView get(HttpSession session, @PathVariable Long id) { return patients.get(session, id); }

    @PostMapping("/{id}/default")
    public PortalProfileView setDefault(HttpSession session, @PathVariable Long id) {
        return patients.setDefault(session, id);
    }

    @PostMapping(value = "/{id}/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PortalProfileView uploadAvatar(HttpSession session, @PathVariable Long id,
            @RequestParam("avatar") MultipartFile avatar) {
        return patients.uploadAvatar(session, id, avatar);
    }

    @PatchMapping("/{id}")
    public PortalProfileView update(HttpSession session, @PathVariable Long id,
                                    @Valid @RequestBody PortalProfileForm form) {
        return patients.update(session, id, form);
    }

    @GetMapping("/{id}/visits")
    public List<VisitView> visits(HttpSession session, @PathVariable Long id) {
        return patients.visits(session, id);
    }

    @GetMapping("/{id}/visits/{visitId}")
    public PortalPatientService.VisitDetails visit(HttpSession session, @PathVariable Long id,
                                                   @PathVariable Long visitId) {
        return patients.visit(session, id, visitId);
    }

    @GetMapping("/{id}/overview")
    public PortalRecordOverviewDTO overview(HttpSession session, @PathVariable Long id) {
        return patients.overview(session, id);
    }

    @PatchMapping("/{id}/health-notes")
    public PortalRecordOverviewDTO.ProfileSummary updateHealthNotes(
            HttpSession session,
            @PathVariable Long id,
            @RequestBody PortalRecordOverviewDTO.HealthNotesRequest form) {
        return patients.updateHealthNotes(session, id, form);
    }

    @PostMapping(value = "/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PortalRecordOverviewDTO.DocumentItem uploadDocument(
            HttpSession session,
            @PathVariable Long id,
            @RequestParam("type") DocumentType type,
            @RequestParam("file") MultipartFile file) {
        return patients.uploadDocument(session, id, type, file);
    }

    @GetMapping("/{id}/documents/{docId}")
    public ResponseEntity<Resource> downloadDocument(
            HttpSession session,
            @PathVariable Long id,
            @PathVariable Long docId) {
        PatientDocumentStorageService.PatientDocumentFile file = patients.downloadDocument(session, id, docId);
        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
        try {
            mediaType = MediaType.parseMediaType(file.contentType());
        } catch (Exception ignored) {
        }
        ContentDisposition disposition = ContentDisposition.inline()
                .filename(file.originalName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(file.resource());
    }

    @PostMapping("/{id}/transfer-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public PatientTransferService.TransferStarted startTransfer(HttpSession session, @PathVariable Long id,
                                                                 @Valid @RequestBody TransferStartForm form) {
        return transfers.start(session, id, form);
    }

    @PostMapping("/{id}/transfer-requests/{requestId}/confirm")
    public PatientTransferService.TransferCompleted confirmTransfer(HttpSession session,
            @PathVariable Long id, @PathVariable Long requestId,
            @Valid @RequestBody TransferConfirmForm form) {
        return transfers.confirm(session, id, requestId, form);
    }

    public record DuplicateCheck(boolean duplicate) {}
}
