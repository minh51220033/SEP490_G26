package com.cvdcms.controller;

import com.cvdcms.DTO.PortalProfileForm;
import com.cvdcms.DTO.PortalProfileView;
import com.cvdcms.DTO.PortalRecordOverviewDTO;
import com.cvdcms.DTO.TransferConfirmForm;
import com.cvdcms.DTO.TransferStartForm;
import com.cvdcms.entity.enums.DocumentType;
import com.cvdcms.security.UrlIdCodec;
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

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private UrlIdCodec urlIdCodec = UrlIdCodec.shared();

    private UrlIdCodec codec() {
        return urlIdCodec != null ? urlIdCodec : UrlIdCodec.shared();
    }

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
            @RequestParam(name = "excludeId", required = false) String excludeRef) {
        Long excludeId = (excludeRef == null || excludeRef.isBlank()) ? null : codec().decodePatientOrThrow(excludeRef);
        return new DuplicateCheck(patients.hasDuplicateCandidates(session, fullName, dob, phoneNumber, excludeId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PortalProfileView create(HttpSession session, @Valid @RequestBody PortalProfileForm form) {
        return patients.create(session, form);
    }

    @GetMapping("/{patientRef}")
    public PortalProfileView get(HttpSession session, @PathVariable String patientRef) {
        return patients.get(session, codec().decodePatientOrThrow(patientRef));
    }

    @PostMapping("/{patientRef}/default")
    public PortalProfileView setDefault(HttpSession session, @PathVariable String patientRef) {
        return patients.setDefault(session, codec().decodePatientOrThrow(patientRef));
    }

    @PostMapping(value = "/{patientRef}/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PortalProfileView uploadAvatar(HttpSession session, @PathVariable String patientRef,
            @RequestParam("avatar") MultipartFile avatar) {
        return patients.uploadAvatar(session, codec().decodePatientOrThrow(patientRef), avatar);
    }

    @PatchMapping("/{patientRef}")
    public PortalProfileView update(HttpSession session, @PathVariable String patientRef,
                                    @Valid @RequestBody PortalProfileForm form) {
        return patients.update(session, codec().decodePatientOrThrow(patientRef), form);
    }

    @GetMapping("/{patientRef}/visits")
    public List<VisitView> visits(HttpSession session, @PathVariable String patientRef) {
        return patients.visits(session, codec().decodePatientOrThrow(patientRef));
    }

    @GetMapping("/{patientRef}/visits/{visitRef}")
    public PortalPatientService.VisitDetails visit(HttpSession session, @PathVariable String patientRef,
                                                   @PathVariable String visitRef) {
        return patients.visit(session, codec().decodePatientOrThrow(patientRef), codec().decodeVisitOrThrow(visitRef));
    }

    @GetMapping("/{patientRef}/overview")
    public PortalRecordOverviewDTO overview(HttpSession session, @PathVariable String patientRef) {
        return patients.overview(session, codec().decodePatientOrThrow(patientRef));
    }

    @PatchMapping("/{patientRef}/health-notes")
    public PortalRecordOverviewDTO.ProfileSummary updateHealthNotes(
            HttpSession session,
            @PathVariable String patientRef,
            @RequestBody PortalRecordOverviewDTO.HealthNotesRequest form) {
        return patients.updateHealthNotes(session, codec().decodePatientOrThrow(patientRef), form);
    }

    @PostMapping(value = "/{patientRef}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PortalRecordOverviewDTO.DocumentItem uploadDocument(
            HttpSession session,
            @PathVariable String patientRef,
            @RequestParam("type") DocumentType type,
            @RequestParam("file") MultipartFile file) {
        return patients.uploadDocument(session, codec().decodePatientOrThrow(patientRef), type, file);
    }

    @GetMapping("/{patientRef}/documents/{docId}")
    public ResponseEntity<Resource> downloadDocument(
            HttpSession session,
            @PathVariable String patientRef,
            @PathVariable Long docId) {
        Long id = codec().decodePatientOrThrow(patientRef);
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

    @PostMapping("/{patientRef}/transfer-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public PatientTransferService.TransferStarted startTransfer(HttpSession session, @PathVariable String patientRef,
                                                                 @Valid @RequestBody TransferStartForm form) {
        return transfers.start(session, codec().decodePatientOrThrow(patientRef), form);
    }

    @PostMapping("/{patientRef}/transfer-requests/{requestRef}/confirm")
    public PatientTransferService.TransferCompleted confirmTransfer(HttpSession session,
            @PathVariable String patientRef, @PathVariable String requestRef,
            @Valid @RequestBody TransferConfirmForm form) {
        return transfers.confirm(session, codec().decodePatientOrThrow(patientRef), codec().decodeTransferOrThrow(requestRef), form);
    }

    public record DuplicateCheck(boolean duplicate) {}
}
