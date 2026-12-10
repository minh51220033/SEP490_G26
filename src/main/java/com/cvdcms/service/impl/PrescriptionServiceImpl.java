package com.cvdcms.service.impl;

import com.cvdcms.DTO.*;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionEntryVO;
import com.cvdcms.entity.vo.VisitPrescriptionVO.PrescriptionItemVO;
import com.cvdcms.repository.*;
import com.cvdcms.service.PrescriptionService;
import com.cvdcms.service.VisitPrescriptionStore;
import com.cvdcms.util.StockMovementNoteCodec;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PrescriptionServiceImpl implements PrescriptionService {

    private final VisitPrescriptionStore visitPrescriptionStore;
    private final InventoryItemRepository inventoryItemRepository;
    private final VisitRepository visitRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final PatientProfileRepository patientProfileRepository;
    private final InventoryBatchRepository inventoryBatchRepository;
    private final StockMovementRepository stockMovementRepository;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.context.ApplicationEventPublisher careEventPublisher;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private CrmTaskRepository crmTaskRepository;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private InvoiceRepository invoiceRepository;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private InvoiceItemRepository invoiceItemRepository;
    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Override
    @Transactional(readOnly = true)
    public List<MedicationDTO> getActiveMedications() {
        return getActiveMedicationsForBranch(null);
    }

    @Override
    @Transactional(readOnly = true)
    public Long resolveBranchIdForVisit(Long visitId) {
        if (visitId == null) {
            return null;
        }
        return visitRepository.findById(visitId)
                .map(v -> {
                    if (v.getBranch() != null) return v.getBranch().getBranchId();
                    if (v.getPatientProfile() != null && v.getPatientProfile().getPreferredBranch() != null) {
                        return v.getPatientProfile().getPreferredBranch().getBranchId();
                    }
                    return null;
                })
                .orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MedicationDTO> getActiveMedicationsForBranch(Long branchId) {
        List<InventoryItem> meds = inventoryItemRepository
                .findByItemTypeAndIsActiveTrueOrderByItemNameAsc(InventoryItemType.MEDICATION);
        if (meds.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Long> itemIds = new LinkedHashSet<>();
        for (InventoryItem med : meds) {
            if (med.getItemId() != null) {
                itemIds.add(med.getItemId());
            }
        }

        Map<Long, BigDecimal> availableByItem = new HashMap<>();
        Map<Long, LocalDate> nearestExpiryByItem = new HashMap<>();
        Map<Long, String> nearestBatchByItem = new HashMap<>();
        Map<Long, BigDecimal> expiredByItem = new HashMap<>();

        if (branchId != null && !itemIds.isEmpty()) {
            LocalDate today = LocalDate.now();
            List<InventoryBatch> activeBatches = inventoryBatchRepository
                    .findActiveAvailableBatchesByBranchAndItemIds(branchId, itemIds, today);
            if (activeBatches != null) {
                for (InventoryBatch b : activeBatches) {
                    Long itemId = b.getItem().getItemId();
                    BigDecimal qty = b.getQtyOnHand() != null ? b.getQtyOnHand() : BigDecimal.ZERO;
                    availableByItem.merge(itemId, qty, BigDecimal::add);
                    nearestExpiryByItem.putIfAbsent(itemId, b.getExpiryDate());
                    nearestBatchByItem.putIfAbsent(itemId, b.getBatchNumber());
                }
            }
            List<Object[]> expiredRows = inventoryBatchRepository
                    .sumExpiredStockByBranchAndItemIds(branchId, itemIds, today);
            if (expiredRows != null) {
                for (Object[] row : expiredRows) {
                    if (row != null && row.length >= 2 && row[0] != null) {
                        Long itemId = ((Number) row[0]).longValue();
                        BigDecimal expQty = row[1] instanceof BigDecimal bd ? bd : new BigDecimal(row[1].toString());
                        expiredByItem.put(itemId, expQty);
                    }
                }
            }
        }

        List<MedicationDTO> result = new ArrayList<>(meds.size());
        for (InventoryItem med : meds) {
            Long itemId = med.getItemId();
            BigDecimal minThreshold = med.getMinStockThreshold() != null
                    ? med.getMinStockThreshold()
                    : new BigDecimal("10.00");

            BigDecimal available = itemId != null ? availableByItem.getOrDefault(itemId, BigDecimal.ZERO) : BigDecimal.ZERO;
            BigDecimal expired = itemId != null ? expiredByItem.getOrDefault(itemId, BigDecimal.ZERO) : BigDecimal.ZERO;
            LocalDate nearestExpiry = itemId != null ? nearestExpiryByItem.get(itemId) : null;
            String nearestBatch = itemId != null ? nearestBatchByItem.get(itemId) : null;

            String stockStatus;
            if (available.compareTo(BigDecimal.ZERO) > 0) {
                stockStatus = available.compareTo(minThreshold) <= 0 ? "LOW_STOCK" : "IN_STOCK";
            } else if (expired.compareTo(BigDecimal.ZERO) > 0) {
                stockStatus = "EXPIRED_ONLY";
            } else {
                stockStatus = "OUT_OF_STOCK";
            }

            result.add(MedicationDTO.builder()
                    .medicationId(itemId)
                    .drugCode(med.getItemCode())
                    .drugName(med.getItemName())
                    .activeIngredient(med.getActiveIngredient())
                    .unit(med.getBaseUnit())
                    .usageInstruction(med.getUsageInstruction())
                    .isActive(med.getIsActive())
                    .salePrice(med.getSellingPrice())
                    .materialId(itemId)
                    .availableStock(available)
                    .expiredStock(expired)
                    .minStockThreshold(minThreshold)
                    .nearestExpiryDate(nearestExpiry)
                    .nearestBatchNumber(nearestBatch)
                    .stockStatus(stockStatus)
                    .build());
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PrescriptionResponseDTO> getPrescriptionsByVisit(Long visitId) {
        return visitPrescriptionStore.findByVisitId(visitId).stream()
                .map(this::mapToPrescriptionResponseDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public PrescriptionResponseDTO getPrescriptionById(Long prescriptionId) {
        PrescriptionEntryVO prescription = visitPrescriptionStore.findById(prescriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn thuốc."));
        return mapToPrescriptionResponseDTO(prescription);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PrescriptionResponseDTO createPrescription(PrescriptionRequestDTO request) {
        if (request == null) {
            throw new IllegalArgumentException("Dữ liệu đơn thuốc không hợp lệ!");
        }

        String normalizedRequestId = (request.getClientRequestId() != null && !request.getClientRequestId().isBlank())
                ? request.getClientRequestId().trim()
                : null;
        if (normalizedRequestId != null) {
            Optional<PrescriptionEntryVO> existing = visitPrescriptionStore.findByClientRequestId(normalizedRequestId);
            if (existing.isPresent()) {
                log.info("Phát hiện yêu cầu kê đơn trùng lặp clientRequestId={} → trả về đơn đã lưu {}",
                        normalizedRequestId, existing.get().getPrescriptionCode());
                return mapToPrescriptionResponseDTO(existing.get());
            }
        }

        Visit visit;
        if (request.getVisitId() != null) {
            visit = visitRepository.findById(request.getVisitId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ca khám để kê đơn thuốc!"));
            if (request.getPatientId() != null && visit.getPatientProfile() != null
                    && !visit.getPatientProfile().getProfileId().equals(request.getPatientId())) {
                throw new IllegalArgumentException("Ca khám không thuộc về hồ sơ bệnh nhân được chọn!");
            }
        } else if (request.getPatientId() != null) {
            visit = visitRepository.findFirstByPatientProfile_ProfileIdOrderByCheckInAtDesc(request.getPatientId())
                    .orElseThrow(() -> new IllegalArgumentException("Bệnh nhân chưa có ca khám nào để kê đơn thuốc!"));
        } else {
            throw new IllegalArgumentException("Không tìm thấy ca khám hoặc hồ sơ bệnh nhân để kê đơn thuốc!");
        }

        com.cvdcms.util.EmrStatePolicy.assertMutableVisitAndEmr(
                visit,
                "Bệnh án lâm sàng đã hoàn tất và khóa bất biến. Không thể tạo đơn thuốc mới");

        PatientProfile patient = visit.getPatientProfile() != null
                ? visit.getPatientProfile()
                : (request.getPatientId() != null ? patientProfileRepository.findById(request.getPatientId()).orElse(null) : null);
        if (patient == null) {
            throw new IllegalArgumentException("Không tìm thấy hồ sơ bệnh nhân!");
        }

        Branch targetBranch = visit.getBranch() != null ? visit.getBranch() : patient.getPreferredBranch();
        if (targetBranch == null) {
            throw new IllegalArgumentException("Không xác định được chi nhánh của ca khám để kê đơn thuốc!");
        }

        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new IllegalArgumentException("Đơn thuốc phải có ít nhất 1 loại thuốc!");
        }

        StaffProfile doctor;
        if (request.getDoctorId() != null) {
            doctor = staffProfileRepository.findById(request.getDoctorId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thông tin bác sĩ kê đơn!"));
        } else {
            doctor = visit.getPrimaryDoctor();
        }
        if (doctor == null) {
            throw new IllegalArgumentException("Vui lòng chọn bác sĩ kê đơn!");
        }
        validateDoctorForPrescription(doctor, visit, targetBranch);
        validatePatientAllergySafety(patient, request);

        PrescriptionEntryVO prescription = new PrescriptionEntryVO();
        prescription.setPrescriptionCode(generateUniquePrescriptionCode());
        prescription.setClientRequestId(normalizedRequestId);
        prescription.setVisit(visit);
        prescription.setPatientProfile(patient);
        prescription.setBranch(targetBranch);
        prescription.setDoctor(doctor);
        prescription.setDiagnosisText(
                (request.getDiagnosisText() != null && !request.getDiagnosisText().trim().isEmpty())
                        ? request.getDiagnosisText().trim()
                        : "Khám và điều trị nha khoa"
        );
        prescription.setAdviceNotes(request.getAdviceNotes());

        if (request.getFollowupDays() != null && request.getFollowupDays() > 0) {
            prescription.setFollowupDate(LocalDate.now().plusDays(request.getFollowupDays()));
        } else if (request.getFollowupDate() != null && !request.getFollowupDate().trim().isEmpty()) {
            try {
                prescription.setFollowupDate(LocalDate.parse(request.getFollowupDate().trim()));
            } catch (Exception e) {
                throw new IllegalArgumentException("Định dạng ngày tái khám không hợp lệ (cần yyyy-MM-dd).");
            }
        }

        prescription.setCreatedAt(LocalDateTime.now());

        TreeMap<Long, BigDecimal> requestedQtyByItem = new TreeMap<>();
        Map<Long, InventoryItem> itemById = new HashMap<>();
        Map<Long, String> drugNameByItem = new HashMap<>();
        buildAndValidatePrescriptionItems(prescription, request.getItems(), requestedQtyByItem, itemById, drugNameByItem);

        if (prescription.getItems().isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn ít nhất 1 loại thuốc hợp lệ trong đơn!");
        }

        // Bác sĩ chỉ xem tồn kho tham khảo khi kê đơn — KHÔNG tự ý trừ kho.
        // Việc bệnh nhân có mua thuốc tại phòng khám hay không và xuất kho FEFO do Kế toán quyết định khi lập hóa đơn.
        prescription.setInventoryDeducted(false);
        PrescriptionEntryVO saved = visitPrescriptionStore.save(prescription);

        log.info("Đã tạo đơn thuốc {} (ID={}) tại chi nhánh {} (chỉ tham khảo tồn kho, chờ Kế toán quyết định mua thuốc & xuất kho)",
                saved.getPrescriptionCode(), saved.getPrescriptionId(), targetBranch.getBranchName());
        if (careEventPublisher != null && saved.getPrescriptionId() != null
                && Boolean.TRUE.equals(request.getRequirePostPrescriptionCare())) {
            careEventPublisher.publishEvent(new com.cvdcms.event.CustomerCareDomainEvents.PrescriptionCreatedCareEvent(saved.getPrescriptionId()));
        }
        return mapToPrescriptionResponseDTO(saved);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PrescriptionResponseDTO updatePrescription(Long prescriptionId, PrescriptionRequestDTO request) {
        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            throw new IllegalArgumentException("Đơn thuốc cập nhật phải có ít nhất 1 loại thuốc!");
        }
        PrescriptionEntryVO prescription = visitPrescriptionStore.findByIdForUpdate(prescriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn thuốc."));

        assertPrescriptionMutableForEditOrCancel(prescription, "sửa");

        Branch targetBranch = prescription.getBranch();
        StaffProfile doctor = prescription.getDoctor();
        if (targetBranch == null) {
            throw new IllegalStateException("Không xác định được chi nhánh của đơn thuốc.");
        }

        Map<Long, BigDecimal> oldQtyByItem = new HashMap<>();
        if (prescription.getItems() != null) {
            for (PrescriptionItemVO oldItem : prescription.getItems()) {
                Long medId = oldItem.getMedication() != null ? oldItem.getMedication().getItemId() : oldItem.getMedicationId();
                if (medId != null && oldItem.getQuantity() != null) {
                    oldQtyByItem.merge(medId, oldItem.getQuantity(), BigDecimal::add);
                }
            }
        }

        PrescriptionEntryVO tempHolder = new PrescriptionEntryVO();
        TreeMap<Long, BigDecimal> newQtyByItem = new TreeMap<>();
        Map<Long, InventoryItem> itemById = new HashMap<>();
        Map<Long, String> drugNameByItem = new HashMap<>();
        buildAndValidatePrescriptionItems(tempHolder, request.getItems(), newQtyByItem, itemById, drugNameByItem);

        if (tempHolder.getItems().isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn ít nhất 1 loại thuốc hợp lệ trong đơn!");
        }

        if (prescription.isInventoryDeducted()) {
            TreeSet<Long> allItemIds = new TreeSet<>();
            allItemIds.addAll(oldQtyByItem.keySet());
            allItemIds.addAll(newQtyByItem.keySet());

            TreeMap<Long, BigDecimal> toDeduct = new TreeMap<>();
            TreeMap<Long, BigDecimal> toReturn = new TreeMap<>();
            for (Long itemId : allItemIds) {
                BigDecimal oldQ = oldQtyByItem.getOrDefault(itemId, BigDecimal.ZERO);
                BigDecimal newQ = newQtyByItem.getOrDefault(itemId, BigDecimal.ZERO);
                int cmp = newQ.compareTo(oldQ);
                if (cmp > 0) {
                    toDeduct.put(itemId, newQ.subtract(oldQ));
                } else if (cmp < 0) {
                    toReturn.put(itemId, oldQ.subtract(newQ));
                }
            }

            if (!toReturn.isEmpty()) {
                returnPartialStockForPrescription(
                        prescription,
                        targetBranch,
                        doctor,
                        toReturn,
                        "Hoàn kho điều chỉnh giảm khi sửa đơn " + prescription.getPrescriptionCode()
                );
            }
            if (!toDeduct.isEmpty()) {
                deductInventoryFefoForPrescription(
                        prescription,
                        targetBranch,
                        doctor,
                        toDeduct,
                        itemById,
                        drugNameByItem,
                        "Xuất bổ sung khi sửa đơn " + prescription.getPrescriptionCode(),
                        "BS: " + (doctor != null ? doctor.getFullName() : "") + " | Điều chỉnh tăng số lượng đơn thuốc"
                );
            }
        }

        if (request.getDiagnosisText() != null && !request.getDiagnosisText().trim().isEmpty()) {
            prescription.setDiagnosisText(request.getDiagnosisText().trim());
        }
        if (request.getAdviceNotes() != null) {
            prescription.setAdviceNotes(request.getAdviceNotes());
        }
        if (request.getFollowupDays() != null && request.getFollowupDays() > 0) {
            prescription.setFollowupDate(LocalDate.now().plusDays(request.getFollowupDays()));
        } else if (request.getFollowupDate() != null && !request.getFollowupDate().trim().isEmpty()) {
            try {
                prescription.setFollowupDate(LocalDate.parse(request.getFollowupDate().trim()));
            } catch (Exception e) {
                throw new IllegalArgumentException("Định dạng ngày tái khám không hợp lệ (cần yyyy-MM-dd).");
            }
        }

        prescription.getItems().clear();
        for (PrescriptionItemVO newItem : tempHolder.getItems()) {
            newItem.setPrescription(prescription);
            prescription.getItems().add(newItem);
        }

        PrescriptionEntryVO saved = visitPrescriptionStore.save(prescription);
        log.info("Đã cập nhật đơn thuốc {} (ID={}) và đồng bộ chênh lệch kho.", saved.getPrescriptionCode(), saved.getPrescriptionId());
        if (careEventPublisher != null && saved.getPrescriptionId() != null
                && Boolean.TRUE.equals(request.getRequirePostPrescriptionCare())) {
            careEventPublisher.publishEvent(new com.cvdcms.event.CustomerCareDomainEvents.PrescriptionCreatedCareEvent(saved.getPrescriptionId()));
        }
        return mapToPrescriptionResponseDTO(saved);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PrescriptionResponseDTO cancelPrescription(Long prescriptionId, String reason) {
        PrescriptionEntryVO prescription = visitPrescriptionStore.findByIdForUpdate(prescriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn thuốc."));

        if (prescription.getStatus() == PrescriptionStatus.CANCELLED) {
            throw new IllegalStateException("Đơn thuốc này đã ở trạng thái Đã hủy.");
        }

        assertPrescriptionMutableForEditOrCancel(prescription, "hủy");

        String cleanReason = (reason != null && !reason.isBlank()) ? reason.trim() : "Bác sĩ hủy đơn thuốc";
        if (prescription.isInventoryDeducted()) {
            restoreAllDeductedStockForPrescription(
                    prescription,
                    "Hoàn kho do hủy đơn thuốc " + prescription.getPrescriptionCode() + " (" + cleanReason + ")"
            );
            prescription.setInventoryDeducted(false);
        }

        prescription.setStatus(PrescriptionStatus.CANCELLED);
        prescription.setChoiceNote(cleanReason);
        prescription.setHandledAt(LocalDateTime.now());
        PrescriptionEntryVO saved = visitPrescriptionStore.save(prescription);
        cancelOpenLinkedCareTasks(saved, cleanReason);
        log.info("Đã hủy đơn thuốc {} (ID={}) và hoàn kho hợp lệ.", saved.getPrescriptionCode(), saved.getPrescriptionId());
        return mapToPrescriptionResponseDTO(saved);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deletePrescription(Long prescriptionId) {
        PrescriptionEntryVO prescription = visitPrescriptionStore.findByIdForUpdate(prescriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn thuốc."));

        assertPrescriptionMutableForEditOrCancel(prescription, "xóa");

        if (prescription.isInventoryDeducted()) {
            restoreAllDeductedStockForPrescription(
                    prescription,
                    "Hoàn kho do xóa đơn thuốc " + prescription.getPrescriptionCode()
            );
            prescription.setInventoryDeducted(false);
        }

        deleteLinkedCareTasks(prescription);
        visitPrescriptionStore.delete(prescription);
        log.info("Đã xóa đơn thuốc ID: {} (lịch sử kho được bảo toàn).", prescriptionId);
    }

    /**
     * Xuất kho FEFO theo đơn thuốc (được dùng bởi luồng sửa tăng số lượng đơn đã trừ kho và kiểm thử FEFO).
     */
    @Transactional(rollbackFor = Exception.class)
    public List<StockMovement> deductInventoryFefoForPrescription(
            PrescriptionEntryVO prescription,
            Branch branch,
            StaffProfile issuer,
            TreeMap<Long, BigDecimal> requestedQtyByItem,
            Map<Long, InventoryItem> itemById,
            Map<Long, String> drugNameByItem,
            String issueReason,
            String notes) {
        LocalDate today = LocalDate.now();
        Long branchId = branch.getBranchId();
        String issueCode = generateUniqueIssueCode();
        User performedBy = issuer != null ? issuer.getUser() : null;
        LocalDateTime now = LocalDateTime.now();

        List<StockMovement> movements = new ArrayList<>();

        for (Map.Entry<Long, BigDecimal> entry : requestedQtyByItem.entrySet()) {
            Long itemId = entry.getKey();
            BigDecimal requestedQty = entry.getValue();
            InventoryItem item = itemById.get(itemId);
            String drugName = drugNameByItem.getOrDefault(itemId, item != null ? item.getItemName() : ("ID " + itemId));
            String unit = item != null && item.getBaseUnit() != null ? item.getBaseUnit() : "Viên";

            List<InventoryBatch> availableBatches = inventoryBatchRepository.findAvailableBatchesFefoForUpdate(branchId, itemId, today);
            BigDecimal totalAvailable = availableBatches.stream()
                    .map(b -> b.getQtyOnHand() != null ? b.getQtyOnHand() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            if (totalAvailable.compareTo(BigDecimal.ZERO) <= 0) {
                List<InventoryBatch> expiredBatches = inventoryBatchRepository.findExpiredBatchesForUpdate(branchId, itemId, today);
                if (expiredBatches != null && !expiredBatches.isEmpty()) {
                    throw new IllegalStateException("Thuốc '" + drugName + "' tại chi nhánh " + branch.getBranchName()
                            + " chỉ còn lô đã hết hạn sử dụng (tồn khả dụng: 0 " + unit + "), không thể kê đơn.");
                }
                throw new IllegalStateException("Thuốc '" + drugName + "' tại chi nhánh " + branch.getBranchName()
                        + " hiện đã hết hàng (tồn khả dụng: 0 " + unit + "), không thể kê đơn.");
            }
            if (totalAvailable.compareTo(requestedQty) < 0) {
                throw new IllegalStateException("Thuốc '" + drugName + "' không đủ tồn kho khả dụng tại chi nhánh "
                        + branch.getBranchName() + " (Tồn còn hạn: " + totalAvailable.stripTrailingZeros().toPlainString()
                        + " " + unit + ", Yêu cầu kê: " + requestedQty.stripTrailingZeros().toPlainString() + " " + unit + ").");
            }

            BigDecimal remainingToDeduct = requestedQty;
            for (InventoryBatch batch : availableBatches) {
                if (remainingToDeduct.compareTo(BigDecimal.ZERO) <= 0) break;
                BigDecimal batchQty = batch.getQtyOnHand() != null ? batch.getQtyOnHand() : BigDecimal.ZERO;
                if (batchQty.compareTo(BigDecimal.ZERO) <= 0) continue;

                BigDecimal take = batchQty.min(remainingToDeduct);
                BigDecimal after = batchQty.subtract(take);
                batch.setQtyOnHand(after);
                if (after.compareTo(BigDecimal.ZERO) <= 0) {
                    batch.setStatus(BatchStatus.OUT_OF_STOCK);
                }
                inventoryBatchRepository.save(batch);
                remainingToDeduct = remainingToDeduct.subtract(take);

                String itemNote = "Xuất FEFO đơn " + prescription.getPrescriptionCode() + " - Lô: " + batch.getBatchNumber()
                        + (batch.getExpiryDate() != null ? " (HSD: " + batch.getExpiryDate().format(DATE_FORMATTER) + ")" : "");
                StockMovement mov = new StockMovement();
                mov.setMovementCode(issueCode);
                mov.setMovementType(StockMovementType.PRESCRIPTION_DISPENSE);
                mov.setBranch(branch);
                mov.setItem(item);
                mov.setBatch(batch);
                mov.setReferenceType("PRESCRIPTION");
                mov.setReferenceId(prescription.getPrescriptionId());
                mov.setQtyChange(take.negate());
                mov.setQtyBalanceAfter(after);
                mov.setUnitCost(batch.getImportUnitCost() != null ? batch.getImportUnitCost() : BigDecimal.ZERO);
                mov.setPerformedBy(performedBy);
                mov.setNotes(StockMovementNoteCodec.encodeIssueMeta(issueReason, prescription.getPrescriptionCode(), notes, itemNote));
                mov.setMovementAt(now);
                StockMovement saved = stockMovementRepository.saveAndFlush(mov);
                movements.add(saved != null ? saved : mov);
            }

            if (remainingToDeduct.compareTo(BigDecimal.ZERO) > 0) {
                throw new IllegalStateException("Không thể phân bổ đủ số lượng FEFO cho thuốc '" + drugName + "'.");
            }
        }

        return movements;
    }

    private void restoreAllDeductedStockForPrescription(PrescriptionEntryVO prescription, String reason) {
        List<StockMovement> history = stockMovementRepository.findByReferenceWithDetails("PRESCRIPTION", prescription.getPrescriptionId());
        if (history == null || history.isEmpty()) {
            return;
        }
        // Số lượng ròng đã xuất theo batchId = -SUM(qtyChange) (vì xuất âm, hoàn dương)
        Map<Long, BigDecimal> netOutByBatchId = new LinkedHashMap<>();
        Map<Long, InventoryItem> itemByBatchId = new HashMap<>();
        for (StockMovement m : history) {
            if (m.getBatch() == null || m.getBatch().getBatchId() == null || m.getQtyChange() == null) continue;
            if (m.getMovementType() != StockMovementType.PRESCRIPTION_DISPENSE
                    && m.getMovementType() != StockMovementType.ADJUSTMENT) {
                continue;
            }
            Long batchId = m.getBatch().getBatchId();
            netOutByBatchId.merge(batchId, m.getQtyChange().negate(), BigDecimal::add);
            itemByBatchId.putIfAbsent(batchId, m.getItem());
        }

        Branch branch = prescription.getBranch();
        StaffProfile issuer = prescription.getDoctor();
        User performedBy = issuer != null ? issuer.getUser() : null;
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        String returnCode = generateUniqueIssueCode();

        for (Map.Entry<Long, BigDecimal> entry : netOutByBatchId.entrySet()) {
            BigDecimal netQty = entry.getValue();
            if (netQty == null || netQty.compareTo(BigDecimal.ZERO) <= 0) continue;

            Long batchId = entry.getKey();
            InventoryBatch batch = inventoryBatchRepository.findByIdForUpdate(batchId).orElse(null);
            if (batch == null) continue;

            BigDecimal curRem = batch.getQtyOnHand() != null ? batch.getQtyOnHand() : BigDecimal.ZERO;
            BigDecimal nextRem = curRem.add(netQty);
            batch.setQtyOnHand(nextRem);
            if (batch.getStatus() == BatchStatus.OUT_OF_STOCK) {
                batch.setStatus(batch.getExpiryDate() != null && batch.getExpiryDate().isBefore(today)
                        ? BatchStatus.EXPIRED : BatchStatus.ACTIVE);
            }
            inventoryBatchRepository.save(batch);

            InventoryItem item = batch.getItem() != null ? batch.getItem() : itemByBatchId.get(batchId);
            StockMovement ret = new StockMovement();
            ret.setMovementCode(returnCode);
            ret.setMovementType(StockMovementType.ADJUSTMENT);
            ret.setBranch(branch);
            ret.setItem(item);
            ret.setBatch(batch);
            ret.setReferenceType("PRESCRIPTION");
            ret.setReferenceId(prescription.getPrescriptionId());
            ret.setQtyChange(netQty);
            ret.setQtyBalanceAfter(nextRem);
            ret.setUnitCost(batch.getImportUnitCost() != null ? batch.getImportUnitCost() : BigDecimal.ZERO);
            ret.setPerformedBy(performedBy);
            ret.setNotes(StockMovementNoteCodec.encodeIssueMeta(
                    reason, prescription.getPrescriptionCode(),
                    "Hoàn kho tự động - Đơn thuốc: " + prescription.getPrescriptionCode(),
                    "Hoàn về lô " + batch.getBatchNumber() + " từ đơn " + prescription.getPrescriptionCode()));
            ret.setMovementAt(now);
            stockMovementRepository.saveAndFlush(ret);
        }
    }

    private void returnPartialStockForPrescription(
            PrescriptionEntryVO prescription,
            Branch branch,
            StaffProfile issuer,
            TreeMap<Long, BigDecimal> qtyToReturnByItem,
            String reason) {
        List<StockMovement> history = stockMovementRepository.findByReferenceWithDetails("PRESCRIPTION", prescription.getPrescriptionId());
        Map<Long, LinkedHashMap<Long, BigDecimal>> netOutByItemAndBatch = new HashMap<>();
        if (history != null) {
            for (StockMovement m : history) {
                if (m.getItem() == null || m.getBatch() == null || m.getQtyChange() == null) continue;
                if (m.getMovementType() != StockMovementType.PRESCRIPTION_DISPENSE
                        && m.getMovementType() != StockMovementType.ADJUSTMENT) {
                    continue;
                }
                Long itemId = m.getItem().getItemId();
                Long batchId = m.getBatch().getBatchId();
                netOutByItemAndBatch.computeIfAbsent(itemId, k -> new LinkedHashMap<>())
                        .merge(batchId, m.getQtyChange().negate(), BigDecimal::add);
            }
        }

        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        User performedBy = issuer != null ? issuer.getUser() : null;
        String returnCode = generateUniqueIssueCode();

        for (Map.Entry<Long, BigDecimal> entry : qtyToReturnByItem.entrySet()) {
            Long itemId = entry.getKey();
            BigDecimal needReturn = entry.getValue();
            if (needReturn == null || needReturn.compareTo(BigDecimal.ZERO) <= 0) continue;

            LinkedHashMap<Long, BigDecimal> batchNets = netOutByItemAndBatch.getOrDefault(itemId, new LinkedHashMap<>());
            List<Long> batchIdsDesc = new ArrayList<>(batchNets.keySet());
            Collections.reverse(batchIdsDesc);

            for (Long batchId : batchIdsDesc) {
                if (needReturn.compareTo(BigDecimal.ZERO) <= 0) break;
                BigDecimal maxReturnable = batchNets.getOrDefault(batchId, BigDecimal.ZERO);
                if (maxReturnable.compareTo(BigDecimal.ZERO) <= 0) continue;

                InventoryBatch batch = inventoryBatchRepository.findByIdForUpdate(batchId).orElse(null);
                if (batch == null) continue;

                BigDecimal giveBack = maxReturnable.min(needReturn);
                BigDecimal curRem = batch.getQtyOnHand() != null ? batch.getQtyOnHand() : BigDecimal.ZERO;
                BigDecimal nextRem = curRem.add(giveBack);
                batch.setQtyOnHand(nextRem);
                if (batch.getStatus() == BatchStatus.OUT_OF_STOCK) {
                    batch.setStatus(batch.getExpiryDate() != null && batch.getExpiryDate().isBefore(today)
                            ? BatchStatus.EXPIRED : BatchStatus.ACTIVE);
                }
                inventoryBatchRepository.save(batch);
                needReturn = needReturn.subtract(giveBack);

                StockMovement ret = new StockMovement();
                ret.setMovementCode(returnCode);
                ret.setMovementType(StockMovementType.ADJUSTMENT);
                ret.setBranch(branch);
                ret.setItem(batch.getItem());
                ret.setBatch(batch);
                ret.setReferenceType("PRESCRIPTION");
                ret.setReferenceId(prescription.getPrescriptionId());
                ret.setQtyChange(giveBack);
                ret.setQtyBalanceAfter(nextRem);
                ret.setUnitCost(batch.getImportUnitCost() != null ? batch.getImportUnitCost() : BigDecimal.ZERO);
                ret.setPerformedBy(performedBy);
                ret.setNotes(StockMovementNoteCodec.encodeIssueMeta(
                        reason, prescription.getPrescriptionCode(),
                        "Hoàn kho điều chỉnh sửa đơn " + prescription.getPrescriptionCode(),
                        "Hoàn về lô " + batch.getBatchNumber() + " do giảm số lượng đơn " + prescription.getPrescriptionCode()));
                ret.setMovementAt(now);
                stockMovementRepository.saveAndFlush(ret);
            }
        }
    }

    private void validatePatientAllergySafety(PatientProfile patient, PrescriptionRequestDTO request) {
        if (patient == null || Boolean.TRUE.equals(request.getConfirmAllergyWarning())) return;
        String rawDetails = patient.getAllergyDetails() != null ? patient.getAllergyDetails().trim() : "";
        String normalized = rawDetails.toLowerCase();
        boolean hasBenignNoneText = normalized.isEmpty()
                || normalized.equals("không") || normalized.equals("khong")
                || normalized.equals("không có") || normalized.equals("chưa ghi nhận")
                || normalized.equals("none") || normalized.equals("no");
        boolean hasAllergyFlag = Boolean.TRUE.equals(patient.getHasAllergies()) || !hasBenignNoneText;
        if (!hasAllergyFlag) return;
        String desc = !hasBenignNoneText ? rawDetails : "Đã đánh dấu có tiền sử dị ứng trong hồ sơ";
        throw new IllegalArgumentException(
                "Cảnh báo dị ứng: Bệnh nhân có tiền sử dị ứng (" + desc + "). Vui lòng kiểm tra kỹ hoạt chất và xác nhận trước khi kê đơn!");
    }

    private void validateDoctorForPrescription(StaffProfile doctor, Visit visit, Branch targetBranch) {
        if (doctor.getStatus() != StaffStatus.ACTIVE) {
            throw new IllegalArgumentException("Bác sĩ kê đơn hiện không ở trạng thái hoạt động.");
        }
        if (doctor.getUser() != null && Boolean.FALSE.equals(doctor.getUser().getIsActive())) {
            throw new IllegalArgumentException("Tài khoản bác sĩ kê đơn đã bị khóa.");
        }
        if (visit != null && visit.getPrimaryDoctor() != null
                && doctor.getStaffId().equals(visit.getPrimaryDoctor().getStaffId())) {
            return;
        }
        if (visit != null && visit.hasActiveCoverGrantForDoctor(doctor.getStaffId(), LocalDateTime.now())) {
            return;
        }
        Long branchId = targetBranch != null ? targetBranch.getBranchId() : null;
        if (branchId == null) return;
        boolean hasBranchMetadata = false;
        if (doctor.getUser() != null && doctor.getUser().getBranch() != null) {
            hasBranchMetadata = true;
            if (branchId.equals(doctor.getUser().getBranch().getBranchId())) return;
        }
        Set<Long> branchIds = doctor.getActiveBranchIds();
        if (!branchIds.isEmpty()) {
            hasBranchMetadata = true;
            if (branchIds.contains(branchId)) return;
        }
        if (hasBranchMetadata) {
            throw new IllegalArgumentException("Bác sĩ kê đơn không thuộc chi nhánh của ca khám.");
        }
    }

    private void assertPrescriptionMutableForEditOrCancel(PrescriptionEntryVO prescription, String actionVerb) {
        com.cvdcms.util.EmrStatePolicy.assertMutableVisitAndEmr(
                prescription.getVisit(),
                "Bệnh án lâm sàng đã khóa bất biến. Không thể " + actionVerb + " đơn thuốc");

        if (prescription.getStatus() == PrescriptionStatus.CLINIC_PURCHASE_PARTIAL
                || prescription.getStatus() == PrescriptionStatus.CLINIC_PURCHASE_COMPLETED
                || prescription.getStatus() == PrescriptionStatus.DISPENSED) {
            throw new IllegalStateException("Đơn thuốc đã phát sinh mua/xuất/cấp phát tại phòng khám, không thể " + actionVerb + ".");
        }
        boolean anyBought = prescription.getItems() != null && prescription.getItems().stream()
                .anyMatch(it -> it.getBoughtQuantity() != null && it.getBoughtQuantity().compareTo(BigDecimal.ZERO) > 0);
        if (anyBought) {
            throw new IllegalStateException("Đơn thuốc đã có dòng thuốc được lập hóa đơn/xuất bán, không thể " + actionVerb + ".");
        }
        assertNotReferencedByActiveInvoices(prescription);
    }

    private String generateUniquePrescriptionCode() {
        String datePart = LocalDate.now().format(DateTimeFormatter.ofPattern("yyMMdd"));
        String randPart = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        return "DT" + datePart + "-" + randPart;
    }

    private String generateUniqueIssueCode() {
        String datePart = LocalDate.now().format(DateTimeFormatter.ofPattern("yyMMdd"));
        String randPart = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        return "PX" + datePart + "-" + randPart;
    }

    private void buildAndValidatePrescriptionItems(
            PrescriptionEntryVO prescription,
            List<PrescriptionItemRequestDTO> itemDTOs,
            TreeMap<Long, BigDecimal> requestedQtyByItem,
            Map<Long, InventoryItem> itemById,
            Map<Long, String> drugNameByItem) {
        for (PrescriptionItemRequestDTO itemDTO : itemDTOs) {
            if (itemDTO == null) continue;
            if (itemDTO.getMedicationId() == null && (itemDTO.getDrugName() == null || itemDTO.getDrugName().trim().isEmpty())) {
                continue;
            }
            if (itemDTO.getQuantity() == null || itemDTO.getQuantity().compareTo(BigDecimal.ONE) < 0) {
                throw new IllegalArgumentException("Số lượng thuốc kê đơn phải lớn hơn hoặc bằng 1!");
            }
            if (itemDTO.getQuantity().stripTrailingZeros().scale() > 0) {
                throw new IllegalArgumentException("Số lượng thuốc kê đơn phải là số nguyên!");
            }
            if (itemDTO.getQuantity().compareTo(BigDecimal.valueOf(1000)) > 0) {
                throw new IllegalArgumentException("Số lượng thuốc kê đơn tối đa 1000!");
            }

            InventoryItem med = null;
            if (itemDTO.getMedicationId() != null) {
                med = inventoryItemRepository.findById(itemDTO.getMedicationId())
                        .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thuốc trong danh mục ID: " + itemDTO.getMedicationId()));
                if (Boolean.FALSE.equals(med.getIsActive())) {
                    throw new IllegalStateException("Thuốc '" + med.getItemName() + "' đã ngừng sử dụng trong danh mục.");
                }
            }

            PrescriptionItemVO item = new PrescriptionItemVO();
            item.setPrescription(prescription);
            item.setMedication(med);
            item.setDrugName(
                    (itemDTO.getDrugName() != null && !itemDTO.getDrugName().trim().isEmpty())
                            ? itemDTO.getDrugName().trim()
                            : (med != null ? med.getItemName() : "")
            );
            item.setDosage(
                    (itemDTO.getDosage() != null && !itemDTO.getDosage().trim().isEmpty())
                            ? itemDTO.getDosage().trim()
                            : "Theo chỉ dẫn"
            );
            item.setDurationDays(
                    (itemDTO.getDurationDays() != null && itemDTO.getDurationDays() > 0)
                            ? itemDTO.getDurationDays()
                            : 5
            );
            item.setQuantity(itemDTO.getQuantity());
            item.setUnit(
                    (itemDTO.getUnit() != null && !itemDTO.getUnit().trim().isEmpty())
                            ? itemDTO.getUnit().trim()
                            : (med != null && med.getBaseUnit() != null && !med.getBaseUnit().isBlank() ? med.getBaseUnit() : "Viên")
            );
            item.setUsageInstruction(
                    (itemDTO.getUsageInstruction() != null && !itemDTO.getUsageInstruction().trim().isEmpty())
                            ? itemDTO.getUsageInstruction().trim()
                            : (med != null && med.getUsageInstruction() != null && !med.getUsageInstruction().isBlank()
                                    ? med.getUsageInstruction() : "Uống sau khi ăn")
            );

            if (itemDTO.getUnitPrice() != null && itemDTO.getUnitPrice().compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Đơn giá thuốc không được âm!");
            }
            BigDecimal unitPrice = (med != null && med.getSellingPrice() != null)
                    ? med.getSellingPrice()
                    : (itemDTO.getUnitPrice() != null ? itemDTO.getUnitPrice() : BigDecimal.ZERO);
            item.setUnitPrice(unitPrice);

            prescription.getItems().add(item);

            if (med != null && med.getItemId() != null) {
                Long itemId = med.getItemId();
                requestedQtyByItem.merge(itemId, item.getQuantity(), BigDecimal::add);
                itemById.put(itemId, med);
                drugNameByItem.putIfAbsent(itemId, med.getItemName());
            }
        }
    }

    private void assertNotReferencedByActiveInvoices(PrescriptionEntryVO prescription) {
        Long prescriptionId = prescription.getPrescriptionId();
        if (prescriptionId == null) return;
        if (invoiceRepository != null && prescription.getPatientProfile() != null) {
            List<Invoice> activeInvoices = invoiceRepository.findByPatientProfile_ProfileIdAndStatusNotOrderByIssuedAtDesc(
                    prescription.getPatientProfile().getProfileId(),
                    InvoiceStatus.CANCELLED
            );
            if (activeInvoices != null) {
                for (Invoice inv : activeInvoices) {
                    if (prescriptionId.equals(inv.getPrescriptionId())) {
                        throw new IllegalStateException("Đơn thuốc đã được lập hóa đơn, không thể xóa.");
                    }
                }
            }
        }
    }

    private void cancelOpenLinkedCareTasks(PrescriptionEntryVO prescription, String reason) {
        Long prescriptionId = prescription != null ? prescription.getPrescriptionId() : null;
        if (prescriptionId == null || crmTaskRepository == null || prescription.getPatientProfile() == null) {
            return;
        }
        List<CrmTask> patientTasks = crmTaskRepository.findByPatientProfileIdAndTypesWithDetails(
                prescription.getPatientProfile().getProfileId(), CrmTaskRepository.CUSTOMER_CARE_TYPES);
        if (patientTasks == null || patientTasks.isEmpty()) {
            return;
        }
        String sysNote = "[Hệ thống] Đơn thuốc " + prescription.getPrescriptionCode() + " đã hủy"
                + (reason != null && !reason.isBlank() ? " (" + reason.trim() + ")" : "") + ".";
        for (CrmTask t : patientTasks) {
            if (prescriptionId.equals(t.getPrescriptionId())
                    && t.getCareTaskType() == CustomerCareTaskType.MEDICATION_REMINDER
                    && t.getCareStatus() != CustomerCareTaskStatus.COMPLETED
                    && t.getCareStatus() != CustomerCareTaskStatus.CANCELLED) {
                t.setCareStatus(CustomerCareTaskStatus.CANCELLED);
                String existing = t.getNotes();
                t.setNotes(existing == null || existing.isBlank() ? sysNote : existing + "\n" + sysNote);
                crmTaskRepository.save(t);
            }
        }
    }

    private void deleteLinkedCareTasks(PrescriptionEntryVO prescription) {
        Long prescriptionId = prescription.getPrescriptionId();
        if (prescriptionId == null) return;
        if (crmTaskRepository != null && prescription.getPatientProfile() != null) {
            List<CrmTask> patientTasks = crmTaskRepository.findByPatientProfileIdAndTypesWithDetails(
                    prescription.getPatientProfile().getProfileId(), CrmTaskRepository.CUSTOMER_CARE_TYPES);
            if (patientTasks != null && !patientTasks.isEmpty()) {
                List<CrmTask> toDelete = patientTasks.stream()
                        .filter(t -> prescriptionId.equals(t.getPrescriptionId()))
                        .collect(Collectors.toList());
                if (!toDelete.isEmpty()) {
                    crmTaskRepository.deleteAll(toDelete);
                    crmTaskRepository.flush();
                }
            }
        }
    }

    private PrescriptionResponseDTO mapToPrescriptionResponseDTO(PrescriptionEntryVO p) {
        PatientProfile patient = p.getPatientProfile();
        StaffProfile doctor = p.getDoctor();
        Branch branch = p.getBranch();
        Visit visit = p.getVisit();

        Integer age = null;
        String dobStr = null;
        if (patient != null && patient.getDob() != null) {
            age = Period.between(patient.getDob(), LocalDate.now()).getYears();
            dobStr = patient.getDob().format(DATE_FORMATTER);
        }

        List<PrescriptionItemResponseDTO> itemDTOs = new ArrayList<>();
        BigDecimal totalPrescAmount = BigDecimal.ZERO;
        if (p.getItems() != null) {
            for (PrescriptionItemVO it : p.getItems()) {
                BigDecimal uPrice = (it.getUnitPrice() != null && it.getUnitPrice().compareTo(BigDecimal.ZERO) > 0)
                        ? it.getUnitPrice()
                        : getEstimatedPriceForDrug(it.getDrugName());
                BigDecimal qty = (it.getQuantity() != null && it.getQuantity().compareTo(BigDecimal.ZERO) > 0)
                        ? it.getQuantity()
                        : BigDecimal.ONE;
                BigDecimal fPrice = uPrice.multiply(qty);
                totalPrescAmount = totalPrescAmount.add(fPrice);

                BigDecimal bought = it.getBoughtQuantity() != null ? it.getBoughtQuantity() : BigDecimal.ZERO;
                BigDecimal rem = it.getRemainingQuantity();

                itemDTOs.add(PrescriptionItemResponseDTO.builder()
                        .itemId(it.getItemId())
                        .medicationId(it.getMedication() != null ? it.getMedication().getItemId() : it.getMedicationId())
                        .drugName(it.getDrugName())
                        .dosage(it.getDosage())
                        .durationDays(it.getDurationDays())
                        .quantity(it.getQuantity())
                        .boughtQuantity(bought)
                        .remainingQuantity(rem)
                        .unit(it.getUnit())
                        .usageInstruction(it.getUsageInstruction())
                        .unitPrice(uPrice)
                        .finalPrice(fPrice)
                        .build());
            }
        }

        String statusName = p.getStatus() != null ? p.getStatus().name() : "PENDING";
        String statusDisplay = switch (statusName) {
            case "EXTERNAL_PURCHASE" -> "Tự mua ngoài";
            case "CLINIC_PURCHASE_PARTIAL" -> "Đã mua 1 phần";
            case "CLINIC_PURCHASE_COMPLETED" -> "Đã mua đủ tại PK";
            case "DISPENSED" -> "Đã cấp phát";
            case "CANCELLED" -> "Đã hủy";
            default -> p.isInventoryDeducted() ? "Đã xuất kho theo đơn" : "Chờ kế toán xử lý";
        };

        String latestIssueCode = null;
        if (p.getPrescriptionId() != null) {
            List<StockMovement> movements = stockMovementRepository.findByReferenceWithDetails("PRESCRIPTION", p.getPrescriptionId());
            if (movements != null) {
                for (int i = movements.size() - 1; i >= 0; i--) {
                    if (movements.get(i).getMovementType() == StockMovementType.PRESCRIPTION_DISPENSE
                            && movements.get(i).getQtyChange() != null
                            && movements.get(i).getQtyChange().compareTo(BigDecimal.ZERO) < 0) {
                        latestIssueCode = movements.get(i).getMovementCode();
                        break;
                    }
                }
            }
        }

        return PrescriptionResponseDTO.builder()
                .prescriptionId(p.getPrescriptionId())
                .prescriptionCode(p.getPrescriptionCode())
                .visitId(visit != null ? visit.getVisitId() : null)
                .visitCode(visit != null ? visit.getVisitCode() : null)
                .patientId(patient != null ? patient.getProfileId() : null)
                .patientCode(patient != null ? patient.getPatientCode() : null)
                .patientName(patient != null ? patient.getFullName() : null)
                .gender(patient != null ? patient.getGender() : null)
                .dob(dobStr)
                .age(age)
                .phoneNumber(patient != null ? patient.getPhoneNumber() : null)
                .address(patient != null ? patient.getAddress() : null)
                .doctorId(doctor != null ? doctor.getStaffId() : null)
                .doctorName(doctor != null ? doctor.getFullName() : null)
                .doctorTitle(doctor != null ? doctor.getPositionTitle() : "Bác sĩ điều trị")
                .branchName(branch != null ? branch.getBranchName() : "Nha khoa Quốc tế DCMS")
                .branchAddress(branch != null ? branch.getAddress() : "Hà Nội / TP.HCM")
                .branchPhone(branch != null ? branch.getPhone() : "1900 1234")
                .diagnosisText(p.getDiagnosisText())
                .adviceNotes(p.getAdviceNotes())
                .followupDate(p.getFollowupDate() != null ? p.getFollowupDate().format(DATE_FORMATTER) : null)
                .createdAt(p.getCreatedAt() != null ? p.getCreatedAt().format(DATE_TIME_FORMATTER) : null)
                .totalAmount(totalPrescAmount)
                .status(statusName)
                .statusDisplay(statusDisplay)
                .purchaseChoice(p.getPurchaseChoice() != null ? p.getPurchaseChoice().name() : null)
                .choiceNote(p.getChoiceNote())
                .handledByName(p.getHandledBy() != null ? p.getHandledBy().getFullName() : null)
                .handledAt(p.getHandledAt() != null ? p.getHandledAt().format(DATE_TIME_FORMATTER) : null)
                .inventoryDeducted(p.isInventoryDeducted())
                .stockIssueCode(latestIssueCode)
                .items(itemDTOs)
                .build();
    }

    private BigDecimal getEstimatedPriceForDrug(String drugName) {
        if (drugName == null || drugName.trim().isEmpty()) return BigDecimal.valueOf(5000);
        String lower = drugName.toLowerCase();
        if (lower.contains("augmentin") || lower.contains("amoxicillin clavulanate")) return BigDecimal.valueOf(22000);
        if (lower.contains("kin") || lower.contains("súc miệng") || lower.contains("suc mieng")) return BigDecimal.valueOf(130000);
        if (lower.contains("ibuprofen")) return BigDecimal.valueOf(3500);
        if (lower.contains("alphachymotrypsin") || lower.contains("chymo")) return BigDecimal.valueOf(3500);
        if (lower.contains("paracetamol") || lower.contains("panadol") || lower.contains("efferalgan")) return BigDecimal.valueOf(2500);
        if (lower.contains("rodogyl") || lower.contains("spiramycin")) return BigDecimal.valueOf(7000);
        if (lower.contains("amoxicillin")) return BigDecimal.valueOf(3000);
        if (lower.contains("cefuroxim") || lower.contains("zinnat")) return BigDecimal.valueOf(18000);
        if (lower.contains("prednisolon") || lower.contains("medrol")) return BigDecimal.valueOf(4000);
        if (lower.contains("gaviscon")) return BigDecimal.valueOf(12000);
        return BigDecimal.valueOf(5000);
    }
}
