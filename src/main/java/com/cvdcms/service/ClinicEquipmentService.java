package com.cvdcms.service;

import com.cvdcms.entity.Branch;
import com.cvdcms.entity.ClinicResource;
import com.cvdcms.entity.enums.ClinicResourceType;
import com.cvdcms.entity.enums.EquipmentAllocationMode;
import com.cvdcms.entity.enums.EquipmentStatus;
import com.cvdcms.entity.enums.EquipmentType;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.ClinicResourceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class ClinicEquipmentService {

    private final ClinicResourceRepository clinicResourceRepository;
    private final BranchRepository branchRepository;

    @Transactional(readOnly = true)
    public List<ClinicResource> getEquipmentsByBranch(Long branchId) {
        return clinicResourceRepository.findByBranchBranchIdAndResourceTypeOrderByResourceCodeAsc(
                branchId, ClinicResourceType.EQUIPMENT);
    }

    @Transactional(readOnly = true)
    public List<ClinicResource> getActiveEquipmentsByBranch(Long branchId) {
        return clinicResourceRepository.findByBranchBranchIdAndResourceTypeAndStatusOrderByResourceCodeAsc(
                branchId, ClinicResourceType.EQUIPMENT, EquipmentStatus.ACTIVE.name());
    }

    @Transactional
    public ClinicResource createEquipment(
            Long branchId,
            String equipmentCode,
            String equipmentName,
            EquipmentType equipmentType,
            EquipmentAllocationMode allocationMode,
            Long fixedRoomId,
            String deviceSerialNumber,
            EquipmentStatus initialStatus
    ) {
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh."));
        String code = normalizeCode(equipmentCode);
        if (equipmentName == null || equipmentName.isBlank()) {
            throw new IllegalArgumentException("Tên thiết bị không được để trống.");
        }
        if (clinicResourceRepository.existsByBranchBranchIdAndResourceCode(branchId, code)) {
            throw new IllegalArgumentException("Mã thiết bị '" + code + "' đã tồn tại trong chi nhánh.");
        }
        String serial = normalizeSerial(deviceSerialNumber);
        if (serial != null && serialExists(serial, null)) {
            throw new IllegalArgumentException("Số serial '" + serial + "' đã tồn tại trên hệ thống.");
        }

        EquipmentAllocationMode mode = allocationMode != null ? allocationMode : EquipmentAllocationMode.FIXED_ROOM;
        ClinicResource fixedRoom = resolveFixedRoom(branchId, mode, fixedRoomId);

        ClinicResource equipment = new ClinicResource();
        equipment.setBranch(branch);
        equipment.setResourceType(ClinicResourceType.EQUIPMENT);
        equipment.setEquipmentCode(code);
        equipment.setEquipmentName(equipmentName.trim());
        equipment.setEquipmentType(equipmentType != null ? equipmentType : EquipmentType.OTHER);
        equipment.setAllocationMode(mode);
        equipment.setFixedRoom(fixedRoom);
        equipment.setCurrentRoomId(fixedRoom != null ? fixedRoom.getResourceId() : null);
        equipment.setDeviceSerialNumber(serial);
        equipment.setEquipmentStatus(initialStatus != null ? initialStatus : EquipmentStatus.PENDING_VERIFICATION);
        return clinicResourceRepository.save(equipment);
    }

    @Transactional
    public ClinicResource verifyAndActivate(Long branchId, Long equipmentId, String confirmedSerial) {
        ClinicResource equipment = requireEquipmentOfBranch(branchId, equipmentId);
        String serial = normalizeSerial(confirmedSerial != null ? confirmedSerial : equipment.getDeviceSerialNumber());
        if (serial != null && serialExists(serial, equipmentId)) {
            throw new IllegalArgumentException("Số serial '" + serial + "' đã được dùng cho thiết bị khác.");
        }
        if (equipment.getAllocationMode() == EquipmentAllocationMode.FIXED_ROOM && equipment.getFixedRoom() == null) {
            throw new IllegalArgumentException("Thiết bị cố định phải gắn với 1 phòng hợp lệ trước khi kích hoạt.");
        }
        equipment.setDeviceSerialNumber(serial);
        equipment.setEquipmentStatus(EquipmentStatus.ACTIVE);
        return clinicResourceRepository.save(equipment);
    }

    @Transactional
    public ClinicResource updateStatus(Long branchId, Long equipmentId, EquipmentStatus newStatus) {
        ClinicResource equipment = requireEquipmentOfBranch(branchId, equipmentId);
        if (newStatus == null) {
            throw new IllegalArgumentException("Trạng thái thiết bị không được để trống.");
        }
        equipment.setEquipmentStatus(newStatus);
        return clinicResourceRepository.save(equipment);
    }

    public ClinicResource requireEquipmentOfBranch(Long branchId, Long equipmentId) {
        ClinicResource equipment = clinicResourceRepository
                .findByResourceIdAndResourceType(equipmentId, ClinicResourceType.EQUIPMENT)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thiết bị."));
        if (!Objects.equals(equipment.getBranch().getBranchId(), branchId)) {
            throw new IllegalArgumentException("Thiết bị không thuộc chi nhánh này.");
        }
        return equipment;
    }

    private boolean serialExists(String serial, Long excludeResourceId) {
        return clinicResourceRepository.findByResourceType(ClinicResourceType.EQUIPMENT).stream()
                .anyMatch(e -> !Objects.equals(e.getResourceId(), excludeResourceId)
                        && serial.equalsIgnoreCase(e.getDeviceSerialNumber()));
    }

    private ClinicResource resolveFixedRoom(Long branchId, EquipmentAllocationMode mode, Long fixedRoomId) {
        if (mode == EquipmentAllocationMode.BRANCH_SHARED) {
            if (fixedRoomId != null) {
                throw new IllegalArgumentException("Thiết bị dùng chung toàn chi nhánh không được gán cố định 1 phòng.");
            }
            return null;
        }
        if (fixedRoomId == null) {
            throw new IllegalArgumentException("Thiết bị cố định (FIXED_ROOM) bắt buộc chọn phòng gắn cố định.");
        }
        ClinicResource room = clinicResourceRepository
                .findByResourceIdAndResourceType(fixedRoomId, ClinicResourceType.ROOM)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phòng gắn thiết bị."));
        if (!Objects.equals(room.getBranch().getBranchId(), branchId)) {
            throw new IllegalArgumentException("Phòng gắn thiết bị không thuộc chi nhánh này.");
        }
        return room;
    }

    private String normalizeCode(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Mã thiết bị không được để trống.");
        }
        String code = raw.trim().toUpperCase(Locale.ROOT);
        if (!code.matches("^[A-Z0-9_\\-]{2,30}$")) {
            throw new IllegalArgumentException("Mã thiết bị chỉ gồm 2–30 ký tự chữ không dấu, số, gạch ngang hoặc gạch dưới.");
        }
        return code;
    }

    private String normalizeSerial(String raw) {
        return (raw == null || raw.isBlank()) ? null : raw.trim().toUpperCase(Locale.ROOT);
    }
}
