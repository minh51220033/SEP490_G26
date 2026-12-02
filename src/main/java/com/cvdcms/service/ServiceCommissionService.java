package com.cvdcms.service;

import com.cvdcms.DTO.ServiceCommissionView;
import com.cvdcms.entity.Invoice;
import com.cvdcms.entity.PerformedService;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

public interface ServiceCommissionService {

    /**
     * Tính và lưu hoa hồng (ServiceCommission) cho bác sĩ thực hiện chính và phụ tá (nếu có)
     * dựa trên các chính sách hoa hồng đang hoạt động.
     */
    void calculateCommissionsForPerformedService(PerformedService performedService);

    /**
     * Xóa hoặc bảo vệ các khoản hoa hồng theo trạng thái kỳ lương khi dịch vụ thực hiện bị hủy/sửa.
     */
    void cancelPendingCommissionsForPerformedService(Long performedId);

    /**
     * Tính lại hoa hồng khi dịch vụ thực hiện thay đổi dịch vụ hoặc giá trước khi lập hóa đơn.
     */
    default void recalculateCommissionsForPerformedService(PerformedService performedService) {
        if (performedService != null && performedService.getPerformedId() != null) {
            cancelPendingCommissionsForPerformedService(performedService.getPerformedId());
            calculateCommissionsForPerformedService(performedService);
        }
    }

    /**
     * Đảm bảo các dịch vụ thực hiện trên hóa đơn đã được ghi nhận hoa hồng (idempotent).
     */
    void ensureCommissionsForInvoice(Invoice invoice);

    default boolean hasCommissionsForPerformedService(Long performedId) {
        return false;
    }

    default List<ServiceCommissionView> findPendingUnboundCommissionsForStaffInPeriod(
            Long staffId, LocalDateTime start, LocalDateTime end) {
        return Collections.emptyList();
    }

    default List<ServiceCommissionView> findPendingUnboundCommissionsForStaffListInPeriod(
            List<Long> staffIds, LocalDateTime start, LocalDateTime end) {
        return Collections.emptyList();
    }

    default void markCommissionsPaid(Collection<Long> commissionIds) {
    }
}
