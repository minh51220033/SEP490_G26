package com.cvdcms.service.impl;

import com.cvdcms.DTO.PaymentAllocationDTO;
import com.cvdcms.DTO.PaymentAllocationPreviewDTO;
import com.cvdcms.entity.FinancialTransaction;
import com.cvdcms.entity.Invoice;
import com.cvdcms.entity.InvoiceItem;
import com.cvdcms.entity.enums.FinancialTxCategory;
import com.cvdcms.entity.enums.InvoiceItemPaymentStatus;
import com.cvdcms.entity.enums.InvoiceItemType;
import com.cvdcms.entity.vo.FinancialTxAllocationVO;
import com.cvdcms.repository.FinancialTransactionRepository;
import com.cvdcms.repository.InvoiceItemRepository;
import com.cvdcms.repository.InvoiceRepository;
import com.cvdcms.service.PaymentAllocationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * [Phân hệ]: Phân bổ Thanh toán Chi tiết (FIFO từng dòng hóa đơn)
 * [Vai trò]: Service khởi tạo công nợ từng dòng khi lập hóa đơn, xem trước (preview) và thực thi phân bổ FIFO (Dịch vụ -> Thuốc -> Phụ thu) cho mỗi đợt thu một phần hoặc thu đủ, lưu trữ trong {@code financial_transactions.allocations_json}, đồng thời tái dựng lịch sử số dư nợ sau từng lần thanh toán.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PaymentAllocationServiceImpl implements PaymentAllocationService {

    private static final List<FinancialTxCategory> PAYMENT_CATEGORIES = List.of(FinancialTxCategory.PATIENT_PAYMENT);

    private final FinancialTransactionRepository financialTransactionRepository;
    private final InvoiceItemRepository invoiceItemRepository;
    private final InvoiceRepository invoiceRepository;

    @Override
    public void initializeItemizedDebtOnInvoiceCreation(Invoice invoice) {
        if (invoice == null || invoice.getItems() == null || invoice.getItems().isEmpty()) {
            return;
        }

        List<InvoiceItem> items = invoice.getItems();
        List<InvoiceItem> services = items.stream()
                .filter(it -> it.getItemType() == null || it.getItemType() == InvoiceItemType.SERVICE)
                .toList();
        List<InvoiceItem> medicines = items.stream()
                .filter(it -> it.getItemType() != null && it.getItemType() == InvoiceItemType.MEDICINE)
                .toList();

        int order = 1;

        BigDecimal totalDiscount = invoice.getTotalDiscount() != null ? invoice.getTotalDiscount() : BigDecimal.ZERO;
        BigDecimal totalService = services.stream()
                .map(it -> it.getFinalAmount() != null ? it.getFinalAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (totalDiscount.compareTo(totalService) > 0) {
            totalDiscount = totalService;
        }

        BigDecimal allocatedDiscountSum = BigDecimal.ZERO;
        int discountScale = totalDiscount.stripTrailingZeros().scale() <= 0 ? 0 : 2;

        for (int i = 0; i < services.size(); i++) {
            InvoiceItem item = services.get(i);
            item.setLineOrder(order++);
            BigDecimal lineAmount = item.getFinalAmount() != null ? item.getFinalAmount() : BigDecimal.ZERO;

            BigDecimal itemDiscount = BigDecimal.ZERO;
            if (totalService.compareTo(BigDecimal.ZERO) > 0 && totalDiscount.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal remainingDiscount = totalDiscount.subtract(allocatedDiscountSum).max(BigDecimal.ZERO);
                if (i == services.size() - 1) {
                    itemDiscount = remainingDiscount.min(lineAmount);
                } else {
                    itemDiscount = totalDiscount.multiply(lineAmount)
                            .divide(totalService, discountScale, RoundingMode.HALF_UP)
                            .min(lineAmount)
                            .min(remainingDiscount)
                            .max(BigDecimal.ZERO);
                }
                itemDiscount = itemDiscount.setScale(2, RoundingMode.HALF_UP);
                allocatedDiscountSum = allocatedDiscountSum.add(itemDiscount);
            }

            item.setDiscountAmount(itemDiscount);
            BigDecimal payable = lineAmount.subtract(itemDiscount);
            item.setPayableAmount(payable);
            item.setPaidAmount(BigDecimal.ZERO);
            item.setRemainingDebt(payable);
            item.setPaymentStatus(payable.compareTo(BigDecimal.ZERO) == 0 ? InvoiceItemPaymentStatus.PAID : InvoiceItemPaymentStatus.UNPAID);
        }

        for (InvoiceItem med : medicines) {
            med.setLineOrder(order++);
            med.setDiscountAmount(BigDecimal.ZERO);
            BigDecimal payable = med.getFinalAmount() != null ? med.getFinalAmount() : BigDecimal.ZERO;
            med.setPayableAmount(payable);
            med.setPaidAmount(BigDecimal.ZERO);
            med.setRemainingDebt(payable);
            med.setPaymentStatus(payable.compareTo(BigDecimal.ZERO) == 0 ? InvoiceItemPaymentStatus.PAID : InvoiceItemPaymentStatus.UNPAID);
        }

        BigDecimal surcharge = invoice.getSurchargeAmount() != null ? invoice.getSurchargeAmount() : BigDecimal.ZERO;
        invoice.setSurchargePaidAmount(BigDecimal.ZERO);
        invoice.setSurchargeRemainingDebt(surcharge);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentAllocationPreviewDTO previewPaymentAllocation(Long invoiceId, BigDecimal paymentAmount) {
        if (invoiceId == null) {
            throw new IllegalArgumentException("invoiceId không được để trống.");
        }
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hóa đơn ID: " + invoiceId));

        BigDecimal payAmount = paymentAmount != null ? paymentAmount : BigDecimal.ZERO;
        if (payAmount.compareTo(BigDecimal.ZERO) < 0) {
            payAmount = BigDecimal.ZERO;
        }

        List<InvoiceItem> items = invoiceItemRepository.findByInvoice_InvoiceIdOrderByLineOrderAscItemIdAsc(invoiceId);
        List<PaymentAllocationPreviewDTO.ItemAllocationPreview> previewItems = new ArrayList<>();

        BigDecimal unallocated = payAmount;
        int orderCount = 1;

        for (InvoiceItem item : items) {
            BigDecimal payable = item.getPayableAmount() != null ? item.getPayableAmount() : (item.getFinalAmount() != null ? item.getFinalAmount() : BigDecimal.ZERO);
            BigDecimal prevPaid = item.getPaidAmount() != null ? item.getPaidAmount() : BigDecimal.ZERO;
            BigDecimal currentDebt = item.getRemainingDebt() != null ? item.getRemainingDebt() : payable.subtract(prevPaid).max(BigDecimal.ZERO);

            BigDecimal alloc = BigDecimal.ZERO;
            if (unallocated.compareTo(BigDecimal.ZERO) > 0 && currentDebt.compareTo(BigDecimal.ZERO) > 0) {
                alloc = unallocated.min(currentDebt);
                unallocated = unallocated.subtract(alloc);
            }

            BigDecimal remainingAfter = currentDebt.subtract(alloc);
            String statusAfter = remainingAfter.compareTo(BigDecimal.ZERO) == 0 ? "PAID" : ((prevPaid.add(alloc)).compareTo(BigDecimal.ZERO) > 0 ? "PARTIAL" : "UNPAID");

            previewItems.add(PaymentAllocationPreviewDTO.ItemAllocationPreview.builder()
                    .lineOrder(item.getLineOrder() != null ? item.getLineOrder() : orderCount++)
                    .itemId(item.getItemId())
                    .itemType(item.getItemType() != null ? item.getItemType().name() : "SERVICE")
                    .itemTitle(item.getItemName())
                    .originalAmount(item.getFinalAmount())
                    .discountAmount(item.getDiscountAmount() != null ? item.getDiscountAmount() : BigDecimal.ZERO)
                    .payableAmount(payable)
                    .previouslyPaidAmount(prevPaid)
                    .currentDebt(currentDebt)
                    .allocatedAmount(alloc)
                    .remainingDebtAfter(remainingAfter)
                    .statusAfter(statusAfter)
                    .build());
        }

        if (invoice.getSurchargeAmount() != null && invoice.getSurchargeAmount().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal surchPayable = invoice.getSurchargeAmount();
            BigDecimal surchPrevPaid = invoice.getSurchargePaidAmount() != null ? invoice.getSurchargePaidAmount() : BigDecimal.ZERO;
            BigDecimal surchDebt = invoice.getSurchargeRemainingDebt() != null ? invoice.getSurchargeRemainingDebt() : surchPayable.subtract(surchPrevPaid).max(BigDecimal.ZERO);

            BigDecimal surchAlloc = BigDecimal.ZERO;
            if (unallocated.compareTo(BigDecimal.ZERO) > 0 && surchDebt.compareTo(BigDecimal.ZERO) > 0) {
                surchAlloc = unallocated.min(surchDebt);
                unallocated = unallocated.subtract(surchAlloc);
            }

            BigDecimal surchRemainingAfter = surchDebt.subtract(surchAlloc);
            String surchStatusAfter = surchRemainingAfter.compareTo(BigDecimal.ZERO) == 0 ? "PAID" : ((surchPrevPaid.add(surchAlloc)).compareTo(BigDecimal.ZERO) > 0 ? "PARTIAL" : "UNPAID");

            String desc = invoice.getSurchargeDescription() != null && !invoice.getSurchargeDescription().isBlank()
                    ? invoice.getSurchargeDescription() : "Phí phát sinh ngoài danh mục";

            previewItems.add(PaymentAllocationPreviewDTO.ItemAllocationPreview.builder()
                    .lineOrder(999)
                    .itemId(null)
                    .itemType("SURCHARGE")
                    .itemTitle("Phụ thu: " + desc)
                    .originalAmount(surchPayable)
                    .discountAmount(BigDecimal.ZERO)
                    .payableAmount(surchPayable)
                    .previouslyPaidAmount(surchPrevPaid)
                    .currentDebt(surchDebt)
                    .allocatedAmount(surchAlloc)
                    .remainingDebtAfter(surchRemainingAfter)
                    .statusAfter(surchStatusAfter)
                    .build());
        }

        BigDecimal currentTotalDebt = invoice.getRemainingDebt() != null ? invoice.getRemainingDebt() : BigDecimal.ZERO;
        BigDecimal debtAfter = currentTotalDebt.subtract(payAmount).max(BigDecimal.ZERO);

        return PaymentAllocationPreviewDTO.builder()
                .invoiceId(invoice.getInvoiceId())
                .invoiceCode(invoice.getInvoiceCode())
                .paymentAmount(payAmount)
                .invoiceTotalAmount(invoice.getTotalAmount())
                .invoicePaidAmount(invoice.getPaidAmount())
                .invoiceRemainingDebt(currentTotalDebt)
                .remainingDebtAfterPayment(debtAfter)
                .items(previewItems)
                .build();
    }

    @Override
    public List<FinancialTxAllocationVO> allocatePayment(FinancialTransaction payment, BigDecimal amount) {
        if (payment == null || payment.getInvoice() == null) {
            throw new IllegalArgumentException("Khoản thanh toán phải liên kết với hóa đơn hợp lệ.");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Số tiền phân bổ phải lớn hơn 0.");
        }

        Invoice invoice = payment.getInvoice();
        Long invoiceId = invoice.getInvoiceId();
        List<InvoiceItem> items = invoiceItemRepository.findByInvoice_InvoiceIdOrderByLineOrderAscItemIdAsc(invoiceId);

        List<FinancialTxAllocationVO> allocations = new ArrayList<>();
        BigDecimal unallocated = amount;
        LocalDateTime now = LocalDateTime.now();
        long idBase = (payment.getTxId() != null ? payment.getTxId() * 1000L : 1000L);
        int seq = 1;

        for (InvoiceItem item : items) {
            if (unallocated.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }

            BigDecimal currentDebt = item.getRemainingDebt();
            if (currentDebt == null) {
                BigDecimal payable = item.getPayableAmount() != null ? item.getPayableAmount() : item.getFinalAmount();
                BigDecimal paid = item.getPaidAmount() != null ? item.getPaidAmount() : BigDecimal.ZERO;
                currentDebt = payable.subtract(paid).max(BigDecimal.ZERO);
                item.setRemainingDebt(currentDebt);
            }

            if (currentDebt.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal alloc = unallocated.min(currentDebt);

                BigDecimal oldPaid = item.getPaidAmount() != null ? item.getPaidAmount() : BigDecimal.ZERO;
                BigDecimal newPaid = oldPaid.add(alloc);
                BigDecimal newDebt = currentDebt.subtract(alloc);

                item.setPaidAmount(newPaid);
                item.setRemainingDebt(newDebt);
                item.setPaymentStatus(newDebt.compareTo(BigDecimal.ZERO) == 0 ? InvoiceItemPaymentStatus.PAID : InvoiceItemPaymentStatus.PARTIAL);
                invoiceItemRepository.save(item);

                FinancialTxAllocationVO vo = FinancialTxAllocationVO.builder()
                        .allocationId(idBase + (seq++))
                        .invoiceId(invoiceId)
                        .invoiceItemId(item.getItemId())
                        .itemType(item.getItemType() != null ? item.getItemType().name() : "SERVICE")
                        .itemTitle(item.getItemName())
                        .lineOrder(item.getLineOrder() != null ? item.getLineOrder() : 1)
                        .amount(alloc)
                        .notes("Phân bổ từ phiếu thu " + payment.getPaymentCode())
                        .createdAt(now)
                        .build();
                allocations.add(vo);

                unallocated = unallocated.subtract(alloc);
            }
        }

        if (unallocated.compareTo(BigDecimal.ZERO) > 0 && invoice.getSurchargeAmount() != null && invoice.getSurchargeAmount().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal surchDebt = invoice.getSurchargeRemainingDebt();
            if (surchDebt == null) {
                BigDecimal paid = invoice.getSurchargePaidAmount() != null ? invoice.getSurchargePaidAmount() : BigDecimal.ZERO;
                surchDebt = invoice.getSurchargeAmount().subtract(paid).max(BigDecimal.ZERO);
            }

            if (surchDebt.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal alloc = unallocated.min(surchDebt);

                BigDecimal oldSurchPaid = invoice.getSurchargePaidAmount() != null ? invoice.getSurchargePaidAmount() : BigDecimal.ZERO;
                invoice.setSurchargePaidAmount(oldSurchPaid.add(alloc));
                invoice.setSurchargeRemainingDebt(surchDebt.subtract(alloc));
                invoiceRepository.save(invoice);

                String desc = invoice.getSurchargeDescription() != null && !invoice.getSurchargeDescription().isBlank()
                        ? invoice.getSurchargeDescription() : "Phí phát sinh";
                FinancialTxAllocationVO vo = FinancialTxAllocationVO.builder()
                        .allocationId(idBase + 999L)
                        .invoiceId(invoiceId)
                        .invoiceItemId(null)
                        .itemType("SURCHARGE")
                        .itemTitle("Phụ thu: " + desc)
                        .lineOrder(999)
                        .amount(alloc)
                        .notes("Phân bổ phụ thu từ " + payment.getPaymentCode())
                        .createdAt(now)
                        .build();
                allocations.add(vo);

                unallocated = unallocated.subtract(alloc);
            }
        }

        BigDecimal totalAllocated = allocations.stream()
                .map(FinancialTxAllocationVO::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (totalAllocated.compareTo(amount) != 0) {
            log.warn("Tổng tiền phân bổ ({} đ) không khớp với số tiền thanh toán ({} đ).", totalAllocated, amount);
            throw new IllegalStateException("Tổng tiền phân bổ chi tiết (" + totalAllocated + " đ) không khớp với số tiền thanh toán (" + amount + " đ). Không thể ghi nhận thanh toán thành công.");
        }

        payment.setAllocations(new ArrayList<>(allocations));
        financialTransactionRepository.save(payment);

        return allocations;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentAllocationDTO> getAllocationsByPaymentId(Long paymentId) {
        if (paymentId == null) {
            return List.of();
        }
        FinancialTransaction payment = financialTransactionRepository.findWithDetailsById(paymentId).orElse(null);
        if (payment == null || payment.getAllocationsSafe().isEmpty()) {
            return List.of();
        }

        Long invoiceId = payment.getInvoice() != null ? payment.getInvoice().getInvoiceId() : null;
        Invoice invoice = payment.getInvoice();
        Map<Long, InvoiceItem> itemMap = invoiceId != null
                ? invoiceItemRepository.findByInvoice_InvoiceIdOrderByLineOrderAscItemIdAsc(invoiceId).stream()
                    .filter(it -> it.getItemId() != null)
                    .collect(Collectors.toMap(InvoiceItem::getItemId, it -> it, (a, b) -> a))
                : Map.of();

        List<TxAllocationEntry> chronology = new ArrayList<>();
        if (invoiceId != null) {
            List<FinancialTransaction> invoicePayments = financialTransactionRepository
                    .findByInvoice_InvoiceIdAndTxCategoryInOrderByTransactedAtAscTxIdAsc(invoiceId, PAYMENT_CATEGORIES);
            for (FinancialTransaction tx : invoicePayments) {
                for (FinancialTxAllocationVO vo : tx.getAllocationsSafe()) {
                    chronology.add(new TxAllocationEntry(tx, vo));
                }
            }
        }
        if (chronology.isEmpty()) {
            for (FinancialTxAllocationVO vo : payment.getAllocationsSafe()) {
                chronology.add(new TxAllocationEntry(payment, vo));
            }
        }

        Map<String, SnapshotAfter> snapshots = computeSnapshots(chronology, invoice, itemMap);
        return payment.getAllocationsSafe().stream()
                .sorted(Comparator.comparing(vo -> vo.getLineOrder() != null ? vo.getLineOrder() : Integer.MAX_VALUE))
                .map(vo -> toDTO(payment, vo, invoice, itemMap, snapshots.get(snapshotKey(payment, vo))))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentAllocationDTO> getAllocationsByInvoiceId(Long invoiceId) {
        if (invoiceId == null) {
            return List.of();
        }
        List<FinancialTransaction> payments = financialTransactionRepository
                .findByInvoice_InvoiceIdAndTxCategoryInOrderByTransactedAtAscTxIdAsc(invoiceId, PAYMENT_CATEGORIES);
        if (payments == null || payments.isEmpty()) {
            return List.of();
        }

        Invoice invoice = invoiceRepository.findById(invoiceId).orElse(null);
        Map<Long, InvoiceItem> itemMap = invoiceItemRepository.findByInvoice_InvoiceIdOrderByLineOrderAscItemIdAsc(invoiceId).stream()
                .filter(it -> it.getItemId() != null)
                .collect(Collectors.toMap(InvoiceItem::getItemId, it -> it, (a, b) -> a));

        List<TxAllocationEntry> entries = new ArrayList<>();
        for (FinancialTransaction tx : payments) {
            for (FinancialTxAllocationVO vo : tx.getAllocationsSafe()) {
                entries.add(new TxAllocationEntry(tx, vo));
            }
        }
        if (entries.isEmpty()) {
            return List.of();
        }

        Map<String, SnapshotAfter> snapshots = computeSnapshots(entries, invoice, itemMap);
        return entries.stream()
                .sorted(Comparator
                        .comparing((TxAllocationEntry e) -> e.vo().getLineOrder() != null ? e.vo().getLineOrder() : Integer.MAX_VALUE)
                        .thenComparing(e -> e.createdAt(), Comparator.nullsLast(Comparator.naturalOrder())))
                .map(e -> toDTO(e.tx(), e.vo(), invoice, itemMap, snapshots.get(snapshotKey(e.tx(), e.vo()))))
                .toList();
    }

    private record TxAllocationEntry(FinancialTransaction tx, FinancialTxAllocationVO vo) {
        LocalDateTime createdAt() {
            if (vo != null && vo.getCreatedAt() != null) {
                return vo.getCreatedAt();
            }
            return tx != null ? tx.getTransactedAt() : null;
        }
    }

    private record SnapshotAfter(BigDecimal remainingDebt, String status) {}

    private String snapshotKey(FinancialTransaction tx, FinancialTxAllocationVO vo) {
        long txId = tx != null && tx.getTxId() != null ? tx.getTxId() : 0L;
        long allocId = vo != null && vo.getAllocationId() != null ? vo.getAllocationId() : System.identityHashCode(vo);
        return txId + ":" + allocId;
    }

    private Map<String, SnapshotAfter> computeSnapshots(
            List<TxAllocationEntry> entries,
            Invoice invoice,
            Map<Long, InvoiceItem> itemMap
    ) {
        List<TxAllocationEntry> ordered = new ArrayList<>(entries);
        ordered.sort(Comparator
                .comparing(TxAllocationEntry::createdAt, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(e -> e.tx() != null && e.tx().getTxId() != null ? e.tx().getTxId() : 0L)
                .thenComparing(e -> e.vo() != null && e.vo().getAllocationId() != null ? e.vo().getAllocationId() : 0L));

        Map<String, BigDecimal> cumulativePaidByKey = new HashMap<>();
        Map<String, SnapshotAfter> snapshots = new HashMap<>();

        for (TxAllocationEntry entry : ordered) {
            FinancialTxAllocationVO vo = entry.vo();
            if (vo == null) {
                continue;
            }
            String key;
            BigDecimal targetTotal;
            if (vo.getInvoiceItemId() != null && itemMap.containsKey(vo.getInvoiceItemId())) {
                InvoiceItem it = itemMap.get(vo.getInvoiceItemId());
                key = "ITEM:" + it.getItemId();
                targetTotal = it.getPayableAmount() != null ? it.getPayableAmount()
                        : (it.getFinalAmount() != null ? it.getFinalAmount() : BigDecimal.ZERO);
            } else if ("SURCHARGE".equalsIgnoreCase(vo.getItemType()) && invoice != null) {
                key = "SURCHARGE:" + invoice.getInvoiceId();
                targetTotal = invoice.getSurchargeAmount() != null ? invoice.getSurchargeAmount() : BigDecimal.ZERO;
            } else {
                continue;
            }

            BigDecimal allocAmt = vo.getAmount() != null ? vo.getAmount() : BigDecimal.ZERO;
            BigDecimal newCumPaid = cumulativePaidByKey.getOrDefault(key, BigDecimal.ZERO).add(allocAmt);
            cumulativePaidByKey.put(key, newCumPaid);

            BigDecimal rem = targetTotal.subtract(newCumPaid).max(BigDecimal.ZERO);
            String status = rem.compareTo(BigDecimal.ZERO) == 0 ? "PAID"
                    : (newCumPaid.compareTo(BigDecimal.ZERO) > 0 ? "PARTIAL" : "UNPAID");
            snapshots.put(snapshotKey(entry.tx(), vo), new SnapshotAfter(rem, status));
        }
        return snapshots;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasAllocations(Long invoiceId) {
        if (invoiceId == null) {
            return false;
        }
        List<FinancialTransaction> payments = financialTransactionRepository
                .findByInvoice_InvoiceIdAndTxCategoryInOrderByTransactedAtAscTxIdAsc(invoiceId, PAYMENT_CATEGORIES);
        return payments != null && payments.stream().anyMatch(tx -> !tx.getAllocationsSafe().isEmpty());
    }

    private PaymentAllocationDTO toDTO(
            FinancialTransaction p,
            FinancialTxAllocationVO vo,
            Invoice invoice,
            Map<Long, InvoiceItem> itemMap,
            SnapshotAfter snapshot
    ) {
        String methodName = "Tiền mặt";
        String methodCode = "CASH";
        if (p != null && p.getPaymentMethod() != null) {
            methodCode = p.getPaymentMethod().name();
            methodName = switch (p.getPaymentMethod()) {
                case CASH -> "Tiền mặt";
                case BANK_TRANSFER -> "Chuyển khoản";
                case POS_CARD -> "Thẻ POS";
                case DEPOSIT_WALLET -> "Ví tạm ứng";
            };
        }

        String cashier = (p != null && p.getCashier() != null) ? p.getCashier().getFullName() : "Thu ngân";

        BigDecimal remainingDebt = snapshot != null ? snapshot.remainingDebt() : null;
        String status = snapshot != null ? snapshot.status() : null;
        if (snapshot == null) {
            if (vo.getInvoiceItemId() != null && itemMap.containsKey(vo.getInvoiceItemId())) {
                InvoiceItem it = itemMap.get(vo.getInvoiceItemId());
                remainingDebt = it.getRemainingDebt();
                status = it.getPaymentStatus() != null ? it.getPaymentStatus().name() : "PAID";
            } else if ("SURCHARGE".equalsIgnoreCase(vo.getItemType()) && invoice != null) {
                remainingDebt = invoice.getSurchargeRemainingDebt();
                if (remainingDebt != null && remainingDebt.compareTo(BigDecimal.ZERO) == 0) {
                    status = "PAID";
                } else if (remainingDebt != null && invoice.getSurchargeAmount() != null && remainingDebt.compareTo(invoice.getSurchargeAmount()) < 0) {
                    status = "PARTIAL";
                } else {
                    status = "UNPAID";
                }
            }
        }

        return PaymentAllocationDTO.builder()
                .allocationId(vo.getAllocationId())
                .paymentId(p != null ? p.getPaymentId() : null)
                .paymentCode(p != null ? p.getPaymentCode() : "")
                .itemId(vo.getInvoiceItemId())
                .itemTitle(vo.getItemTitle())
                .itemType(vo.getItemType())
                .lineOrder(vo.getLineOrder())
                .allocatedAmount(vo.getAmount())
                .remainingDebtAfter(remainingDebt)
                .statusAfter(status)
                .paidAt(vo.getCreatedAt() != null ? vo.getCreatedAt() : (p != null ? p.getTransactedAt() : null))
                .paymentMethod(methodCode)
                .paymentMethodName(methodName)
                .cashierName(cashier)
                .notes(vo.getNotes())
                .build();
    }
}
