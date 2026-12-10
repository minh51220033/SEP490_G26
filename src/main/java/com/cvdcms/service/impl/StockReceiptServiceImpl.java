package com.cvdcms.service.impl;

import com.cvdcms.DTO.StockReceiptCreateDTO;
import com.cvdcms.DTO.StockReceiptResponseDTO;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.repository.*;
import com.cvdcms.service.BranchAccessService;
import com.cvdcms.service.StockReceiptService;
import com.cvdcms.util.InventoryFileStorageUtil;
import com.cvdcms.util.StockMovementNoteCodec;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

@Service
public class StockReceiptServiceImpl implements StockReceiptService {

    private static final Pattern BATCH_NUMBER_PATTERN = Pattern.compile("^[A-Za-z0-9._/-]{1,50}$");
    private static final Pattern INVOICE_NO_PATTERN = Pattern.compile("^[A-Za-z0-9._/-]{1,50}$");
    private static final Pattern REFERENCE_NO_PATTERN = Pattern.compile("^[A-Za-z0-9._/-]{1,100}$");
    private static final Set<String> ALLOWED_PAYMENT_METHODS = Set.of("CASH", "BANK_TRANSFER");

    private static final AtomicLong CODE_SEQ = new AtomicLong(System.currentTimeMillis());
    private static final AtomicLong PAYMENT_CODE_SEQ = new AtomicLong(System.currentTimeMillis());

    private final BranchRepository branchRepository;
    private final SupplierRepository supplierRepository;
    private final InventoryItemRepository inventoryItemRepository;
    private final InventoryBatchRepository batchRepository;
    private final StockMovementRepository stockMovementRepository;
    private final StaffProfileRepository staffRepository;
    private final UserRepository userRepository;
    private final FinancialTransactionRepository financialTransactionRepository;
    private final BranchAccessService accessService;

    public StockReceiptServiceImpl(
            BranchRepository branchRepository,
            SupplierRepository supplierRepository,
            InventoryItemRepository inventoryItemRepository,
            InventoryBatchRepository batchRepository,
            StockMovementRepository stockMovementRepository,
            StaffProfileRepository staffRepository,
            UserRepository userRepository,
            FinancialTransactionRepository financialTransactionRepository,
            BranchAccessService accessService) {
        this.branchRepository = branchRepository;
        this.supplierRepository = supplierRepository;
        this.inventoryItemRepository = inventoryItemRepository;
        this.batchRepository = batchRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.staffRepository = staffRepository;
        this.userRepository = userRepository;
        this.financialTransactionRepository = financialTransactionRepository;
        this.accessService = accessService;
    }

    @Override
    @Transactional
    public StockReceiptResponseDTO create(StockReceiptCreateDTO dto, Long userId) {
        if (dto == null || dto.getBranchId() == null || dto.getBranchId() <= 0) {
            bad("Chi nhánh không hợp lệ.");
        }
        if (!accessService.canAccessBranch(userId, dto.getBranchId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền nhập kho tại chi nhánh này.");
        }
        if (dto.getSupplierId() == null || dto.getSupplierId() <= 0) {
            bad("Vui lòng chọn nhà cung cấp.");
        }
        if (dto.getItems() == null || dto.getItems().isEmpty()) {
            bad("Phiếu nhập phải có ít nhất một vật tư.");
        }

        String attachmentUrl = InventoryFileStorageUtil.validateRequiredInvoiceUrl(dto.getAttachmentUrl());

        LocalDate receiptDate = dto.getReceiptDate() == null ? LocalDate.now() : dto.getReceiptDate();
        if (receiptDate.isAfter(LocalDate.now())) {
            bad("Ngày nhập không được ở tương lai.");
        }

        String invoiceNo = trimToNull(dto.getSupplierInvoiceNo());
        if (invoiceNo != null && !INVOICE_NO_PATTERN.matcher(invoiceNo).matches()) {
            bad("Số hóa đơn nhà cung cấp tối đa 50 ký tự và chỉ chứa chữ, số, ., _, /, -.");
        }

        String notes = trimToNull(dto.getNotes());
        if (notes != null && notes.length() > 255) {
            bad("Ghi chú phiếu nhập tối đa 255 ký tự.");
        }

        Branch branch = branchRepository.findById(dto.getBranchId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy chi nhánh."));
        if (!Boolean.TRUE.equals(branch.getIsActive())) {
            bad("Chi nhánh đã ngừng hoạt động.");
        }

        Supplier supplier = supplierRepository.findById(dto.getSupplierId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy nhà cung cấp."));
        if (!Boolean.TRUE.equals(supplier.getIsActive())) {
            bad("Nhà cung cấp đã ngừng hoạt động.");
        }

        StaffProfile receiver = resolveOrCreateStaffProfile(userId, branch);
        User performedBy = receiver.getUser() != null
                ? receiver.getUser()
                : (userId != null ? userRepository.findById(userId).orElse(null) : null);

        String receiptCode = generateUniqueReceiptCode();
        LocalDateTime movementAt = receiptDate.equals(LocalDate.now())
                ? LocalDateTime.now()
                : receiptDate.atTime(LocalTime.NOON);

        BigDecimal total = BigDecimal.ZERO;
        List<StockMovement> movements = new ArrayList<>();
        Map<String, InventoryBatch> batchCache = new HashMap<>();
        Set<String> seenMaterialBatchesInReceipt = new HashSet<>();

        String encodedMeta = StockMovementNoteCodec.encodeReceiptMeta(invoiceNo, attachmentUrl, notes);

        for (StockReceiptCreateDTO.Item input : dto.getItems()) {
            if (input == null || input.getMaterialId() == null || input.getMaterialId() <= 0) {
                bad("Vật tư không hợp lệ.");
            }
            String rawBatchNo = input.getBatchNumber() == null ? "" : input.getBatchNumber().trim();
            if (rawBatchNo.isEmpty() || !BATCH_NUMBER_PATTERN.matcher(rawBatchNo).matches()) {
                bad("Số lô là bắt buộc (1-50 ký tự) và chỉ được chứa chữ, số, dấu chấm (.), gạch dưới (_), gạch chéo (/) hoặc gạch ngang (-).");
            }
            String batchNo = rawBatchNo.toUpperCase(Locale.ROOT);

            if (input.getExpiryDate() == null || input.getExpiryDate().isBefore(receiptDate)) {
                bad("Hạn sử dụng phải có và không được trước ngày nhập.");
            }
            if (input.getQuantity() == null || input.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                bad("Số lượng nhập phải lớn hơn 0.");
            }
            if (input.getUnitPrice() == null || input.getUnitPrice().compareTo(BigDecimal.ZERO) < 0) {
                bad("Đơn giá không được âm.");
            }

            BigDecimal quantity = input.getQuantity().setScale(2, RoundingMode.HALF_UP);
            BigDecimal unitPrice = input.getUnitPrice().setScale(2, RoundingMode.HALF_UP);

            InventoryItem item = inventoryItemRepository.findById(input.getMaterialId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                            "Không tìm thấy vật tư ID " + input.getMaterialId()));
            if (!Boolean.TRUE.equals(item.getIsActive())) {
                bad("Vật tư " + item.getItemCode() + " đã ngừng hoạt động.");
            }

            String batchKey = item.getItemId() + "::" + batchNo;
            if (!seenMaterialBatchesInReceipt.add(batchKey)) {
                bad("Vật tư " + item.getItemCode() + " (" + item.getItemName()
                        + ") với số lô " + batchNo + " bị trùng lặp trong cùng phiếu nhập. Vui lòng gộp số lượng hoặc nhập số lô khác nhau.");
            }

            InventoryBatch batch = batchCache.get(batchKey);
            if (batch == null) {
                batch = batchRepository.findForUpdate(branch.getBranchId(), item.getItemId(), batchNo).orElse(null);
            }

            if (batch == null) {
                batch = new InventoryBatch();
                batch.setBranch(branch);
                batch.setItem(item);
                batch.setBatchNumber(batchNo);
                batch.setExpiryDate(input.getExpiryDate());
                batch.setQtyImported(quantity);
                batch.setQtyOnHand(quantity);
                batch.setImportUnitCost(unitPrice);
                batch.setSupplier(supplier);
            } else {
                if (batch.getExpiryDate() != null && !batch.getExpiryDate().equals(input.getExpiryDate())) {
                    bad("Số lô " + batchNo + " của vật tư " + item.getItemCode()
                            + " đã tồn tại với hạn sử dụng " + batch.getExpiryDate() + " (không khớp hạn mới).");
                }
                BigDecimal curImported = batch.getQtyImported() != null ? batch.getQtyImported() : BigDecimal.ZERO;
                BigDecimal curOnHand = batch.getQtyOnHand() != null ? batch.getQtyOnHand() : BigDecimal.ZERO;
                batch.setQtyImported(curImported.add(quantity));
                batch.setQtyOnHand(curOnHand.add(quantity));
                batch.setImportUnitCost(unitPrice);
                batch.setSupplier(supplier);
            }

            if (batch.getQtyOnHand().compareTo(BigDecimal.ZERO) <= 0) {
                batch.setStatus(BatchStatus.OUT_OF_STOCK);
            } else if (batch.getExpiryDate() != null && batch.getExpiryDate().isBefore(LocalDate.now())) {
                batch.setStatus(BatchStatus.EXPIRED);
            } else {
                batch.setStatus(BatchStatus.ACTIVE);
            }

            InventoryBatch savedBatch = batchRepository.save(batch);
            if (savedBatch != null) {
                batch = savedBatch;
            }
            batchCache.put(batchKey, batch);

            StockMovement mov = new StockMovement();
            mov.setMovementCode(receiptCode);
            mov.setMovementType(StockMovementType.RECEIPT);
            mov.setBranch(branch);
            mov.setSupplier(supplier);
            mov.setItem(item);
            mov.setBatch(batch);
            mov.setReferenceType("PURCHASE_ORDER");
            mov.setQtyChange(quantity);
            mov.setQtyBalanceAfter(batch.getQtyOnHand());
            mov.setUnitCost(unitPrice);
            mov.setPerformedBy(performedBy);
            mov.setNotes(encodedMeta);
            mov.setMovementAt(movementAt);
            movements.add(mov);

            BigDecimal lineTotal = quantity.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);
            total = total.add(lineTotal);
        }

        BigDecimal computedTotal = total.setScale(2, RoundingMode.HALF_UP);

        BigDecimal paidAmount = BigDecimal.ZERO;
        if (dto.getPaidAmount() != null) {
            if (dto.getPaidAmount().compareTo(BigDecimal.ZERO) < 0) {
                bad("Số tiền đã thanh toán không được nhỏ hơn 0.");
            }
            paidAmount = dto.getPaidAmount().setScale(2, RoundingMode.HALF_UP);
            if (paidAmount.compareTo(computedTotal) > 0) {
                bad("Số tiền đã thanh toán (" + paidAmount + ") không được vượt quá tổng tiền phiếu nhập (" + computedTotal + ").");
            }
        }

        String paymentMethod = "BANK_TRANSFER";
        String paymentRefNo = null;
        if (paidAmount.compareTo(BigDecimal.ZERO) > 0) {
            if (dto.getPaymentMethod() != null && !dto.getPaymentMethod().isBlank()) {
                paymentMethod = dto.getPaymentMethod().trim().toUpperCase(Locale.ROOT);
            }
            if (!ALLOWED_PAYMENT_METHODS.contains(paymentMethod)) {
                bad("Hình thức thanh toán chỉ chấp nhận CASH (Tiền mặt) hoặc BANK_TRANSFER (Chuyển khoản).");
            }
            paymentRefNo = trimToNull(dto.getPaymentReferenceNo());
            if (paymentRefNo != null && !REFERENCE_NO_PATTERN.matcher(paymentRefNo).matches()) {
                bad("Số chứng từ thanh toán tối đa 100 ký tự và chỉ chứa chữ, số, ., _, /, -.");
            }
        }

        List<StockMovement> savedMovements = new ArrayList<>();
        for (StockMovement mov : movements) {
            StockMovement savedMov = stockMovementRepository.save(mov);
            savedMovements.add(savedMov != null ? savedMov : mov);
        }
        Long receiptId = savedMovements.get(0).getMovementId();

        if (paidAmount.compareTo(BigDecimal.ZERO) > 0) {
            FinancialTransaction initialPayment = new FinancialTransaction();
            initialPayment.setTxCode(generateUniquePaymentCode());
            initialPayment.setDirection(FinancialDirection.OUT);
            initialPayment.setTxCategory(FinancialTxCategory.SUPPLIER_PAYMENT);
            initialPayment.setTxPaymentMethod("CASH".equals(paymentMethod)
                    ? FinancialPaymentMethod.CASH
                    : FinancialPaymentMethod.BANK_TRANSFER);
            initialPayment.setBranch(branch);
            initialPayment.setSupplier(supplier);
            initialPayment.setStaff(receiver);
            initialPayment.setCreatedBy(performedBy);
            initialPayment.setAmount(paidAmount);
            initialPayment.setStatus(FinancialTxStatus.COMPLETED);
            initialPayment.setTransactedAt(movementAt);
            initialPayment.setReceiptMovementId(receiptId);
            initialPayment.setReceiptCode(receiptCode);
            initialPayment.setPaymentDate(receiptDate);
            initialPayment.setReferenceNo(paymentRefNo != null ? paymentRefNo : invoiceNo);
            initialPayment.setNotes("Thanh toán khi nhập kho phiếu " + receiptCode);
            financialTransactionRepository.save(initialPayment);
        }

        StockReceiptResponseDTO response = toDetailDTO(savedMovements, paidAmount, receiver.getFullName());
        return response;
    }

    private String generateUniqueReceiptCode() {
        String code;
        do {
            long next = CODE_SEQ.updateAndGet(prev -> Math.max(System.currentTimeMillis(), prev + 1));
            code = "PN" + next;
        } while (stockMovementRepository.existsByMovementCode(code));
        return code;
    }

    private String generateUniquePaymentCode() {
        String code;
        do {
            long next = PAYMENT_CODE_SEQ.updateAndGet(prev -> Math.max(System.currentTimeMillis(), prev + 1));
            code = "PC" + next;
        } while (financialTransactionRepository.existsByTxCode(code));
        return code;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<StockReceiptResponseDTO> search(
            Long branchId,
            Long supplierId,
            String keyword,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable,
            Long userId) {

        if (branchId == null || branchId <= 0) {
            bad("Chi nhánh không hợp lệ.");
        }
        if (!accessService.canAccessBranch(userId, branchId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem phiếu nhập của chi nhánh này.");
        }
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            bad("Từ ngày không được sau đến ngày.");
        }

        LocalDateTime fromDt = fromDate != null ? fromDate.atStartOfDay() : null;
        LocalDateTime toDt = toDate != null ? toDate.atTime(LocalTime.MAX) : null;
        List<StockMovement> allRows = stockMovementRepository.findReceiptsByBranchWithDetails(branchId, supplierId, fromDt, toDt);

        Map<String, List<StockMovement>> grouped = new LinkedHashMap<>();
        if (allRows != null) {
            for (StockMovement m : allRows) {
                grouped.computeIfAbsent(m.getMovementCode(), k -> new ArrayList<>()).add(m);
            }
        }

        Map<String, BigDecimal> paidByReceiptCode = loadPaidByReceiptCode(branchId, supplierId);
        Map<Long, BigDecimal> paidByReceiptId = loadPaidByReceiptId(branchId, supplierId);

        String kw = trimToNull(keyword);
        String kwLower = kw != null ? kw.toLowerCase(Locale.ROOT) : null;

        List<StockReceiptResponseDTO> summaries = new ArrayList<>();
        for (List<StockMovement> lines : grouped.values()) {
            lines.sort(Comparator.comparing(StockMovement::getMovementId, Comparator.nullsLast(Comparator.naturalOrder())));
            StockMovement head = lines.get(0);
            BigDecimal paid = resolvePaidForReceipt(head, paidByReceiptCode, paidByReceiptId);
            StockReceiptResponseDTO dto = toSummaryDTO(lines, paid, resolveUserDisplayName(head.getPerformedBy()));
            if (kwLower != null) {
                boolean match = containsIgnoreCase(dto.getReceiptCode(), kwLower)
                        || containsIgnoreCase(dto.getSupplierInvoiceNo(), kwLower)
                        || containsIgnoreCase(dto.getSupplierName(), kwLower)
                        || containsIgnoreCase(dto.getSupplierCode(), kwLower);
                if (!match) continue;
            }
            summaries.add(dto);
        }

        summaries.sort(resolveReceiptComparator(pageable != null ? pageable.getSort() : Sort.unsorted()));

        int total = summaries.size();
        if (pageable == null || pageable.isUnpaged()) {
            return new PageImpl<>(summaries);
        }
        int start = (int) Math.min((long) pageable.getPageNumber() * pageable.getPageSize(), total);
        int end = Math.min(start + pageable.getPageSize(), total);
        return new PageImpl<>(summaries.subList(start, end), pageable, total);
    }

    @Override
    @Transactional(readOnly = true)
    public StockReceiptResponseDTO getById(Long receiptId, Long userId) {
        if (receiptId == null || receiptId <= 0) {
            bad("Mã phiếu nhập không hợp lệ.");
        }
        StockMovement anchor = stockMovementRepository.findById(receiptId)
                .filter(m -> m.getMovementType() == StockMovementType.RECEIPT)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy phiếu nhập kho."));

        if (!accessService.canAccessBranch(userId, anchor.getBranch().getBranchId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem phiếu nhập của chi nhánh này.");
        }

        List<StockMovement> lines = stockMovementRepository.findByMovementCodeWithDetails(
                anchor.getMovementCode(), StockMovementType.RECEIPT);
        if (lines == null || lines.isEmpty()) {
            lines = List.of(anchor);
        }
        StockMovement head = lines.get(0);
        Long branchId = head.getBranch().getBranchId();
        Long supplierId = head.getSupplier() != null ? head.getSupplier().getSupplierId() : null;
        BigDecimal paid = resolvePaidForReceipt(head,
                loadPaidByReceiptCode(branchId, supplierId),
                loadPaidByReceiptId(branchId, supplierId));

        return toDetailDTO(lines, paid, resolveUserDisplayName(head.getPerformedBy()));
    }

    private Map<String, BigDecimal> loadPaidByReceiptCode(Long branchId, Long supplierId) {
        Map<String, BigDecimal> map = new HashMap<>();
        List<FinancialTransaction> txs = financialTransactionRepository.findSupplierPayments(branchId, supplierId, null, null);
        if (txs != null) {
            for (FinancialTransaction tx : txs) {
                if (tx.getStatus() == FinancialTxStatus.CANCELLED) continue;
                String code = tx.getReceiptCode();
                if (code != null && !code.isBlank() && tx.getAmount() != null) {
                    map.merge(code, tx.getAmount(), BigDecimal::add);
                }
            }
        }
        return map;
    }

    private Map<Long, BigDecimal> loadPaidByReceiptId(Long branchId, Long supplierId) {
        Map<Long, BigDecimal> map = new HashMap<>();
        List<FinancialTransaction> txs = financialTransactionRepository.findSupplierPayments(branchId, supplierId, null, null);
        if (txs != null) {
            for (FinancialTransaction tx : txs) {
                if (tx.getStatus() == FinancialTxStatus.CANCELLED) continue;
                Long rid = tx.getReceiptMovementId();
                if (rid != null && tx.getAmount() != null) {
                    map.merge(rid, tx.getAmount(), BigDecimal::add);
                }
            }
        }
        return map;
    }

    private BigDecimal resolvePaidForReceipt(
            StockMovement head,
            Map<String, BigDecimal> byCode,
            Map<Long, BigDecimal> byId) {
        BigDecimal fromCode = head.getMovementCode() != null ? byCode.get(head.getMovementCode()) : null;
        if (fromCode != null && fromCode.compareTo(BigDecimal.ZERO) > 0) {
            return fromCode;
        }
        BigDecimal fromId = head.getMovementId() != null ? byId.get(head.getMovementId()) : null;
        return fromId != null ? fromId : BigDecimal.ZERO;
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

    private StockReceiptResponseDTO toSummaryDTO(List<StockMovement> lines, BigDecimal paidAmount, String receiverName) {
        StockMovement head = lines.get(0);
        Map<String, String> meta = StockMovementNoteCodec.decode(head.getNotes());

        BigDecimal total = BigDecimal.ZERO;
        for (StockMovement m : lines) {
            BigDecimal q = m.getQtyChange() != null ? m.getQtyChange().abs() : BigDecimal.ZERO;
            BigDecimal u = m.getUnitCost() != null ? m.getUnitCost() : BigDecimal.ZERO;
            total = total.add(q.multiply(u).setScale(2, RoundingMode.HALF_UP));
        }
        total = total.setScale(2, RoundingMode.HALF_UP);

        LocalDate rDate = head.getMovementAt() != null ? head.getMovementAt().toLocalDate() : LocalDate.now();
        Long supplierId = head.getSupplier() != null ? head.getSupplier().getSupplierId() : null;

        StockReceiptResponseDTO dto = new StockReceiptResponseDTO(
                head.getMovementId(),
                head.getMovementCode(),
                head.getBranch().getBranchId(),
                supplierId,
                rDate,
                total
        );
        dto.setBranchName(head.getBranch().getBranchName());
        if (head.getSupplier() != null) {
            dto.setSupplierCode(head.getSupplier().getSupplierCode());
            dto.setSupplierName(head.getSupplier().getSupplierName());
        }
        dto.setSupplierInvoiceNo(meta.get("inv"));
        dto.setAttachmentUrl(meta.get("att"));
        dto.setNotes(meta.get("note"));
        dto.setReceiverName(receiverName);
        dto.setItemCount(lines.size());

        BigDecimal paid = paidAmount != null ? paidAmount : BigDecimal.ZERO;
        BigDecimal debt = total.subtract(paid);
        if (debt.compareTo(BigDecimal.ZERO) < 0) debt = BigDecimal.ZERO;
        dto.setPaidAmount(paid);
        dto.setRemainingDebt(debt);
        return dto;
    }

    private StockReceiptResponseDTO toDetailDTO(List<StockMovement> lines, BigDecimal paidAmount, String receiverName) {
        StockReceiptResponseDTO dto = toSummaryDTO(lines, paidAmount, receiverName);
        List<StockReceiptResponseDTO.ItemDetail> detailList = new ArrayList<>();
        for (StockMovement m : lines) {
            BigDecimal q = m.getQtyChange() != null ? m.getQtyChange().abs() : BigDecimal.ZERO;
            BigDecimal u = m.getUnitCost() != null ? m.getUnitCost() : BigDecimal.ZERO;
            BigDecimal lineTotal = q.multiply(u).setScale(2, RoundingMode.HALF_UP);
            detailList.add(new StockReceiptResponseDTO.ItemDetail(
                    m.getMovementId(),
                    m.getItem() != null ? m.getItem().getItemId() : null,
                    m.getItem() != null ? m.getItem().getItemCode() : null,
                    m.getItem() != null ? m.getItem().getItemName() : null,
                    m.getItem() != null ? m.getItem().getBaseUnit() : null,
                    m.getBatch() != null ? m.getBatch().getBatchNumber() : null,
                    m.getBatch() != null ? m.getBatch().getExpiryDate() : null,
                    q,
                    u,
                    lineTotal
            ));
        }
        dto.setItems(detailList);
        dto.setItemCount(detailList.size());
        return dto;
    }

    private Comparator<StockReceiptResponseDTO> resolveReceiptComparator(Sort sort) {
        if (sort == null || sort.isUnsorted()) {
            return Comparator.comparing(StockReceiptResponseDTO::getReceiptDate, Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(StockReceiptResponseDTO::getReceiptId, Comparator.nullsLast(Comparator.reverseOrder()));
        }
        Sort.Order first = sort.iterator().next();
        Comparator<StockReceiptResponseDTO> cmp = switch (first.getProperty()) {
            case "receiptId" -> Comparator.comparing(StockReceiptResponseDTO::getReceiptId, Comparator.nullsLast(Comparator.naturalOrder()));
            case "receiptCode" -> Comparator.comparing(StockReceiptResponseDTO::getReceiptCode, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
            case "totalAmount" -> Comparator.comparing(StockReceiptResponseDTO::getTotalAmount, Comparator.nullsLast(Comparator.naturalOrder()));
            default -> Comparator.comparing(StockReceiptResponseDTO::getReceiptDate, Comparator.nullsLast(Comparator.naturalOrder()));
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
