package com.cvdcms.service;

import com.cvdcms.entity.ClinicResource;
import com.cvdcms.entity.Service;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.StaffShift;
import com.cvdcms.entity.enums.ChairStatus;
import com.cvdcms.entity.enums.ClinicResourceType;
import com.cvdcms.entity.enums.DoctorServicePermissionStatus;
import com.cvdcms.entity.enums.EquipmentAllocationMode;
import com.cvdcms.entity.enums.EquipmentStatus;
import com.cvdcms.entity.enums.RoomStatus;
import com.cvdcms.entity.enums.RoomType;
import com.cvdcms.entity.enums.ServiceType;
import com.cvdcms.entity.vo.ServiceSchedulingConfigVO;
import com.cvdcms.entity.vo.StaffEmploymentProfileVO;
import com.cvdcms.repository.ClinicResourceRepository;
import com.cvdcms.repository.ServiceRepository;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.StaffShiftRepository;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Kiểm tra năng lực chuyên môn của bác sĩ (DoctorServicePermission), phân công phòng (DoctorRoomAssignment)
 * và yêu cầu phòng/thiết bị của dịch vụ (ServiceResourceRequirement) tại thời điểm điều phối & thực hiện lâm sàng.
 */
@org.springframework.stereotype.Service
public class DoctorClinicalCapabilityService {

    @Autowired(required = false)
    private StaffProfileRepository staffProfileRepo;

    @Autowired(required = false)
    private StaffShiftRepository staffShiftRepo;

    @Autowired(required = false)
    private ClinicResourceRepository clinicResourceRepo;

    @Autowired(required = false)
    private ServiceRepository serviceRepo;

    public record CapabilityCheckResult(
            boolean allowed,
            boolean serviceAllowed,
            boolean roomAllowed,
            String reasonCode,
            String message
    ) {
        public static CapabilityCheckResult ok() {
            return new CapabilityCheckResult(true, true, true, null, null);
        }
    }

    public record EligibleDoctorDTO(
            Long staffId,
            String staffCode,
            String fullName,
            String specialty,
            String positionTitle,
            boolean eligibleForService,
            boolean busy,
            String busyPatientName,
            int waitingCount,
            List<Long> assignedRoomIds,
            List<String> assignedRoomNames,
            boolean suggestedReturn,
            String reason
    ) {
    }

    public record RoomOccupancyDTO(
            Long roomId,
            String roomCode,
            String roomName,
            String roomType,
            String floor,
            boolean occupied,
            String occupiedByPatient,
            int freeChairCount,
            int totalChairCount,
            boolean assignedToSelectedDoctor,
            boolean matchesServiceRequirement
    ) {
    }

    public record HandoverRecordDTO(
            Long fromDoctorId,
            String fromDoctorName,
            Long toDoctorId,
            String toDoctorName,
            Long returnToDoctorId,
            String serviceName,
            String timestamp,
            String note
    ) {
    }

    public record HandoverOptionsDTO(
            Long visitId,
            String visitCode,
            Long currentDoctorId,
            String currentDoctorName,
            Long currentRoomId,
            String currentRoomName,
            Long serviceId,
            String serviceName,
            Long suggestedReturnDoctorId,
            String suggestedReturnDoctorName,
            List<EligibleDoctorDTO> doctors,
            List<RoomOccupancyDTO> rooms,
            List<HandoverRecordDTO> handoverHistory
    ) {
    }

    public record HandoverResultDTO(
            boolean success,
            Long visitId,
            Long targetDoctorId,
            String targetDoctorName,
            Long targetRoomId,
            String targetRoomName,
            boolean targetCalledImmediately,
            String nextOutgoingDisplayNumber,
            String message
    ) {
    }

    /**
     * Kiểm tra quyền dịch vụ chuyên môn của bác sĩ.
     * Nếu bác sĩ đã được cấu hình danh sách dịch vụ, hoặc dịch vụ đã được phân quyền cho ít nhất 1 bác sĩ khác trong hệ thống,
     * thì bắt buộc bác sĩ phải có bản ghi ACTIVE còn hiệu lực cho dịch vụ đó.
     * Chỉ giữ tương thích ngược (cho phép) khi cả bác sĩ lẫn dịch vụ đều chưa có dòng phân quyền nào trong DB.
     */
    public CapabilityCheckResult checkDoctorServicePermission(Long doctorId, Long serviceId) {
        return checkDoctorServicePermission(null, doctorId, serviceId);
    }

    public CapabilityCheckResult checkDoctorServicePermission(Long branchId, Long doctorId, Long serviceId) {
        if (doctorId == null || serviceId == null || staffProfileRepo == null) {
            return CapabilityCheckResult.ok();
        }
        LocalDate today = LocalDate.now();
        StaffProfile doctor = staffProfileRepo.findById(doctorId).orElse(null);
        List<StaffEmploymentProfileVO.ServicePermissionVO> allPerms = doctor != null
                ? doctor.getServicePermissionsList()
                : List.of();
        if (allPerms == null || allPerms.isEmpty()) {
            boolean serviceIsExplicitlyRestricted = staffProfileRepo.findAll().stream()
                    .flatMap(sp -> sp.getServicePermissionsList().stream())
                    .anyMatch(p -> p != null
                            && p.getStatus() == DoctorServicePermissionStatus.ACTIVE
                            && Objects.equals(serviceId, p.getServiceId())
                            && (branchId == null || p.getBranchId() == null || Objects.equals(branchId, p.getBranchId()))
                            && isWithinEffectiveDates(p.getEffectiveFrom(), p.getEffectiveTo(), today));
            if (!serviceIsExplicitlyRestricted) {
                return CapabilityCheckResult.ok();
            }
            return new CapabilityCheckResult(
                    false,
                    false,
                    true,
                    "SERVICE_PERMISSION_DENIED",
                    "Bác sĩ hiện tại chưa được phân quyền chuyên môn cho dịch vụ này. Vui lòng chọn bác sĩ phù hợp."
            );
        }
        boolean permitted = allPerms.stream()
                .anyMatch(p -> p != null
                        && p.getStatus() == DoctorServicePermissionStatus.ACTIVE
                        && Objects.equals(serviceId, p.getServiceId())
                        && (branchId == null || p.getBranchId() == null || Objects.equals(branchId, p.getBranchId()))
                        && isWithinEffectiveDates(p.getEffectiveFrom(), p.getEffectiveTo(), today));
        if (permitted) {
            return CapabilityCheckResult.ok();
        }
        return new CapabilityCheckResult(
                false,
                false,
                true,
                "SERVICE_PERMISSION_DENIED",
                "Bác sĩ hiện tại chưa được phân quyền chuyên môn cho dịch vụ này (hoặc quyền đã hết hiệu lực). Vui lòng chuyển BS chuyên môn."
        );
    }

    /**
     * Kiểm tra bác sĩ có đủ điều kiện tiếp nhận lượt khám tổng quát / vãng lai (chưa chỉ định dịch vụ cụ thể) hay không.
     * Chặn các bác sĩ chỉ được phân quyền cận lâm sàng (X-quang / Xét nghiệm) hoặc chỉ trực phòng XRAY/LAB nhận bệnh nhân khám thường.
     */
    public boolean canDoctorServeGeneralExamVisit(Long branchId, Long doctorId) {
        if (doctorId == null) {
            return false;
        }
        LocalDate today = LocalDate.now();
        if (staffProfileRepo != null) {
            StaffProfile doctor = staffProfileRepo.findById(doctorId).orElse(null);
            List<StaffEmploymentProfileVO.ServicePermissionVO> allPerms = doctor != null
                    ? doctor.getServicePermissionsList()
                    : List.of();
            if (allPerms != null && !allPerms.isEmpty()) {
                boolean hasClinicalNonParaclinicalPermission = allPerms.stream()
                        .anyMatch(p -> {
                            if (p == null || p.getStatus() != DoctorServicePermissionStatus.ACTIVE || p.getServiceId() == null) {
                                return false;
                            }
                            if (branchId != null && p.getBranchId() != null && !Objects.equals(branchId, p.getBranchId())) {
                                return false;
                            }
                            if (!isWithinEffectiveDates(p.getEffectiveFrom(), p.getEffectiveTo(), today)) {
                                return false;
                            }
                            return !isParaclinicalOrLabService(p.getServiceId());
                        });
                if (!hasClinicalNonParaclinicalPermission) {
                    return false;
                }
            }
        }
        if (branchId != null && staffShiftRepo != null && clinicResourceRepo != null) {
            List<StaffShift> todayShifts = staffShiftRepo.findByStaffAndDateAndStatus(doctorId, today, "ACTIVE")
                    .stream()
                    .filter(s -> s.getBranch() != null && Objects.equals(branchId, s.getBranch().getBranchId()))
                    .filter(s -> s.getRoomResourceId() != null)
                    .toList();
            if (!todayShifts.isEmpty()) {
                List<Long> roomIds = todayShifts.stream().map(StaffShift::getRoomResourceId).distinct().toList();
                List<ClinicResource> activeRooms = clinicResourceRepo
                        .findByResourceIdInAndResourceType(roomIds, ClinicResourceType.ROOM).stream()
                        .filter(r -> r.getRoomStatus() == RoomStatus.ACTIVE)
                        .toList();
                if (!activeRooms.isEmpty() && activeRooms.stream()
                        .allMatch(r -> r.getRoomType() == RoomType.XRAY || r.getRoomType() == RoomType.LAB)) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean isWithinEffectiveDates(LocalDate from, LocalDate to, LocalDate today) {
        if (from != null && from.isAfter(today)) {
            return false;
        }
        if (to != null && to.isBefore(today)) {
            return false;
        }
        return true;
    }

    /**
     * Kiểm tra đồng thời quyền dịch vụ, phân công phòng của bác sĩ và yêu cầu phòng/thiết bị của dịch vụ.
     */
    public CapabilityCheckResult checkDoctorAndRoomCapability(Long branchId, Long doctorId, Long visitRoomId, Long serviceId) {
        CapabilityCheckResult svcCheck = checkDoctorServicePermission(branchId, doctorId, serviceId);
        if (!svcCheck.allowed()) {
            return svcCheck;
        }

        LocalDate today = LocalDate.now();

        // 1. Kiểm tra bác sĩ có được phân công tại phòng này không (nếu bác sĩ đã có cấu hình phòng ở chi nhánh)
        if (visitRoomId != null && branchId != null && doctorId != null && staffShiftRepo != null) {
            List<StaffShift> todayRoomShifts = staffShiftRepo.findByStaffAndDateAndStatus(doctorId, today, "ACTIVE")
                    .stream()
                    .filter(s -> s.getBranch() != null && Objects.equals(branchId, s.getBranch().getBranchId()))
                    .filter(s -> s.getRoomResourceId() != null)
                    .toList();
            if (!todayRoomShifts.isEmpty()) {
                boolean roomAssigned = todayRoomShifts.stream()
                        .anyMatch(s -> Objects.equals(visitRoomId, s.getRoomResourceId()));
                if (!roomAssigned) {
                    return new CapabilityCheckResult(
                            false,
                            true,
                            false,
                            "DOCTOR_ROOM_DENIED",
                            "Bác sĩ chưa được phân công phụ trách phòng khám hiện tại. Vui lòng chuyển sang phòng/bác sĩ phù hợp."
                    );
                }
            }
        }

        // 2. Kiểm tra phòng hiện tại có đáp ứng yêu cầu phòng và thiết bị chuyên dụng của dịch vụ không
        if (serviceId != null && serviceRepo != null && clinicResourceRepo != null) {
            List<ServiceSchedulingConfigVO.ResourceRequirementVO> reqs = serviceRepo.findById(serviceId)
                    .map(Service::getResourceRequirements)
                    .orElse(List.of());
            if (!reqs.isEmpty()) {
                List<ServiceSchedulingConfigVO.ResourceRequirementVO> roomReqs = reqs.stream()
                        .filter(r -> Boolean.TRUE.equals(r.getIsRequired())
                                && (r.getRoomId() != null || r.getRoomType() != null))
                        .toList();
                List<ServiceSchedulingConfigVO.ResourceRequirementVO> equipReqs = reqs.stream()
                        .filter(r -> Boolean.TRUE.equals(r.getIsRequired())
                                && (r.getEquipmentId() != null || r.getEquipmentType() != null))
                        .toList();
                if (!roomReqs.isEmpty() || !equipReqs.isEmpty()) {
                    ClinicResource currentRoom = visitRoomId != null
                            ? clinicResourceRepo.findByResourceIdAndResourceType(visitRoomId, ClinicResourceType.ROOM).orElse(null)
                            : null;
                    if (currentRoom == null) {
                        return new CapabilityCheckResult(
                                false,
                                true,
                                false,
                                !equipReqs.isEmpty() && roomReqs.isEmpty()
                                        ? "EQUIPMENT_REQUIREMENT_MISMATCH"
                                        : "ROOM_REQUIREMENT_MISMATCH",
                                "Dịch vụ này yêu cầu phòng/thiết bị chuyên dụng, nhưng ca khám chưa được phân phòng phù hợp."
                        );
                    }
                    if (!roomReqs.isEmpty() && roomReqs.stream().noneMatch(r -> matchesRoomRequirement(currentRoom, r))) {
                        return new CapabilityCheckResult(
                                false,
                                true,
                                false,
                                "ROOM_REQUIREMENT_MISMATCH",
                                "Phòng khám hiện tại (" + currentRoom.getRoomName()
                                        + ") chưa đáp ứng yêu cầu phòng/thiết bị cho dịch vụ này. Vui lòng chuyển BS / phòng chuyên môn."
                        );
                    }
                    if (!equipReqs.isEmpty()) {
                        Long effectiveBranchId = branchId != null ? branchId
                                : (currentRoom.getBranch() != null ? currentRoom.getBranch().getBranchId() : null);
                        List<ClinicResource> activeEquipments = effectiveBranchId != null
                                ? clinicResourceRepo.findByBranchBranchIdAndResourceTypeAndStatusOrderByResourceCodeAsc(
                                        effectiveBranchId, ClinicResourceType.EQUIPMENT, EquipmentStatus.ACTIVE.name())
                                : List.of();
                        if (!matchesEquipmentRequirements(currentRoom.getRoomId(), equipReqs, activeEquipments)) {
                            return new CapabilityCheckResult(
                                    false,
                                    true,
                                    false,
                                    "EQUIPMENT_REQUIREMENT_MISMATCH",
                                    "Phòng khám hiện tại (" + currentRoom.getRoomName()
                                            + ") chưa có thiết bị chuyên dụng khả dụng cho dịch vụ này."
                            );
                        }
                    }
                }
            }
        }

        return CapabilityCheckResult.ok();
    }

    /**
     * Trả về null nếu bác sĩ và dịch vụ đều không có giới hạn phòng nào;
     * trả về Set (có thể rỗng nếu giao nhau bằng rỗng) khi có ràng buộc phòng/thiết bị cụ thể.
     */
    public Set<Long> resolveRestrictedRoomIds(Long branchId, Long doctorId, Long serviceId) {
        if (branchId == null) {
            return null;
        }
        LocalDate today = LocalDate.now();
        Set<Long> doctorRooms = null;
        if (doctorId != null && staffShiftRepo != null) {
            List<StaffShift> todayRoomShifts = staffShiftRepo.findByStaffAndDateAndStatus(doctorId, today, "ACTIVE")
                    .stream()
                    .filter(s -> s.getBranch() != null && Objects.equals(branchId, s.getBranch().getBranchId()))
                    .filter(s -> s.getRoomResourceId() != null)
                    .toList();
            if (!todayRoomShifts.isEmpty()) {
                doctorRooms = new LinkedHashSet<>();
                for (StaffShift s : todayRoomShifts) {
                    doctorRooms.add(s.getRoomResourceId());
                }
            }
        }

        Set<Long> serviceRooms = null;
        if (serviceId != null && serviceRepo != null && clinicResourceRepo != null) {
            List<ServiceSchedulingConfigVO.ResourceRequirementVO> allReqs = serviceRepo.findById(serviceId)
                    .map(Service::getResourceRequirements)
                    .orElse(List.of());
            List<ServiceSchedulingConfigVO.ResourceRequirementVO> roomReqs = allReqs.stream()
                    .filter(r -> Boolean.TRUE.equals(r.getIsRequired()) && (r.getRoomId() != null || r.getRoomType() != null))
                    .toList();
            List<ServiceSchedulingConfigVO.ResourceRequirementVO> equipReqs = allReqs.stream()
                    .filter(r -> Boolean.TRUE.equals(r.getIsRequired()) && (r.getEquipmentId() != null || r.getEquipmentType() != null))
                    .toList();
            if (!roomReqs.isEmpty() || !equipReqs.isEmpty()) {
                List<ClinicResource> activeEquipments = !equipReqs.isEmpty()
                        ? clinicResourceRepo.findByBranchBranchIdAndResourceTypeAndStatusOrderByResourceCodeAsc(
                                branchId, ClinicResourceType.EQUIPMENT, EquipmentStatus.ACTIVE.name())
                        : List.of();
                serviceRooms = new LinkedHashSet<>();
                for (ClinicResource r : clinicResourceRepo.findByBranchBranchIdAndResourceTypeAndStatusOrderByResourceCodeAsc(
                        branchId, ClinicResourceType.ROOM, RoomStatus.ACTIVE.name())) {
                    boolean roomOk = roomReqs.isEmpty() || roomReqs.stream().anyMatch(req -> matchesRoomRequirement(r, req));
                    boolean equipOk = equipReqs.isEmpty()
                            || matchesEquipmentRequirements(r.getRoomId(), equipReqs, activeEquipments);
                    if (roomOk && equipOk) {
                        serviceRooms.add(r.getRoomId());
                    }
                }
            }
        }

        if (doctorRooms == null && serviceRooms == null) {
            return null;
        }
        if (doctorRooms != null && serviceRooms != null) {
            Set<Long> intersection = new LinkedHashSet<>(doctorRooms);
            intersection.retainAll(serviceRooms);
            return intersection;
        }
        return doctorRooms != null ? doctorRooms : serviceRooms;
    }

    public Set<Long> resolveAllowedRoomIdsForDoctor(Long branchId, Long doctorId, Long serviceId) {
        Set<Long> restricted = resolveRestrictedRoomIds(branchId, doctorId, serviceId);
        return restricted != null ? restricted : Collections.emptySet();
    }

    public boolean doesRoomMatchServiceRequirement(ClinicResource room, Long serviceId) {
        if (room == null || serviceId == null || serviceRepo == null) {
            return true;
        }
        return doesRoomMatchServiceRequirement(room.getRoomId(), room.getRoomType(),
                room.getBranch() != null ? room.getBranch().getBranchId() : null, serviceId);
    }

    private boolean doesRoomMatchServiceRequirement(Long roomId, RoomType roomType, Long branchId, Long serviceId) {
        List<ServiceSchedulingConfigVO.ResourceRequirementVO> allReqs = serviceRepo.findById(serviceId)
                .map(Service::getResourceRequirements)
                .orElse(List.of());
        List<ServiceSchedulingConfigVO.ResourceRequirementVO> roomReqs = allReqs.stream()
                .filter(r -> Boolean.TRUE.equals(r.getIsRequired()) && (r.getRoomId() != null || r.getRoomType() != null))
                .toList();
        List<ServiceSchedulingConfigVO.ResourceRequirementVO> equipReqs = allReqs.stream()
                .filter(r -> Boolean.TRUE.equals(r.getIsRequired()) && (r.getEquipmentId() != null || r.getEquipmentType() != null))
                .toList();
        if (!roomReqs.isEmpty() && roomReqs.stream().noneMatch(req -> matchesRoomRequirement(roomId, roomType, req))) {
            return false;
        }
        if (!equipReqs.isEmpty() && clinicResourceRepo != null) {
            if (branchId == null) {
                return false;
            }
            List<ClinicResource> activeEquipments = clinicResourceRepo
                    .findByBranchBranchIdAndResourceTypeAndStatusOrderByResourceCodeAsc(
                            branchId, ClinicResourceType.EQUIPMENT, EquipmentStatus.ACTIVE.name());
            return matchesEquipmentRequirements(roomId, equipReqs, activeEquipments);
        }
        return true;
    }

    private boolean matchesEquipmentRequirements(Long roomId,
                                                 List<ServiceSchedulingConfigVO.ResourceRequirementVO> equipReqs,
                                                 List<ClinicResource> activeBranchEquipments) {
        if (equipReqs == null || equipReqs.isEmpty()) {
            return true;
        }
        if (roomId == null || activeBranchEquipments == null || activeBranchEquipments.isEmpty()) {
            return false;
        }
        return equipReqs.stream().allMatch(req -> activeBranchEquipments.stream().anyMatch(eq -> {
            if (eq.getEquipmentStatus() != EquipmentStatus.ACTIVE) {
                return false;
            }
            if (req.getEquipmentId() != null && !Objects.equals(eq.getEquipmentId(), req.getEquipmentId())) {
                return false;
            }
            if (req.getEquipmentType() != null && eq.getEquipmentType() != req.getEquipmentType()) {
                return false;
            }
            if (eq.getAllocationMode() == EquipmentAllocationMode.BRANCH_SHARED) {
                return true;
            }
            Long eqRoomId = eq.getCurrentRoomId();
            return eqRoomId != null && Objects.equals(eqRoomId, roomId);
        }));
    }

    public boolean isParaclinicalOrLabService(Long serviceId) {
        if (serviceId == null || serviceRepo == null) {
            return false;
        }
        Service svc = serviceRepo.findById(serviceId).orElse(null);
        return svc != null && (Boolean.TRUE.equals(svc.getIsParaclinical())
                || svc.getServiceType() == ServiceType.XRAY
                || svc.getServiceType() == ServiceType.LAB);
    }

    public String roomTypeLabel(RoomType roomType) {
        if (roomType == null) {
            return "Phòng khám";
        }
        return switch (roomType) {
            case EXAM -> "Khám & Tư vấn";
            case TREATMENT -> "Điều trị";
            case XRAY -> "Chẩn đoán hình ảnh";
            case LAB -> "Xét nghiệm / Labo";
            case OTHER -> "Phòng chức năng khác";
        };
    }

    private boolean matchesRoomRequirement(ClinicResource room, ServiceSchedulingConfigVO.ResourceRequirementVO req) {
        if (room == null || req == null) {
            return false;
        }
        return matchesRoomRequirement(room.getRoomId(), room.getRoomType(), req);
    }

    private boolean matchesRoomRequirement(Long roomId, RoomType roomType, ServiceSchedulingConfigVO.ResourceRequirementVO req) {
        if (req == null) {
            return false;
        }
        if (req.getRoomId() != null && !Objects.equals(roomId, req.getRoomId())) {
            return false;
        }
        if (req.getRoomType() != null && roomType != req.getRoomType()) {
            return false;
        }
        return true;
    }

    public boolean isChairOperational(ClinicResource chair) {
        return chair != null
                && chair.getParentResource() != null
                && chair.getParentResource().getRoomStatus() == RoomStatus.ACTIVE
                && chair.getChairStatus() == ChairStatus.AVAILABLE;
    }
}
