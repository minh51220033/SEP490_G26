package com.cvdcms.service.impl;

import com.cvdcms.DTO.StockIssueCreateDTO;
import com.cvdcms.DTO.StockIssueResponseDTO;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.repository.*;
import com.cvdcms.service.BranchAccessService;
import com.cvdcms.service.StockIssueService;
import com.cvdcms.util.StockMovementNoteCodec;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class StockIssueServiceImpl implements StockIssueService {

    private static final AtomicLong CODE_SEQ = new AtomicLong(System.currentTimeMillis());

    private final BranchRepository branchRepository;
    private final InventoryItemRepository inventoryItemRepository;
    private final InventoryBatchRepository batchRepository;
    private final StockMovementRepository stockMovementRepository;
    private final StaffProfileRepository staffRepository;
    private final UserRepository userRepository;
    private final BranchAccessService accessService;

    public StockIssueServiceImpl(
            BranchRepository branchRepository,
            InventoryItemRepository inventoryItemRepository,
            InventoryBatchRepository batchRepository,
            StockMovementRepository stockMovementRepository,
            StaffProfileRepository staffRepository,
            UserRepository userRepository,
            BranchAccessService accessService) {
        this.branchRepository = branchRepository;
        this.inventoryItemRepository = inventoryItemRepository;
        this.batchRepository = batchRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.staffRepository = staffRepository;
        this.userRepository = userRepository;
        this.accessService = accessService;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public StockIssueResponseDTO create(StockIssueCreateDTO dto, Long userId) {
        if (dto == null || dto.getBranchId() == null || dto.getBranchId() <= 0) {
            bad("Chi nhánh xuất không hợp lệ.");
        }
        if (!accessService.canAccessBranch(userId, dto.getBranchId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xuất/điều chuyển kho tại chi nhánh này.");
        }
        if (dto.getItems() == null || dto.getItems().isEmpty()) {
            bad("Phiếu phải có ít nhất một dòng vật tư.");
        }

        StockIssueType type = parseIssueType(dto.getIssueType());
        if (type == StockIssueType.PRESCRIPTION_OUT || type == StockIssueType.PRESCRIPTION_RETURN) {
            bad("Loại phiếu xuất theo đơn thuốc chỉ được tạo tự động từ luồng kê đơn/hóa đơn (chỉ chấp nhận INTERNAL_USE, TRANSFER, DISCARD_EXPIRED, OTHER).");
        }
        LocalDate today = LocalDate.now();
        LocalDate issueDate = dto.getIssueDate() == null ? today : dto.getIssueDate();
        if (issueDate.isAfter(today)) {
            bad("Ngày lập phiếu không được ở tương lai.");
        }

        String issueReason = trimToNull(dto.getIssueReason());
        if (type == StockIssueType.OTHER) {
            if (issueReason == null) {
                bad("Vui lòng nhập lý do xuất kho khi chọn loại xuất kho là Mục đích khác.");
            }
            if (issueReason.length() > 255) {
                bad("Lý do xuất kho tối đa 255 ký tự.");
            }
        } else {
            issueReason = null;
        }

        String notes = trimToNull(dto.getNotes());
        if (notes != null && notes.length() > 255) {
            bad("Ghi chú phiếu tối đa 255 ký tự.");
        }

        Branch sourceBranch = branchRepository.findById(dto.getBranchId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy chi nhánh nguồn."));
        if (!Boolean.TRUE.equals(sourceBranch.getIsActive())) {
            bad("Chi nhánh nguồn đã ngừng hoạt động.");
        }

        Branch destinationBranch = null;
        if (type == StockIssueType.TRANSFER) {
            if (dto.getDestinationBranchId() == null || dto.getDestinationBranchId() <= 0) {
                bad("Vui lòng chọn chi nhánh đích khi điều chuyển kho.");
            }
            if (dto.getDestinationBranchId().equals(sourceBranch.getBranchId())) {
                bad("Chi nhánh đích phải khác chi nhánh nguồn.");
            }
            destinationBranch = branchRepository.findById(dto.getDestinationBranchId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy chi nhánh đích."));
            if (!Boolean.TRUE.equals(destinationBranch.getIsActive())) {
                bad("Chi nhánh đích đã ngừng hoạt động.");
            }
        }

        StaffProfile issuer = resolveOrCreateStaffProfile(userId, sourceBranch);
        User performedBy = issuer.getUser() != null
                ? issuer.getUser()
                : (userId != null ? userRepository.findById(userId).orElse(null) : null);

        String issueCode = generateUniqueIssueCode(type == StockIssueType.TRANSFER ? "DC" : "PX");
        LocalDateTime movementAt = issueDate.equals(today) ? LocalDateTime.now() : issueDate.atTime(LocalTime.NOON);

        List<StockMovement> outMovements = new ArrayList<>();
        List<StockMovement> inMovements = new ArrayList<>();

        Map<Long, InventoryBatch> sourceBatchCache = new HashMap<>();
        Map<String, InventoryBatch> destBatchCache = new HashMap<>();
        Set<Long> autoBatchMaterialIdsInVoucher = new HashSet<>();
        Set<Long> anyMaterialIdsInVoucher = new HashSet<>();
        Set<String> explicitMaterialBatchesInVoucher = new HashSet<>();

        // Sắp xếp thứ tự khóa xác định theo (materialId, batchId) nhằm ngăn deadlock AB-BA khi nhiều phiếu xuất đồng thời
        List<StockIssueCreateDTO.Item> orderedItems = new ArrayList<>(dto.getItems());
        orderedItems.sort(Comparator
                .comparing((StockIssueCreateDTO.Item it) -> it != null && it.getMaterialId() != null ? it.getMaterialId() : Long.MAX_VALUE)
                .thenComparing(it -> it != null && it.getBatchId() != null ? it.getBatchId() : Long.MAX_VALUE));

        for (StockIssueCreateDTO.Item input : orderedItems) {
            if (input == null || input.getMaterialId() == null || input.getMaterialId() <= 0) {
                bad("Vật tư không hợp lệ.");
            }
            if (input.getQuantity() == null || input.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                bad("Số lượng xuất phải lớn hơn 0.");
            }

            BigDecimal requestedQty = input.getQuantity().setScale(2, RoundingMode.HALF_UP);
            String itemNote = trimToNull(input.getNotes());
            if (itemNote != null && itemNote.length() > 255) {
                bad("Ghi chú dòng vật tư tối đa 255 ký tự.");
            }

            InventoryItem item = inventoryItemRepository.findById(input.getMaterialId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                            "Không tìm thấy vật tư ID " + input.getMaterialId()));

            Long matId = item.getItemId();
            Long reqBatchId = (input.getBatchId() != null && input.getBatchId() > 0) ? input.getBatchId() : null;
            if (reqBatchId == null) {
                if (!anyMaterialIdsInVoucher.add(matId)) {
                    bad("Vật tư " + item.getItemCode() + " (" + item.getItemName()
                            + ") bị chọn trùng lặp trong cùng phiếu. Vui lòng gộp số lượng vào cùng một dòng.");
                }
                autoBatchMaterialIdsInVoucher.add(matId);
            } else {
                if (autoBatchMaterialIdsInVoucher.contains(matId)) {
                    bad("Vật tư " + item.getItemCode() + " (" + item.getItemName()
                            + ") đã có dòng xuất tự động theo FEFO trong phiếu. Không thể chọn trùng vật tư này.");
                }
                String matBatchKey = matId + "::" + reqBatchId;
                if (!explicitMaterialBatchesInVoucher.add(matBatchKey)) {
                    bad("Vật tư " + item.getItemCode() + " (" + item.getItemName()
                            + ") bị chọn trùng cùng một lô trong phiếu. Vui lòng gộp số lượng.");
                }
                anyMaterialIdsInVoucher.add(matId);
            }

            String encodedNote = StockMovementNoteCodec.encodeIssueMeta(issueReason, null, notes, itemNote);
            StockMovementType movType = (type == StockIssueType.TRANSFER) ? StockMovementType.TRANSFER_OUT : StockMovementType.ISSUE;
            String refType = (type == StockIssueType.TRANSFER) ? "TRANSFER_BRANCH" : type.name();
            Long refId = (type == StockIssueType.TRANSFER && destinationBranch != null) ? destinationBranch.getBranchId() : null;

            if (reqBatchId != null) {
                InventoryBatch batch = sourceBatchCache.get(reqBatchId);
                if (batch == null) {
                    batch = batchRepository.findByIdForUpdate(reqBatchId)
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                                    "Không tìm thấy lô vật tư ID " + reqBatchId));
                }

                if (!batch.getBranch().getBranchId().equals(sourceBranch.getBranchId())
                        || !batch.getItem().getItemId().equals(item.getItemId())) {
                    bad("Lô " + batch.getBatchNumber() + " không thuộc vật tư hoặc chi nhánh đã chọn.");
                }

                if (batch.getStatus() == BatchStatus.LOCKED || batch.getStatus() == BatchStatus.RECALLED) {
                    bad("Lô " + batch.getBatchNumber() + " đang ở trạng thái " + batch.getStatus().name()
                            + ", không thể xuất kho hoặc điều chuyển.");
                }

                if ((type == StockIssueType.INTERNAL_USE
                        || type == StockIssueType.TRANSFER
                        || type == StockIssueType.OTHER)
                        && batch.getExpiryDate() != null
                        && batch.getExpiryDate().isBefore(today)) {
                    bad("Lô " + batch.getBatchNumber() + " của vật tư " + item.getItemCode()
                            + " đã hết hạn (" + batch.getExpiryDate()
                            + "). Không được xuất sử dụng, mục đích khác hoặc điều chuyển lô hết hạn.");
                }

                if (batch.getQtyOnHand().compareTo(requestedQty) < 0) {
                    bad("Số lượng xuất (" + requestedQty + ") vượt quá tồn khả dụng của lô "
                            + batch.getBatchNumber() + " (Còn lại: " + batch.getQtyOnHand() + ").");
                }

                batch = deductFromBatch(batch, requestedQty, today);
                sourceBatchCache.put(batch.getBatchId(), batch);

                outMovements.add(buildMovement(issueCode, movType, sourceBranch, item, batch,
                        refType, refId, requestedQty.negate(), batch.getQtyOnHand(),
                        batch.getImportUnitCost(), performedBy, encodedNote, movementAt));

                if (type == StockIssueType.TRANSFER && destinationBranch != null) {
                    InventoryBatch destBatch = creditDestinationBranch(destinationBranch, item, batch, requestedQty, today, destBatchCache);
                    inMovements.add(buildMovement(issueCode, StockMovementType.TRANSFER_IN, destinationBranch, item, destBatch,
                            "TRANSFER_FROM_BRANCH", sourceBranch.getBranchId(), requestedQty, destBatch.getQtyOnHand(),
                            destBatch.getImportUnitCost(), performedBy, encodedNote, movementAt));
                }
            } else {
                List<InventoryBatch> candidateBatches;
                if (type == StockIssueType.DISCARD_EXPIRED) {
                    candidateBatches = batchRepository.findExpiredBatchesForUpdate(
                            sourceBranch.getBranchId(), item.getItemId(), today);
                } else {
                    candidateBatches = batchRepository.findAvailableBatchesFefoForUpdate(
                            sourceBranch.getBranchId(), item.getItemId(), today);
                }

                List<InventoryBatch> syncedCandidates = new ArrayList<>();
                if (candidateBatches != null) {
                    for (InventoryBatch b : candidateBatches) {
                        InventoryBatch cached = sourceBatchCache.get(b.getBatchId());
                        syncedCandidates.add(cached != null ? cached : b);
                    }
                }

                BigDecimal totalAvailableInBatches = syncedCandidates.stream()
                        .map(b -> b.getQtyOnHand() != null ? b.getQtyOnHand() : BigDecimal.ZERO)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

                if (totalAvailableInBatches.compareTo(requestedQty) < 0) {
                    if (type == StockIssueType.DISCARD_EXPIRED) {
                        bad("Tổng lượng tồn các lô đã hết hạn của vật tư " + item.getItemCode()
                                + " (" + totalAvailableInBatches + ") nhỏ hơn số lượng yêu cầu hủy (" + requestedQty
                                + "). Vui lòng chọn lô cụ thể nếu muốn hủy lô chưa hết hạn.");
                    } else {
                        bad("Vật tư " + item.getItemCode() + " (" + item.getItemName()
                                + ") không đủ tồn kho khả dụng tại chi nhánh (Hiện có: " + totalAvailableInBatches
                                + ", Yêu cầu: " + requestedQty + ").");
                    }
                }

                BigDecimal remainingToDeduct = requestedQty;
                for (InventoryBatch batch : syncedCandidates) {
                    if (remainingToDeduct.compareTo(BigDecimal.ZERO) <= 0) break;
                    BigDecimal avail = batch.getQtyOnHand() != null ? batch.getQtyOnHand() : BigDecimal.ZERO;
                    if (avail.compareTo(BigDecimal.ZERO) <= 0) continue;

                    BigDecimal alloc = remainingToDeduct.min(avail);
                    batch = deductFromBatch(batch, alloc, today);
                    sourceBatchCache.put(batch.getBatchId(), batch);

                    outMovements.add(buildMovement(issueCode, movType, sourceBranch, item, batch,
                            refType, refId, alloc.negate(), batch.getQtyOnHand(),
                            batch.getImportUnitCost(), performedBy, encodedNote, movementAt));

                    if (type == StockIssueType.TRANSFER && destinationBranch != null) {
                        InventoryBatch destBatch = creditDestinationBranch(destinationBranch, item, batch, alloc, today, destBatchCache);
                        inMovements.add(buildMovement(issueCode, StockMovementType.TRANSFER_IN, destinationBranch, item, destBatch,
                                "TRANSFER_FROM_BRANCH", sourceBranch.getBranchId(), alloc, destBatch.getQtyOnHand(),
                                destBatch.getImportUnitCost(), performedBy, encodedNote, movementAt));
                    }

                    remainingToDeduct = remainingToDeduct.subtract(alloc);
                }
            }
        }

        List<StockMovement> savedOuts = new ArrayList<>();
        for (StockMovement m : outMovements) {
            StockMovement saved = stockMovementRepository.save(m);
            savedOuts.add(saved != null ? saved : m);
        }
        for (StockMovement m : inMovements) {
            stockMovementRepository.save(m);
        }

        return toDetailDTO(savedOuts, destinationBranch, issuer.getFullName());
    }

    private StockMovement buildMovement(
            String code,
            StockMovementType type,
            Branch branch,
            InventoryItem item,
            InventoryBatch batch,
            String refType,
            Long refId,
            BigDecimal qtyChange,
            BigDecimal balanceAfter,
            BigDecimal unitCost,
            User performedBy,
            String notes,
            LocalDateTime movementAt) {
        StockMovement m = new StockMovement();
        m.setMovementCode(code);
        m.setMovementType(type);
        m.setBranch(branch);
        m.setItem(item);
        m.setBatch(batch);
        m.setReferenceType(refType);
        m.setReferenceId(refId);
        m.setQtyChange(qtyChange);
        m.setQtyBalanceAfter(balanceAfter != null ? balanceAfter : BigDecimal.ZERO);
        m.setUnitCost(unitCost != null ? unitCost : BigDecimal.ZERO);
        m.setPerformedBy(performedBy);
        m.setNotes(notes);
        m.setMovementAt(movementAt);
        return m;
    }

    private String generateUniqueIssueCode(String prefix) {
        String code;
        do {
            long next = CODE_SEQ.updateAndGet(prev -> Math.max(System.currentTimeMillis(), prev + 1));
            code = prefix + next;
        } while (stockMovementRepository.existsByMovementCode(code));
        return code;
    }

    private InventoryBatch deductFromBatch(InventoryBatch batch, BigDecimal qty, LocalDate today) {
        BigDecimal nextQty = batch.getQtyOnHand().subtract(qty);
        if (nextQty.compareTo(BigDecimal.ZERO) < 0) {
            bad("Số lượng còn lại của lô " + batch.getBatchNumber() + " không được âm.");
        }
        batch.setQtyOnHand(nextQty);
        if (nextQty.compareTo(BigDecimal.ZERO) == 0) {
            batch.setStatus(BatchStatus.OUT_OF_STOCK);
        } else if (batch.getExpiryDate() != null && batch.getExpiryDate().isBefore(today)) {
            batch.setStatus(BatchStatus.EXPIRED);
        } else {
            batch.setStatus(BatchStatus.ACTIVE);
        }
        InventoryBatch savedBatch = batchRepository.save(batch);
        return savedBatch != null ? savedBatch : batch;
    }

    private InventoryBatch creditDestinationBranch(
            Branch destinationBranch,
            InventoryItem item,
            InventoryBatch sourceBatch,
            BigDecimal qty,
            LocalDate today,
            Map<String, InventoryBatch> destBatchCache) {

        String destBatchKey = destinationBranch.getBranchId() + "::" + item.getItemId() + "::"
                + sourceBatch.getBatchNumber().toUpperCase(Locale.ROOT);

        InventoryBatch destBatch = destBatchCache.get(destBatchKey);
        if (destBatch == null) {
            destBatch = batchRepository.findForUpdate(
                            destinationBranch.getBranchId(),
                            item.getItemId(),
                            sourceBatch.getBatchNumber())
                    .orElse(null);
        }

        if (destBatch == null) {
            destBatch = new InventoryBatch();
            destBatch.setBranch(destinationBranch);
            destBatch.setItem(item);
            destBatch.setBatchNumber(sourceBatch.getBatchNumber());
            destBatch.setExpiryDate(sourceBatch.getExpiryDate());
            destBatch.setQtyImported(qty);
            destBatch.setQtyOnHand(qty);
            destBatch.setImportUnitCost(sourceBatch.getImportUnitCost() != null ? sourceBatch.getImportUnitCost() : BigDecimal.ZERO);
            destBatch.setSupplier(sourceBatch.getSupplier());
        } else {
            if (destBatch.getExpiryDate() != null
                    && sourceBatch.getExpiryDate() != null
                    && !destBatch.getExpiryDate().equals(sourceBatch.getExpiryDate())) {
                bad("Lô " + sourceBatch.getBatchNumber() + " của vật tư " + item.getItemCode()
                        + " tại chi nhánh đích đã tồn tại với hạn sử dụng " + destBatch.getExpiryDate()
                        + " (không khớp hạn " + sourceBatch.getExpiryDate() + " của chi nhánh nguồn).");
            }
            destBatch.setQtyImported((destBatch.getQtyImported() != null ? destBatch.getQtyImported() : BigDecimal.ZERO).add(qty));
            destBatch.setQtyOnHand((destBatch.getQtyOnHand() != null ? destBatch.getQtyOnHand() : BigDecimal.ZERO).add(qty));
            if (destBatch.getImportUnitCost() == null || destBatch.getImportUnitCost().compareTo(BigDecimal.ZERO) == 0) {
                destBatch.setImportUnitCost(sourceBatch.getImportUnitCost() != null ? sourceBatch.getImportUnitCost() : BigDecimal.ZERO);
            }
            if (destBatch.getSupplier() == null && sourceBatch.getSupplier() != null) {
                destBatch.setSupplier(sourceBatch.getSupplier());
            }
        }

        if (destBatch.getQtyOnHand().compareTo(BigDecimal.ZERO) <= 0) {
            destBatch.setStatus(BatchStatus.OUT_OF_STOCK);
        } else if (destBatch.getExpiryDate() != null && destBatch.getExpiryDate().isBefore(today)) {
            destBatch.setStatus(BatchStatus.EXPIRED);
        } else {
            destBatch.setStatus(BatchStatus.ACTIVE);
        }
        InventoryBatch savedDestBatch = batchRepository.save(destBatch);
        if (savedDestBatch != null) {
            destBatch = savedDestBatch;
        }
        destBatchCache.put(destBatchKey, destBatch);
        return destBatch;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<StockIssueResponseDTO> searchIssues(
            Long branchId,
            String issueType,
            boolean excludeTransfer,
            String keyword,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable,
            Long userId) {

        if (branchId == null || branchId <= 0) {
            bad("Chi nhánh không hợp lệ.");
        }
        if (!accessService.canAccessBranch(userId, branchId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền truy cập kho của chi nhánh này.");
        }
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            bad("Từ ngày không được sau đến ngày.");
        }

        StockIssueType parsedType = null;
        if (issueType != null && !issueType.isBlank()) {
            parsedType = parseIssueType(issueType);
        }

        List<StockMovementType> queryTypes = new ArrayList<>();
        queryTypes.add(StockMovementType.ISSUE);
        queryTypes.add(StockMovementType.PRESCRIPTION_DISPENSE);
        queryTypes.add(StockMovementType.ADJUSTMENT);
        if (!excludeTransfer) {
            queryTypes.add(StockMovementType.TRANSFER_OUT);
        }

        LocalDateTime fromDt = fromDate != null ? fromDate.atStartOfDay() : null;
        LocalDateTime toDt = toDate != null ? toDate.atTime(LocalTime.MAX) : null;
        List<StockMovement> rows = stockMovementRepository.findIssuesByBranchWithDetails(branchId, queryTypes, fromDt, toDt);

        return groupAndPaginateIssues(rows, parsedType, excludeTransfer, keyword, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<StockIssueResponseDTO> searchTransfers(
            Long branchId,
            Long destinationBranchId,
            String keyword,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable,
            Long userId) {

        if (branchId == null || branchId <= 0) {
            bad("Chi nhánh không hợp lệ.");
        }
        if (!accessService.canAccessBranch(userId, branchId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền truy cập kho của chi nhánh này.");
        }
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            bad("Từ ngày không được sau đến ngày.");
        }

        LocalDateTime fromDt = fromDate != null ? fromDate.atStartOfDay() : null;
        LocalDateTime toDt = toDate != null ? toDate.atTime(LocalTime.MAX) : null;
        List<StockMovement> rows = stockMovementRepository.findTransfersByBranchWithDetails(
                branchId, destinationBranchId, fromDt, toDt);

        return groupAndPaginateIssues(rows, StockIssueType.TRANSFER, false, keyword, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public StockIssueResponseDTO getById(Long issueId, Long userId) {
        if (issueId == null || issueId <= 0) {
            bad("Mã phiếu xuất không hợp lệ.");
        }
        StockMovement anchor = stockMovementRepository.findById(issueId)
                .filter(m -> m.getMovementType() != StockMovementType.RECEIPT)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy phiếu xuất/điều chuyển."));

        Branch destBranch = resolveDestinationBranch(anchor);
        boolean canAccessSource = accessService.canAccessBranch(userId, anchor.getBranch().getBranchId());
        boolean canAccessDest = destBranch != null && accessService.canAccessBranch(userId, destBranch.getBranchId());

        if (!canAccessSource && !canAccessDest) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem phiếu này.");
        }

        List<StockMovement> lines = stockMovementRepository.findByMovementCodeWithDetails(
                anchor.getMovementCode(), anchor.getMovementType());
        if (lines == null || lines.isEmpty()) {
            lines = List.of(anchor);
        }

        return toDetailDTO(lines, destBranch, resolveUserDisplayName(anchor.getPerformedBy()));
    }

    private Page<StockIssueResponseDTO> groupAndPaginateIssues(
            List<StockMovement> rows,
            StockIssueType filterType,
            boolean excludeTransfer,
            String keyword,
            Pageable pageable) {

        Map<String, List<StockMovement>> grouped = new LinkedHashMap<>();
        if (rows != null) {
            for (StockMovement m : rows) {
                grouped.computeIfAbsent(m.getMovementCode(), k -> new ArrayList<>()).add(m);
            }
        }

        String kw = trimToNull(keyword);
        String kwLower = kw != null ? kw.toLowerCase(Locale.ROOT) : null;

        List<StockIssueResponseDTO> list = new ArrayList<>();
        for (List<StockMovement> lines : grouped.values()) {
            lines.sort(Comparator.comparing(StockMovement::getMovementId, Comparator.nullsLast(Comparator.naturalOrder())));
            StockMovement head = lines.get(0);
            StockIssueType resolvedType = resolveLegacyIssueType(head);
            if (excludeTransfer && resolvedType == StockIssueType.TRANSFER) continue;
            if (filterType != null && resolvedType != filterType) continue;

            Branch destBranch = resolveDestinationBranch(head);
            StockIssueResponseDTO dto = toSummaryDTO(lines, destBranch, resolveUserDisplayName(head.getPerformedBy()));
            if (kwLower != null) {
                boolean match = containsIgnoreCase(dto.getIssueCode(), kwLower)
                        || containsIgnoreCase(dto.getIssueReason(), kwLower)
                        || containsIgnoreCase(dto.getNotes(), kwLower)
                        || containsIgnoreCase(dto.getPrescriptionCode(), kwLower)
                        || containsIgnoreCase(dto.getIssuerName(), kwLower)
                        || containsIgnoreCase(dto.getBranchName(), kwLower)
                        || containsIgnoreCase(dto.getDestinationBranchName(), kwLower);
                if (!match) continue;
            }
            list.add(dto);
        }

        list.sort(resolveIssueComparator(pageable != null ? pageable.getSort() : Sort.unsorted()));

        int total = list.size();
        if (pageable == null || pageable.isUnpaged()) {
            return new PageImpl<>(list);
        }
        int start = (int) Math.min((long) pageable.getPageNumber() * pageable.getPageSize(), total);
        int end = Math.min(start + pageable.getPageSize(), total);
        return new PageImpl<>(list.subList(start, end), pageable, total);
    }

    private Branch resolveDestinationBranch(StockMovement m) {
        if (m.getMovementType() == StockMovementType.TRANSFER_OUT && m.getReferenceId() != null) {
            return branchRepository.findById(m.getReferenceId()).orElse(null);
        }
        return null;
    }

    private StockIssueType resolveLegacyIssueType(StockMovement m) {
        if (m.getMovementType() == StockMovementType.TRANSFER_OUT) {
            return StockIssueType.TRANSFER;
        }
        if (m.getMovementType() == StockMovementType.PRESCRIPTION_DISPENSE) {
            return (m.getQtyChange() != null && m.getQtyChange().compareTo(BigDecimal.ZERO) > 0)
                    ? StockIssueType.PRESCRIPTION_RETURN
                    : StockIssueType.PRESCRIPTION_OUT;
        }
        if (m.getMovementType() == StockMovementType.ADJUSTMENT && "PRESCRIPTION".equalsIgnoreCase(m.getReferenceType())) {
            return StockIssueType.PRESCRIPTION_RETURN;
        }
        if (m.getReferenceType() != null) {
            try {
                return StockIssueType.valueOf(m.getReferenceType().trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return StockIssueType.INTERNAL_USE;
    }

    private StaffProfile resolveOrCreateStaffProfile(Long userId, Branch fallbackBranch) {
        return staffRepository.findByUser_UserId(userId).orElseGet(() -> {
            if (!accessService.isAdmin(userId)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Tài khoản hiện tại chưa được liên kết với hồ sơ nhân viên; không thể tạo phiếu kho.");
            }
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Không tìm thấy tài khoản."));
            StaffProfile adminStaff = new StaffProfile();
            adminStaff.setUser(user);
            adminStaff.setPrimaryBranch(user.getBranch() != null ? user.getBranch() : fallbackBranch);
            adminStaff.setStaffCode("NV-ADM-" + user.getUserId());
            adminStaff.setFullName("Quản trị viên (" + user.getUsername() + ")");
            adminStaff.setPhoneNumber(user.getPhoneNumber());
            adminStaff.setEmail(user.getEmail());
            adminStaff.setDepartment("Quản trị hệ thống");
            adminStaff.setPositionTitle("Quản trị viên");
            adminStaff.setStatus(StaffStatus.ACTIVE);
            return staffRepository.save(adminStaff);
        });
    }

    private String resolveUserDisplayName(User user) {
        if (user == null) return null;
        if (user.getUserId() != null) {
            Optional<StaffProfile> sp = staffRepository.findByUser_UserId(user.getUserId());
            if (sp.isPresent() && sp.get().getFullName() != null) {
                return sp.get().getFullName();
            }
        }
        return user.getUsername();
    }

    private StockIssueType parseIssueType(String value) {
        if (value == null || value.isBlank()) {
            return StockIssueType.INTERNAL_USE;
        }
        try {
            return StockIssueType.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            bad("Loại phiếu xuất không hợp lệ (chỉ chấp nhận INTERNAL_USE, TRANSFER, DISCARD_EXPIRED, OTHER).");
            return StockIssueType.INTERNAL_USE;
        }
    }

    private StockIssueResponseDTO toSummaryDTO(List<StockMovement> lines, Branch destinationBranch, String issuerName) {
        StockMovement head = lines.get(0);
        Map<String, String> meta = StockMovementNoteCodec.decode(head.getNotes());
        StockIssueType legacyType = resolveLegacyIssueType(head);

        StockIssueResponseDTO dto = new StockIssueResponseDTO();
        dto.setIssueId(head.getMovementId());
        dto.setIssueCode(head.getMovementCode());
        dto.setBranchId(head.getBranch().getBranchId());
        dto.setBranchName(head.getBranch().getBranchName());
        dto.setIssueType(legacyType.name());
        dto.setIssueReason(meta.get("rsn"));
        dto.setIssueDate(head.getMovementAt() != null ? head.getMovementAt().toLocalDate() : LocalDate.now());
        if (destinationBranch != null) {
            dto.setDestinationBranchId(destinationBranch.getBranchId());
            dto.setDestinationBranchName(destinationBranch.getBranchName());
        }
        dto.setIssuerName(issuerName);
        dto.setNotes(meta.get("note"));
        if ("PRESCRIPTION".equalsIgnoreCase(head.getReferenceType())) {
            dto.setPrescriptionId(head.getReferenceId());
            dto.setPrescriptionCode(meta.get("rx"));
        }

        BigDecimal totalQty = BigDecimal.ZERO;
        BigDecimal totalVal = BigDecimal.ZERO;
        for (StockMovement m : lines) {
            BigDecimal qty = m.getQtyChange() != null ? m.getQtyChange().abs() : BigDecimal.ZERO;
            totalQty = totalQty.add(qty);
            BigDecimal price = m.getUnitCost() != null ? m.getUnitCost() : BigDecimal.ZERO;
            totalVal = totalVal.add(qty.multiply(price).setScale(2, RoundingMode.HALF_UP));
        }
        dto.setItemCount(lines.size());
        dto.setTotalQuantity(totalQty);
        dto.setTotalEstimatedValue(totalVal);
        return dto;
    }

    private StockIssueResponseDTO toDetailDTO(List<StockMovement> lines, Branch destinationBranch, String issuerName) {
        StockIssueResponseDTO dto = toSummaryDTO(lines, destinationBranch, issuerName);
        List<StockIssueResponseDTO.ItemDetail> details = new ArrayList<>();
        for (StockMovement m : lines) {
            Map<String, String> meta = StockMovementNoteCodec.decode(m.getNotes());
            BigDecimal qty = m.getQtyChange() != null ? m.getQtyChange().abs() : BigDecimal.ZERO;
            BigDecimal price = m.getUnitCost() != null ? m.getUnitCost() : BigDecimal.ZERO;

            StockIssueResponseDTO.ItemDetail d = new StockIssueResponseDTO.ItemDetail();
            d.setIssueItemId(m.getMovementId());
            if (m.getItem() != null) {
                d.setMaterialId(m.getItem().getItemId());
                d.setMaterialCode(m.getItem().getItemCode());
                d.setMaterialName(m.getItem().getItemName());
                d.setUnit(m.getItem().getBaseUnit());
            }
            if (m.getBatch() != null) {
                d.setBatchId(m.getBatch().getBatchId());
                d.setBatchNumber(m.getBatch().getBatchNumber());
                d.setExpiryDate(m.getBatch().getExpiryDate());
            }
            d.setImportPrice(price);
            d.setLineValue(qty.multiply(price).setScale(2, RoundingMode.HALF_UP));
            d.setQuantity(qty);
            d.setNotes(meta.getOrDefault("inote", meta.get("note")));
            details.add(d);
        }
        dto.setItems(details);
        dto.setItemCount(details.size());
        return dto;
    }

    private Comparator<StockIssueResponseDTO> resolveIssueComparator(Sort sort) {
        if (sort == null || sort.isUnsorted()) {
            return Comparator.comparing(StockIssueResponseDTO::getIssueDate, Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(StockIssueResponseDTO::getIssueId, Comparator.nullsLast(Comparator.reverseOrder()));
        }
        Sort.Order first = sort.iterator().next();
        Comparator<StockIssueResponseDTO> cmp = switch (first.getProperty()) {
            case "issueId" -> Comparator.comparing(StockIssueResponseDTO::getIssueId, Comparator.nullsLast(Comparator.naturalOrder()));
            case "issueCode" -> Comparator.comparing(StockIssueResponseDTO::getIssueCode, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
            default -> Comparator.comparing(StockIssueResponseDTO::getIssueDate, Comparator.nullsLast(Comparator.naturalOrder()));
        };
        return first.isDescending() ? cmp.reversed() : cmp;
    }

    private static boolean containsIgnoreCase(String field, String kwLower) {
        return field != null && field.toLowerCase(Locale.ROOT).contains(kwLower);
    }

    private static String trimToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static void bad(String message) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
