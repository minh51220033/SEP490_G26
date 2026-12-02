package com.cvdcms.service.impl;

import com.cvdcms.DTO.MemberCardDTO;
import com.cvdcms.DTO.PointAdjustmentDTO;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.LoyaltyLedgerEntryType;
import com.cvdcms.entity.enums.PromotionRecordKind;
import com.cvdcms.repository.PatientLoyaltyLedgerRepository;
import com.cvdcms.repository.PatientProfileRepository;
import com.cvdcms.repository.PromotionRepository;
import com.cvdcms.service.LoyaltyService;
import com.cvdcms.service.MembershipTierService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * [Phân hệ]: Thẻ thành viên & Ví điểm tích lũy
 * [Vai trò]: Service triển khai nghiệp vụ quản lý ví điểm tích lũy của bệnh nhân, cộng điểm khi thanh toán, trừ điểm khi hoàn tiền, điều chỉnh điểm thủ công và tra cứu thẻ thành viên (lưu sổ cái trên patient_loyalty_ledger).
 */
@Service
@Transactional
public class LoyaltyServiceImpl implements LoyaltyService {

    private static final List<LoyaltyLedgerEntryType> POINT_ENTRY_TYPES = List.of(
            LoyaltyLedgerEntryType.POINT_EARN,
            LoyaltyLedgerEntryType.POINT_REDEEM,
            LoyaltyLedgerEntryType.POINT_ADJUST
    );

    private final PatientLoyaltyLedgerRepository patientLoyaltyLedgerRepository;
    private final PatientProfileRepository patientProfileRepository;
    private final PromotionRepository promotionRepository;
    private final MembershipTierService membershipTierService;

    public LoyaltyServiceImpl(
            PatientLoyaltyLedgerRepository patientLoyaltyLedgerRepository,
            PatientProfileRepository patientProfileRepository,
            PromotionRepository promotionRepository,
            MembershipTierService membershipTierService
    ) {
        this.patientLoyaltyLedgerRepository = patientLoyaltyLedgerRepository;
        this.patientProfileRepository = patientProfileRepository;
        this.promotionRepository = promotionRepository;
        this.membershipTierService = membershipTierService;
    }

    @Override
    @Transactional(readOnly = true)
    public MemberCardDTO getMemberCard(Long profileId) {
        PatientProfile patient = patientProfileRepository.findById(profileId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy bệnh nhân ID: " + profileId));

        BigDecimal totalSpent = patient.getTotalAccumulatedSpend() != null ? patient.getTotalAccumulatedSpend() : BigDecimal.ZERO;
        Integer currentPoints = patient.getLoyaltyPointsBalance() != null ? patient.getLoyaltyPointsBalance() : 0;

        Promotion tier = resolvePatientTier(patient, totalSpent);

        MemberCardDTO card = new MemberCardDTO();
        card.setProfileId(patient.getProfileId());
        card.setPatientCode(patient.getPatientCode());
        card.setFullName(patient.getFullName());
        card.setPhoneNumber(patient.getPhoneNumber());
        card.setGender(patient.getGender());
        card.setDob(patient.getDob());
        card.setAddress(patient.getAddress());
        card.setAvatarUrl(patient.getAvatarUrl());
        if (patient.getPreferredBranch() != null) {
            card.setPreferredBranchId(patient.getPreferredBranch().getBranchId());
            card.setPreferredBranchName(patient.getPreferredBranch().getBranchName());
        }

        if (tier != null) {
            card.setTierId(tier.getTierId());
            card.setTierCode(tier.getTierCode());
            card.setTierName(tier.getTierName());
            card.setDiscountPercent(tier.getDiscountPercent());
            card.setSpendPerPoint(tier.getSpendPerPoint());
            card.setPointValue(tier.getPointValue());
        }

        card.setCurrentPoints(currentPoints);
        card.setTotalSpentAmount(totalSpent);
        card.setLastUpdated(patient.getUpdatedAt());

        calculateProgression(card, totalSpent, tier);
        buildBenefitsList(card, tier);

        return card;
    }

    private Promotion resolvePatientTier(PatientProfile patient, BigDecimal totalSpent) {
        if (patient.getMembershipTier() != null && patient.getMembershipTier().getTierCode() != null) {
            Promotion byCode = promotionRepository
                    .findByPromoCodeAndRecordKind(patient.getMembershipTier().getTierCode(), PromotionRecordKind.MEMBERSHIP_TIER)
                    .orElse(null);
            if (byCode != null) {
                return byCode;
            }
        }
        return membershipTierService.findHighestQualifyingTier(totalSpent);
    }

    private void calculateProgression(MemberCardDTO card, BigDecimal totalSpent, Promotion currentTier) {
        List<Promotion> activeTiers = promotionRepository
                .findByRecordKindAndIsActiveTrueOrderByMinAccumulatedSpendAsc(PromotionRecordKind.MEMBERSHIP_TIER);
        calculateProgression(card, totalSpent, currentTier, activeTiers);
    }

    private void calculateProgression(MemberCardDTO card, BigDecimal totalSpent, Promotion currentTier, List<Promotion> activeTiers) {
        Promotion nextTier = null;
        if (activeTiers != null) {
            for (Promotion t : activeTiers) {
                if (t.getMinTotalSpent().compareTo(totalSpent) > 0) {
                    nextTier = t;
                    break;
                }
            }
        }

        if (nextTier != null) {
            card.setNextTierName(nextTier.getTierName());
            card.setNextTierMinSpent(nextTier.getMinTotalSpent());
            BigDecimal needed = nextTier.getMinTotalSpent().subtract(totalSpent);
            card.setAmountNeededForNextTier(needed.compareTo(BigDecimal.ZERO) > 0 ? needed : BigDecimal.ZERO);

            BigDecimal prevMin = (currentTier != null && currentTier.getMinTotalSpent() != null) ? currentTier.getMinTotalSpent() : BigDecimal.ZERO;
            BigDecimal range = nextTier.getMinTotalSpent().subtract(prevMin);
            if (range.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal currentInRange = totalSpent.subtract(prevMin);
                if (currentInRange.compareTo(BigDecimal.ZERO) < 0) currentInRange = BigDecimal.ZERO;
                int percent = currentInRange.multiply(new BigDecimal(100)).divide(range, 0, RoundingMode.HALF_UP).intValue();
                card.setProgressPercent(Math.min(percent, 99));
            } else {
                card.setProgressPercent(0);
            }
        } else {
            card.setNextTierName("Hạng cao nhất");
            card.setNextTierMinSpent(totalSpent);
            card.setAmountNeededForNextTier(BigDecimal.ZERO);
            card.setProgressPercent(100);
        }
    }

    private void buildBenefitsList(MemberCardDTO card, Promotion tier) {
        List<String> benefits = new ArrayList<>();
        DecimalFormat currencyFmt = new DecimalFormat("#,###");

        if (tier != null) {
            if (tier.getDiscountPercent() != null && tier.getDiscountPercent().compareTo(BigDecimal.ZERO) > 0) {
                benefits.add("Chiết khấu " + tier.getDiscountPercent() + "% trên tổng hóa đơn viện phí và thủ thuật");
            } else {
                benefits.add("Tích lũy chi tiêu để nâng hạng và nhận chiết khấu đến 15%");
            }

            BigDecimal spend = tier.getSpendPerPoint() != null ? tier.getSpendPerPoint() : new BigDecimal("10000.00");
            benefits.add("Tích lũy 1 điểm cho mỗi " + currencyFmt.format(spend) + " đ thanh toán thành công");

            BigDecimal val = tier.getPointValue() != null ? tier.getPointValue() : new BigDecimal("10.00");
            benefits.add("Quy đổi 1 điểm = " + currencyFmt.format(val) + " đ giảm trừ trực tiếp khi lập hóa đơn viện phí");
            benefits.add("Ưu tiên áp dụng các chương trình khuyến mãi và voucher dành riêng cho hạng " + tier.getTierName());
        } else {
            benefits.add("Tích lũy điểm khi thanh toán dịch vụ nha khoa");
        }
        card.setBenefits(benefits);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PatientLoyaltyLedger> getPointHistory(Long profileId) {
        return patientLoyaltyLedgerRepository
                .findByPatientProfile_ProfileIdAndEntryTypeInOrderByCreatedAtDesc(profileId, POINT_ENTRY_TYPES);
    }

    @Override
    public PatientLoyaltyLedger recordPaymentPoints(FinancialTransaction payment) {
        if (payment == null || payment.getPaymentId() == null) {
            throw new IllegalArgumentException("Dữ liệu thanh toán không hợp lệ để tích điểm.");
        }

        if (patientLoyaltyLedgerRepository.existsByReferenceTypeAndReferenceId("PAYMENT", payment.getPaymentId())) {
            List<PatientLoyaltyLedger> existing = patientLoyaltyLedgerRepository
                    .findByReferenceTypeAndReferenceId("PAYMENT", payment.getPaymentId());
            return existing.isEmpty() ? null : existing.get(0);
        }

        PatientProfile patient = payment.getPatientProfile();
        if (patient == null) {
            throw new IllegalArgumentException("Giao dịch thanh toán thiếu thông tin bệnh nhân.");
        }

        BigDecimal amount = payment.getAmount();
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }

        PatientProfile lockedPatient = patientProfileRepository.findByIdForUpdate(patient.getProfileId())
                .orElse(patient);

        BigDecimal spendPerPoint = new BigDecimal("10000.00");
        if (lockedPatient.getMembershipTier() != null && lockedPatient.getMembershipTier().getSpendPerPoint() != null) {
            spendPerPoint = lockedPatient.getMembershipTier().getSpendPerPoint();
        }

        BigDecimal oldSpent = lockedPatient.getTotalAccumulatedSpend() != null ? lockedPatient.getTotalAccumulatedSpend() : BigDecimal.ZERO;
        BigDecimal newSpent = oldSpent.add(amount);

        int oldPointsEarned = oldSpent.divide(spendPerPoint, 0, RoundingMode.FLOOR).intValue();
        int newPointsEarned = newSpent.divide(spendPerPoint, 0, RoundingMode.FLOOR).intValue();
        int earnedPoints = newPointsEarned - oldPointsEarned;

        lockedPatient.setTotalAccumulatedSpend(newSpent);
        int currentPoints = lockedPatient.getLoyaltyPointsBalance() != null ? lockedPatient.getLoyaltyPointsBalance() : 0;
        if (earnedPoints > 0) {
            currentPoints += earnedPoints;
            lockedPatient.setLoyaltyPointsBalance(currentPoints);
        }
        patientProfileRepository.save(lockedPatient);

        PatientLoyaltyLedger entry = null;
        if (earnedPoints > 0) {
            entry = new PatientLoyaltyLedger();
            entry.setPatientProfile(lockedPatient);
            entry.setEntryType(LoyaltyLedgerEntryType.POINT_EARN);
            entry.setPointsDelta(earnedPoints);
            entry.setPointsBalanceAfter(currentPoints);
            entry.setReferenceType("PAYMENT");
            entry.setReferenceId(payment.getPaymentId());
            entry.setNotes("Tích " + earnedPoints + " điểm từ thanh toán (" + payment.getPaymentCode() + ")");
            entry = patientLoyaltyLedgerRepository.save(entry);
        }

        membershipTierService.recalculatePatientTier(lockedPatient.getProfileId());

        return entry;
    }

    @Override
    public PatientLoyaltyLedger recordRefundAdjustment(FinancialTransaction refund) {
        if (refund == null || refund.getAmount() == null || refund.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }

        PatientProfile patient = refund.getPatientProfile();
        if (patient == null) {
            return null;
        }

        if (refund.getRefundCode() != null && patientLoyaltyLedgerRepository.existsByNotesContaining(refund.getRefundCode())) {
            return null;
        }

        PatientProfile lockedPatient = patientProfileRepository.findByIdForUpdate(patient.getProfileId())
                .orElse(null);
        if (lockedPatient == null) {
            return null;
        }

        BigDecimal spendPerPoint = new BigDecimal("10000.00");
        if (lockedPatient.getMembershipTier() != null && lockedPatient.getMembershipTier().getSpendPerPoint() != null) {
            spendPerPoint = lockedPatient.getMembershipTier().getSpendPerPoint();
        }

        BigDecimal oldSpent = lockedPatient.getTotalAccumulatedSpend() != null ? lockedPatient.getTotalAccumulatedSpend() : BigDecimal.ZERO;
        BigDecimal newSpent = oldSpent.subtract(refund.getAmount()).max(BigDecimal.ZERO);

        int oldPointsEarned = oldSpent.divide(spendPerPoint, 0, RoundingMode.FLOOR).intValue();
        int newPointsEarned = newSpent.divide(spendPerPoint, 0, RoundingMode.FLOOR).intValue();
        int pointsToDeduct = oldPointsEarned - newPointsEarned;

        lockedPatient.setTotalAccumulatedSpend(newSpent);
        int currentPoints = lockedPatient.getLoyaltyPointsBalance() != null ? lockedPatient.getLoyaltyPointsBalance() : 0;
        if (pointsToDeduct > 0) {
            currentPoints = Math.max(currentPoints - pointsToDeduct, 0);
            lockedPatient.setLoyaltyPointsBalance(currentPoints);
        }
        patientProfileRepository.save(lockedPatient);

        PatientLoyaltyLedger entry = null;
        if (pointsToDeduct > 0) {
            entry = new PatientLoyaltyLedger();
            entry.setPatientProfile(lockedPatient);
            entry.setEntryType(LoyaltyLedgerEntryType.POINT_ADJUST);
            entry.setPointsDelta(-pointsToDeduct);
            entry.setPointsBalanceAfter(currentPoints);
            entry.setReferenceType("REFUND");
            entry.setReferenceId(refund.getTxId());
            entry.setNotes("Điều chỉnh trừ " + pointsToDeduct + " điểm do hoàn tiền phiếu " + refund.getRefundCode());
            entry = patientLoyaltyLedgerRepository.save(entry);
        }

        membershipTierService.recalculatePatientTier(lockedPatient.getProfileId());

        return entry;
    }

    @Override
    public PatientLoyaltyLedger adjustPoints(PointAdjustmentDTO dto, Long staffUserId) {
        if (dto == null || dto.getProfileId() == null || dto.getPoints() == null) {
            throw new IllegalArgumentException("Dữ liệu điều chỉnh điểm không hợp lệ.");
        }
        if (dto.getPoints() == 0) {
            throw new IllegalArgumentException("Số điểm điều chỉnh phải khác 0.");
        }
        if (dto.getReason() == null || dto.getReason().trim().isEmpty()) {
            throw new IllegalArgumentException("Cần cung cấp lý do điều chỉnh điểm.");
        }

        PatientProfile patient = patientProfileRepository.findByIdForUpdate(dto.getProfileId())
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy bệnh nhân ID: " + dto.getProfileId()));

        int currentPoints = patient.getLoyaltyPointsBalance() != null ? patient.getLoyaltyPointsBalance() : 0;
        int newBalance = currentPoints + dto.getPoints();
        if (newBalance < 0) {
            throw new IllegalArgumentException("Số điểm sau điều chỉnh không được nhỏ hơn 0. Điểm hiện tại: " + currentPoints);
        }

        patient.setLoyaltyPointsBalance(newBalance);
        patientProfileRepository.save(patient);

        PatientLoyaltyLedger entry = new PatientLoyaltyLedger();
        entry.setPatientProfile(patient);
        entry.setEntryType(LoyaltyLedgerEntryType.POINT_ADJUST);
        entry.setPointsDelta(dto.getPoints());
        entry.setPointsBalanceAfter(newBalance);
        entry.setReferenceType("MANUAL_ADJUST");
        entry.setReferenceId(staffUserId);
        entry.setNotes(dto.getReason().trim());

        return patientLoyaltyLedgerRepository.save(entry);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MemberCardDTO> searchMemberCards(String keyword, Long branchId) {
        String cleanKeyword = (keyword != null && !keyword.trim().isEmpty()) ? keyword.trim() : null;
        List<PatientProfile> patients = patientProfileRepository.searchActivePatientsForLoyalty(cleanKeyword, branchId);
        if (patients.isEmpty()) {
            return Collections.emptyList();
        }

        List<Promotion> activeTiers = promotionRepository
                .findByRecordKindAndIsActiveTrueOrderByMinAccumulatedSpendAsc(PromotionRecordKind.MEMBERSHIP_TIER);

        List<MemberCardDTO> results = new ArrayList<>();
        for (PatientProfile patient : patients) {
            BigDecimal totalSpent = patient.getTotalAccumulatedSpend() != null ? patient.getTotalAccumulatedSpend() : BigDecimal.ZERO;
            Integer currentPoints = patient.getLoyaltyPointsBalance() != null ? patient.getLoyaltyPointsBalance() : 0;
            LocalDateTime lastUpdated = patient.getUpdatedAt();

            Promotion tier = resolvePatientTier(patient, totalSpent);

            MemberCardDTO card = new MemberCardDTO();
            card.setProfileId(patient.getProfileId());
            card.setPatientCode(patient.getPatientCode());
            card.setFullName(patient.getFullName());
            card.setPhoneNumber(patient.getPhoneNumber());
            card.setGender(patient.getGender());
            card.setDob(patient.getDob());
            card.setAddress(patient.getAddress());
            card.setAvatarUrl(patient.getAvatarUrl());
            if (patient.getPreferredBranch() != null) {
                card.setPreferredBranchId(patient.getPreferredBranch().getBranchId());
                card.setPreferredBranchName(patient.getPreferredBranch().getBranchName());
            }

            if (tier != null) {
                card.setTierId(tier.getTierId());
                card.setTierCode(tier.getTierCode());
                card.setTierName(tier.getTierName());
                card.setDiscountPercent(tier.getDiscountPercent());
                card.setSpendPerPoint(tier.getSpendPerPoint());
                card.setPointValue(tier.getPointValue());
            }

            card.setCurrentPoints(currentPoints);
            card.setTotalSpentAmount(totalSpent);
            card.setLastUpdated(lastUpdated);

            calculateProgression(card, totalSpent, tier, activeTiers);
            buildBenefitsList(card, tier);

            results.add(card);
        }
        return results;
    }
}
