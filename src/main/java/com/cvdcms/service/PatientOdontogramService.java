package com.cvdcms.service;

import com.cvdcms.DTO.OdontogramRequestDTO;
import com.cvdcms.DTO.OdontogramResponseDTO;
import com.cvdcms.entity.PatientProfile;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.User;
import com.cvdcms.entity.Visit;
import com.cvdcms.entity.vo.PatientOdontogramStateVO;
import com.cvdcms.repository.PatientProfileRepository;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.VisitRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class PatientOdontogramService {

    private static final DateTimeFormatter DATE_DISPLAY_FMT = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final DateTimeFormatter DATETIME_DISPLAY_FMT = DateTimeFormatter.ofPattern("HH:mm dd-MM-yyyy");

    private final PatientProfileRepository patientProfileRepository;
    private final VisitRepository visitRepository;
    private final StaffProfileRepository staffProfileRepository;

    @Transactional(readOnly = true)
    public List<OdontogramResponseDTO> listByPatient(Long patientId) {
        PatientProfile patient = patientProfileRepository.findById(patientId).orElse(null);
        if (patient == null || patient.getOdontogramState() == null) {
            return List.of();
        }
        return patient.getOdontogramState().getOrCreateEntries().stream()
                .filter(e -> !Boolean.TRUE.equals(e.getIsDeleted()))
                .sorted(Comparator.comparing(PatientOdontogramStateVO.OdontogramEntry::getChartDate,
                                Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(PatientOdontogramStateVO.OdontogramEntry::getCreatedAt,
                                Comparator.nullsLast(Comparator.reverseOrder())))
                .map(entry -> toDto(patientId, entry, false))
                .toList();
    }

    @Transactional(readOnly = true)
    public OdontogramResponseDTO getDetail(Long odontogramId) {
        return getDetail(odontogramId, null);
    }

    @Transactional(readOnly = true)
    public OdontogramResponseDTO getDetail(Long odontogramId, Long patientId) {
        PatientProfile patient = findPatientByOdontogramIdOrThrow(odontogramId, patientId);
        PatientOdontogramStateVO.OdontogramEntry entry = findActiveEntryOrThrow(patient, odontogramId);
        return toDto(patient.getProfileId(), entry, true);
    }

    @Transactional
    public OdontogramResponseDTO create(Long patientId, OdontogramRequestDTO req, User actor) {
        PatientProfile patient = patientProfileRepository.findById(patientId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy hồ sơ bệnh nhân."));

        PatientOdontogramStateVO state = patient.getOrCreateOdontogramState();
        List<PatientOdontogramStateVO.OdontogramEntry> entries = state.getOrCreateEntries();
        long localNextId = state.getNextSequenceId() != null
                ? state.getNextSequenceId()
                : entries.stream()
                        .map(PatientOdontogramStateVO.OdontogramEntry::getOdontogramId)
                        .filter(Objects::nonNull)
                        .max(Long::compareTo)
                        .orElse(0L) + 1L;
        Long dbMaxId = patientProfileRepository.findMaxOdontogramId();
        long globalNextId = (dbMaxId != null ? dbMaxId : 0L) + 1L;
        long nextId = Math.max(localNextId, globalNextId);
        state.setNextSequenceId(nextId + 1L);

        PatientOdontogramStateVO.OdontogramEntry entry = new PatientOdontogramStateVO.OdontogramEntry();
        entry.setOdontogramId(nextId);
        entry.setCreatedAt(LocalDateTime.now());
        entry.setIsDeleted(false);
        applyRequestFields(entry, patient, req);

        if (actor != null) {
            entry.setCreatedByUserId(actor.getUserId());
            entry.setCreatedByName(resolveActorDisplayName(actor));
        }

        entries.add(entry);
        state.setLastUpdatedAt(LocalDateTime.now());
        patient.setOdontogramState(state);
        patientProfileRepository.save(patient);
        return toDto(patient.getProfileId(), entry, true);
    }

    @Transactional
    public OdontogramResponseDTO update(Long odontogramId, OdontogramRequestDTO req, User actor) {
        return update(odontogramId, req, actor, null);
    }

    @Transactional
    public OdontogramResponseDTO update(Long odontogramId, OdontogramRequestDTO req, User actor, Long patientId) {
        PatientProfile patient = findPatientByOdontogramIdOrThrow(odontogramId, patientId);
        PatientOdontogramStateVO.OdontogramEntry entry = findActiveEntryOrThrow(patient, odontogramId);
        applyRequestFields(entry, patient, req);

        if (actor != null) {
            entry.setUpdatedByUserId(actor.getUserId());
            entry.setUpdatedByName(resolveActorDisplayName(actor));
        }
        LocalDateTime now = LocalDateTime.now();
        entry.setUpdatedAt(now);
        patient.getOrCreateOdontogramState().setLastUpdatedAt(now);
        patientProfileRepository.save(patient);
        return toDto(patient.getProfileId(), entry, true);
    }

    @Transactional
    public void softDelete(Long odontogramId, User actor) {
        softDelete(odontogramId, actor, null);
    }

    @Transactional
    public void softDelete(Long odontogramId, User actor, Long patientId) {
        PatientProfile patient = findPatientByOdontogramIdOrThrow(odontogramId, patientId);
        PatientOdontogramStateVO.OdontogramEntry entry = findActiveEntryOrThrow(patient, odontogramId);
        entry.setIsDeleted(true);
        if (actor != null) {
            entry.setUpdatedByUserId(actor.getUserId());
            entry.setUpdatedByName(resolveActorDisplayName(actor));
        }
        LocalDateTime now = LocalDateTime.now();
        entry.setUpdatedAt(now);
        patient.getOrCreateOdontogramState().setLastUpdatedAt(now);
        patientProfileRepository.save(patient);
    }

    private PatientProfile findPatientByOdontogramIdOrThrow(Long odontogramId, Long patientId) {
        if (odontogramId == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy bản ghi tình trạng răng.");
        }
        if (patientId != null) {
            return patientProfileRepository.findById(patientId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy bản ghi tình trạng răng."));
        }
        List<PatientProfile> matches = patientProfileRepository.findAllByOdontogramId(odontogramId);
        if (matches.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy bản ghi tình trạng răng.");
        }
        if (matches.size() > 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Dữ liệu tình trạng răng bị trùng ID giữa nhiều hồ sơ, vui lòng truyền kèm patientId.");
        }
        return matches.get(0);
    }

    private PatientOdontogramStateVO.OdontogramEntry findActiveEntryOrThrow(PatientProfile patient, Long odontogramId) {
        if (patient.getOdontogramState() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy bản ghi tình trạng răng.");
        }
        return patient.getOdontogramState().getOrCreateEntries().stream()
                .filter(e -> Objects.equals(e.getOdontogramId(), odontogramId) && !Boolean.TRUE.equals(e.getIsDeleted()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy bản ghi tình trạng răng."));
    }

    private void applyRequestFields(PatientOdontogramStateVO.OdontogramEntry entry, PatientProfile patient, OdontogramRequestDTO req) {
        if (req == null) {
            throw new IllegalArgumentException("Dữ liệu sơ đồ răng không hợp lệ.");
        }
        String normalizedType = "CHILD".equalsIgnoreCase(req.getChartType()) ? "CHILD" : "ADULT";
        entry.setChartType(normalizedType);
        entry.setChartDate(req.getChartDate() != null ? req.getChartDate() : LocalDate.now());
        entry.setNote(req.getNote() != null ? req.getNote().trim() : null);

        String payload = req.getPayloadJson();
        entry.setPayloadJson(payload != null && !payload.isBlank() ? payload : "{}");
        entry.setStatusCount(req.getStatusCount() != null && req.getStatusCount() >= 0 ? req.getStatusCount() : 0);
        entry.setPlanCount(req.getPlanCount() != null && req.getPlanCount() >= 0 ? req.getPlanCount() : 0);
        entry.setAffectedTeethCount(req.getAffectedTeethCount() != null && req.getAffectedTeethCount() >= 0 ? req.getAffectedTeethCount() : 0);

        if (req.getVisitId() != null) {
            Visit visit = visitRepository.findById(req.getVisitId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ca khám liên kết."));
            if (visit.getPatientProfile() == null || !visit.getPatientProfile().getProfileId().equals(patient.getProfileId())) {
                throw new IllegalArgumentException("Ca khám được chọn không thuộc hồ sơ bệnh nhân này.");
            }
            entry.setVisitId(visit.getVisitId());
            entry.setVisitCode(visit.getVisitCode());
        }
    }

    private String resolveActorDisplayName(User user) {
        if (user == null) {
            return null;
        }
        if (user.getUserId() != null) {
            StaffProfile staff = staffProfileRepository.findByUser_UserId(user.getUserId()).orElse(null);
            if (staff != null && staff.getFullName() != null && !staff.getFullName().isBlank()) {
                return staff.getFullName().trim();
            }
        }
        return user.getUsername();
    }

    private OdontogramResponseDTO toDto(Long patientId, PatientOdontogramStateVO.OdontogramEntry e, boolean includePayload) {
        LocalDate cDate = e.getChartDate();
        return OdontogramResponseDTO.builder()
                .odontogramId(e.getOdontogramId())
                .patientId(patientId)
                .visitId(e.getVisitId())
                .visitCode(e.getVisitCode())
                .chartDate(cDate != null ? cDate.toString() : null)
                .chartDateDisplay(cDate != null ? cDate.format(DATE_DISPLAY_FMT) : "—")
                .chartType(e.getChartType())
                .note(e.getNote())
                .statusCount(e.getStatusCount() != null ? e.getStatusCount() : 0)
                .planCount(e.getPlanCount() != null ? e.getPlanCount() : 0)
                .affectedTeethCount(e.getAffectedTeethCount() != null ? e.getAffectedTeethCount() : 0)
                .createdByName(e.getCreatedByName())
                .createdAt(e.getCreatedAt() != null ? e.getCreatedAt().format(DATETIME_DISPLAY_FMT) : null)
                .createdAtIso(e.getCreatedAt() != null ? e.getCreatedAt().toString() : null)
                .updatedByName(e.getUpdatedByName())
                .updatedAt(e.getUpdatedAt() != null ? e.getUpdatedAt().format(DATETIME_DISPLAY_FMT) : null)
                .payloadJson(includePayload ? e.getPayloadJson() : null)
                .build();
    }
}
