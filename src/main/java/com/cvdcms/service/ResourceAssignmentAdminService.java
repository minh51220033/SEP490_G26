package com.cvdcms.service;

import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.*;
import com.cvdcms.entity.vo.ServiceSchedulingConfigVO;
import com.cvdcms.entity.vo.StaffEmploymentProfileVO;
import com.cvdcms.repository.*;
import com.cvdcms.security.RbacCatalog;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
@RequiredArgsConstructor
public class ResourceAssignmentAdminService {

    public static final class DoctorRoomAssignmentView {
        private Long assignmentId;
        private StaffProfile staff;
        private Branch branch;
        private ClinicResource room;
        private Boolean isPrimary = false;
        private LocalDate effectiveFrom;
        private LocalDate effectiveTo;
        private DoctorAssignmentStatus status = DoctorAssignmentStatus.ACTIVE;
        private String note;

        public Long getAssignmentId() { return assignmentId; }
        public void setAssignmentId(Long assignmentId) { this.assignmentId = assignmentId; }
        public StaffProfile getStaff() { return staff; }
        public void setStaff(StaffProfile staff) { this.staff = staff; }
        public Branch getBranch() { return branch; }
        public void setBranch(Branch branch) { this.branch = branch; }
        public ClinicResource getRoom() { return room; }
        public void setRoom(ClinicResource room) { this.room = room; }
        public Boolean getIsPrimary() { return isPrimary; }
        public void setIsPrimary(Boolean isPrimary) { this.isPrimary = isPrimary; }
        public LocalDate getEffectiveFrom() { return effectiveFrom; }
        public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
        public LocalDate getEffectiveTo() { return effectiveTo; }
        public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
        public DoctorAssignmentStatus getStatus() { return status; }
        public void setStatus(DoctorAssignmentStatus status) { this.status = status; }
        public String getNote() { return note; }
        public void setNote(String note) { this.note = note; }
    }

    public static final class DoctorServicePermissionView {
        private Long permissionId;
        private StaffProfile staff;
        private com.cvdcms.entity.Service service;
        private Branch branch;
        private LocalDate effectiveFrom;
        private LocalDate effectiveTo;
        private DoctorServicePermissionStatus status = DoctorServicePermissionStatus.ACTIVE;
        private String note;

        public Long getPermissionId() { return permissionId; }
        public void setPermissionId(Long permissionId) { this.permissionId = permissionId; }
        public StaffProfile getStaff() { return staff; }
        public void setStaff(StaffProfile staff) { this.staff = staff; }
        public com.cvdcms.entity.Service getService() { return service; }
        public void setService(com.cvdcms.entity.Service service) { this.service = service; }
        public Branch getBranch() { return branch; }
        public void setBranch(Branch branch) { this.branch = branch; }
        public LocalDate getEffectiveFrom() { return effectiveFrom; }
        public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
        public LocalDate getEffectiveTo() { return effectiveTo; }
        public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
        public DoctorServicePermissionStatus getStatus() { return status; }
        public void setStatus(DoctorServicePermissionStatus status) { this.status = status; }
        public String getNote() { return note; }
        public void setNote(String note) { this.note = note; }
    }

    private final BranchRepository branchRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final ServiceRepository serviceRepository;
    private final ClinicResourceRepository clinicResourceRepository;
    private final StaffShiftRepository staffShiftRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private AppointmentRepository appointmentRepository;

    private final Map<Long, DoctorRoomAssignmentView> roomAssignmentStore = new ConcurrentHashMap<>();
    private final AtomicLong roomAssignmentIdSeq = new AtomicLong(1L);
    private final AtomicLong servicePermissionIdSeq = new AtomicLong(1000L);
    private final AtomicLong resourceReqIdSeq = new AtomicLong(1L);

    @Transactional(readOnly = true)
    public List<DoctorRoomAssignmentView> getActiveRoomAssignments(Long branchId, Long staffId) {
        List<StaffProfile> profiles = staffId != null
                ? staffProfileRepository.findById(staffId).map(List::of).orElse(List.of())
                : staffProfileRepository.findAll();
        List<DoctorRoomAssignmentView> result = new ArrayList<>();
        for (StaffProfile sp : profiles) {
            if (sp.getEmploymentProfile() == null || sp.getEmploymentProfile().getRoomAssignments() == null) continue;
            for (StaffEmploymentProfileVO.RoomAssignmentVO vo : sp.getEmploymentProfile().getRoomAssignments()) {
                if (vo == null || vo.getStatus() != DoctorAssignmentStatus.ACTIVE) continue;
                if (branchId != null && !Objects.equals(branchId, vo.getBranchId())) continue;
                DoctorRoomAssignmentView view = toRoomAssignmentView(sp, vo);
                if (view != null) {
                    result.add(view);
                }
            }
        }
        return result;
    }

    private DoctorRoomAssignmentView toRoomAssignmentView(StaffProfile staff, StaffEmploymentProfileVO.RoomAssignmentVO vo) {
        if (vo == null || vo.getRoomId() == null) return null;
        ClinicResource room = clinicResourceRepository.findByResourceIdAndResourceType(vo.getRoomId(), ClinicResourceType.ROOM)
                .orElse(null);
        if (room == null) return null;
        Branch branch = vo.getBranchId() != null
                ? branchRepository.findById(vo.getBranchId()).orElse(room.getBranch())
                : room.getBranch();
        DoctorRoomAssignmentView view = new DoctorRoomAssignmentView();
        view.setAssignmentId(vo.getAssignmentId());
        view.setBranch(branch);
        view.setStaff(staff);
        view.setRoom(toRoomView(room));
        view.setIsPrimary(vo.getIsPrimary());
        view.setEffectiveFrom(vo.getEffectiveFrom());
        view.setEffectiveTo(vo.getEffectiveTo());
        view.setStatus(vo.getStatus() != null ? vo.getStatus() : DoctorAssignmentStatus.ACTIVE);
        return view;
    }

    @Transactional(readOnly = true)
    public boolean isDoctorStaff(Long staffId) {
        if (staffId == null) return false;
        return staffProfileRepository.findById(staffId)
                .map(this::isDoctorStaff)
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean isDoctorStaff(StaffProfile staff) {
        if (staff == null) return false;
        if (RbacCatalog.hasRole(staff.getUser(), "DOCTOR", "BAC_SI")) {
            return true;
        }
        return staff.getBranchAssignmentsList().stream()
                .anyMatch(a -> a != null && (a.getStatus() == null || a.getStatus() == AssignmentStatus.ACTIVE)
                        && isDoctorRoleName(a.getRoleCode()));
    }

    private static boolean isDoctorRoleName(String roleName) {
        return "BAC_SI".equalsIgnoreCase(roleName) || "DOCTOR".equalsIgnoreCase(roleName);
    }

    private void requireDoctorStaff(StaffProfile staff) {
        if (!isDoctorStaff(staff)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Chức năng phân công phòng và dịch vụ chuyên môn chỉ áp dụng cho nhân sự có vai trò Bác sĩ.");
        }
    }

    @Transactional(readOnly = true)
    public List<DoctorRoomAssignmentView> getAllRoomAssignments(Long branchId, Long staffId) {
        StaffProfile staff = staffProfileRepository.findById(staffId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy nhân sự."));
        requireDoctorStaff(staff);
        if (staff.getEmploymentProfile() == null || staff.getEmploymentProfile().getRoomAssignments() == null) {
            return List.of();
        }
        List<DoctorRoomAssignmentView> result = new ArrayList<>();
        for (StaffEmploymentProfileVO.RoomAssignmentVO vo : staff.getEmploymentProfile().getRoomAssignments()) {
            if (vo == null) continue;
            if (branchId != null && !Objects.equals(branchId, vo.getBranchId())) continue;
            DoctorRoomAssignmentView view = toRoomAssignmentView(staff, vo);
            if (view != null) {
                result.add(view);
            }
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<DoctorServicePermissionView> getActiveServicePermissions(Long serviceId) {
        List<DoctorServicePermissionView> result = new ArrayList<>();
        com.cvdcms.entity.Service svc = serviceId != null ? serviceRepository.findById(serviceId).orElse(null) : null;
        for (StaffProfile sp : staffProfileRepository.findAll()) {
            for (StaffEmploymentProfileVO.ServicePermissionVO vo : sp.getActiveServicePermissions()) {
                if (Objects.equals(serviceId, vo.getServiceId())) {
                    result.add(toServicePermissionView(sp, vo, svc));
                }
            }
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<DoctorServicePermissionView> getAllServicePermissionsByStaff(Long staffId) {
        return getAllServicePermissionsByStaff(staffId, null);
    }

    @Transactional(readOnly = true)
    public List<DoctorServicePermissionView> getAllServicePermissionsByStaff(Long staffId, Long branchId) {
        StaffProfile staff = staffProfileRepository.findById(staffId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy nhân sự."));
        requireDoctorStaff(staff);
        List<StaffEmploymentProfileVO.ServicePermissionVO> raw = staff.getServicePermissionsList();
        boolean hasBranchSpecific = branchId != null && raw.stream()
                .anyMatch(vo -> vo != null && Objects.equals(branchId, vo.getBranchId()));
        List<DoctorServicePermissionView> result = new ArrayList<>();
        for (StaffEmploymentProfileVO.ServicePermissionVO vo : raw) {
            if (vo == null) continue;
            if (branchId != null) {
                if (hasBranchSpecific) {
                    if (!Objects.equals(branchId, vo.getBranchId())) continue;
                } else {
                    // Tương thích ngược dữ liệu cũ (branchId == null) trước lần lưu theo chi nhánh đầu tiên
                    if (vo.getBranchId() != null) continue;
                }
            }
            com.cvdcms.entity.Service svc = vo.getServiceId() != null
                    ? serviceRepository.findById(vo.getServiceId()).orElse(null)
                    : null;
            result.add(toServicePermissionView(staff, vo, svc));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public Long findRoomAssignmentBranchId(Long assignmentId) {
        if (assignmentId == null) return null;
        for (StaffProfile staff : staffProfileRepository.findAll()) {
            if (staff.getEmploymentProfile() == null || staff.getEmploymentProfile().getRoomAssignments() == null) continue;
            for (StaffEmploymentProfileVO.RoomAssignmentVO vo : staff.getEmploymentProfile().getRoomAssignments()) {
                if (vo != null && Objects.equals(assignmentId, vo.getAssignmentId())) {
                    return vo.getBranchId();
                }
            }
        }
        return null;
    }

    @Transactional(readOnly = true)
    public Long findServicePermissionBranchId(Long permissionId) {
        if (permissionId == null) return null;
        for (StaffProfile staff : staffProfileRepository.findAll()) {
            for (StaffEmploymentProfileVO.ServicePermissionVO vo : staff.getServicePermissionsList()) {
                if (vo != null && Objects.equals(permissionId, vo.getPermissionId())) {
                    return vo.getBranchId();
                }
            }
        }
        return null;
    }

    private static long nextServicePermissionId(List<StaffEmploymentProfileVO.ServicePermissionVO> perms) {
        return perms.stream()
                .filter(Objects::nonNull)
                .map(StaffEmploymentProfileVO.ServicePermissionVO::getPermissionId)
                .filter(Objects::nonNull)
                .mapToLong(Long::longValue)
                .max()
                .orElse(0L) + 1L;
    }

    @Transactional
    public DoctorRoomAssignmentView assignDoctorRoom(
            Long branchId,
            Long staffId,
            Long roomId,
            boolean isPrimary,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            DoctorAssignmentStatus status
    ) {
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh."));
        StaffProfile staff = staffProfileRepository.findById(staffId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy nhân sự."));
        requireDoctorStaff(staff);
        ClinicResource room = clinicResourceRepository.findByResourceIdAndResourceType(roomId, ClinicResourceType.ROOM)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phòng."));
        if (!Objects.equals(room.getBranch().getBranchId(), branchId)) {
            throw new IllegalArgumentException("Phòng không thuộc chi nhánh được phân công.");
        }
        if (room.getRoomStatus() != RoomStatus.ACTIVE) {
            throw new IllegalArgumentException("Phòng " + room.getRoomCode() + " hiện không ở trạng thái hoạt động (ACTIVE).");
        }
        Set<Long> activeBranches = staff.getActiveBranchIds();
        if (!activeBranches.isEmpty() && !activeBranches.contains(branchId)) {
            throw new IllegalArgumentException("Nhân sự không thuộc phạm vi phân công ACTIVE của chi nhánh này.");
        }
        boolean alreadyExists = getActiveRoomAssignments(branchId, staffId).stream()
                .anyMatch(a -> a.getRoom() != null && Objects.equals(roomId, a.getRoom().getRoomId()));
        if (alreadyExists) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Nhân sự đã được phân công phòng " + room.getRoomCode() + ".");
        }

        List<StaffEmploymentProfileVO.RoomAssignmentVO> list = staff.getOrCreateEmploymentProfile().getOrCreateRoomAssignments();
        long nextId = list.stream()
                .map(StaffEmploymentProfileVO.RoomAssignmentVO::getAssignmentId)
                .filter(Objects::nonNull)
                .mapToLong(Long::longValue)
                .max().orElse(0L) + 1L;
        StaffEmploymentProfileVO.RoomAssignmentVO vo = StaffEmploymentProfileVO.RoomAssignmentVO.builder()
                .assignmentId(nextId)
                .branchId(branchId)
                .roomId(roomId)
                .isPrimary(isPrimary)
                .effectiveFrom(effectiveFrom != null ? effectiveFrom : LocalDate.now())
                .effectiveTo(effectiveTo)
                .status(status != null ? status : DoctorAssignmentStatus.ACTIVE)
                .build();
        list.add(vo);
        staffProfileRepository.save(staff);
        return toRoomAssignmentView(staff, vo);
    }

    @Transactional
    public DoctorRoomAssignmentView revokeRoomAssignment(Long assignmentId) {
        for (StaffProfile staff : staffProfileRepository.findAll()) {
            if (staff.getEmploymentProfile() == null || staff.getEmploymentProfile().getRoomAssignments() == null) continue;
            for (StaffEmploymentProfileVO.RoomAssignmentVO vo : staff.getEmploymentProfile().getRoomAssignments()) {
                if (vo != null && Objects.equals(assignmentId, vo.getAssignmentId())) {
                    requireDoctorStaff(staff);
                    ClinicResource room = vo.getRoomId() != null
                            ? clinicResourceRepository.findByResourceIdAndResourceType(vo.getRoomId(), ClinicResourceType.ROOM).orElse(null)
                            : null;
                    assertNoUpcomingActiveShiftInRoom(
                            vo.getBranchId(),
                            staff.getStaffId(),
                            vo.getRoomId(),
                            room != null ? room.getRoomCode() : null);
                    vo.setStatus(DoctorAssignmentStatus.INACTIVE);
                    staffProfileRepository.save(staff);
                    return toRoomAssignmentView(staff, vo);
                }
            }
        }
        throw new IllegalArgumentException("Không tìm thấy phân công phòng.");
    }

    private void assertNoUpcomingActiveShiftInRoom(Long branchId, Long staffId, Long roomId, String roomCode) {
        if (staffShiftRepository == null || branchId == null || staffId == null || roomId == null) {
            return;
        }
        LocalDate today = LocalDate.now();
        long upcoming = staffShiftRepository
                .findByBranchAndDateRangeWithDetails(branchId, today, today.plusYears(2)).stream()
                .filter(s -> "ACTIVE".equalsIgnoreCase(s.getStatus()))
                .filter(s -> s.getStaff() != null && Objects.equals(staffId, s.getStaff().getStaffId()))
                .filter(s -> Objects.equals(roomId, s.getRoomResourceId()))
                .count();
        if (upcoming > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Không thể thu hồi quyền phòng " + roomCode + " vì bác sĩ đang có " + upcoming
                            + " ca trực sắp tới tại phòng này. Vui lòng gỡ hoặc chuyển phòng trên Bảng phân ca trước.");
        }
    }

    @Transactional
    public DoctorServicePermissionView grantDoctorServicePermission(
            Long staffId,
            Long serviceId,
            Long branchId,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            DoctorServicePermissionStatus status,
            String note
    ) {
        StaffProfile staff = staffProfileRepository.findById(staffId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy nhân sự."));
        requireDoctorStaff(staff);
        com.cvdcms.entity.Service service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy dịch vụ."));
        if (service.getStatus() != ServiceStatus.ACTIVE) {
            throw new IllegalArgumentException("Dịch vụ " + service.getServiceCode() + " đã ngừng hoạt động, không thể cấp quyền.");
        }
        List<StaffEmploymentProfileVO.ServicePermissionVO> perms = staff.getOrCreateEmploymentProfile().getOrCreateServicePermissions();
        boolean exists = perms.stream().anyMatch(p -> p != null
                && Objects.equals(serviceId, p.getServiceId())
                && Objects.equals(branchId, p.getBranchId())
                && (p.getStatus() == null || p.getStatus() == DoctorServicePermissionStatus.ACTIVE));
        if (exists) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Nhân sự đã có quyền thực hiện dịch vụ " + service.getServiceCode() + ".");
        }
        if (branchId != null) {
            branchRepository.findById(branchId)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh."));
        }

        StaffEmploymentProfileVO.ServicePermissionVO vo = StaffEmploymentProfileVO.ServicePermissionVO.builder()
                .permissionId(nextServicePermissionId(perms))
                .serviceId(service.getServiceId())
                .serviceCode(service.getServiceCode())
                .serviceName(service.getServiceName())
                .branchId(branchId)
                .effectiveFrom(effectiveFrom != null ? effectiveFrom : LocalDate.now())
                .effectiveTo(effectiveTo)
                .status(status != null ? status : DoctorServicePermissionStatus.ACTIVE)
                .note(note)
                .build();
        perms.add(vo);
        staffProfileRepository.save(staff);
        return toServicePermissionView(staff, vo, service);
    }

    @Transactional
    public DoctorServicePermissionView revokeServicePermission(Long permissionId) {
        for (StaffProfile staff : staffProfileRepository.findAll()) {
            List<StaffEmploymentProfileVO.ServicePermissionVO> perms = staff.getServicePermissionsList();
            for (StaffEmploymentProfileVO.ServicePermissionVO vo : perms) {
                if (vo != null && Objects.equals(permissionId, vo.getPermissionId())) {
                    requireDoctorStaff(staff);
                    assertNoUpcomingAppointmentsForService(
                            vo.getBranchId(),
                            staff.getStaffId(),
                            vo.getServiceId(),
                            vo.getServiceName() != null ? vo.getServiceName() : vo.getServiceCode());
                    vo.setStatus(DoctorServicePermissionStatus.INACTIVE);
                    staffProfileRepository.save(staff);
                    com.cvdcms.entity.Service svc = vo.getServiceId() != null
                            ? serviceRepository.findById(vo.getServiceId()).orElse(null)
                            : null;
                    return toServicePermissionView(staff, vo, svc);
                }
            }
        }
        throw new IllegalArgumentException("Không tìm thấy phân quyền dịch vụ.");
    }

    @Transactional
    public List<DoctorRoomAssignmentView> syncDoctorRooms(Long branchId, Long staffId, Collection<Long> roomIds) {
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh."));
        StaffProfile staff = staffProfileRepository.findById(staffId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy nhân sự."));
        requireDoctorStaff(staff);
        Set<Long> activeBranches = staff.getActiveBranchIds();
        if (!activeBranches.isEmpty() && !activeBranches.contains(branchId)) {
            throw new IllegalArgumentException("Nhân sự không thuộc phạm vi phân công ACTIVE của chi nhánh này.");
        }

        Set<Long> targetIds = new LinkedHashSet<>();
        if (roomIds != null) {
            for (Long id : roomIds) {
                if (id != null) targetIds.add(id);
            }
        }

        List<StaffEmploymentProfileVO.RoomAssignmentVO> allRooms = staff.getOrCreateEmploymentProfile().getOrCreateRoomAssignments();
        Map<Long, StaffEmploymentProfileVO.RoomAssignmentVO> activeByRoom = new HashMap<>();
        Map<Long, StaffEmploymentProfileVO.RoomAssignmentVO> inactiveByRoom = new HashMap<>();

        for (StaffEmploymentProfileVO.RoomAssignmentVO a : allRooms) {
            if (a == null || !Objects.equals(branchId, a.getBranchId()) || a.getRoomId() == null) continue;
            Long rId = a.getRoomId();
            if (a.getStatus() == DoctorAssignmentStatus.ACTIVE) {
                if (!targetIds.contains(rId)) {
                    ClinicResource rm = clinicResourceRepository.findByResourceIdAndResourceType(rId, ClinicResourceType.ROOM).orElse(null);
                    assertNoUpcomingActiveShiftInRoom(branchId, staffId, rId, rm != null ? rm.getRoomCode() : null);
                    a.setStatus(DoctorAssignmentStatus.INACTIVE);
                } else {
                    activeByRoom.putIfAbsent(rId, a);
                }
            } else {
                inactiveByRoom.putIfAbsent(rId, a);
            }
        }

        long nextId = allRooms.stream()
                .map(StaffEmploymentProfileVO.RoomAssignmentVO::getAssignmentId)
                .filter(Objects::nonNull)
                .mapToLong(Long::longValue)
                .max().orElse(0L) + 1L;
        LocalDate today = LocalDate.now();
        for (Long rId : targetIds) {
            if (activeByRoom.containsKey(rId)) {
                continue;
            }
            ClinicResource room = clinicResourceRepository.findByResourceIdAndResourceType(rId, ClinicResourceType.ROOM)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phòng khám #" + rId + "."));
            if (!Objects.equals(room.getBranch().getBranchId(), branchId)) {
                throw new IllegalArgumentException("Phòng " + room.getRoomCode() + " không thuộc chi nhánh được phân công.");
            }
            if (room.getRoomStatus() != RoomStatus.ACTIVE) {
                throw new IllegalArgumentException("Phòng " + room.getRoomCode() + " hiện không ở trạng thái hoạt động (ACTIVE).");
            }
            StaffEmploymentProfileVO.RoomAssignmentVO reusable = inactiveByRoom.get(rId);
            if (reusable != null) {
                reusable.setStatus(DoctorAssignmentStatus.ACTIVE);
                reusable.setEffectiveFrom(today);
                reusable.setEffectiveTo(null);
            } else {
                allRooms.add(StaffEmploymentProfileVO.RoomAssignmentVO.builder()
                        .assignmentId(nextId++)
                        .branchId(branchId)
                        .roomId(rId)
                        .isPrimary(false)
                        .effectiveFrom(today)
                        .status(DoctorAssignmentStatus.ACTIVE)
                        .build());
            }
        }

        staffProfileRepository.save(staff);
        return getActiveRoomAssignments(branchId, staffId);
    }

    @Transactional
    public List<DoctorServicePermissionView> syncDoctorServices(Long staffId, Long branchId, Collection<Long> serviceIds) {
        StaffProfile staff = staffProfileRepository.findById(staffId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy nhân sự."));
        requireDoctorStaff(staff);
        if (branchId != null) {
            branchRepository.findById(branchId)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy chi nhánh."));
            Set<Long> activeBranches = staff.getActiveBranchIds();
            if (!activeBranches.isEmpty() && !activeBranches.contains(branchId)) {
                throw new IllegalArgumentException("Nhân sự không thuộc phạm vi phân công ACTIVE của chi nhánh này.");
            }
        }

        Set<Long> targetIds = new LinkedHashSet<>();
        if (serviceIds != null) {
            for (Long id : serviceIds) {
                if (id != null) targetIds.add(id);
            }
        }

        List<StaffEmploymentProfileVO.ServicePermissionVO> perms = staff.getOrCreateEmploymentProfile().getOrCreateServicePermissions();
        long nextId = nextServicePermissionId(perms);

        // Chuyển đổi an toàn dữ liệu cũ (branchId == null) sang tách theo từng chi nhánh khi lưu theo chi nhánh:
        // Bảo toàn quyền cũ cho các chi nhánh khác của bác sĩ, đồng thời gỡ bản ghi chung (null) để không rò quyền sang chi nhánh đang tắt.
        if (branchId != null) {
            List<StaffEmploymentProfileVO.ServicePermissionVO> legacyGlobal = perms.stream()
                    .filter(p -> p != null && p.getBranchId() == null)
                    .toList();
            if (!legacyGlobal.isEmpty()) {
                for (StaffEmploymentProfileVO.ServicePermissionVO g : legacyGlobal) {
                    if (g.getServiceId() != null
                            && (g.getStatus() == null || g.getStatus() == DoctorServicePermissionStatus.ACTIVE)
                            && !targetIds.contains(g.getServiceId())) {
                        assertNoUpcomingAppointmentsForService(
                                branchId,
                                staffId,
                                g.getServiceId(),
                                g.getServiceName() != null ? g.getServiceName() : g.getServiceCode());
                    }
                }
                Set<Long> otherActiveBranches = new LinkedHashSet<>(staff.getActiveBranchIds());
                otherActiveBranches.remove(branchId);
                for (Long otherBranchId : otherActiveBranches) {
                    boolean otherHasSpecific = perms.stream()
                            .anyMatch(p -> p != null && Objects.equals(otherBranchId, p.getBranchId()));
                    if (otherHasSpecific) continue;
                    for (StaffEmploymentProfileVO.ServicePermissionVO g : legacyGlobal) {
                        if (g.getServiceId() == null) continue;
                        perms.add(StaffEmploymentProfileVO.ServicePermissionVO.builder()
                                .permissionId(nextId++)
                                .serviceId(g.getServiceId())
                                .serviceCode(g.getServiceCode())
                                .serviceName(g.getServiceName())
                                .branchId(otherBranchId)
                                .effectiveFrom(g.getEffectiveFrom() != null ? g.getEffectiveFrom() : LocalDate.now())
                                .effectiveTo(g.getEffectiveTo())
                                .status(g.getStatus() != null ? g.getStatus() : DoctorServicePermissionStatus.ACTIVE)
                                .note(g.getNote())
                                .build());
                    }
                }
                perms.removeIf(p -> p != null && p.getBranchId() == null);
            }
        }

        Map<Long, StaffEmploymentProfileVO.ServicePermissionVO> activeByService = new HashMap<>();
        Map<Long, StaffEmploymentProfileVO.ServicePermissionVO> inactiveByService = new HashMap<>();

        for (StaffEmploymentProfileVO.ServicePermissionVO p : perms) {
            if (p == null || p.getServiceId() == null) continue;
            if (branchId != null && !Objects.equals(branchId, p.getBranchId())) continue;
            if (branchId == null && p.getBranchId() != null) continue;
            Long sId = p.getServiceId();
            if (p.getStatus() == null || p.getStatus() == DoctorServicePermissionStatus.ACTIVE) {
                if (!targetIds.contains(sId)) {
                    assertNoUpcomingAppointmentsForService(
                            branchId,
                            staffId,
                            sId,
                            p.getServiceName() != null ? p.getServiceName() : p.getServiceCode());
                    p.setStatus(DoctorServicePermissionStatus.INACTIVE);
                } else {
                    activeByService.putIfAbsent(sId, p);
                }
            } else {
                inactiveByService.putIfAbsent(sId, p);
            }
        }

        LocalDate today = LocalDate.now();
        for (Long sId : targetIds) {
            StaffEmploymentProfileVO.ServicePermissionVO alreadyActive = activeByService.get(sId);
            if (alreadyActive != null) {
                continue;
            }
            com.cvdcms.entity.Service service = serviceRepository.findById(sId)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy dịch vụ #" + sId + "."));
            if (service.getStatus() != ServiceStatus.ACTIVE) {
                throw new IllegalArgumentException("Dịch vụ " + service.getServiceCode() + " đã ngừng hoạt động, không thể cấp quyền.");
            }
            StaffEmploymentProfileVO.ServicePermissionVO reusable = inactiveByService.get(sId);
            if (reusable != null) {
                reusable.setBranchId(branchId);
                reusable.setStatus(DoctorServicePermissionStatus.ACTIVE);
                reusable.setEffectiveFrom(today);
                reusable.setEffectiveTo(null);
            } else {
                perms.add(StaffEmploymentProfileVO.ServicePermissionVO.builder()
                        .permissionId(nextId++)
                        .serviceId(service.getServiceId())
                        .serviceCode(service.getServiceCode())
                        .serviceName(service.getServiceName())
                        .branchId(branchId)
                        .effectiveFrom(today)
                        .status(DoctorServicePermissionStatus.ACTIVE)
                        .build());
            }
        }

        staffProfileRepository.save(staff);
        return staff.getActiveServicePermissions().stream()
                .filter(vo -> branchId == null ? vo.getBranchId() == null : Objects.equals(branchId, vo.getBranchId()))
                .map(vo -> toServicePermissionView(staff, vo,
                        vo.getServiceId() != null ? serviceRepository.findById(vo.getServiceId()).orElse(null) : null))
                .toList();
    }

    private void assertNoUpcomingAppointmentsForService(Long branchId, Long staffId, Long serviceId, String serviceLabel) {
        if (appointmentRepository == null || staffId == null || serviceId == null) {
            return;
        }
        LocalDate today = LocalDate.now();
        long count = appointmentRepository.findAffectedAppointments(
                        staffId,
                        today,
                        today.plusYears(2),
                        List.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED, AppointmentStatus.CHECKED_IN))
                .stream()
                .filter(a -> a.getService() != null && Objects.equals(serviceId, a.getService().getServiceId()))
                .filter(a -> branchId == null || (a.getBranch() != null && Objects.equals(branchId, a.getBranch().getBranchId())))
                .count();
        if (count > 0) {
            String label = (serviceLabel != null && !serviceLabel.isBlank()) ? serviceLabel : ("dịch vụ #" + serviceId);
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Không thể thu hồi quyền dịch vụ \"" + label + "\" vì bác sĩ đang có " + count
                            + " lịch hẹn sắp tới sử dụng dịch vụ này. Vui lòng chuyển bác sĩ cho các lịch hẹn trước.");
        }
    }

    private DoctorServicePermissionView toServicePermissionView(
            StaffProfile staff, StaffEmploymentProfileVO.ServicePermissionVO vo, com.cvdcms.entity.Service svc) {
        DoctorServicePermissionView view = new DoctorServicePermissionView();
        view.setPermissionId(vo.getPermissionId());
        view.setStaff(staff);
        view.setService(svc);
        if (vo.getBranchId() != null) {
            view.setBranch(branchRepository.findById(vo.getBranchId()).orElse(null));
        }
        view.setEffectiveFrom(vo.getEffectiveFrom());
        view.setEffectiveTo(vo.getEffectiveTo());
        view.setStatus(vo.getStatus() != null ? vo.getStatus() : DoctorServicePermissionStatus.ACTIVE);
        view.setNote(vo.getNote());
        return view;
    }

    private static ClinicResource toRoomView(ClinicResource res) {
        return res;
    }

    @Transactional
    public com.cvdcms.DTO.ServiceResourceRequirementView addServiceRequirement(
            Long serviceId,
            ResourceRequirementKind kind,
            RoomType roomType,
            Long roomId,
            EquipmentType equipmentType,
            Long equipmentId,
            ResourceUsagePhase usagePhase,
            boolean isRequired
    ) {
        com.cvdcms.entity.Service service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy dịch vụ."));
        if (kind == null) {
            throw new IllegalArgumentException("Vui lòng chọn loại yêu cầu tài nguyên.");
        }

        ClinicResource room = null;
        if (roomId != null) {
            room = clinicResourceRepository
                    .findByResourceIdAndResourceType(roomId, ClinicResourceType.ROOM)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phòng yêu cầu."));
        }
        ClinicResource equipment = null;
        if (equipmentId != null) {
            equipment = clinicResourceRepository
                    .findByResourceIdAndResourceType(equipmentId, ClinicResourceType.EQUIPMENT)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy thiết bị yêu cầu."));
        }

        List<ServiceSchedulingConfigVO.ResourceRequirementVO> reqs =
                service.getOrCreateSchedulingConfig().getOrCreateResourceRequirements();
        long nextId = reqs.stream()
                .map(ServiceSchedulingConfigVO.ResourceRequirementVO::getRequirementId)
                .filter(Objects::nonNull)
                .max(Long::compareTo)
                .map(id -> Math.max(id + 1, resourceReqIdSeq.getAndIncrement()))
                .orElseGet(resourceReqIdSeq::getAndIncrement);

        ServiceSchedulingConfigVO.ResourceRequirementVO vo = ServiceSchedulingConfigVO.ResourceRequirementVO.builder()
                .requirementId(nextId)
                .resourceKind(kind)
                .roomType(roomType)
                .roomId(room != null ? room.getResourceId() : null)
                .equipmentType(equipmentType)
                .equipmentId(equipment != null ? equipment.getResourceId() : null)
                .usagePhase(usagePhase != null ? usagePhase : ResourceUsagePhase.PROCEDURE)
                .isRequired(isRequired)
                .build();
        reqs.add(vo);
        serviceRepository.save(service);

        return toRequirementView(service, vo, room, equipment);
    }

    @Transactional(readOnly = true)
    public List<com.cvdcms.DTO.ServiceResourceRequirementView> getServiceRequirements(Long serviceId) {
        if (serviceId == null) {
            return List.of();
        }
        com.cvdcms.entity.Service service = serviceRepository.findById(serviceId).orElse(null);
        if (service == null) {
            return List.of();
        }
        return service.getResourceRequirements().stream()
                .filter(Objects::nonNull)
                .map(vo -> {
                    ClinicResource room = vo.getRoomId() != null
                            ? clinicResourceRepository.findById(vo.getRoomId()).orElse(null)
                            : null;
                    ClinicResource equipment = vo.getEquipmentId() != null
                            ? clinicResourceRepository.findById(vo.getEquipmentId()).orElse(null)
                            : null;
                    return toRequirementView(service, vo, room, equipment);
                })
                .toList();
    }

    private com.cvdcms.DTO.ServiceResourceRequirementView toRequirementView(
            com.cvdcms.entity.Service service,
            ServiceSchedulingConfigVO.ResourceRequirementVO vo,
            ClinicResource room,
            ClinicResource equipment
    ) {
        com.cvdcms.DTO.ServiceResourceRequirementView req = new com.cvdcms.DTO.ServiceResourceRequirementView();
        req.setRequirementId(vo.getRequirementId());
        req.setService(service);
        req.setResourceKind(vo.getResourceKind());
        req.setRoomType(vo.getRoomType());
        req.setRoom(room);
        req.setEquipmentType(vo.getEquipmentType());
        req.setEquipment(equipment);
        req.setUsagePhase(vo.getUsagePhase() != null ? vo.getUsagePhase() : ResourceUsagePhase.PROCEDURE);
        req.setIsRequired(vo.getIsRequired() != null ? vo.getIsRequired() : Boolean.TRUE);
        return req;
    }
}
