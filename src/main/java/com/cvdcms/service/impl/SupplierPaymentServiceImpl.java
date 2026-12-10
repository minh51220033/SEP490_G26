package com.cvdcms.service.impl;

import com.cvdcms.DTO.StockReceiptResponseDTO;
import com.cvdcms.DTO.SupplierDebtSummaryDTO;
import com.cvdcms.DTO.SupplierPaymentCreateDTO;
import com.cvdcms.DTO.SupplierPaymentResponseDTO;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.repository.*;
import com.cvdcms.service.BranchAccessService;
import com.cvdcms.service.SupplierPaymentService;
import com.cvdcms.util.StockMovementNoteCodec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

@Service
public class SupplierPaymentServiceImpl implements SupplierPaymentService {

    private static final Set<String> ALLOWED_METHODS = Set.of("CASH", "BANK_TRANSFER");
    private static final Pattern REFERENCE_NO_PATTERN = Pattern.compile("^[A-Za-z0-9._/-]{1,100}$");
    private static final AtomicLong CODE_SEQ = new AtomicLong(System.currentTimeMillis());

    private final Map<String, Long> recentRequestIds = new ConcurrentHashMap<>();
    private final Map<String, Long> recentPaymentFingerprints = new ConcurrentHashMap<>();

    private final SupplierRepository supplierRepository;
    private final BranchRepository branchRepository;
    private final StockMovementRepository stockMovementRepository;
    private final FinancialTransactionRepository financialTransactionRepository;
    private final StaffProfileRepository staffRepository;
    private final UserRepository userRepository;
    private final BranchAccessService accessService;
    @Autowired(required = false)
    private StaffProfileRepository staffProfileRepository;

    public SupplierPaymentServiceImpl(
            SupplierRepository supplierRepository,
            BranchRepository branchRepository,
            StockMovementRepository stockMovementRepository,
            FinancialTransactionRepository financialTransactionRepository,
            StaffProfileRepository staffRepository,
            UserRepository userRepository,
            BranchAccessService accessService) {
        this.supplierRepository = supplierRepository;
        this.branchRepository = branchRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.financialTransactionRepository = financialTransactionRepository;
        this.staffRepository = staffRepository;
        this.userRepository = userRepository;
        this.accessService = accessService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SupplierDebtSummaryDTO> getDebtSummaries(Long branchId, String keyword, Long userId) {
        if (branchId == null || branchId <= 0) {
            bad("Chi nhánh không hợp lệ.");
        }
        if (!accessService.canAccessBranch(userId, branchId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem công nợ nhà cung cấp của chi nhánh này.");
        }
        return getDebtSummariesInternal(branchId, keyword);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SupplierDebtSummaryDTO> getDebtSummariesForFinance(Long branchId, String keyword, Long userId) {
        if (branchId == null || branchId <= 0) {
            bad("Chi nhánh không hợp lệ.");
        }
        if (!canAccessBranchForFinance(userId, branchId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem công nợ nhà cung cấp của chi nhánh này.");
        }
        return getDebtSummariesInternal(branchId, keyword);
    }

    private List<SupplierDebtSummaryDTO> getDebtSummariesInternal(Long branchId, String keyword) {
        Page<Supplier> suppliers = supplierRepository.searchSuppliers(
                trimToNull(keyword),
                null,
                PageRequest.of(0, 500, Sort.by(Sort.Direction.ASC, "supplierName"))
        );
        List<Supplier> supplierList = (suppliers != null && suppliers.getContent() != null)
                ? suppliers.getContent()
                : supplierRepository.findAll();

        if (supplierList == null || supplierList.isEmpty()) {
            return List.of();
        }

        List<Long> supplierIds = supplierList.stream()
                .map(Supplier::getSupplierId)
                .filter(Objects::nonNull)
                .toList();

        Map<Long, Integer> receiptCountMap = new HashMap<>();
        Map<Long, BigDecimal> importSumMap = new HashMap<>();
        Map<Long, BigDecimal> paidSumMap = new HashMap<>();
        boolean hasBatchReceiptAgg = false;
        boolean hasBatchPaidAgg = false;

        if (!supplierIds.isEmpty()) {
            List<Object[]> receiptAggs = stockMovementRepository.aggregateReceiptsByBranchAndSuppliers(branchId, supplierIds);
            if (receiptAggs != null && !receiptAggs.isEmpty()) {
                hasBatchReceiptAgg = true;
                for (Object[] row : receiptAggs) {
                    if (row != null && row.length >= 3 && row[0] instanceof Number sid) {
                        int cnt = row[1] instanceof Number n ? n.intValue() : 0;
                        BigDecimal sum = row[2] instanceof BigDecimal bd ? bd : BigDecimal.ZERO;
                        receiptCountMap.put(sid.longValue(), cnt);
                        importSumMap.put(sid.longValue(), sum);
                    }
                }
            }
            List<Object[]> paidAggs = financialTransactionRepository.aggregateSupplierPaidByBranchAndSuppliers(branchId, supplierIds);
            if (paidAggs != null && !paidAggs.isEmpty()) {
                hasBatchPaidAgg = true;
                for (Object[] row : paidAggs) {
                    if (row != null && row.length >= 2 && row[0] instanceof Number sid) {
                        BigDecimal sum = row[1] instanceof BigDecimal bd ? bd : BigDecimal.ZERO;
                        paidSumMap.put(sid.longValue(), sum);
                    }
                }
            }
        }

        List<SupplierDebtSummaryDTO> result = new ArrayList<>(supplierList.size());
        for (Supplier s : supplierList) {
            Long sid = s.getSupplierId();
            int receiptCount;
            BigDecimal totalImport;
            if (hasBatchReceiptAgg) {
                receiptCount = receiptCountMap.getOrDefault(sid, 0);
                totalImport = importSumMap.getOrDefault(sid, BigDecimal.ZERO);
            } else {
                long countedReceipts = stockMovementRepository.countReceiptsByBranchAndSupplier(branchId, sid);
                receiptCount = (int) countedReceipts;
                totalImport = stockMovementRepository.sumReceiptAmountByBranchAndSupplier(branchId, sid);
                if (totalImport == null) totalImport = BigDecimal.ZERO;
            }

            BigDecimal totalPaid;
            if (hasBatchPaidAgg) {
                totalPaid = paidSumMap.getOrDefault(sid, BigDecimal.ZERO);
            } else {
                totalPaid = financialTransactionRepository.sumSupplierPaidByBranchAndSupplier(branchId, sid);
                if (totalPaid == null) totalPaid = BigDecimal.ZERO;
            }

            BigDecimal remainingDebt = totalImport.subtract(totalPaid);
            if (remainingDebt.compareTo(BigDecimal.ZERO) < 0) {
                remainingDebt = BigDecimal.ZERO;
            }

            result.add(new SupplierDebtSummaryDTO(
                    s.getSupplierId(),
                    s.getSupplierCode(),
                    s.getSupplierName(),
                    s.getTaxCode(),
                    s.getPhoneNumber(),
                    s.getIsActive(),
                    receiptCount,
                    totalImport,
                    totalPaid,
                    remainingDebt
            ));
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SupplierPaymentResponseDTO> searchPayments(
            Long branchId,
            Long supplierId,
            String keyword,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable,
            Long userId) {
        if (branchId == null || branchId <= 0) bad("Chi nhánh không hợp lệ.");
        if (!accessService.canAccessBranch(userId, branchId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền truy cập chi nhánh này.");
        }
        return searchPaymentsInternal(branchId, supplierId, keyword, fromDate, toDate, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SupplierPaymentResponseDTO> searchPaymentsForFinance(
            Long branchId,
            Long supplierId,
            String keyword,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable,
            Long userId) {
        if (branchId == null || branchId <= 0) bad("Chi nhánh không hợp lệ.");
        if (!canAccessBranchForFinance(userId, branchId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền truy cập chi nhánh này.");
        }
        return searchPaymentsInternal(branchId, supplierId, keyword, fromDate, toDate, pageable);
    }

    private Page<SupplierPaymentResponseDTO> searchPaymentsInternal(
            Long branchId,
            Long supplierId,
            String keyword,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            bad("Từ ngày không được sau đến ngày.");
        }

        LocalDateTime fromDt = fromDate != null ? fromDate.atStartOfDay() : null;
        LocalDateTime toDt = toDate != null ? toDate.atTime(LocalTime.MAX) : null;
        List<FinancialTransaction> rows = financialTransactionRepository.findSupplierPayments(branchId, supplierId, fromDt, toDt);

        String kw = trimToNull(keyword);
        String kwLower = kw != null ? kw.toLowerCase(Locale.ROOT) : null;

        List<SupplierPaymentResponseDTO> list = new ArrayList<>();
        if (rows != null) {
            for (FinancialTransaction tx : rows) {
                SupplierPaymentResponseDTO dto = toDTO(tx);
                if (kwLower != null) {
                    boolean match = containsIgnoreCase(dto.getPaymentCode(), kwLower)
                            || containsIgnoreCase(dto.getSupplierName(), kwLower)
                            || containsIgnoreCase(dto.getSupplierCode(), kwLower)
                            || containsIgnoreCase(dto.getReferenceNo(), kwLower)
                            || containsIgnoreCase(dto.getReceiptCode(), kwLower);
                    if (!match) continue;
                }
                list.add(dto);
            }
        }

        int total = list.size();
        if (pageable == null || pageable.isUnpaged()) {
            return new PageImpl<>(list);
        }
        int start = (int) Math.min((long) pageable.getPageNumber() * pageable.getPageSize(), total);
        int end = Math.min(start + pageable.getPageSize(), total);
        return new PageImpl<>(list.subList(start, end), pageable, total);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SupplierPaymentResponseDTO createPayment(SupplierPaymentCreateDTO dto, Long userId) {
        if (dto == null || dto.getBranchId() == null || dto.getBranchId() <= 0) bad("Chi nhánh không hợp lệ.");
        if (!accessService.canAccessBranch(userId, dto.getBranchId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền tạo thanh toán tại chi nhánh này.");
        }
        return createPaymentInternal(dto, userId);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SupplierPaymentResponseDTO createPaymentForFinance(SupplierPaymentCreateDTO dto, Long userId) {
        if (dto == null || dto.getBranchId() == null || dto.getBranchId() <= 0) bad("Chi nhánh không hợp lệ.");
        if (!canAccessBranchForFinance(userId, dto.getBranchId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền tạo thanh toán tại chi nhánh này.");
        }
        return createPaymentInternal(dto, userId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<StockReceiptResponseDTO> getUnpaidReceiptsForFinance(Long branchId, Long supplierId, Long userId) {
        if (branchId == null || branchId <= 0 || supplierId == null || supplierId <= 0) {
            return List.of();
        }
        if (!canAccessBranchForFinance(userId, branchId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem phiếu nhập của chi nhánh này.");
        }
        List<StockMovement> allRows = stockMovementRepository.findReceiptsByBranchWithDetails(branchId, supplierId, null, null);
        if (allRows == null || allRows.isEmpty()) {
            return List.of();
        }

        Map<String, List<StockMovement>> grouped = new LinkedHashMap<>();
        for (StockMovement m : allRows) {
            grouped.computeIfAbsent(m.getMovementCode(), k -> new ArrayList<>()).add(m);
        }

        Map<String, BigDecimal> paidByCode = new HashMap<>();
        Map<Long, BigDecimal> paidById = new HashMap<>();
        BigDecimal totalPaidAll = BigDecimal.ZERO;
        List<FinancialTransaction> txs = financialTransactionRepository.findSupplierPayments(branchId, supplierId, null, null);
        if (txs != null) {
            for (FinancialTransaction tx : txs) {
                if (tx.getStatus() == FinancialTxStatus.CANCELLED || tx.getAmount() == null) continue;
                totalPaidAll = totalPaidAll.add(tx.getAmount());
                if (tx.getReceiptCode() != null) paidByCode.merge(tx.getReceiptCode(), tx.getAmount(), BigDecimal::add);
                if (tx.getReceiptMovementId() != null) paidById.merge(tx.getReceiptMovementId(), tx.getAmount(), BigDecimal::add);
            }
        }

        // Xây dựng danh sách phiếu theo thứ tự cũ nhất -> mới nhất để phân bổ FIFO phần tiền trả chung / dư
        List<List<StockMovement>> orderedReceipts = new ArrayList<>(grouped.values());
        for (List<StockMovement> lines : orderedReceipts) {
            lines.sort(Comparator.comparing(StockMovement::getMovementId, Comparator.nullsLast(Comparator.naturalOrder())));
        }
        orderedReceipts.sort(Comparator
                .comparing((List<StockMovement> lines) -> lines.get(0).getMovementAt(), Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(lines -> lines.get(0).getMovementId(), Comparator.nullsLast(Comparator.naturalOrder())));

        BigDecimal totalImportAll = BigDecimal.ZERO;
        BigDecimal totalDirectApplied = BigDecimal.ZERO;
        List<BigDecimal> receiptTotals = new ArrayList<>(orderedReceipts.size());
        List<BigDecimal> receiptDirectPaids = new ArrayList<>(orderedReceipts.size());
        for (List<StockMovement> lines : orderedReceipts) {
            StockMovement head = lines.get(0);
            BigDecimal total = computeReceiptTotal(lines);
            BigDecimal directPaid = paidByCode.getOrDefault(head.getMovementCode(),
                    paidById.getOrDefault(head.getMovementId(), BigDecimal.ZERO));
            BigDecimal cappedDirect = directPaid.min(total);
            receiptTotals.add(total);
            receiptDirectPaids.add(cappedDirect);
            totalImportAll = totalImportAll.add(total);
            totalDirectApplied = totalDirectApplied.add(cappedDirect);
        }

        if (totalImportAll.subtract(totalPaidAll).compareTo(BigDecimal.ZERO) <= 0) {
            return List.of();
        }

        BigDecimal unallocatedCredit = totalPaidAll.subtract(totalDirectApplied).max(BigDecimal.ZERO);

        List<StockReceiptResponseDTO> result = new ArrayList<>();
        for (int i = 0; i < orderedReceipts.size(); i++) {
            List<StockMovement> lines = orderedReceipts.get(i);
            StockMovement head = lines.get(0);
            BigDecimal total = receiptTotals.get(i);
            BigDecimal directPaid = receiptDirectPaids.get(i);
            BigDecimal rawRemaining = total.subtract(directPaid);
            if (rawRemaining.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal creditApplied = rawRemaining.min(unallocatedCredit);
            unallocatedCredit = unallocatedCredit.subtract(creditApplied);
            BigDecimal effectivePaid = directPaid.add(creditApplied);
            BigDecimal remaining = total.subtract(effectivePaid);
            if (remaining.compareTo(BigDecimal.ZERO) > 0) {
                Map<String, String> meta = StockMovementNoteCodec.decode(head.getNotes());
                StockReceiptResponseDTO dto = new StockReceiptResponseDTO(
                        head.getMovementId(),
                        head.getMovementCode(),
                        branchId,
                        supplierId,
                        head.getMovementAt() != null ? head.getMovementAt().toLocalDate() : LocalDate.now(),
                        total
                );
                dto.setSupplierInvoiceNo(meta.get("inv"));
                dto.setPaidAmount(effectivePaid);
                dto.setRemainingDebt(remaining);
                result.add(dto);
            }
        }
        Collections.reverse(result);
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public SupplierDebtSummaryDTO getSupplierDebtDetailForFinance(Long branchId, Long supplierId, Long userId) {
        if (branchId == null || branchId <= 0 || supplierId == null || supplierId <= 0) {
            bad("Thông tin chi nhánh hoặc nhà cung cấp không hợp lệ.");
        }
        if (!canAccessBranchForFinance(userId, branchId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem công nợ nhà cung cấp của chi nhánh này.");
        }
        Supplier s = supplierRepository.findById(supplierId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy nhà cung cấp."));

        long receiptCount = stockMovementRepository.countReceiptsByBranchAndSupplier(branchId, supplierId);
        BigDecimal totalImport = stockMovementRepository.sumReceiptAmountByBranchAndSupplier(branchId, supplierId);
        if (totalImport == null) totalImport = BigDecimal.ZERO;
        BigDecimal totalPaid = financialTransactionRepository.sumSupplierPaidByBranchAndSupplier(branchId, supplierId);
        if (totalPaid == null) totalPaid = BigDecimal.ZERO;
        BigDecimal remaining = totalImport.subtract(totalPaid);
        if (remaining.compareTo(BigDecimal.ZERO) < 0) remaining = BigDecimal.ZERO;

        return new SupplierDebtSummaryDTO(
                s.getSupplierId(),
                s.getSupplierCode(),
                s.getSupplierName(),
                s.getTaxCode(),
                s.getPhoneNumber(),
                s.getIsActive(),
                (int) receiptCount,
                totalImport,
                totalPaid,
                remaining
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<StockReceiptResponseDTO> getReceiptsForFinance(
            Long branchId,
            Long supplierId,
            String keyword,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable,
            Long userId) {
        if (branchId == null || branchId <= 0) bad("Chi nhánh không hợp lệ.");
        if (!canAccessBranchForFinance(userId, branchId)) {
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

        Map<String, BigDecimal> paidByCode = new HashMap<>();
        Map<Long, BigDecimal> paidById = new HashMap<>();
        List<FinancialTransaction> txs = financialTransactionRepository.findSupplierPayments(branchId, supplierId, null, null);
        if (txs != null) {
            for (FinancialTransaction tx : txs) {
                if (tx.getStatus() == FinancialTxStatus.CANCELLED || tx.getAmount() == null) continue;
                if (tx.getReceiptCode() != null) paidByCode.merge(tx.getReceiptCode(), tx.getAmount(), BigDecimal::add);
                if (tx.getReceiptMovementId() != null) paidById.merge(tx.getReceiptMovementId(), tx.getAmount(), BigDecimal::add);
            }
        }

        String kw = trimToNull(keyword);
        String kwLower = kw != null ? kw.toLowerCase(Locale.ROOT) : null;

        List<StockReceiptResponseDTO> list = new ArrayList<>();
        for (List<StockMovement> lines : grouped.values()) {
            lines.sort(Comparator.comparing(StockMovement::getMovementId, Comparator.nullsLast(Comparator.naturalOrder())));
            StockMovement head = lines.get(0);
            Map<String, String> meta = StockMovementNoteCodec.decode(head.getNotes());
            BigDecimal total = computeReceiptTotal(lines);
            BigDecimal paid = paidByCode.getOrDefault(head.getMovementCode(),
                    paidById.getOrDefault(head.getMovementId(), BigDecimal.ZERO));
            BigDecimal remaining = total.subtract(paid).max(BigDecimal.ZERO);

            StockReceiptResponseDTO dto = new StockReceiptResponseDTO(
                    head.getMovementId(),
                    head.getMovementCode(),
                    head.getBranch() != null ? head.getBranch().getBranchId() : branchId,
                    head.getSupplier() != null ? head.getSupplier().getSupplierId() : supplierId,
                    head.getMovementAt() != null ? head.getMovementAt().toLocalDate() : LocalDate.now(),
                    total
            );
            dto.setBranchName(head.getBranch() != null ? head.getBranch().getBranchName() : null);
            if (head.getSupplier() != null) {
                dto.setSupplierCode(head.getSupplier().getSupplierCode());
                dto.setSupplierName(head.getSupplier().getSupplierName());
            }
            dto.setSupplierInvoiceNo(meta.get("inv"));
            dto.setPaidAmount(paid);
            dto.setRemainingDebt(remaining);
            dto.setNotes(meta.get("note"));

            if (kwLower != null) {
                boolean match = containsIgnoreCase(dto.getReceiptCode(), kwLower)
                        || containsIgnoreCase(dto.getSupplierInvoiceNo(), kwLower)
                        || containsIgnoreCase(dto.getSupplierName(), kwLower)
                        || containsIgnoreCase(dto.getSupplierCode(), kwLower);
                if (!match) continue;
            }
            list.add(dto);
        }

        int total = list.size();
        if (pageable == null || pageable.isUnpaged()) {
            return new PageImpl<>(list);
        }
        int start = (int) Math.min((long) pageable.getPageNumber() * pageable.getPageSize(), total);
        int end = Math.min(start + pageable.getPageSize(), total);
        return new PageImpl<>(list.subList(start, end), pageable, total);
    }

    private boolean canAccessBranchForFinance(Long userId, Long branchId) {
        if (accessService.canAccessBranch(userId, branchId)) return true;
        if (userId == null || userId <= 0 || branchId == null || branchId <= 0) return false;
        boolean hasFinancePerm = userRepository.hasActivePermission(userId, "FINANCE_EXPENSES")
                || userRepository.hasActivePermission(userId, "FINANCE_DASHBOARD")
                || userRepository.hasActivePermission(userId, "SUPPLIER_MANAGE");
        if (!hasFinancePerm) return false;
        Set<Long> activeBranches = new java.util.LinkedHashSet<>(userRepository.findManagedBranchIds(userId));
        if (staffProfileRepository != null) {
            staffProfileRepository.findByUser_UserId(userId)
                    .ifPresent(sp -> activeBranches.addAll(sp.getActiveBranchIds()));
        }
        return activeBranches.contains(branchId);
    }

    private SupplierPaymentResponseDTO createPaymentInternal(SupplierPaymentCreateDTO dto, Long userId) {
        if (dto.getSupplierId() == null || dto.getSupplierId() <= 0) bad("Vui lòng chọn nhà cung cấp.");
        if (dto.getAmount() == null || dto.getAmount().compareTo(BigDecimal.ZERO) <= 0) bad("Số tiền thanh toán phải lớn hơn 0.");

        LocalDate today = LocalDate.now();
        LocalDate paymentDate = dto.getPaymentDate() == null ? today : dto.getPaymentDate();
        if (paymentDate.isAfter(today)) bad("Ngày thanh toán không được ở tương lai.");

        String method = dto.getPaymentMethod() == null || dto.getPaymentMethod().isBlank()
                ? "BANK_TRANSFER"
                : dto.getPaymentMethod().trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_METHODS.contains(method)) {
            bad("Hình thức thanh toán chỉ chấp nhận CASH (Tiền mặt) hoặc BANK_TRANSFER (Chuyển khoản).");
        }

        String refNo = trimToNull(dto.getReferenceNo());
        if (refNo != null && !REFERENCE_NO_PATTERN.matcher(refNo).matches()) {
            bad("Số chứng từ / Mã giao dịch tối đa 100 ký tự và chỉ chứa chữ, số, ., _, /, -.");
        }

        String notes = trimToNull(dto.getNotes());
        if (notes != null && notes.length() > 255) bad("Ghi chú thanh toán tối đa 255 ký tự.");

        String clientReqId = trimToNull(dto.getClientRequestId());
        long nowMs = System.currentTimeMillis();
        recentRequestIds.entrySet().removeIf(e -> nowMs - e.getValue() > 30_000L);
        recentPaymentFingerprints.entrySet().removeIf(e -> nowMs - e.getValue() > 5_000L);
        final String reqKey = clientReqId != null ? (userId + "::" + clientReqId) : null;
        if (reqKey != null) {
            Long prevTime = recentRequestIds.putIfAbsent(reqKey, nowMs);
            if (prevTime != null && (nowMs - prevTime) <= 30_000L) {
                bad("Yêu cầu thanh toán đang được xử lý hoặc vừa được gửi. Vui lòng không bấm thanh toán nhiều lần.");
            }
        }

        String fpKeyAcquired = null;
        long fpTimestamp = nowMs;
        try {
            Branch branch = branchRepository.findById(dto.getBranchId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy chi nhánh."));

            Supplier supplier = supplierRepository.findByIdForUpdate(dto.getSupplierId())
                    .orElseGet(() -> supplierRepository.findById(dto.getSupplierId())
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy nhà cung cấp.")));

            BigDecimal amount = dto.getAmount().setScale(2, RoundingMode.HALF_UP);

            Long targetReceiptId = (dto.getReceiptId() != null && dto.getReceiptId() > 0) ? dto.getReceiptId() : null;
            List<FinancialTransaction> recentDups = financialTransactionRepository.findRecentDuplicateSupplierPayments(
                    branch.getBranchId(), supplier.getSupplierId(), amount, LocalDateTime.now().minusSeconds(5));
            if (recentDups != null) {
                for (FinancialTransaction dup : recentDups) {
                    if (Objects.equals(targetReceiptId, dup.getReceiptMovementId())) {
                        bad("Giao dịch thanh toán cùng số tiền vừa được ghi nhận cách đây vài giây. Vui lòng kiểm tra lại lịch sử thanh toán.");
                    }
                }
            }

            // Chống lặp giao dịch trong cửa sổ 5 giây kể cả khi paymentDate < today (transactedAt nằm trong quá khứ)
            long fpNow = System.currentTimeMillis();
            recentPaymentFingerprints.entrySet().removeIf(e -> fpNow - e.getValue() > 5_000L);
            String candidateFpKey = branch.getBranchId() + "::" + supplier.getSupplierId() + "::"
                    + (targetReceiptId != null ? targetReceiptId : "GEN") + "::" + paymentDate + "::" + amount.toPlainString();
            Long prevFp = recentPaymentFingerprints.putIfAbsent(candidateFpKey, fpNow);
            if (prevFp != null && (fpNow - prevFp) <= 5_000L) {
                bad("Giao dịch thanh toán cùng số tiền vừa được ghi nhận cách đây vài giây. Vui lòng kiểm tra lại lịch sử thanh toán.");
            }
            fpKeyAcquired = candidateFpKey;
            fpTimestamp = fpNow;

            StockMovement linkedReceiptHead = null;
            if (targetReceiptId != null) {
                linkedReceiptHead = stockMovementRepository.findByIdForUpdate(targetReceiptId)
                        .orElseGet(() -> stockMovementRepository.findById(targetReceiptId)
                                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy phiếu nhập kho.")));

                if ((linkedReceiptHead.getMovementType() != null && linkedReceiptHead.getMovementType() != StockMovementType.RECEIPT)
                        || !linkedReceiptHead.getBranch().getBranchId().equals(branch.getBranchId())
                        || linkedReceiptHead.getSupplier() == null
                        || !linkedReceiptHead.getSupplier().getSupplierId().equals(supplier.getSupplierId())) {
                    bad("Phiếu nhập được chọn không thuộc nhà cung cấp hoặc chi nhánh này.");
                }
                BigDecimal receiptTotal = stockMovementRepository.sumReceiptTotalByMovementCode(linkedReceiptHead.getMovementCode());
                if (receiptTotal == null || receiptTotal.compareTo(BigDecimal.ZERO) == 0) {
                    BigDecimal q = linkedReceiptHead.getQtyChange() != null ? linkedReceiptHead.getQtyChange().abs() : BigDecimal.ZERO;
                    BigDecimal u = linkedReceiptHead.getUnitCost() != null ? linkedReceiptHead.getUnitCost() : BigDecimal.ZERO;
                    receiptTotal = q.multiply(u).setScale(2, RoundingMode.HALF_UP);
                }

                BigDecimal paidForReceipt = BigDecimal.ZERO;
                List<FinancialTransaction> existingTxs = financialTransactionRepository.findSupplierPayments(
                        branch.getBranchId(), supplier.getSupplierId(), null, null);
                if (existingTxs != null) {
                    for (FinancialTransaction tx : existingTxs) {
                        if (tx.getStatus() == FinancialTxStatus.CANCELLED || tx.getAmount() == null) continue;
                        if (Objects.equals(linkedReceiptHead.getMovementCode(), tx.getReceiptCode())
                                || Objects.equals(targetReceiptId, tx.getReceiptMovementId())) {
                            paidForReceipt = paidForReceipt.add(tx.getAmount());
                        }
                    }
                }
                BigDecimal receiptRemaining = receiptTotal.subtract(paidForReceipt);
                if (receiptRemaining.compareTo(BigDecimal.ZERO) <= 0) {
                    bad("Phiếu nhập " + linkedReceiptHead.getMovementCode() + " đã được thanh toán đủ, không còn công nợ.");
                }
                if (amount.compareTo(receiptRemaining) > 0) {
                    bad("Số tiền thanh toán (" + amount + ") vượt quá công nợ còn lại của phiếu nhập "
                            + linkedReceiptHead.getMovementCode() + " (Còn nợ: " + receiptRemaining + ").");
                }
            }

            BigDecimal totalImport = stockMovementRepository.sumReceiptAmountByBranchAndSupplier(
                    branch.getBranchId(), supplier.getSupplierId());
            if (totalImport == null) totalImport = BigDecimal.ZERO;
            BigDecimal totalPaid = financialTransactionRepository.sumSupplierPaidByBranchAndSupplier(
                    branch.getBranchId(), supplier.getSupplierId());
            if (totalPaid == null) totalPaid = BigDecimal.ZERO;
            BigDecimal totalRemaining = totalImport.subtract(totalPaid);

            if (linkedReceiptHead == null || totalImport.compareTo(BigDecimal.ZERO) > 0) {
                if (totalRemaining.compareTo(BigDecimal.ZERO) <= 0) {
                    bad("Nhà cung cấp " + supplier.getSupplierName() + " không còn công nợ tại chi nhánh này.");
                }
                if (amount.compareTo(totalRemaining) > 0) {
                    bad("Số tiền thanh toán (" + amount + ") vượt quá tổng công nợ hiện tại của nhà cung cấp "
                            + supplier.getSupplierName() + " tại chi nhánh (Còn nợ: " + totalRemaining + ").");
                }
            }

            StaffProfile paidBy = resolveOrCreateStaffProfile(userId, branch);
            User actorUser = paidBy.getUser() != null
                    ? paidBy.getUser()
                    : (userId != null ? userRepository.findById(userId).orElse(null) : null);

            FinancialTransaction payment = new FinancialTransaction();
            payment.setTxCode(generateUniquePaymentCode());
            payment.setDirection(FinancialDirection.OUT);
            payment.setTxCategory(FinancialTxCategory.SUPPLIER_PAYMENT);
            payment.setTxPaymentMethod("CASH".equals(method) ? FinancialPaymentMethod.CASH : FinancialPaymentMethod.BANK_TRANSFER);
            payment.setBranch(branch);
            payment.setSupplier(supplier);
            payment.setStaff(paidBy);
            payment.setCreatedBy(actorUser);
            payment.setAmount(amount);
            payment.setStatus(FinancialTxStatus.COMPLETED);
            payment.setTransactedAt(paymentDate.equals(today) ? LocalDateTime.now() : paymentDate.atTime(LocalTime.NOON));
            if (linkedReceiptHead != null) {
                payment.setReceiptMovementId(linkedReceiptHead.getMovementId());
                payment.setReceiptCode(linkedReceiptHead.getMovementCode());
            }
            payment.setPaymentDate(paymentDate);
            payment.setReferenceNo(refNo);
            payment.setNotes(notes);
            String rawSig = trimToNull(dto.getSignatureData());
            if (rawSig != null) {
                payment.setSignatureUrl(com.cvdcms.util.InventoryFileStorageUtil.saveSignatureDataUrl(
                        rawSig, "supplier-payment"));
            }

            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                final String finalFpKey = fpKeyAcquired;
                final long finalFpTs = fpTimestamp;
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {
                        if (status != STATUS_COMMITTED) {
                            if (reqKey != null) {
                                recentRequestIds.remove(reqKey, nowMs);
                            }
                            if (finalFpKey != null) {
                                recentPaymentFingerprints.remove(finalFpKey, finalFpTs);
                            }
                        }
                    }
                });
            }

            FinancialTransaction saved = financialTransactionRepository.save(payment);
            return toDTO(saved != null ? saved : payment);
        } catch (RuntimeException | Error ex) {
            if (reqKey != null) {
                recentRequestIds.remove(reqKey, nowMs);
            }
            if (fpKeyAcquired != null) {
                recentPaymentFingerprints.remove(fpKeyAcquired, fpTimestamp);
            }
            throw ex;
        }
    }

    private String generateUniquePaymentCode() {
        String code;
        do {
            long next = CODE_SEQ.updateAndGet(prev -> Math.max(System.currentTimeMillis(), prev + 1));
            code = "PC" + next;
        } while (financialTransactionRepository.existsByTxCode(code));
        return code;
    }

    private StaffProfile resolveOrCreateStaffProfile(Long userId, Branch fallbackBranch) {
        return staffRepository.findByUser_UserId(userId).orElseGet(() -> {
            if (!accessService.isAdmin(userId)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Tài khoản hiện tại chưa được liên kết với hồ sơ nhân viên.");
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

    private BigDecimal computeReceiptTotal(List<StockMovement> lines) {
        BigDecimal total = BigDecimal.ZERO;
        for (StockMovement m : lines) {
            BigDecimal q = m.getQtyChange() != null ? m.getQtyChange().abs() : BigDecimal.ZERO;
            BigDecimal u = m.getUnitCost() != null ? m.getUnitCost() : BigDecimal.ZERO;
            total = total.add(q.multiply(u).setScale(2, RoundingMode.HALF_UP));
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    private SupplierPaymentResponseDTO toDTO(FinancialTransaction sp) {
        SupplierPaymentResponseDTO dto = new SupplierPaymentResponseDTO();
        dto.setSupplierPaymentId(sp.getTxId());
        dto.setPaymentCode(sp.getTxCode());
        dto.setBranchId(sp.getBranch().getBranchId());
        dto.setBranchName(sp.getBranch().getBranchName());
        dto.setSupplierId(sp.getSupplier().getSupplierId());
        dto.setSupplierCode(sp.getSupplier().getSupplierCode());
        dto.setSupplierName(sp.getSupplier().getSupplierName());
        dto.setReceiptId(sp.getReceiptMovementId());
        dto.setReceiptCode(sp.getReceiptCode());
        dto.setPaymentDate(sp.getPaymentDate());
        dto.setAmount(sp.getAmount());
        dto.setPaymentMethod(sp.getTxPaymentMethod() == FinancialPaymentMethod.CASH ? "CASH" : "BANK_TRANSFER");
        dto.setReferenceNo(sp.getReferenceNo());
        dto.setPaidByName(sp.getStaff() != null ? sp.getStaff().getFullName() : null);
        dto.setNotes(sp.getNotes());
        dto.setSignatureUrl(sp.getSignatureUrl());
        dto.setCreatedAt(sp.getTransactedAt());
        return dto;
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
