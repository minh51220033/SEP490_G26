package com.cvdcms.entity;

import com.cvdcms.entity.enums.TreatmentPlanInstallmentStatus;
import com.cvdcms.entity.enums.TreatmentPlanItemStatus;
import com.cvdcms.entity.enums.TreatmentPlanStageStatus;
import com.cvdcms.entity.enums.TreatmentPlanStatus;
import com.cvdcms.entity.vo.TreatmentPlanInstallmentVO;
import com.cvdcms.entity.vo.TreatmentPlanStageVO;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

@Entity
@Table(
        name = "treatment_plans",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_plans_code", columnNames = "plan_code")
        },
        indexes = {
                @Index(name = "idx_plans_patient_status", columnList = "patient_id, status"),
                @Index(name = "idx_plans_origin_visit", columnList = "origin_visit_id"),
                @Index(name = "idx_plans_branch", columnList = "branch_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class TreatmentPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "plan_id")
    private Long planId;

    @Column(name = "plan_code", nullable = false, length = 40, unique = true)
    private String planCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private PatientProfile patientProfile;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "origin_visit_id")
    private Visit visit;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_id", nullable = false)
    private StaffProfile doctor;

    @Column(name = "plan_name", nullable = false, length = 200)
    private String planName;

    @Column(name = "diagnosis_summary", columnDefinition = "TEXT")
    private String diagnosisSummary;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "stages_meta_json", columnDefinition = "json")
    private List<TreatmentPlanStageVO> stagesMeta = new ArrayList<>();

    @Column(name = "is_installment", nullable = false)
    private Boolean isInstallment = false;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "installments_schedule_json", columnDefinition = "json")
    private List<TreatmentPlanInstallmentVO> installmentsSchedule = new ArrayList<>();

    @Column(name = "final_estimated_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal finalEstimatedCost = BigDecimal.ZERO;

    @Column(name = "total_paid_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalPaidAmount = BigDecimal.ZERO;

    @Column(name = "sent_to_accounting", nullable = false)
    private Boolean sentToAccounting = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private TreatmentPlanStatus status = TreatmentPlanStatus.DRAFT;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "expected_end_date")
    private LocalDate expectedEndDate;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "plan", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("stageOrder ASC, planItemId ASC")
    @org.hibernate.annotations.BatchSize(size = 50)
    private List<TreatmentPlanItem> items = new ArrayList<>();

    // ==================== Compatibility transients ====================

    @Transient
    private BigDecimal totalEstimatedCostTransient;

    @Transient
    private LocalDateTime sentToAccountingAtTransient;

    public Boolean getIsInstallment() {
        return Boolean.TRUE.equals(this.isInstallment);
    }

    @Transient
    public BigDecimal getTotalEstimatedCost() {
        if (this.totalEstimatedCostTransient != null) {
            return this.totalEstimatedCostTransient;
        }
        return this.finalEstimatedCost != null ? this.finalEstimatedCost : BigDecimal.ZERO;
    }

    public void setTotalEstimatedCost(BigDecimal totalEstimatedCost) {
        this.totalEstimatedCostTransient = totalEstimatedCost;
    }

    @Transient
    public String getNotes() {
        return this.diagnosisSummary;
    }

    public void setNotes(String notes) {
        this.diagnosisSummary = notes;
    }

    @Transient
    public LocalDateTime getSentToAccountingAt() {
        return this.sentToAccountingAtTransient;
    }

    public void setSentToAccountingAt(LocalDateTime sentToAccountingAt) {
        this.sentToAccountingAtTransient = sentToAccountingAt;
    }

    @Transient
    public List<TreatmentPlanStageVO> getStages() {
        if (this.stagesMeta == null) {
            this.stagesMeta = new ArrayList<>();
        }
        hydrateStagesAndInstallments();
        return this.stagesMeta;
    }

    public void setStages(List<TreatmentPlanStageVO> stages) {
        this.stagesMeta = stages != null ? stages : new ArrayList<>();
        hydrateStagesAndInstallments();
    }

    @Transient
    public List<TreatmentPlanInstallmentVO> getInstallments() {
        if (this.installmentsSchedule == null) {
            this.installmentsSchedule = new ArrayList<>();
        }
        for (TreatmentPlanInstallmentVO inst : this.installmentsSchedule) {
            if (inst != null) {
                inst.setPlan(this);
            }
        }
        return this.installmentsSchedule;
    }

    public void setInstallments(List<TreatmentPlanInstallmentVO> installments) {
        this.installmentsSchedule = installments != null ? installments : new ArrayList<>();
        for (TreatmentPlanInstallmentVO inst : this.installmentsSchedule) {
            if (inst != null) {
                inst.setPlan(this);
            }
        }
    }

    public void hydrateStagesAndInstallments() {
        // Fallback cho dữ liệu cũ/seed nếu stages_meta_json bị rỗng nhưng treatment_plan_items có dữ liệu
        if ((this.stagesMeta == null || this.stagesMeta.isEmpty()) && this.items != null && !this.items.isEmpty()) {
            java.util.Map<Integer, List<TreatmentPlanItem>> grouped = new java.util.TreeMap<>();
            for (TreatmentPlanItem it : this.items) {
                if (it == null) continue;
                Integer order = it.getStageOrder() != null ? it.getStageOrder() : 1;
                grouped.computeIfAbsent(order, k -> new ArrayList<>()).add(it);
            }
            List<TreatmentPlanStageVO> rebuilt = new ArrayList<>();
            for (java.util.Map.Entry<Integer, List<TreatmentPlanItem>> entry : grouped.entrySet()) {
                List<TreatmentPlanItem> stageItems = entry.getValue();
                stageItems.sort(Comparator.comparing(TreatmentPlanItem::getPlanItemId, Comparator.nullsLast(Comparator.naturalOrder())));
                TreatmentPlanItem first = stageItems.get(0);
                TreatmentPlanStageVO vo = new TreatmentPlanStageVO();
                vo.setStageOrder(entry.getKey());
                vo.setStageName(first.getStageName() != null && !first.getStageName().isBlank()
                        ? first.getStageName()
                        : ("Giai đoạn " + entry.getKey()));
                vo.setExpectedEndDate(first.getStageExpectedDate());
                boolean allDone = stageItems.stream().allMatch(i -> i.getStatus() == TreatmentPlanItemStatus.COMPLETED);
                boolean anyStarted = stageItems.stream().anyMatch(i ->
                        i.getStatus() == TreatmentPlanItemStatus.IN_PROGRESS || i.getStatus() == TreatmentPlanItemStatus.COMPLETED);
                vo.setStatus(allDone ? TreatmentPlanStageStatus.COMPLETED
                        : (anyStarted ? TreatmentPlanStageStatus.IN_PROGRESS : TreatmentPlanStageStatus.PENDING));
                vo.setPlan(this);
                vo.setItems(stageItems);
                rebuilt.add(vo);
            }
            this.stagesMeta = rebuilt;
        }
        if (this.stagesMeta != null) {
            for (TreatmentPlanStageVO st : this.stagesMeta) {
                if (st == null) continue;
                st.setPlan(this);
                if (this.items != null && !this.items.isEmpty()) {
                    List<TreatmentPlanItem> matched = new ArrayList<>();
                    for (TreatmentPlanItem it : this.items) {
                        if (it != null && Objects.equals(it.getStageOrder(), st.getStageOrder())) {
                            matched.add(it);
                        }
                    }
                    if (!matched.isEmpty()) {
                        matched.sort(Comparator.comparing(TreatmentPlanItem::getPlanItemId, Comparator.nullsLast(Comparator.naturalOrder())));
                        st.setItems(matched);
                    }
                }
            }
        }
        if (this.installmentsSchedule != null) {
            for (TreatmentPlanInstallmentVO inst : this.installmentsSchedule) {
                if (inst != null) {
                    inst.setPlan(this);
                }
            }
        }
    }

    /**
     * Thay thế toàn bộ danh sách giai đoạn từ nguồn cập nhật mới (không kích hoạt fallback dựng lại giai đoạn cũ từ items).
     */
    public void replaceStages(List<TreatmentPlanStageVO> newStages) {
        this.stagesMeta = newStages != null ? new ArrayList<>(newStages) : new ArrayList<>();
        if (this.stagesMeta.isEmpty()) {
            if (this.items != null) {
                this.items.clear();
            }
            return;
        }
        syncItemsFromStages();
    }

    /**
     * Đồng bộ danh sách items từ từng stage vào collection phẳng this.items trước khi lưu xuống DB.
     */
    public void syncItemsFromStages() {
        if (this.stagesMeta == null) return;
        List<TreatmentPlanItem> flattened = new ArrayList<>();
        for (TreatmentPlanStageVO st : this.stagesMeta) {
            if (st == null) continue;
            st.setPlan(this);
            int ord = st.getStageOrder() != null ? st.getStageOrder() : 1;
            String sName = st.getStageName() != null && !st.getStageName().isBlank() ? st.getStageName() : ("Giai đoạn " + ord);
            if (st.getItems() != null) {
                for (TreatmentPlanItem it : st.getItems()) {
                    if (it == null) continue;
                    it.setPlan(this);
                    it.setStageOrder(ord);
                    it.setStageName(sName);
                    it.setStageExpectedDate(st.getExpectedEndDate());
                    flattened.add(it);
                }
            }
        }
        if (this.items == null) {
            this.items = new ArrayList<>(flattened);
            return;
        }
        if (flattened.isEmpty()) {
            this.items.clear();
            return;
        }
        java.util.IdentityHashMap<TreatmentPlanItem, Boolean> targetSet = new java.util.IdentityHashMap<>();
        for (TreatmentPlanItem it : flattened) {
            targetSet.put(it, Boolean.TRUE);
        }
        this.items.removeIf(existing -> !targetSet.containsKey(existing));

        java.util.IdentityHashMap<TreatmentPlanItem, Boolean> existingSet = new java.util.IdentityHashMap<>();
        for (TreatmentPlanItem existing : this.items) {
            existingSet.put(existing, Boolean.TRUE);
        }
        for (TreatmentPlanItem it : flattened) {
            if (!existingSet.containsKey(it)) {
                this.items.add(it);
            }
        }
    }

    @Transient
    public BigDecimal getRemainingCost() {
        if (this.status == TreatmentPlanStatus.CANCELLED) {
            return BigDecimal.ZERO;
        }
        BigDecimal total = getEstimatedCost();
        BigDecimal paid = this.totalPaidAmount != null ? this.totalPaidAmount : BigDecimal.ZERO;
        BigDecimal diff = total.subtract(paid);
        return diff.compareTo(BigDecimal.ZERO) > 0 ? diff : BigDecimal.ZERO;
    }

    @Transient
    public BigDecimal getEstimatedCost() {
        if (this.finalEstimatedCost != null && this.finalEstimatedCost.compareTo(BigDecimal.ZERO) > 0) {
            return this.finalEstimatedCost;
        }
        return this.totalEstimatedCostTransient != null ? this.totalEstimatedCostTransient : BigDecimal.ZERO;
    }

    @Transient
    public boolean isFullyPaid() {
        return getEstimatedCost().compareTo(BigDecimal.ZERO) > 0
                && getRemainingCost().compareTo(BigDecimal.ZERO) <= 0;
    }

    @Transient
    public boolean isScheduleLocked() {
        BigDecimal paid = this.totalPaidAmount != null ? this.totalPaidAmount : BigDecimal.ZERO;
        return paid.compareTo(BigDecimal.ZERO) > 0 || isFullyPaid();
    }

    @Transient
    public String getStatusLabel() {
        if (this.status == null) {
            return "Chưa xác định";
        }
        return switch (this.status) {
            case DRAFT -> "Bản nháp";
            case PROPOSED -> "Đã đề xuất";
            case ACCEPTED -> "BN đã đồng ý";
            case IN_PROGRESS -> "Đang điều trị";
            case COMPLETED -> "Hoàn thành";
            case CANCELLED -> "Đã hủy";
        };
    }

    @Transient
    public TreatmentPlanInstallmentVO getNextUnpaidInstallment() {
        List<TreatmentPlanInstallmentVO> list = getInstallments();
        if (list == null || list.isEmpty()) {
            return null;
        }
        for (TreatmentPlanInstallmentVO inst : list) {
            if (inst.getStatus() != TreatmentPlanInstallmentStatus.PAID) {
                return inst;
            }
        }
        return null;
    }

    @PrePersist
    public void prePersist() {
        if (this.planCode == null || this.planCode.isEmpty()) {
            this.planCode = "KHDT" + System.currentTimeMillis();
        }
        if (this.isInstallment == null) {
            this.isInstallment = false;
        }
        if (this.sentToAccounting == null) {
            this.sentToAccounting = false;
        }
    }
}
