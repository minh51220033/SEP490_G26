package com.cvdcms.service;

import com.cvdcms.entity.PerformedService;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.enums.PerformedServiceStatus;
import com.cvdcms.entity.enums.WorkflowExecutionStatus;
import com.cvdcms.entity.vo.PerformedExecutionResultVO;
import com.cvdcms.entity.vo.PerformedExecutionResultVO.WorkflowMetaVO;
import com.cvdcms.entity.vo.PerformedExecutionResultVO.WorkflowStepVO;
import com.cvdcms.repository.PerformedServiceRepository;
import com.cvdcms.repository.StaffProfileRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Store đọc/ghi tiến trình Workflow lâm sàng (WorkflowExecution + WorkflowStepExecution)
 * trực tiếp trên bảng performed_services (execution_and_result_json), Wave 6B.
 */
@Component
public class PerformedWorkflowStore {

    private static final AtomicLong STEP_EXEC_SEQ = new AtomicLong(System.currentTimeMillis() % 1_000_000L + 50_000L);

    private final PerformedServiceRepository performedServices;

    @Autowired(required = false)
    private StaffProfileRepository staffProfiles;

    @Autowired
    public PerformedWorkflowStore(PerformedServiceRepository performedServices) {
        this.performedServices = performedServices;
    }

    public PerformedWorkflowStore(PerformedServiceRepository performedServices,
                                  StaffProfileRepository staffProfiles) {
        this.performedServices = performedServices;
        this.staffProfiles = staffProfiles;
    }

    public List<PerformedService> findAll() {
        if (performedServices == null) return List.of();
        return performedServices.findAllWithVisitDetails().stream()
                .filter(PerformedService::isWorkflowRecord)
                .map(this::hydrate)
                .toList();
    }

    public Optional<PerformedService> findById(Long executionId) {
        if (executionId == null || performedServices == null) return Optional.empty();
        return performedServices.findByIdWithDetails(executionId)
                .filter(PerformedService::isWorkflowRecord)
                .map(this::hydrate);
    }

    public Optional<PerformedService> findForUpdate(Long executionId) {
        if (executionId == null || performedServices == null) return Optional.empty();
        return performedServices.findByIdForUpdate(executionId)
                .filter(PerformedService::isWorkflowRecord)
                .map(this::hydrate);
    }

    public List<PerformedService> findByVisitId(Long visitId) {
        if (visitId == null || performedServices == null) return List.of();
        return performedServices.findAllByVisitIdWithDetails(visitId).stream()
                .filter(PerformedService::isWorkflowRecord)
                .map(this::hydrate)
                .toList();
    }

    public Optional<PerformedService> findFirstByVisitIdAndServiceId(Long visitId, Long serviceId) {
        if (visitId == null || serviceId == null) return Optional.empty();
        return findByVisitId(visitId).stream()
                .filter(ps -> ps.getService() != null && serviceId.equals(ps.getService().getServiceId()))
                .findFirst();
    }

    public List<PerformedService> findByPatientIdOrderByStartedAtDesc(Long profileId) {
        if (profileId == null || performedServices == null) return List.of();
        return performedServices.findAllByProfileIdWithDetails(profileId).stream()
                .filter(PerformedService::isWorkflowRecord)
                .map(this::hydrate)
                .sorted(Comparator.comparing(
                        (PerformedService ps) -> ps.getExecutionAndResult().getWorkflow() != null
                                ? ps.getExecutionAndResult().getWorkflow().getStartedAt() : null,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    public List<PerformedService> findByPlanItemId(Long planItemId) {
        if (planItemId == null || performedServices == null) return List.of();
        return performedServices.findAllRecordsByPlanItemId(planItemId).stream()
                .filter(PerformedService::isWorkflowRecord)
                .map(this::hydrate)
                .toList();
    }

    public Optional<PerformedService> findFirstByPlanItemId(Long planItemId) {
        return findByPlanItemId(planItemId).stream().findFirst();
    }

    public List<PerformedService> findByPlanStageId(Long stageId) {
        if (stageId == null || performedServices == null) return List.of();
        return performedServices.findAllWithVisitDetails().stream()
                .filter(PerformedService::isWorkflowRecord)
                .filter(ps -> ps.getExecutionAndResult().getWorkflow() != null
                        && stageId.equals(ps.getExecutionAndResult().getWorkflow().getPlanStageId()))
                .map(this::hydrate)
                .toList();
    }

    public Optional<PerformedService> findFirstByPlanStageIdAndServiceId(Long stageId, Long serviceId) {
        if (stageId == null || serviceId == null) return Optional.empty();
        return findByPlanStageId(stageId).stream()
                .filter(ps -> ps.getService() != null && serviceId.equals(ps.getService().getServiceId()))
                .findFirst();
    }

    public List<PerformedService> findBoard(LocalDateTime from, LocalDateTime to,
                                            boolean allBranches, Collection<Long> branchIds) {
        if (performedServices == null) return List.of();
        return performedServices.findAllWithVisitDetails().stream()
                .filter(PerformedService::isWorkflowRecord)
                .filter(ps -> {
                    WorkflowMetaVO wf = ps.getExecutionAndResult().getWorkflow();
                    LocalDateTime started = wf != null ? wf.getStartedAt() : null;
                    LocalDateTime checkIn = ps.getVisit() != null ? ps.getVisit().getCheckInAt() : null;
                    boolean inWindow = (started != null && !started.isBefore(from) && started.isBefore(to))
                            || (checkIn != null && !checkIn.isBefore(from) && checkIn.isBefore(to));
                    if (!inWindow) return false;
                    if (allBranches) return true;
                    Long bid = ps.getBranch() != null ? ps.getBranch().getBranchId() : null;
                    return bid != null && branchIds != null && branchIds.contains(bid);
                })
                .map(this::hydrate)
                .sorted(Comparator.comparing(
                        (PerformedService ps) -> ps.getExecutionAndResult().getWorkflow() != null
                                ? ps.getExecutionAndResult().getWorkflow().getStartedAt() : null,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    public List<WorkflowStepVO> findStepsByExecutionId(Long executionId) {
        return findById(executionId)
                .map(ps -> ps.getExecutionAndResult().workflowOrCreate().getSteps())
                .orElse(List.of());
    }

    public List<WorkflowStepVO> findStepsOrderBySequenceAsc(Long executionId) {
        List<WorkflowStepVO> list = new ArrayList<>(findStepsByExecutionId(executionId));
        list.sort(Comparator.comparing(
                WorkflowStepVO::getSequenceOrder, Comparator.nullsLast(Comparator.naturalOrder())));
        return list;
    }

    public Optional<WorkflowStepVO> findStep(Long executionId, Long stepId) {
        if (executionId == null || stepId == null) return Optional.empty();
        return findStepsByExecutionId(executionId).stream()
                .filter(s -> stepId.equals(s.getStepId()))
                .findFirst();
    }

    @Transactional
    public PerformedService save(PerformedService ps) {
        if (ps == null) return null;
        PerformedExecutionResultVO vo = ps.executionAndResultOrCreate();
        vo.setRecordType(PerformedExecutionResultVO.TYPE_WORKFLOW);
        WorkflowMetaVO wf = vo.workflowOrCreate();
        if (wf.getStartedAt() == null) {
            wf.setStartedAt(LocalDateTime.now());
        }
        // Workflow tracker row stays IN_PROGRESS (or CANCELLED when cancelled) so billing queries
        // for status = COMPLETED never double-bill a workflow tracker row.
        if (wf.getStatus() == WorkflowExecutionStatus.CANCELLED) {
            ps.setStatus(PerformedServiceStatus.CANCELLED);
        } else {
            ps.setStatus(PerformedServiceStatus.IN_PROGRESS);
        }
        for (WorkflowStepVO step : wf.getSteps()) {
            if (step.getStepExecutionId() == null) {
                step.setStepExecutionId(STEP_EXEC_SEQ.incrementAndGet());
            }
            if (step.getAssignedStaff() != null) {
                step.setAssignedStaffId(step.getAssignedStaff().getStaffId());
                step.setAssignedStaffName(step.getAssignedStaff().getFullName());
            }
            step.setExecutionOwner(ps);
        }
        PerformedService saved = performedServices.saveAndFlush(ps);
        return hydrate(saved);
    }

    @Transactional
    public void delete(PerformedService ps) {
        if (ps != null && performedServices != null) {
            performedServices.delete(ps);
        }
    }

    private PerformedService hydrate(PerformedService ps) {
        if (ps == null || ps.getExecutionAndResult() == null) return ps;
        WorkflowMetaVO wf = ps.getExecutionAndResult().getWorkflow();
        if (wf != null) {
            for (WorkflowStepVO step : wf.getSteps()) {
                step.setExecutionOwner(ps);
                if (step.getAssignedStaff() == null && step.getAssignedStaffId() != null && staffProfiles != null) {
                    staffProfiles.findById(step.getAssignedStaffId()).ifPresent(step::setAssignedStaff);
                }
            }
        }
        return ps;
    }
}
