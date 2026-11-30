package com.cvdcms.service;

import com.cvdcms.DTO.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Service xử lý nghiệp vụ Quản lý Chăm sóc khách hàng (FT44 - UC-26).
 */
public interface CustomerCareService {

    /**
     * Kiểm tra và trả về vai trò truy cập phân hệ CSKH của tài khoản ('ADMIN', 'LE_TAN', 'BAC_SI').
     * Ném lỗi 403 FORBIDDEN nếu tài khoản thuộc vai trò khác (Bệnh nhân, Quản lý kho, Điều dưỡng...).
     */
    String requireCareRole(Long userId);

    /**
     * Lấy danh sách chi nhánh được phép truy cập của người dùng đăng nhập.
     * - ADMIN: toàn bộ các cơ sở đang hoạt động (cho phép chuyển đổi cơ sở).
     * - LE_TAN / BAC_SI: chỉ cơ sở mà nhân viên/bác sĩ đó đang công tác.
     */
    Map<String, Object> getAccessibleBranches(Long userId);

    /**
     * Lấy danh mục dữ liệu phục vụ bộ lọc và modal (nhân viên CSKH, bác sĩ, bệnh nhân, ca khám, lịch hẹn, đơn thuốc)
     * theo đúng cơ sở được phân quyền.
     */
    Map<String, Object> getLookups(Long branchId, Long userId);

    /**
     * Lấy các chỉ số KPI tổng quan và số lượng công việc theo từng nhóm phân loại (SCR-44.1 & SCR-44.2).
     */
    Map<String, Object> getSummary(Long branchId, Long userId);

    /**
     * Tìm kiếm, lọc và phân trang danh sách công việc CSKH theo nhóm, trạng thái, nhân viên, bác sĩ, ngày hạn và từ khóa.
     */
    Page<CustomerCareTaskDTO> searchTasks(
            Long branchId,
            String tabGroup,
            String status,
            Long assignedStaffId,
            Long escalatedToDoctorId,
            LocalDate fromDate,
            LocalDate toDate,
            String keyword,
            Pageable pageable,
            Long userId
    );

    /**
     * Tìm kiếm, lọc và phân trang danh sách công việc CSKH phiên bản mở rộng (hỗ trợ đầy đủ bộ lọc Today/Overdue,
     * nhóm CSKH, trạng thái phản hồi bác sĩ và chế độ "Công việc của tôi").
     *
     * @param branchId             ID chi nhánh cần lọc (null để lấy theo phạm vi quyền)
     * @param tabGroup             Nhóm tab: ACTIONABLE (cần xử lý), COMPLETED (đã xong) hoặc ALL
     * @param status               Lọc theo trạng thái cụ thể (PENDING, IN_PROGRESS, ESCALATED_TO_DOCTOR, COMPLETED, CANCELLED)
     * @param assignedStaffId      ID nhân viên CSKH phụ trách
     * @param escalatedToDoctorId  ID bác sĩ tiếp nhận hỗ trợ chuyên môn
     * @param fromDate             Ngày hạn từ
     * @param toDate               Ngày hạn đến
     * @param keyword              Từ khóa tìm kiếm (mã task, tên/mã/SĐT bệnh nhân, ghi chú...)
     * @param dueFilter            Lọc theo hạn xử lý (TODAY, OVERDUE, UPCOMING...)
     * @param careGroupFilter      Lọc theo nhóm chăm sóc (POST_TREATMENT_FOLLOWUP, PAYMENT_REMINDER, DOCTOR_LEAVE_RESCHEDULE...)
     * @param doctorResponseFilter Lọc theo tình trạng phản hồi bác sĩ (WAITING_DOCTOR, RESPONDED...)
     * @param myTasksOnly          Chỉ lấy công việc gắn với nhân viên/bác sĩ hiện tại
     * @param pageable             Thông tin phân trang
     * @param userId               ID tài khoản đang đăng nhập
     * @return Trang dữ liệu {@link CustomerCareTaskDTO}
     */
    Page<CustomerCareTaskDTO> searchTasks(
            Long branchId,
            String tabGroup,
            String status,
            Long assignedStaffId,
            Long escalatedToDoctorId,
            LocalDate fromDate,
            LocalDate toDate,
            String keyword,
            String dueFilter,
            String careGroupFilter,
            String doctorResponseFilter,
            Boolean myTasksOnly,
            Pageable pageable,
            Long userId
    );

    /**
     * Lấy danh sách công việc CSKH trong khoảng ngày {@code startDate..endDate} phục vụ chế độ xem Lịch (Calendar).
     */
    List<CustomerCareTaskDTO> getCalendarTasks(
            Long branchId,
            LocalDate startDate,
            LocalDate endDate,
            Long assignedStaffId,
            Long escalatedToDoctorId,
            String careGroupFilter,
            String status,
            Boolean myTasksOnly,
            Long userId
    );

    /**
     * Xem chi tiết một công việc CSKH kèm lịch sử tương tác và dữ liệu khám lâm sàng / lời dặn (SCR-44.4).
     */
    CustomerCareTaskDTO getTaskDetail(Long taskId, Long userId);

    /**
     * Lập lịch / tạo mới công việc CSKH thủ công (SCR-44.3).
     * Chống tạo trùng công việc đang hoạt động cho cùng bệnh nhân / ca khám / lịch hẹn / đơn thuốc.
     */
    CustomerCareTaskDTO createTask(CustomerCareCreateDTO dto, Long userId);

    /**
     * Cập nhật thông tin phân công / thời hạn / ghi chú của công việc CSKH (SCR-44.3).
     */
    CustomerCareTaskDTO updateTask(Long taskId, CustomerCareCreateDTO dto, Long userId);

    /**
     * Tự động tổng hợp công việc CSKH từ ca khám hoàn thành, đơn thuốc và lịch hẹn tại chi nhánh (SCR-44.3).
     */
    Map<String, Object> autoGenerateTasks(Long branchId, Long userId);

    /**
     * Ghi nhận kết quả liên hệ bệnh nhân và đặt lịch hẹn gọi lại khi máy bận / không nghe máy (SCR-44.4).
     */
    CustomerCareTaskDTO recordInteraction(Long taskId, CustomerCareInteractionCreateDTO dto, Long userId);

    /**
     * Chuyển công việc CSKH cho Bác sĩ hỗ trợ chuyên môn (SCR-44.5).
     */
    CustomerCareTaskDTO escalateToDoctor(Long taskId, CustomerCareEscalateDTO dto, Long userId);

    /**
     * Hủy lịch hẹn liên kết từ công việc CSKH (tái sử dụng ReceptionAppointmentService + kiểm tra quyền/chi nhánh/trạng thái + ghi lịch sử tương tác).
     */
    CustomerCareTaskDTO cancelLinkedAppointment(
            Long taskId,
            String reasonCode,
            String note,
            jakarta.servlet.http.HttpSession session,
            Long userId);

    /**
     * Bác sĩ nhập phản hồi chuyên môn cho ca CSKH được chuyển đến (SCR-44.5).
     */
    CustomerCareTaskDTO submitDoctorResponse(Long taskId, CustomerCareEscalateDTO dto, Long userId);

    /**
     * Mở lại công việc CSKH đã hoàn thành (chỉ ADMIN), bắt buộc lý do, ghi Audit Log và thông báo liên quan.
     */
    CustomerCareTaskDTO reopenTask(Long taskId, String reason, Long userId, String ipAddress);

    /**
     * Tìm kiếm và phân trang lịch sử tương tác CSKH (SCR-44.6 Lịch sử chung & Lịch sử bệnh nhân)
     * hỗ trợ tìm theo từ khóa (tên, mã BN, SĐT, mã CV, ghi chú), khoảng thời gian VN, nhân viên, bác sĩ, kênh, kết quả, nhóm CSKH.
     */
    Page<CustomerCareInteractionDTO> searchInteractions(
            Long branchId,
            Long profileId,
            String keyword,
            String timeRange,
            LocalDate fromDate,
            LocalDate toDate,
            Long staffId,
            Long doctorId,
            String channel,
            String contactResult,
            String careGroupFilter,
            Pageable pageable,
            Long userId);

    /**
     * Lấy toàn bộ lịch sử tương tác và công việc chăm sóc của một bệnh nhân theo dạng Timeline (SCR-44.6).
     */
    Map<String, Object> getPatientCareHistory(Long profileId, Long branchId, Long userId);

    /**
     * Lấy tóm tắt hồ sơ khám lâm sàng, chẩn đoán, lời dặn điều trị (#tab-instructions) và đơn thuốc của một lượt khám (Visit)
     * phục vụ nhân viên CSKH tra cứu khi chăm sóc sau điều trị (chỉ đọc dữ liệu, tuân thủ phân quyền cơ sở).
     */
    Map<String, Object> getVisitExaminationSummary(Long visitId, Long userId);

    /**
     * Ghi nhận tương tác / cuộc gọi CSKH trực tiếp cho một ca khám lâm sàng (dành cho Bác sĩ hoặc Lễ tân).
     * Tự động gắn vào task CSKH đang mở của ca khám/bệnh nhân, hoặc tạo mới task nếu chưa có.
     */
    CustomerCareTaskDTO recordVisitInteraction(Long visitId, CustomerCareInteractionCreateDTO dto, Long userId);
}
