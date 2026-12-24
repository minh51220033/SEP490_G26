package com.cvdcms.service;

import com.cvdcms.entity.InventoryItem;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.Visit;
import com.cvdcms.entity.enums.PrescriptionStatus;
import com.cvdcms.entity.vo.VisitPrescriptionVO;
import com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionEntryVO;
import com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionItemVO;
import com.cvdcms.repository.InventoryItemRepository;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.VisitRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Store đọc/ghi đơn thuốc trực tiếp trong cột visits.prescription_json (Wave 6B),
 * thay thế hoàn toàn bảng prescriptions & prescription_items.
 */
@Component
public class VisitPrescriptionStore {

    private static final AtomicLong PRESC_ID_SEQ = new AtomicLong(System.currentTimeMillis() % 1_000_000L + 1000L);
    private static final AtomicLong ITEM_ID_SEQ = new AtomicLong(System.currentTimeMillis() % 1_000_000L + 10_000L);

    private final VisitRepository visits;
    @Autowired(required = false)
    private StaffProfileRepository staffProfiles;
    @Autowired(required = false)
    private InventoryItemRepository inventoryItems;

    @Autowired
    public VisitPrescriptionStore(VisitRepository visits) {
        this.visits = visits;
    }

    public VisitPrescriptionStore(VisitRepository visits,
                                  StaffProfileRepository staffProfiles,
                                  InventoryItemRepository inventoryItems) {
        this.visits = visits;
        this.staffProfiles = staffProfiles;
        this.inventoryItems = inventoryItems;
    }

    public List<PrescriptionEntryVO> findByVisitId(Long visitId) {
        if (visitId == null || visits == null) return List.of();
        return visits.findById(visitId)
                .map(this::extractAndHydrate)
                .orElse(List.of());
    }

    public List<PrescriptionEntryVO> findByPatientId(Long profileId) {
        if (profileId == null || visits == null) return List.of();
        List<Visit> patientVisits = visits.findVisitsWithPrescriptionsByPatientId(profileId);
        if (patientVisits == null || patientVisits.isEmpty()) return List.of();
        List<PrescriptionEntryVO> out = new ArrayList<>();
        for (Visit v : patientVisits) {
            out.addAll(extractAndHydrate(v));
        }
        out.sort(Comparator.comparing(PrescriptionEntryVO::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        return out;
    }

    public List<PrescriptionEntryVO> findByBranchOrderByCreatedAtDesc(Long branchId) {
        if (visits == null) return List.of();
        List<Visit> all = (branchId == null)
                ? visits.findAllWithPrescriptions()
                : visits.findVisitsWithPrescriptionsByBranches(List.of(branchId));
        if (all == null || all.isEmpty()) return List.of();
        List<PrescriptionEntryVO> out = new ArrayList<>();
        for (Visit v : all) {
            if (branchId != null && (v.getBranch() == null || !branchId.equals(v.getBranch().getBranchId()))) {
                continue;
            }
            out.addAll(extractAndHydrate(v));
        }
        out.sort(Comparator.comparing(PrescriptionEntryVO::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        return out;
    }

    public List<Long> findPatientProfileIdsByStatusNotInAndBranches(
            Collection<PrescriptionStatus> excludedStatuses, Collection<Long> branchIds) {
        if (visits == null) return List.of();
        if (branchIds != null && branchIds.isEmpty()) return List.of();
        List<Visit> source = (branchIds == null)
                ? visits.findAllWithPrescriptions()
                : visits.findVisitsWithPrescriptionsByBranches(branchIds);
        if (source == null || source.isEmpty()) return List.of();
        Set<Long> result = new LinkedHashSet<>();
        for (Visit v : source) {
            if (v.getPatientProfile() == null) continue;
            if (branchIds != null && (v.getBranch() == null || !branchIds.contains(v.getBranch().getBranchId()))) {
                continue;
            }
            if (v.getPrescriptionData() == null) continue;
            for (PrescriptionEntryVO p : v.getPrescriptionData().getPrescriptions()) {
                if (p != null && (excludedStatuses == null || !excludedStatuses.contains(p.getStatus()))) {
                    result.add(v.getPatientProfile().getProfileId());
                }
            }
        }
        return new ArrayList<>(result);
    }

    public Optional<PrescriptionEntryVO> findById(Long prescriptionId) {
        if (prescriptionId == null || visits == null) return Optional.empty();
        List<Visit> source = visits.findAllWithPrescriptions();
        if (source == null || source.isEmpty()) return Optional.empty();
        for (Visit v : source) {
            if (v.getPrescriptionData() == null) continue;
            for (PrescriptionEntryVO p : v.getPrescriptionData().getPrescriptions()) {
                if (p != null && prescriptionId.equals(p.getPrescriptionId())) {
                    return Optional.of(hydrate(v, p));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<PrescriptionEntryVO> findByIdForUpdate(Long prescriptionId) {
        Optional<PrescriptionEntryVO> found = findById(prescriptionId);
        if (found.isEmpty()) return Optional.empty();
        Visit locked = visits.lockById(found.get().getVisit().getVisitId()).orElse(found.get().getVisit());
        if (locked.getPrescriptionData() == null) return Optional.empty();
        return locked.getPrescriptionData().getPrescriptions().stream()
                .filter(p -> p != null && prescriptionId.equals(p.getPrescriptionId()))
                .findFirst()
                .map(p -> hydrate(locked, p));
    }

    public Optional<PrescriptionEntryVO> findByClientRequestId(String clientRequestId) {
        if (clientRequestId == null || clientRequestId.isBlank() || visits == null) return Optional.empty();
        List<Visit> source = visits.findAllWithPrescriptions();
        if (source == null || source.isEmpty()) return Optional.empty();
        for (Visit v : source) {
            if (v.getPrescriptionData() == null) continue;
            for (PrescriptionEntryVO p : v.getPrescriptionData().getPrescriptions()) {
                if (p != null && clientRequestId.equals(p.getClientRequestId())) {
                    return Optional.of(hydrate(v, p));
                }
            }
        }
        return Optional.empty();
    }

    public Optional<PrescriptionItemVO> findItemById(Long itemId) {
        if (itemId == null || visits == null) return Optional.empty();
        List<Visit> source = visits.findAllWithPrescriptions();
        if (source == null || source.isEmpty()) return Optional.empty();
        for (Visit v : source) {
            if (v.getPrescriptionData() == null) continue;
            for (PrescriptionEntryVO p : v.getPrescriptionData().getPrescriptions()) {
                if (p == null) continue;
                for (PrescriptionItemVO it : p.getItems()) {
                    if (it != null && itemId.equals(it.getItemId())) {
                        hydrate(v, p);
                        return Optional.of(it);
                    }
                }
            }
        }
        return Optional.empty();
    }

    public long countItemsByMedicationId(Long medicationId) {
        if (medicationId == null || visits == null) return 0L;
        List<Visit> source = visits.findAllWithPrescriptions();
        if (source == null || source.isEmpty()) return 0L;
        long count = 0;
        for (Visit v : source) {
            if (v.getPrescriptionData() == null) continue;
            for (PrescriptionEntryVO p : v.getPrescriptionData().getPrescriptions()) {
                if (p == null) continue;
                for (PrescriptionItemVO it : p.getItems()) {
                    if (it != null && medicationId.equals(it.getMedicationId())) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    @Transactional
    public PrescriptionEntryVO save(PrescriptionEntryVO entry) {
        if (entry == null || entry.getVisit() == null) {
            throw new IllegalArgumentException("Đơn thuốc phải gắn với một lượt khám hợp lệ.");
        }
        Visit visit = entry.getVisit();
        if (entry.getPrescriptionId() == null) {
            entry.setPrescriptionId(PRESC_ID_SEQ.incrementAndGet());
        }
        if (entry.getPrescriptionCode() == null || entry.getPrescriptionCode().isBlank()) {
            String datePart = LocalDate.now().format(DateTimeFormatter.ofPattern("yyMMdd"));
            String randPart = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
            entry.setPrescriptionCode("DT" + datePart + "-" + randPart);
        }
        if (entry.getCreatedAt() == null) {
            entry.setCreatedAt(LocalDateTime.now());
        }
        if (entry.getDoctor() != null) {
            entry.setDoctorId(entry.getDoctor().getStaffId());
            entry.setDoctorName(entry.getDoctor().getFullName());
        }
        if (entry.getHandledBy() != null) {
            entry.setHandledByStaffId(entry.getHandledBy().getStaffId());
            entry.setHandledByName(entry.getHandledBy().getFullName());
        }
        for (PrescriptionItemVO item : entry.getItems()) {
            if (item.getItemId() == null) {
                item.setItemId(ITEM_ID_SEQ.incrementAndGet());
            }
            if (item.getMedication() != null) {
                item.setMedicationId(item.getMedication().getItemId());
            }
            item.setPrescription(entry);
        }

        VisitPrescriptionVO container = visit.prescriptionDataOrCreate();
        List<PrescriptionEntryVO> list = container.getPrescriptions();
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++) {
            if (Objects.equals(list.get(i).getPrescriptionId(), entry.getPrescriptionId())) {
                list.set(i, entry);
                replaced = true;
                break;
            }
        }
        if (!replaced) {
            list.add(entry);
        }
        visits.saveAndFlush(visit);
        return hydrate(visit, entry);
    }

    @Transactional
    public void delete(PrescriptionEntryVO entry) {
        if (entry == null || entry.getVisit() == null || entry.getPrescriptionId() == null) return;
        Visit visit = entry.getVisit();
        if (visit.getPrescriptionData() != null) {
            visit.getPrescriptionData().getPrescriptions()
                    .removeIf(p -> Objects.equals(p.getPrescriptionId(), entry.getPrescriptionId()));
            visits.saveAndFlush(visit);
        }
    }

    public List<PrescriptionEntryVO> extractAndHydrate(Visit visit) {
        if (visit == null || visit.getPrescriptionData() == null) return List.of();
        List<PrescriptionEntryVO> out = new ArrayList<>();
        for (PrescriptionEntryVO p : visit.getPrescriptionData().getPrescriptions()) {
            if (p != null) {
                out.add(hydrate(visit, p));
            }
        }
        out.sort(Comparator.comparing(PrescriptionEntryVO::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        return out;
    }

    private PrescriptionEntryVO hydrate(Visit visit, PrescriptionEntryVO p) {
        p.setVisit(visit);
        p.setPatientProfile(visit.getPatientProfile());
        p.setBranch(visit.getBranch());
        if (p.getDoctor() == null) {
            if (p.getDoctorId() != null && staffProfiles != null) {
                StaffProfile doc = staffProfiles.findById(p.getDoctorId()).orElse(visit.getPrimaryDoctor());
                p.setDoctor(doc);
            } else {
                p.setDoctor(visit.getPrimaryDoctor());
            }
        }
        if (p.getHandledBy() == null && p.getHandledByStaffId() != null && staffProfiles != null) {
            staffProfiles.findById(p.getHandledByStaffId()).ifPresent(p::setHandledBy);
        }
        for (PrescriptionItemVO item : p.getItems()) {
            item.setPrescription(p);
            if (item.getMedication() == null && item.getMedicationId() != null && inventoryItems != null) {
                InventoryItem med = inventoryItems.findById(item.getMedicationId()).orElse(null);
                item.setMedication(med);
            }
        }
        return p;
    }
}
