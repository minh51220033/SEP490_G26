package com.cvdcms.DTO;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * DTO tổng hợp đầy đủ thông tin hồ sơ bệnh nhân cho Cổng thông tin Khách hàng (/portal/records/{id}).
 * Toàn bộ dữ liệu được kiểm tra quyền sở hữu tài khoản bệnh nhân và lọc bỏ các thông tin nội bộ nhân viên.
 */
public record PortalRecordOverviewDTO(
        ProfileSummary profile,
        FinanceSummary finance,
        List<VisitCard> visits,
        List<ToothSummary> teeth,
        List<PlanCard> plans,
        List<PrescriptionCard> prescriptions,
        List<AppointmentCard> appointments,
        List<DocumentItem> documents,
        List<PhotoItem> photos,
        List<InvoiceCard> invoices
) {
    public record ProfileSummary(
            Long id,
            String code,
            String avatarUrl,
            String fullName,
            LocalDate dob,
            Integer age,
            String gender,
            String genderShort,
            String phoneNumber,
            String email,
            String address,
            Long branchId,
            String branchName,
            String branchPhone,
            String branchAddress,
            String idCardNumber,
            String healthInsuranceNumber,
            String guardianName,
            String guardianPhone,
            String guardianRelationship,
            boolean self,
            boolean defaultProfile,
            String status,
            String membershipTierName,
            BigDecimal depositBalance,
            String allergyDetails,
            String underlyingDiseaseDetails,
            String cardiovascularDetails,
            boolean medicalHistoryCompleted,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        public String getPatientToken() {
            return com.cvdcms.security.UrlIdCodec.shared().encodePatient(id);
        }
    }

    public record FinanceSummary(
            BigDecimal totalIncurred,
            BigDecimal totalPaid,
            BigDecimal totalDebt,
            BigDecimal depositBalance,
            int invoiceCount,
            int unpaidCount
    ) {}

    public record DiagnosisItem(
            String icd10Code,
            String diagnosisText,
            String type,
            String toothNumbers
    ) {}

    public record PerformedItem(
            String serviceName,
            String stepName,
            String toothNumbers,
            BigDecimal quantity,
            BigDecimal finalPrice,
            String doctorName,
            LocalDateTime completedAt,
            String clinicalNotes
    ) {}

    public record VisitCard(
            Long id,
            String code,
            LocalDateTime checkInAt,
            String branchName,
            String doctorName,
            String status,
            String statusLabel,
            boolean completed,
            boolean inProgress,
            String initialSymptoms,
            String summaryAssessment,
            List<DiagnosisItem> diagnoses,
            List<PerformedItem> services,
            List<String> prescriptionCodes
    ) {
        public String getVisitToken() {
            return com.cvdcms.security.UrlIdCodec.shared().encodeVisit(id);
        }
    }

    public record ToothSummary(
            String toothNumber,
            String state,
            List<String> diagnoses,
            List<String> procedures,
            List<String> plannedSteps
    ) {}

    public record PlanStepItem(
            Long itemId,
            String serviceName,
            String stepName,
            String toothNumbers,
            BigDecimal quantity,
            BigDecimal estimatedPrice,
            String status,
            String statusLabel,
            LocalDateTime completedAt
    ) {}

    public record PlanStageItem(
            Long stageId,
            Integer stageOrder,
            String stageName,
            String description,
            String status,
            String statusLabel,
            LocalDate expectedEndDate,
            List<PlanStepItem> items
    ) {}

    public record PlanCard(
            Long planId,
            String planCode,
            String planName,
            String doctorName,
            String branchName,
            String status,
            String statusLabel,
            LocalDate startDate,
            LocalDate expectedEndDate,
            LocalDateTime createdAt,
            String notes,
            BigDecimal estimatedCost,
            BigDecimal paidAmount,
            BigDecimal remainingCost,
            int totalItems,
            int completedItems,
            int progressPercent,
            List<PlanStageItem> stages
    ) {}

    public record PrescriptionLine(
            String drugName,
            String dosage,
            BigDecimal quantity,
            String unit,
            Integer durationDays,
            String usageInstruction
    ) {}

    public record PrescriptionCard(
            Long prescriptionId,
            String prescriptionCode,
            String visitCode,
            String branchName,
            String doctorName,
            String diagnosisText,
            String adviceNotes,
            LocalDate followupDate,
            String status,
            String statusLabel,
            LocalDateTime createdAt,
            List<PrescriptionLine> items
    ) {}

    public record AppointmentCard(
            Long appointmentId,
            String appointmentCode,
            LocalDate appointmentDate,
            LocalTime expectedTime,
            String preferredSession,
            String branchName,
            String doctorName,
            String serviceName,
            String initialSymptoms,
            String status,
            String statusLabel
    ) {
        public String getAppointmentToken() {
            return com.cvdcms.security.UrlIdCodec.shared().encodeAppointment(appointmentId);
        }
    }

    public record DocumentItem(
            Long id,
            String type,
            String typeLabel,
            String name,
            String fileType,
            LocalDateTime uploadedAt,
            String downloadUrl
    ) {}

    public record PhotoItem(
            String imageUrl,
            String caption,
            String visitCode,
            String stage,
            String stageLabel,
            String category,
            String categoryLabel,
            LocalDateTime capturedAt
    ) {}

    public record InvoiceLine(
            String itemType,
            String itemName,
            BigDecimal quantity,
            String unit,
            BigDecimal unitPrice,
            BigDecimal discountAmount,
            BigDecimal payableAmount,
            String usageInstruction
    ) {}

    public record InvoiceCard(
            Long invoiceId,
            String invoiceCode,
            String invoiceType,
            String invoiceTypeLabel,
            LocalDateTime issuedAt,
            String branchName,
            String visitCode,
            BigDecimal totalServiceAmount,
            BigDecimal totalMedicineAmount,
            BigDecimal surchargeAmount,
            BigDecimal totalDiscount,
            BigDecimal totalAmount,
            BigDecimal paidAmount,
            BigDecimal remainingDebt,
            String paymentStatus,
            String paymentStatusLabel,
            String status,
            List<InvoiceLine> items
    ) {}

    public record HealthNotesRequest(
            String allergyDetails,
            String underlyingDiseaseDetails,
            String cardiovascularDetails
    ) {}
}
