package com.cvdcms.service.impl;

import com.cvdcms.DTO.MembershipTierDTO;
import com.cvdcms.entity.PatientProfile;
import com.cvdcms.entity.Promotion;
import com.cvdcms.entity.enums.PromotionRecordKind;
import com.cvdcms.repository.PatientProfileRepository;
import com.cvdcms.repository.PromotionRepository;
import com.cvdcms.service.MembershipTierService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

/**
 * [Phân hệ]: Hạng thành viên & Quy tắc tích điểm
 * [Vai trò]: Service triển khai nghiệp vụ quản lý danh mục hạng thẻ thành viên (lưu trên bảng promotions với record_kind = MEMBERSHIP_TIER), xác định hạng đủ điều kiện theo chi tiêu và tính lại hạng tự động cho bệnh nhân.
 */
@Service
@Transactional
public class MembershipTierServiceImpl implements MembershipTierService {

    private final PromotionRepository promotionRepository;
    private final PatientProfileRepository patientProfileRepository;

    public MembershipTierServiceImpl(
            PromotionRepository promotionRepository,
            PatientProfileRepository patientProfileRepository
    ) {
        this.promotionRepository = promotionRepository;
        this.patientProfileRepository = patientProfileRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Promotion> getAllTiers() {
        return promotionRepository.findByRecordKindOrderByMinAccumulatedSpendAsc(PromotionRecordKind.MEMBERSHIP_TIER)
                .stream()
                .sorted(Comparator.comparing(Promotion::getDisplayOrder).thenComparing(Promotion::getMinTotalSpent))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Promotion> getActiveTiers() {
        return promotionRepository.findByRecordKindAndIsActiveTrueOrderByMinAccumulatedSpendAsc(PromotionRecordKind.MEMBERSHIP_TIER)
                .stream()
                .sorted(Comparator.comparing(Promotion::getDisplayOrder).thenComparing(Promotion::getMinTotalSpent))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Promotion getTierById(Long tierId) {
        return promotionRepository.findById(tierId)
                .filter(p -> p.getRecordKind() == PromotionRecordKind.MEMBERSHIP_TIER)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hạng thành viên với ID: " + tierId));
    }

    @Override
    @Transactional(readOnly = true)
    public Promotion getTierByCode(String tierCode) {
        return promotionRepository.findByPromoCodeAndRecordKind(tierCode, PromotionRecordKind.MEMBERSHIP_TIER)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hạng thành viên với mã: " + tierCode));
    }

    @Override
    public Promotion createTier(MembershipTierDTO dto) {
        if (dto == null) {
            throw new IllegalArgumentException("Dữ liệu hạng thành viên không được rỗng.");
        }
        String cleanCode = dto.getTierCode().trim().toUpperCase();
        if (promotionRepository.existsByPromoCode(cleanCode)) {
            throw new IllegalArgumentException("Mã hạng thành viên '" + cleanCode + "' đã tồn tại trong hệ thống.");
        }

        validateTierDto(dto);

        Promotion tier = new Promotion();
        tier.setRecordKind(PromotionRecordKind.MEMBERSHIP_TIER);
        tier.setPromoCode(cleanCode);
        tier.setPromoName(dto.getTierName().trim());
        tier.setDiscountType("PERCENT");
        tier.setDiscountValue(dto.getDiscountPercent());
        tier.setMinAccumulatedSpend(dto.getMinTotalSpent());
        tier.setPointEarnMultiplier(BigDecimal.ONE);
        tier.setUsedCount(0);
        tier.setSpendPerPoint(dto.getSpendPerPoint());
        tier.setPointValue(dto.getPointValue());
        tier.setDisplayOrder(dto.getDisplayOrder());
        tier.setIsActive(dto.getIsActive() != null ? dto.getIsActive() : true);

        return promotionRepository.save(tier);
    }

    @Override
    public Promotion updateTier(Long tierId, MembershipTierDTO dto) {
        if (dto == null) {
            throw new IllegalArgumentException("Dữ liệu cập nhật không được rỗng.");
        }
        Promotion existing = getTierById(tierId);
        String cleanCode = dto.getTierCode().trim().toUpperCase();

        if (promotionRepository.existsByPromoCodeAndPromotionIdNot(cleanCode, tierId)) {
            throw new IllegalArgumentException("Mã hạng thành viên '" + cleanCode + "' đã được sử dụng bởi hạng khác.");
        }

        validateTierDto(dto);

        boolean isCurrentBaseTier = existing.getMinAccumulatedSpend() != null
                && BigDecimal.ZERO.compareTo(existing.getMinAccumulatedSpend()) == 0;
        boolean willDeactivate = dto.getIsActive() != null && !dto.getIsActive();
        boolean willChangeSpentFromZero = dto.getMinTotalSpent() != null && dto.getMinTotalSpent().compareTo(BigDecimal.ZERO) > 0;

        if (isCurrentBaseTier && (willDeactivate || willChangeSpentFromZero)) {
            long otherZeroSpentActiveCount = promotionRepository
                    .findByRecordKindAndIsActiveTrueOrderByMinAccumulatedSpendAsc(PromotionRecordKind.MEMBERSHIP_TIER)
                    .stream()
                    .filter(t -> t.getMinAccumulatedSpend() != null
                            && t.getMinAccumulatedSpend().compareTo(BigDecimal.ZERO) == 0
                            && !t.getPromotionId().equals(tierId))
                    .count();
            if (otherZeroSpentActiveCount == 0) {
                throw new IllegalStateException("Không thể sửa hoặc vô hiệu hóa hạng thành viên cơ sở (mức chi tiêu 0 đ) làm mất hạng có ngưỡng chi tiêu 0 đ.");
            }
        }

        existing.setPromoCode(cleanCode);
        existing.setPromoName(dto.getTierName().trim());
        existing.setMinAccumulatedSpend(dto.getMinTotalSpent());
        existing.setDiscountValue(dto.getDiscountPercent());
        existing.setSpendPerPoint(dto.getSpendPerPoint());
        existing.setPointValue(dto.getPointValue());
        existing.setDisplayOrder(dto.getDisplayOrder());
        if (dto.getIsActive() != null) {
            existing.setIsActive(dto.getIsActive());
        }

        return promotionRepository.save(existing);
    }

    @Override
    public Promotion toggleTierStatus(Long tierId) {
        Promotion tier = getTierById(tierId);
        boolean newStatus = !Boolean.TRUE.equals(tier.getIsActive());
        if (!newStatus && BigDecimal.ZERO.compareTo(tier.getMinTotalSpent()) == 0) {
            long zeroSpentActiveCount = promotionRepository
                    .findByRecordKindAndIsActiveTrueOrderByMinAccumulatedSpendAsc(PromotionRecordKind.MEMBERSHIP_TIER)
                    .stream()
                    .filter(t -> t.getMinTotalSpent().compareTo(BigDecimal.ZERO) == 0 && !t.getPromotionId().equals(tierId))
                    .count();
            if (zeroSpentActiveCount == 0) {
                throw new IllegalStateException("Không thể vô hiệu hóa hạng thành viên cơ sở duy nhất.");
            }
        }
        tier.setIsActive(newStatus);
        return promotionRepository.save(tier);
    }

    @Override
    @Transactional(readOnly = true)
    public Promotion findHighestQualifyingTier(BigDecimal totalSpent) {
        if (totalSpent == null || totalSpent.compareTo(BigDecimal.ZERO) < 0) {
            totalSpent = BigDecimal.ZERO;
        }
        List<Promotion> activeTiers = promotionRepository
                .findByRecordKindAndIsActiveTrueOrderByMinAccumulatedSpendAsc(PromotionRecordKind.MEMBERSHIP_TIER);
        Promotion qualifying = null;
        for (Promotion tier : activeTiers) {
            if (totalSpent.compareTo(tier.getMinTotalSpent()) >= 0) {
                qualifying = tier;
            }
        }
        if (qualifying == null && !activeTiers.isEmpty()) {
            qualifying = activeTiers.get(0);
        }
        return qualifying;
    }

    @Override
    public void recalculatePatientTier(Long profileId) {
        PatientProfile patient = patientProfileRepository.findById(profileId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hồ sơ bệnh nhân ID: " + profileId));
        BigDecimal totalSpent = patient.getTotalAccumulatedSpend() != null
                ? patient.getTotalAccumulatedSpend()
                : BigDecimal.ZERO;

        Promotion qualifyingTier = findHighestQualifyingTier(totalSpent);
        if (qualifyingTier != null && (patient.getMembershipTier() == null
                || !qualifyingTier.getPromotionId().equals(patient.getMembershipTier().getPromotionId()))) {
            patient.setMembershipTier(qualifyingTier);
            patientProfileRepository.save(patient);
        }
    }

    private void validateTierDto(MembershipTierDTO dto) {
        if (dto.getMinTotalSpent() == null || dto.getMinTotalSpent().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Ngưỡng chi tiêu tối thiểu phải >= 0 đ.");
        }
        if (dto.getDiscountPercent() == null || dto.getDiscountPercent().compareTo(BigDecimal.ZERO) < 0 || dto.getDiscountPercent().compareTo(new BigDecimal("100.00")) > 0) {
            throw new IllegalArgumentException("Tỷ lệ chiết khấu phải từ 0% đến 100%.");
        }
        if (dto.getSpendPerPoint() == null || dto.getSpendPerPoint().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Mức chi tiêu đổi 1 điểm phải lớn hơn 0 đ.");
        }
        if (dto.getPointValue() == null || dto.getPointValue().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Giá trị quy đổi 1 điểm phải >= 0 đ.");
        }
    }
}
