package com.cvdcms.repository;

import com.cvdcms.entity.InvoiceItem;
import com.cvdcms.entity.enums.InvoicePaymentStatus;
import com.cvdcms.entity.enums.InvoiceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface InvoiceItemRepository extends JpaRepository<InvoiceItem, Long> {

    List<InvoiceItem> findByInvoice_InvoiceId(Long invoiceId);

    List<InvoiceItem> findByInvoice_InvoiceIdOrderByLineOrderAscInvoiceItemIdAsc(Long invoiceId);

    default List<InvoiceItem> findByInvoice_InvoiceIdOrderByLineOrderAscItemIdAsc(Long invoiceId) {
        return findByInvoice_InvoiceIdOrderByLineOrderAscInvoiceItemIdAsc(invoiceId);
    }

    @Query("""
        SELECT ii FROM InvoiceItem ii
        LEFT JOIN FETCH ii.service s
        LEFT JOIN FETCH ii.performedService ps
        LEFT JOIN FETCH ps.planItem pli
        LEFT JOIN FETCH ps.doctor doc
        LEFT JOIN FETCH ps.visit psv
        LEFT JOIN FETCH psv.branch psb
        LEFT JOIN FETCH ii.inventoryItem m
        LEFT JOIN FETCH ii.batch b
        WHERE ii.invoice.invoiceId = :invoiceId
        ORDER BY ii.lineOrder ASC, ii.invoiceItemId ASC
        """)
    List<InvoiceItem> findWithDetailsByInvoiceId(@Param("invoiceId") Long invoiceId);

    @Query("""
        SELECT ii.performedService.performedId FROM InvoiceItem ii
        WHERE ii.performedService IS NOT NULL
          AND ii.invoice.paymentStatus <> :cancelledStatus
          AND ii.invoice.visit.visitId = :visitId
        """)
    List<Long> findBilledPerformedServiceIdsByVisitIdInternal(
            @Param("visitId") Long visitId,
            @Param("cancelledStatus") InvoicePaymentStatus cancelledStatus
    );

    @Query("""
        SELECT COUNT(ii) > 0 FROM InvoiceItem ii
        WHERE ii.performedService.performedId = :performedId
          AND ii.invoice.paymentStatus <> :cancelledStatus
        """)
    boolean existsByPerformedIdAndInvoiceNotCancelledInternal(
            @Param("performedId") Long performedId,
            @Param("cancelledStatus") InvoicePaymentStatus cancelledStatus
    );

    @Query("""
        SELECT ii FROM InvoiceItem ii
        JOIN FETCH ii.invoice inv
        JOIN FETCH ii.performedService ps
        JOIN FETCH ps.planItem pli
        JOIN FETCH pli.plan pl
        WHERE inv.invoiceId = :invoiceId
        """)
    List<InvoiceItem> findWithPlanDetailsByInvoiceId(@Param("invoiceId") Long invoiceId);

    @Query("""
        SELECT ii FROM InvoiceItem ii
        JOIN FETCH ii.invoice inv
        JOIN FETCH ii.performedService ps
        JOIN FETCH ps.planItem pli
        JOIN FETCH pli.plan pl
        WHERE pl.planId IN :planIds
          AND inv.paymentStatus <> :cancelledStatus
        """)
    List<InvoiceItem> findActivePlanInvoiceItems(
            @Param("planIds") Collection<Long> planIds,
            @Param("cancelledStatus") InvoicePaymentStatus cancelledStatus
    );

    boolean existsByPerformedService_PerformedId(Long performedId);

    default boolean existsByPerformedIdAndInvoiceNotCancelled(Long performedId) {
        return existsByPerformedIdAndInvoiceNotCancelledInternal(performedId, InvoicePaymentStatus.CANCELLED);
    }

    default boolean existsByPerformedIdAndInvoiceNotCancelled(Long performedId, InvoiceStatus cancelledStatus) {
        return existsByPerformedIdAndInvoiceNotCancelledInternal(performedId, InvoicePaymentStatus.CANCELLED);
    }

    default List<Long> findBilledPerformedServiceIdsByVisitId(Long visitId) {
        return findBilledPerformedServiceIdsByVisitIdInternal(visitId, InvoicePaymentStatus.CANCELLED);
    }

    default List<Long> findBilledPerformedServiceIdsByVisitId(Long visitId, InvoiceStatus cancelledStatus) {
        return findBilledPerformedServiceIdsByVisitIdInternal(visitId, InvoicePaymentStatus.CANCELLED);
    }
}
