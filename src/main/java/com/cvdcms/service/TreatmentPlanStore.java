package com.cvdcms.service;

import com.cvdcms.entity.TreatmentPlan;
import com.cvdcms.entity.TreatmentPlanItem;
import com.cvdcms.entity.enums.TreatmentPlanInstallmentStatus;
import com.cvdcms.entity.enums.TreatmentPlanStatus;
import com.cvdcms.entity.vo.TreatmentPlanInstallmentVO;
import com.cvdcms.entity.vo.TreatmentPlanStageVO;
import com.cvdcms.repository.TreatmentPlanItemRepository;
import com.cvdcms.repository.TreatmentPlanRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Store đọc/ghi giai đoạn (stages_meta_json) và lịch trả góp (installments_schedule_json)
 * trực tiếp trên bảng treatment_plans + treatment_plan_items (Wave 6B),
 * thay thế hoàn toàn treatment_plan_stages & treatment_plan_installments.
 */
@Component
public class TreatmentPlanStore {

    private static final AtomicLong STAGE_ID_SEQ = new AtomicLong(System.currentTimeMillis() % 1_000_000L + 10_000L);
    private static final AtomicLong INSTALLMENT_ID_SEQ = new AtomicLong(System.currentTimeMillis() % 1_000_000L + 50_000L);

    private final TreatmentPlanRepository plans;
    private final TreatmentPlanItemRepository items;

    @Autowired
    public TreatmentPlanStore(TreatmentPlanRepository plans, TreatmentPlanItemRepository items) {
        this.plans = plans;
        this.items = items;
    }

    public Long nextStageId() {
        return STAGE_ID_SEQ.incrementAndGet();
    }

    public Long nextInstallmentId() {
        return INSTALLMENT_ID_SEQ.incrementAndGet();
    }

    public Optional<TreatmentPlanStageVO> findStageById(Long stageId) {
        if (stageId == null || plans == null) return Optional.empty();
        for (TreatmentPlan plan : plans.findAll()) {
            for (TreatmentPlanStageVO st : plan.getStages()) {
                if (stageId.equals(st.getStageId())) {
                    return Optional.of(st);
                }
            }
        }
        return Optional.empty();
    }

    public List<TreatmentPlanStageVO> findStagesByPlanId(Long planId) {
        if (planId == null || plans == null) return List.of();
        return plans.findByIdWithDetails(planId)
                .map(p -> {
                    List<TreatmentPlanStageVO> list = new ArrayList<>(p.getStages());
                    list.sort(Comparator.comparing(TreatmentPlanStageVO::getStageOrder, Comparator.nullsLast(Comparator.naturalOrder())));
                    return list;
                })
                .orElse(List.of());
    }

    public List<TreatmentPlanItem> findItemsByStageId(Long stageId) {
        if (stageId == null) return List.of();
        return findStageById(stageId)
                .map(st -> {
                    if (st.getPlan() != null && st.getPlan().getPlanId() != null && items != null) {
                        List<TreatmentPlanItem> found = items.findByPlan_PlanIdAndStageOrderOrderByPlanItemIdAsc(
                                st.getPlan().getPlanId(), st.getStageOrder());
                        if (found != null && !found.isEmpty()) {
                            return found;
                        }
                    }
                    return st.getItems();
                })
                .orElse(List.of());
    }

    public Optional<TreatmentPlanInstallmentVO> findInstallmentById(Long installmentId) {
        if (installmentId == null || plans == null) return Optional.empty();
        for (TreatmentPlan plan : plans.findAllWithPatientAndBranch()) {
            for (TreatmentPlanInstallmentVO inst : plan.getInstallments()) {
                if (installmentId.equals(inst.getInstallmentId())) {
                    return Optional.of(inst);
                }
            }
        }
        return Optional.empty();
    }

    public List<TreatmentPlanInstallmentVO> findInstallmentsByPlanId(Long planId) {
        if (planId == null || plans == null) return List.of();
        return plans.findByIdWithDetails(planId)
                .map(p -> {
                    List<TreatmentPlanInstallmentVO> list = new ArrayList<>(p.getInstallments());
                    list.sort(Comparator.comparing(TreatmentPlanInstallmentVO::getInstallmentOrder, Comparator.nullsLast(Comparator.naturalOrder())));
                    return list;
                })
                .orElse(List.of());
    }

    public List<TreatmentPlanInstallmentVO> findInstallmentsByProfileId(Long profileId) {
        if (profileId == null || plans == null) return List.of();
        List<TreatmentPlanInstallmentVO> out = new ArrayList<>();
        for (TreatmentPlan plan : plans.findByProfileIdWithDetails(profileId)) {
            out.addAll(plan.getInstallments());
        }
        out.sort(Comparator.comparing(TreatmentPlanInstallmentVO::getExpectedDate, Comparator.nullsLast(Comparator.naturalOrder())));
        return out;
    }

    public List<TreatmentPlanInstallmentVO> findDueInstallmentsForCareReminder(LocalDate cutoffDate) {
        if (cutoffDate == null || plans == null) return List.of();
        List<TreatmentPlanInstallmentVO> out = new ArrayList<>();
        for (TreatmentPlan plan : plans.findAllWithPatientAndBranch()) {
            if (plan.getStatus() == TreatmentPlanStatus.CANCELLED) continue;
            for (TreatmentPlanInstallmentVO inst : plan.getInstallments()) {
                if (inst.getStatus() != TreatmentPlanInstallmentStatus.PAID
                        && inst.getExpectedDate() != null
                        && !inst.getExpectedDate().isAfter(cutoffDate)) {
                    out.add(inst);
                }
            }
        }
        out.sort(Comparator.comparing(TreatmentPlanInstallmentVO::getExpectedDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(TreatmentPlanInstallmentVO::getInstallmentOrder, Comparator.nullsLast(Comparator.naturalOrder())));
        return out;
    }

    public Page<TreatmentPlanInstallmentVO> searchUpcomingInstallments(
            Long branchId,
            LocalDate startDate,
            LocalDate endDate,
            TreatmentPlanInstallmentStatus status,
            String keyword,
            Pageable pageable) {
        if (plans == null) return Page.empty(pageable != null ? pageable : Pageable.unpaged());
        String kw = (keyword != null && !keyword.isBlank()) ? keyword.trim().toLowerCase(Locale.ROOT) : null;
        List<TreatmentPlanInstallmentVO> matched = new ArrayList<>();
        for (TreatmentPlan plan : plans.findAllWithPatientAndBranch()) {
            if (branchId != null && (plan.getBranch() == null || !branchId.equals(plan.getBranch().getBranchId()))) {
                continue;
            }
            String patName = plan.getPatientProfile() != null && plan.getPatientProfile().getFullName() != null
                    ? plan.getPatientProfile().getFullName().toLowerCase(Locale.ROOT) : "";
            String patPhone = plan.getPatientProfile() != null && plan.getPatientProfile().getPhoneNumber() != null
                    ? plan.getPatientProfile().getPhoneNumber().toLowerCase(Locale.ROOT) : "";
            String planCode = plan.getPlanCode() != null ? plan.getPlanCode().toLowerCase(Locale.ROOT) : "";
            if (kw != null && !patName.contains(kw) && !patPhone.contains(kw) && !planCode.contains(kw)) {
                continue;
            }
            for (TreatmentPlanInstallmentVO inst : plan.getInstallments()) {
                if (startDate != null && (inst.getExpectedDate() == null || inst.getExpectedDate().isBefore(startDate))) continue;
                if (endDate != null && (inst.getExpectedDate() == null || inst.getExpectedDate().isAfter(endDate))) continue;
                if (status != null && inst.getStatus() != status) continue;
                matched.add(inst);
            }
        }
        matched.sort(Comparator.comparing(TreatmentPlanInstallmentVO::getExpectedDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(TreatmentPlanInstallmentVO::getInstallmentOrder, Comparator.nullsLast(Comparator.naturalOrder())));
        Pageable p = pageable != null ? pageable : Pageable.unpaged();
        int total = matched.size();
        int start = p.isPaged() ? (int) Math.min(p.getOffset(), total) : 0;
        int end = p.isPaged() ? Math.min(start + p.getPageSize(), total) : total;
        return new PageImpl<>(matched.subList(start, end), p, total);
    }

    public long countByExpectedDateBetweenAndStatusIn(
            LocalDate startDate, LocalDate endDate, Collection<TreatmentPlanInstallmentStatus> statuses) {
        if (plans == null) return 0L;
        long count = 0L;
        for (TreatmentPlan plan : plans.findAll()) {
            for (TreatmentPlanInstallmentVO inst : plan.getInstallments()) {
                if (inst.getExpectedDate() == null) continue;
                if (startDate != null && inst.getExpectedDate().isBefore(startDate)) continue;
                if (endDate != null && inst.getExpectedDate().isAfter(endDate)) continue;
                if (statuses != null && !statuses.contains(inst.getStatus())) continue;
                count++;
            }
        }
        return count;
    }

    @Transactional
    public TreatmentPlan savePlan(TreatmentPlan plan) {
        if (plan == null) return null;
        if (plan.getStagesMeta() != null) {
            int order = 1;
            for (TreatmentPlanStageVO st : plan.getStagesMeta()) {
                if (st == null) continue;
                if (st.getStageId() == null) {
                    st.setStageId(nextStageId());
                }
                if (st.getStageOrder() == null) {
                    st.setStageOrder(order);
                }
                order++;
            }
        }
        if (plan.getInstallmentsSchedule() != null) {
            LocalDateTime now = LocalDateTime.now();
            int order = 1;
            for (TreatmentPlanInstallmentVO inst : plan.getInstallmentsSchedule()) {
                if (inst == null) continue;
                if (inst.getInstallmentId() == null) {
                    inst.setInstallmentId(nextInstallmentId());
                }
                if (inst.getInstallmentOrder() == null) {
                    inst.setInstallmentOrder(order);
                }
                if (inst.getCreatedAt() == null) {
                    inst.setCreatedAt(now);
                }
                inst.setUpdatedAt(now);
                order++;
            }
        }
        plan.syncItemsFromStages();
        TreatmentPlan saved = plans.save(plan);
        if (saved != null) {
            saved.hydrateStagesAndInstallments();
            return saved;
        }
        plan.hydrateStagesAndInstallments();
        return plan;
    }

    @Transactional
    public TreatmentPlanStageVO saveStage(TreatmentPlanStageVO stage) {
        if (stage == null || stage.getPlan() == null) return stage;
        savePlan(stage.getPlan());
        return stage;
    }

    @Transactional
    public TreatmentPlanInstallmentVO saveInstallment(TreatmentPlanInstallmentVO inst) {
        if (inst == null || inst.getPlan() == null) return inst;
        savePlan(inst.getPlan());
        return inst;
    }
}
