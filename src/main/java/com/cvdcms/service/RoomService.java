package com.cvdcms.service;

import com.cvdcms.DTO.RoomDTO;
import com.cvdcms.entity.Branch;
import com.cvdcms.entity.ClinicResource;
import com.cvdcms.entity.enums.ClinicResourceType;
import com.cvdcms.entity.enums.RoomStatus;
import com.cvdcms.entity.enums.RoomType;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.ClinicResourceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

// Nghiệp vụ quản lý Phòng khám (clinic_resources type ROOM) theo từng chi nhánh - FT40.
@Service
public class RoomService {

    private final ClinicResourceRepository clinicResourceRepository;
    private final BranchRepository branchRepository;

    public RoomService(
            ClinicResourceRepository clinicResourceRepository,
            BranchRepository branchRepository) {
        this.clinicResourceRepository = clinicResourceRepository;
        this.branchRepository = branchRepository;
    }

    @Transactional(readOnly = true)
    public List<ClinicResource> getRoomsByBranch(Long branchId) {
        return clinicResourceRepository.findByBranchBranchIdAndResourceTypeOrderByResourceCodeAsc(
                branchId, ClinicResourceType.ROOM);
    }

    @Transactional(readOnly = true)
    public List<ClinicResource> getActiveRoomsByBranch(Long branchId) {
        return clinicResourceRepository.findByBranchBranchIdAndResourceTypeAndStatusOrderByResourceCodeAsc(
                branchId, ClinicResourceType.ROOM, RoomStatus.ACTIVE.name());
    }

    @Transactional(readOnly = true)
    public ClinicResource getRoomById(Long roomId) {
        return clinicResourceRepository.findByResourceIdAndResourceType(roomId, ClinicResourceType.ROOM)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phòng."));
    }

    @Transactional
    public ClinicResource createRoom(Long branchId, RoomDTO dto) {
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh."));

        String code = normalizeCode(dto.getRoomCode(), "Mã phòng");
        String name = requireText(dto.getRoomName(), "Tên phòng");

        if (clinicResourceRepository.existsByBranchBranchIdAndResourceCode(branchId, code)) {
            throw new IllegalArgumentException("Mã phòng '" + code + "' đã tồn tại trong chi nhánh này.");
        }

        ClinicResource room = new ClinicResource();
        room.setBranch(branch);
        room.setResourceType(ClinicResourceType.ROOM);
        room.setRoomCode(code);
        room.setRoomName(name);
        room.setRoomType(dto.getRoomType() != null ? dto.getRoomType() : RoomType.TREATMENT);
        room.setRoomStatus(dto.getStatus() != null ? dto.getStatus() : RoomStatus.ACTIVE);
        room.setFloorLabel(trimToNull(dto.getFloorLabel(), 50));
        room.setZoneLabel(trimToNull(dto.getZoneLabel(), 50));
        room.setFloorOrder(dto.getFloorOrder() != null ? dto.getFloorOrder() : 1);
        return clinicResourceRepository.save(room);
    }

    @Transactional
    public ClinicResource updateRoom(Long branchId, Long roomId, RoomDTO dto) {
        ClinicResource room = getRoomOfBranch(branchId, roomId);

        String code = normalizeCode(dto.getRoomCode(), "Mã phòng");
        String name = requireText(dto.getRoomName(), "Tên phòng");

        if (clinicResourceRepository.existsByBranchBranchIdAndResourceCodeAndResourceIdNot(branchId, code, roomId)) {
            throw new IllegalArgumentException("Mã phòng '" + code + "' đã được dùng bởi phòng khác.");
        }

        room.setRoomCode(code);
        room.setRoomName(name);
        if (dto.getRoomType() != null) {
            room.setRoomType(dto.getRoomType());
        }
        if (dto.getStatus() != null) {
            room.setRoomStatus(dto.getStatus());
        }
        if (dto.getFloorLabel() != null) {
            room.setFloorLabel(trimToNull(dto.getFloorLabel(), 50));
        }
        if (dto.getZoneLabel() != null) {
            room.setZoneLabel(trimToNull(dto.getZoneLabel(), 50));
        }
        if (dto.getFloorOrder() != null) {
            room.setFloorOrder(dto.getFloorOrder());
        }
        return clinicResourceRepository.save(room);
    }

    private String trimToNull(String value, int maxLen) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String t = value.trim();
        if (t.length() > maxLen) {
            throw new IllegalArgumentException("Giá trị không được vượt quá " + maxLen + " ký tự.");
        }
        return t;
    }

    // Chỉ cho xóa phòng khi không còn ghế nha gắn với phòng.
    @Transactional
    public void deleteRoom(Long branchId, Long roomId) {
        ClinicResource room = getRoomOfBranch(branchId, roomId);

        long chairCount = clinicResourceRepository.countByParentResourceResourceIdAndResourceType(
                roomId, ClinicResourceType.DENTAL_CHAIR);
        if (chairCount > 0) {
            throw new IllegalArgumentException(
                    "Phòng đang có " + chairCount + " ghế nha. Hãy chuyển hoặc xóa ghế trước khi xóa phòng.");
        }
        clinicResourceRepository.delete(room);
    }

    private ClinicResource getRoomOfBranch(Long branchId, Long roomId) {
        ClinicResource room = getRoomById(roomId);
        if (!room.getBranch().getBranchId().equals(branchId)) {
            throw new IllegalArgumentException("Phòng không thuộc chi nhánh này.");
        }
        return room;
    }

    private String normalizeCode(String value, String label) {
        String code = requireText(value, label).toUpperCase(Locale.ROOT);
        if (!code.matches("^[A-Z0-9_\\-]{1,20}$")) {
            throw new IllegalArgumentException(label + " chỉ được chứa chữ cái không dấu, số, dấu gạch ngang/dưới (1-20 ký tự).");
        }
        return code;
    }

    private String requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " không được để trống.");
        }
        String t = value.trim();
        if (t.length() > 100) {
            throw new IllegalArgumentException(label + " không được vượt quá 100 ký tự.");
        }
        return t;
    }
}
