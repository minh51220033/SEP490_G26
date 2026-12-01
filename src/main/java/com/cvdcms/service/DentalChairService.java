package com.cvdcms.service;

import com.cvdcms.DTO.DentalChairDTO;
import com.cvdcms.entity.Branch;
import com.cvdcms.entity.ClinicResource;
import com.cvdcms.entity.enums.ChairStatus;
import com.cvdcms.entity.enums.ClinicResourceType;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.ClinicResourceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

// Nghiệp vụ quản lý Ghế nha khoa (clinic_resources type DENTAL_CHAIR) - FT40.
@Service
public class DentalChairService {

    private final ClinicResourceRepository clinicResourceRepository;
    private final BranchRepository branchRepository;

    public DentalChairService(
            ClinicResourceRepository clinicResourceRepository,
            BranchRepository branchRepository) {
        this.clinicResourceRepository = clinicResourceRepository;
        this.branchRepository = branchRepository;
    }

    @Transactional(readOnly = true)
    public List<ClinicResource> getChairsByBranch(Long branchId) {
        return clinicResourceRepository.findByBranchBranchIdAndResourceTypeOrderByResourceCodeAsc(
                branchId, ClinicResourceType.DENTAL_CHAIR);
    }

    @Transactional(readOnly = true)
    public List<ClinicResource> getChairsByRoom(Long roomId) {
        return clinicResourceRepository.findByParentResourceResourceIdAndResourceTypeOrderByResourceCodeAsc(
                roomId, ClinicResourceType.DENTAL_CHAIR);
    }

    @Transactional(readOnly = true)
    public List<ClinicResource> getAvailableChairs(Long branchId) {
        return clinicResourceRepository.findByBranchBranchIdAndResourceTypeAndStatusOrderByResourceCodeAsc(
                branchId, ClinicResourceType.DENTAL_CHAIR, ChairStatus.AVAILABLE.name());
    }

    @Transactional(readOnly = true)
    public long countByStatus(Long branchId, ChairStatus status) {
        return clinicResourceRepository.countByBranchBranchIdAndResourceTypeAndStatus(
                branchId, ClinicResourceType.DENTAL_CHAIR,
                (status != null ? status : ChairStatus.AVAILABLE).name());
    }

    @Transactional
    public ClinicResource createChair(Long branchId, DentalChairDTO dto) {
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh."));

        String code = normalizeCode(dto.getChairCode(), "Mã ghế");
        String name = requireText(dto.getChairName(), "Tên ghế");

        if (clinicResourceRepository.existsByBranchBranchIdAndResourceCode(branchId, code)) {
            throw new IllegalArgumentException("Mã ghế '" + code + "' đã tồn tại trong chi nhánh này.");
        }

        ClinicResource chair = new ClinicResource();
        chair.setBranch(branch);
        chair.setResourceType(ClinicResourceType.DENTAL_CHAIR);
        chair.setRoom(resolveRoom(branchId, dto.getRoomId()));
        chair.setChairCode(code);
        chair.setChairName(name);
        chair.setChairStatus(dto.getStatus() != null ? dto.getStatus() : ChairStatus.AVAILABLE);
        return clinicResourceRepository.save(chair);
    }

    @Transactional
    public ClinicResource updateChair(Long branchId, Long chairId, DentalChairDTO dto) {
        ClinicResource chair = getChairOfBranch(branchId, chairId);

        String code = normalizeCode(dto.getChairCode(), "Mã ghế");
        String name = requireText(dto.getChairName(), "Tên ghế");

        if (clinicResourceRepository.existsByBranchBranchIdAndResourceCodeAndResourceIdNot(branchId, code, chairId)) {
            throw new IllegalArgumentException("Mã ghế '" + code + "' đã được dùng bởi ghế khác.");
        }

        chair.setChairCode(code);
        chair.setChairName(name);
        chair.setRoom(resolveRoom(branchId, dto.getRoomId()));
        if (dto.getStatus() != null) {
            chair.setChairStatus(dto.getStatus());
        }
        return clinicResourceRepository.save(chair);
    }

    @Transactional
    public ClinicResource updateChairStatus(Long branchId, Long chairId, ChairStatus status) {
        ClinicResource chair = getChairOfBranch(branchId, chairId);
        chair.setChairStatus(status);
        return clinicResourceRepository.save(chair);
    }

    @Transactional
    public void deleteChair(Long branchId, Long chairId) {
        ClinicResource chair = getChairOfBranch(branchId, chairId);
        if (chair.getChairStatus() == ChairStatus.IN_USE) {
            throw new IllegalArgumentException("Không thể xóa ghế đang có ca khám (IN_USE).");
        }
        clinicResourceRepository.delete(chair);
    }

    private ClinicResource resolveRoom(Long branchId, Long roomId) {
        if (roomId == null) {
            return null;
        }
        ClinicResource room = clinicResourceRepository.findByResourceIdAndResourceType(roomId, ClinicResourceType.ROOM)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phòng."));
        if (!room.getBranch().getBranchId().equals(branchId)) {
            throw new IllegalArgumentException("Phòng không thuộc chi nhánh này.");
        }
        return room;
    }

    private ClinicResource getChairOfBranch(Long branchId, Long chairId) {
        ClinicResource chair = clinicResourceRepository
                .findByResourceIdAndResourceType(chairId, ClinicResourceType.DENTAL_CHAIR)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy ghế nha."));
        if (!chair.getBranch().getBranchId().equals(branchId)) {
            throw new IllegalArgumentException("Ghế không thuộc chi nhánh này.");
        }
        return chair;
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
        if (t.length() > 50) {
            throw new IllegalArgumentException(label + " không được vượt quá 50 ký tự.");
        }
        return t;
    }
}
