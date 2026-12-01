package com.cvdcms.service;

import com.cvdcms.DTO.EquipmentTransferLogView;
import com.cvdcms.entity.Branch;
import com.cvdcms.entity.ClinicResource;
import com.cvdcms.entity.SystemAuditLog;
import com.cvdcms.entity.enums.ClinicResourceType;
import com.cvdcms.entity.enums.EquipmentAllocationMode;
import com.cvdcms.entity.enums.EquipmentTransferType;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.ClinicResourceRepository;
import com.cvdcms.repository.SystemAuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class EquipmentTransferService {

    private static final String ENTITY_TABLE_EQUIPMENT = "CLINIC_EQUIPMENT";

    private final ClinicResourceRepository clinicResourceRepository;
    private final SystemAuditLogRepository auditLogRepository;
    private final BranchRepository branchRepository;

    @Transactional(readOnly = true)
    public List<EquipmentTransferLogView> getTransferHistory(Long equipmentId) {
        if (equipmentId == null) {
            return List.of();
        }
        return auditLogRepository
                .findByEntityTableAndEntityIdOrderByCreatedAtDescLogIdDesc(ENTITY_TABLE_EQUIPMENT, equipmentId)
                .stream()
                .map(entry -> {
                    EquipmentTransferLogView view = AuditService.deserialize(
                            entry.getMetadataJson(), EquipmentTransferLogView.class);
                    if (view != null) {
                        view.setTransferId(entry.getLogId());
                    }
                    return view;
                })
                .filter(Objects::nonNull)
                .toList();
    }

    @Transactional
    public EquipmentTransferLogView transferEquipment(
            Long equipmentId,
            Long targetBranchId,
            Long targetRoomId,
            String reason,
            Long actorStaffId
    ) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Lý do điều chuyển thiết bị không được để trống.");
        }
        if (actorStaffId == null) {
            throw new IllegalArgumentException("Thiếu thông tin người thực hiện điều chuyển.");
        }
        ClinicResource equipment = clinicResourceRepository
                .findByResourceIdAndResourceType(equipmentId, ClinicResourceType.EQUIPMENT)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thiết bị."));
        Branch targetBranch = branchRepository.findById(targetBranchId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh đích."));

        Long oldBranchId = equipment.getBranch().getBranchId();
        Long oldRoomId = equipment.getFixedRoom() != null ? equipment.getFixedRoom().getResourceId() : null;

        ClinicResource targetRoom = null;
        if (targetRoomId != null) {
            targetRoom = clinicResourceRepository
                    .findByResourceIdAndResourceType(targetRoomId, ClinicResourceType.ROOM)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phòng đích."));
            if (!Objects.equals(targetRoom.getBranch().getBranchId(), targetBranchId)) {
                throw new IllegalArgumentException("Phòng đích không thuộc chi nhánh đích.");
            }
        }
        if (equipment.getAllocationMode() == EquipmentAllocationMode.FIXED_ROOM && targetRoom == null) {
            throw new IllegalArgumentException("Thiết bị cố định (FIXED_ROOM) bắt buộc chọn phòng đích khi điều chuyển.");
        }
        if (equipment.getAllocationMode() == EquipmentAllocationMode.BRANCH_SHARED && targetRoom != null) {
            throw new IllegalArgumentException("Thiết bị dùng chung toàn chi nhánh không gắn cố định vào 1 phòng.");
        }

        boolean branchChanged = !Objects.equals(oldBranchId, targetBranchId);
        if (branchChanged && clinicResourceRepository.existsByBranchBranchIdAndResourceCodeAndResourceIdNot(
                targetBranchId, equipment.getEquipmentCode(), equipmentId)) {
            throw new IllegalArgumentException("Mã thiết bị '" + equipment.getEquipmentCode() + "' đã tồn tại ở chi nhánh đích.");
        }

        LocalDateTime now = LocalDateTime.now();
        EquipmentTransferType transferType = branchChanged
                ? EquipmentTransferType.BRANCH_TRANSFER
                : EquipmentTransferType.ROOM_REASSIGNMENT;
        EquipmentTransferLogView view = EquipmentTransferLogView.builder()
                .equipmentId(equipment.getEquipmentId())
                .transferType(transferType)
                .fromBranchId(oldBranchId)
                .toBranchId(targetBranchId)
                .fromRoomId(oldRoomId)
                .toRoomId(targetRoom != null ? targetRoom.getRoomId() : null)
                .reason(reason.trim())
                .transferredBy(actorStaffId)
                .transferredAt(now)
                .effectiveFrom(now)
                .build();

        equipment.setBranch(targetBranch);
        equipment.setFixedRoom(targetRoom);
        equipment.setCurrentRoomId(targetRoom != null ? targetRoom.getResourceId() : null);
        clinicResourceRepository.save(equipment);

        SystemAuditLog entry = new SystemAuditLog();
        entry.setEntityTable(ENTITY_TABLE_EQUIPMENT);
        entry.setEntityId(equipment.getEquipmentId());
        entry.setAction(transferType.name());
        entry.setBranch(targetBranch);
        entry.setMetadataJson(AuditService.serialize(view));
        entry = auditLogRepository.save(entry);
        view.setTransferId(entry.getLogId());
        return view;
    }
}
