package com.cvdcms.service.impl;

import com.cvdcms.DTO.CommissionPolicyDTO;
import com.cvdcms.DTO.CommissionPolicyView;
import com.cvdcms.entity.StaffProfile;
import com.cvdcms.entity.enums.CommissionType;
import com.cvdcms.entity.vo.ServiceCommercialPolicyVO;
import com.cvdcms.repository.ServiceRepository;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.security.RbacCatalog;
import com.cvdcms.service.CommissionPolicyService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * [Phân hệ]: Tài chính - Cấu hình chính sách hoa hồng
 * [Vai trò]: Triển khai nghiệp vụ quản lý chính sách tính hoa hồng theo dịch vụ, vai trò và nhân sự.
 */
@Service
@Transactional
public class CommissionPolicyServiceImpl implements CommissionPolicyService {

    private final ServiceRepository serviceRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final UserRepository userRepository;

    private final Map<Long, ServiceCommercialPolicyVO.CommissionPolicyVO> globalPolicyStore = new ConcurrentHashMap<>();
    private final AtomicLong policyIdSeq = new AtomicLong(1L);

    public CommissionPolicyServiceImpl(
            ServiceRepository serviceRepository,
            StaffProfileRepository staffProfileRepository,
            UserRepository userRepository
    ) {
        this.serviceRepository = serviceRepository;
        this.staffProfileRepository = staffProfileRepository;
        this.userRepository = userRepository;
    }

    /**
     * [Chức năng]: Lấy toàn bộ danh sách chính sách hoa hồng kèm chi tiết dịch vụ, vai trò và nhân sự.
     * [Mục đích]: Cung cấp dữ liệu hiển thị tại màn hình cấu hình hoa hồng (/payroll/commission-config).
     */
    @Override
    @Transactional(readOnly = true)
    public List<CommissionPolicyView> getAllPolicies() {
        List<CommissionPolicyView> result = new ArrayList<>();
        for (com.cvdcms.entity.Service svc : serviceRepository.findAll()) {
            for (ServiceCommercialPolicyVO.CommissionPolicyVO vo : svc.getCommissionPolicies()) {
                if (vo != null) {
                    result.add(toEntityView(vo, svc));
                }
            }
        }
        for (ServiceCommercialPolicyVO.CommissionPolicyVO vo : globalPolicyStore.values()) {
            if (vo != null) {
                result.add(toEntityView(vo, null));
            }
        }
        result.sort(Comparator.comparing(
                cp -> cp.getPolicyId() != null ? cp.getPolicyId() : 0L,
                Comparator.reverseOrder()
        ));
        return result;
    }

    /**
     * [Chức năng]: Lấy chi tiết một chính sách hoa hồng theo ID.
     */
    @Override
    @Transactional(readOnly = true)
    public CommissionPolicyView getPolicyById(Long policyId) {
        if (policyId == null) {
            throw new IllegalArgumentException("Không tìm thấy chính sách hoa hồng: null");
        }
        ServiceCommercialPolicyVO.CommissionPolicyVO globalVo = globalPolicyStore.get(policyId);
        if (globalVo != null) {
            return toEntityView(globalVo, null);
        }
        for (com.cvdcms.entity.Service svc : serviceRepository.findAll()) {
            for (ServiceCommercialPolicyVO.CommissionPolicyVO vo : svc.getCommissionPolicies()) {
                if (vo != null && Objects.equals(policyId, vo.getPolicyId())) {
                    return toEntityView(vo, svc);
                }
            }
        }
        throw new IllegalArgumentException("Không tìm thấy chính sách hoa hồng: " + policyId);
    }

    @Override
    public CommissionPolicyView savePolicy(CommissionPolicyDTO dto) {
        return savePolicy(dto, null);
    }

    private void requireCommissionPermission(Long currentUserId, String actionMessage) {
        if (currentUserId == null || (!userRepository.hasActiveAdminRole(currentUserId)
                && !userRepository.hasActivePermission(currentUserId, "FINANCE_COMMISSION_CONFIG"))) {
            throw new org.springframework.security.access.AccessDeniedException(actionMessage);
        }
    }

    /**
     * [Chức năng]: Tạo mới hoặc cập nhật một chính sách hoa hồng kèm kiểm tra phân quyền và ràng buộc giá trị.
     */
    @Override
    public CommissionPolicyView savePolicy(CommissionPolicyDTO dto, Long currentUserId) {
        requireCommissionPermission(currentUserId, "Bạn không có quyền tạo hoặc chỉnh sửa chính sách hoa hồng");

        if (dto == null) {
            throw new IllegalArgumentException("Dữ liệu chính sách hoa hồng không được để trống.");
        }
        if (dto.getPolicyName() == null || dto.getPolicyName().trim().isEmpty()) {
            throw new IllegalArgumentException("Tên chính sách hoa hồng không được để trống.");
        }
        if (dto.getCommissionType() == null) {
            throw new IllegalArgumentException("Loại hoa hồng không được để trống.");
        }
        if (dto.getCommissionValue() == null) {
            throw new IllegalArgumentException("Giá trị hoa hồng không được để trống.");
        }
        if (dto.getCommissionValue().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Giá trị hoa hồng không được âm.");
        }
        if (dto.getCommissionType() == CommissionType.PERCENTAGE
                && dto.getCommissionValue().compareTo(new BigDecimal("100.00")) > 0) {
            throw new IllegalArgumentException("Tỷ lệ hoa hồng phần trăm không được vượt quá 100%.");
        }

        com.cvdcms.entity.Service targetService = null;
        if (dto.getServiceId() != null) {
            targetService = serviceRepository.findById(dto.getServiceId())
                    .orElseThrow(() -> new IllegalArgumentException("Dịch vụ với ID " + dto.getServiceId() + " không tồn tại."));
        }

        if (dto.getRoleId() != null && RbacCatalog.findRoleById(dto.getRoleId()) == null) {
            throw new IllegalArgumentException("Vai trò với ID " + dto.getRoleId() + " không tồn tại.");
        }

        if (dto.getStaffId() != null && !staffProfileRepository.existsById(dto.getStaffId())) {
            throw new IllegalArgumentException("Nhân viên với ID " + dto.getStaffId() + " không tồn tại.");
        }

        Long policyId = dto.getPolicyId();
        if (policyId != null) {
            removePolicyFromStores(policyId);
        } else {
            policyId = nextPolicyId();
        }

        ServiceCommercialPolicyVO.CommissionPolicyVO vo = ServiceCommercialPolicyVO.CommissionPolicyVO.builder()
                .policyId(policyId)
                .policyName(dto.getPolicyName().trim())
                .roleId(dto.getRoleId())
                .staffId(dto.getStaffId())
                .commissionType(dto.getCommissionType())
                .commissionValue(dto.getCommissionValue())
                .isActive(dto.getIsActive() != null ? dto.getIsActive() : false)
                .build();

        if (targetService != null) {
            targetService.getOrCreateCommercialPolicy().getOrCreateCommissionPolicies().add(vo);
            serviceRepository.save(targetService);
        } else {
            globalPolicyStore.put(policyId, vo);
        }

        return toEntityView(vo, targetService);
    }

    @Override
    public void togglePolicyStatus(Long policyId, boolean isActive) {
        togglePolicyStatus(policyId, isActive, null);
    }

    @Override
    public void togglePolicyStatus(Long policyId, boolean isActive, Long currentUserId) {
        requireCommissionPermission(currentUserId, "Bạn không có quyền thay đổi trạng thái chính sách hoa hồng");
        if (policyId == null) {
            throw new IllegalArgumentException("Không tìm thấy chính sách hoa hồng: null");
        }
        ServiceCommercialPolicyVO.CommissionPolicyVO globalVo = globalPolicyStore.get(policyId);
        if (globalVo != null) {
            globalVo.setIsActive(isActive);
            return;
        }
        for (com.cvdcms.entity.Service svc : serviceRepository.findAll()) {
            for (ServiceCommercialPolicyVO.CommissionPolicyVO vo : svc.getCommissionPolicies()) {
                if (vo != null && Objects.equals(policyId, vo.getPolicyId())) {
                    vo.setIsActive(isActive);
                    serviceRepository.save(svc);
                    return;
                }
            }
        }
        throw new IllegalArgumentException("Không tìm thấy chính sách hoa hồng: " + policyId);
    }

    @Override
    public void deletePolicy(Long policyId) {
        deletePolicy(policyId, null);
    }

    @Override
    public void deletePolicy(Long policyId, Long currentUserId) {
        requireCommissionPermission(currentUserId, "Bạn không có quyền xóa chính sách hoa hồng");
        if (policyId != null) {
            removePolicyFromStores(policyId);
        }
    }

    private void removePolicyFromStores(Long policyId) {
        globalPolicyStore.remove(policyId);
        for (com.cvdcms.entity.Service svc : serviceRepository.findAll()) {
            if (svc.getCommercialPolicy() != null && svc.getCommercialPolicy().getCommissionPolicies() != null) {
                boolean removed = svc.getCommercialPolicy().getCommissionPolicies()
                        .removeIf(vo -> vo != null && Objects.equals(policyId, vo.getPolicyId()));
                if (removed) {
                    serviceRepository.save(svc);
                }
            }
        }
    }

    private long nextPolicyId() {
        long maxExisting = globalPolicyStore.keySet().stream().max(Long::compareTo).orElse(0L);
        for (com.cvdcms.entity.Service svc : serviceRepository.findAll()) {
            for (ServiceCommercialPolicyVO.CommissionPolicyVO vo : svc.getCommissionPolicies()) {
                if (vo != null && vo.getPolicyId() != null && vo.getPolicyId() > maxExisting) {
                    maxExisting = vo.getPolicyId();
                }
            }
        }
        long candidate = policyIdSeq.getAndIncrement();
        while (candidate <= maxExisting) {
            candidate = policyIdSeq.getAndIncrement();
        }
        return candidate;
    }

    private CommissionPolicyView toEntityView(ServiceCommercialPolicyVO.CommissionPolicyVO vo, com.cvdcms.entity.Service service) {
        CommissionPolicyView policy = new CommissionPolicyView();
        policy.setPolicyId(vo.getPolicyId());
        policy.setPolicyName(vo.getPolicyName());
        policy.setService(service);
        policy.setRoleId(vo.getRoleId());
        if (vo.getStaffId() != null) {
            StaffProfile staff = staffProfileRepository.findById(vo.getStaffId()).orElse(null);
            policy.setStaff(staff);
        }
        policy.setCommissionType(vo.getCommissionType() != null ? vo.getCommissionType() : CommissionType.PERCENTAGE);
        policy.setCommissionValue(vo.getCommissionValue());
        policy.setIsActive(Boolean.TRUE.equals(vo.getIsActive()));
        return policy;
    }
}
