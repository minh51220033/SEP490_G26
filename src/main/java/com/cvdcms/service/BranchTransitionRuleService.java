package com.cvdcms.service;

import com.cvdcms.entity.Branch;
import com.cvdcms.entity.ClinicResource;
import com.cvdcms.entity.enums.ClinicResourceType;
import com.cvdcms.entity.enums.TransitionRuleScope;
import com.cvdcms.entity.vo.BranchRoomTransitionRuleVO;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.ClinicResourceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class BranchTransitionRuleService {

    private final BranchRepository branchRepository;
    private final ClinicResourceRepository clinicResourceRepository;

    @Transactional(readOnly = true)
    public List<BranchRoomTransitionRuleVO> getActiveRules(Long branchId) {
        if (branchId == null) {
            return List.of();
        }
        return branchRepository.findById(branchId)
                .map(branch -> branch.getRoomTransitionRulesSafe().stream()
                        .filter(r -> Boolean.TRUE.equals(r.getIsActive()))
                        .sorted(Comparator
                                .comparing((BranchRoomTransitionRuleVO r) -> r.getRuleScope() != null ? r.getRuleScope().name() : "")
                                .thenComparing(r -> r.getRuleId() != null ? r.getRuleId() : 0L))
                        .toList())
                .orElse(List.of());
    }

    @Transactional
    public BranchRoomTransitionRuleVO createRule(
            Long branchId,
            TransitionRuleScope scope,
            Long fromRoomId,
            Long toRoomId,
            String fromFloorLabel,
            String toFloorLabel,
            Integer travelBufferMinutes
    ) {
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh."));
        if (scope == null) {
            throw new IllegalArgumentException("Vui lòng chọn phạm vi quy tắc di chuyển.");
        }
        int buffer = travelBufferMinutes != null ? travelBufferMinutes : 0;
        if (buffer < 0 || buffer > 120) {
            throw new IllegalArgumentException("Thời gian di chuyển phải từ 0 đến 120 phút.");
        }

        BranchRoomTransitionRuleVO rule = BranchRoomTransitionRuleVO.builder()
                .ruleScope(scope)
                .travelBufferMinutes(buffer)
                .isActive(true)
                .build();

        if (scope == TransitionRuleScope.SPECIFIC_PAIR) {
            if (fromRoomId == null || toRoomId == null || Objects.equals(fromRoomId, toRoomId)) {
                throw new IllegalArgumentException("Cặp phòng di chuyển (SPECIFIC_PAIR) phải chọn hai phòng khác nhau.");
            }
            ClinicResource fromRoom = clinicResourceRepository
                    .findByResourceIdAndResourceType(fromRoomId, ClinicResourceType.ROOM)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phòng xuất phát."));
            ClinicResource toRoom = clinicResourceRepository
                    .findByResourceIdAndResourceType(toRoomId, ClinicResourceType.ROOM)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phòng đích."));
            if (!Objects.equals(fromRoom.getBranch().getBranchId(), branchId)
                    || !Objects.equals(toRoom.getBranch().getBranchId(), branchId)) {
                throw new IllegalArgumentException("Cả hai phòng phải thuộc cùng chi nhánh.");
            }
            rule.setFromRoomId(fromRoom.getResourceId());
            rule.setToRoomId(toRoom.getResourceId());
        } else {
            if (fromRoomId != null || toRoomId != null) {
                throw new IllegalArgumentException("Quy tắc chung theo tầng không được gắn phòng cụ thể.");
            }
            rule.setFromFloorLabel(trimToNull(fromFloorLabel));
            rule.setToFloorLabel(trimToNull(toFloorLabel));
        }

        String signature = rule.computeSignature(branchId);
        List<BranchRoomTransitionRuleVO> rules = new ArrayList<>(branch.getRoomTransitionRulesSafe());
        boolean duplicate = rules.stream()
                .anyMatch(r -> Boolean.TRUE.equals(r.getIsActive()) && Objects.equals(signature, r.getRuleSignature()));
        if (duplicate) {
            throw new IllegalArgumentException("Quy tắc di chuyển tương ứng đã tồn tại trong chi nhánh.");
        }

        long nextId = rules.stream()
                .map(BranchRoomTransitionRuleVO::getRuleId)
                .filter(Objects::nonNull)
                .mapToLong(Long::longValue)
                .max()
                .orElse(0L) + 1L;
        rule.setRuleId(nextId);

        rules.add(rule);
        branch.setRoomTransitionRules(rules);
        branchRepository.save(branch);
        return rule;
    }

    @Transactional
    public void deactivateRule(Long branchId, Long ruleId) {
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh."));
        List<BranchRoomTransitionRuleVO> rules = new ArrayList<>(branch.getRoomTransitionRulesSafe());
        BranchRoomTransitionRuleVO rule = rules.stream()
                .filter(r -> Objects.equals(r.getRuleId(), ruleId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy quy tắc di chuyển."));
        rule.setIsActive(false);
        branch.setRoomTransitionRules(rules);
        branchRepository.save(branch);
    }

    /**
     * Resolve buffer di chuyển theo thứ tự ưu tiên: SPECIFIC_PAIR > DIFF_FLOOR > SAME_FLOOR_DIFF_ROOM.
     */
    @Transactional(readOnly = true)
    public int resolveBufferMinutes(Long branchId, ClinicResource fromRoom, ClinicResource toRoom) {
        if (branchId == null || fromRoom == null || toRoom == null
                || Objects.equals(fromRoom.getResourceId(), toRoom.getResourceId())) {
            return 0;
        }
        List<BranchRoomTransitionRuleVO> activeRules = getActiveRules(branchId);

        for (BranchRoomTransitionRuleVO rule : activeRules) {
            if (rule.getRuleScope() == TransitionRuleScope.SPECIFIC_PAIR
                    && Objects.equals(rule.getFromRoomId(), fromRoom.getResourceId())
                    && Objects.equals(rule.getToRoomId(), toRoom.getResourceId())) {
                return safeMinutes(rule.getTravelBufferMinutes());
            }
        }

        boolean differentFloor = !Objects.equals(fromRoom.getFloorOrder(), toRoom.getFloorOrder())
                || (fromRoom.getFloorLabel() != null && toRoom.getFloorLabel() != null
                && !fromRoom.getFloorLabel().equalsIgnoreCase(toRoom.getFloorLabel()));

        TransitionRuleScope targetScope = differentFloor
                ? TransitionRuleScope.DIFF_FLOOR
                : TransitionRuleScope.SAME_FLOOR_DIFF_ROOM;

        if (differentFloor) {
            for (BranchRoomTransitionRuleVO rule : activeRules) {
                if (rule.getRuleScope() == TransitionRuleScope.DIFF_FLOOR
                        && matchesFloorLabel(rule.getFromFloorLabel(), fromRoom.getFloorLabel())
                        && matchesFloorLabel(rule.getToFloorLabel(), toRoom.getFloorLabel())
                        && (rule.getFromFloorLabel() != null || rule.getToFloorLabel() != null)) {
                    return safeMinutes(rule.getTravelBufferMinutes());
                }
            }
        }

        for (BranchRoomTransitionRuleVO rule : activeRules) {
            if (rule.getRuleScope() == targetScope
                    && rule.getFromFloorLabel() == null && rule.getToFloorLabel() == null) {
                return safeMinutes(rule.getTravelBufferMinutes());
            }
        }
        return 0;
    }

    private boolean matchesFloorLabel(String ruleLabel, String roomLabel) {
        return ruleLabel == null || (roomLabel != null && ruleLabel.trim().equalsIgnoreCase(roomLabel.trim()));
    }

    private int safeMinutes(Integer minutes) {
        return minutes != null && minutes > 0 ? minutes : 0;
    }

    private String trimToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
