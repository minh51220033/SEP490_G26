package com.cvdcms.controller;

import com.cvdcms.DTO.MemberCardDTO;
import com.cvdcms.DTO.PointAdjustmentDTO;
import com.cvdcms.entity.Branch;
import com.cvdcms.entity.PatientLoyaltyLedger;
import com.cvdcms.entity.User;
import com.cvdcms.entity.enums.PromotionRecordKind;
import com.cvdcms.repository.BranchRepository;
import com.cvdcms.repository.PromotionRepository;
import com.cvdcms.repository.StaffProfileRepository;
import com.cvdcms.repository.UserRepository;
import com.cvdcms.service.LoyaltyService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Collection;
import java.util.List;

/**
 * [Phân hệ]: Thẻ thành viên & Ví điểm tích lũy (Lễ tân / Quản trị)
 * [Vai trò]: Controller phục vụ tra cứu thẻ thành viên, xem lịch sử biến động điểm và điều chỉnh điểm tích lũy của bệnh nhân tại /reception/memberships.
 */
@Controller
@RequestMapping("/reception/memberships")
public class ReceptionMembershipController {

    private final LoyaltyService loyaltyService;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final com.cvdcms.repository.PatientProfileRepository patientProfileRepository;
    private final PromotionRepository promotionRepository;

    @org.springframework.beans.factory.annotation.Autowired
    public ReceptionMembershipController(
            LoyaltyService loyaltyService,
            BranchRepository branchRepository,
            UserRepository userRepository,
            StaffProfileRepository staffProfileRepository,
            com.cvdcms.repository.PatientProfileRepository patientProfileRepository,
            PromotionRepository promotionRepository
    ) {
        this.loyaltyService = loyaltyService;
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
        this.staffProfileRepository = staffProfileRepository;
        this.patientProfileRepository = patientProfileRepository;
        this.promotionRepository = promotionRepository;
    }

    public ReceptionMembershipController(
            LoyaltyService loyaltyService,
            BranchRepository branchRepository,
            UserRepository userRepository,
            StaffProfileRepository staffProfileRepository,
            com.cvdcms.repository.PatientProfileRepository patientProfileRepository
    ) {
        this(loyaltyService, branchRepository, userRepository, staffProfileRepository, patientProfileRepository, null);
    }

    /**
     * [Hàm hỗ trợ]: Nạp các thuộc tính giao diện chung cho khu vực lễ tân quản lý thẻ thành viên vào Model.
     */
    private void addLayoutAttributes(HttpSession session, Model model) {
        model.addAttribute("activeMenu", "reception-memberships");
        if (session != null) {
            model.addAttribute("roleNames", session.getAttribute("roleNames"));
            model.addAttribute("displayName", session.getAttribute("displayName"));
            model.addAttribute("loggedInUser", session.getAttribute("loggedInUser"));
        }
    }

    /**
     * [Hàm hỗ trợ]: Xác thực người dùng đăng nhập và kiểm tra quyền truy cập thẻ thành viên (Admin, RECEPTION_MEMBERSHIPS, PATIENT_PROFILE_MANAGE hoặc CUSTOMER_CARE_MANAGE).
     */
    private User getAuthenticatedStaff(HttpSession session) {
        if (session == null || !(session.getAttribute("loggedInUser") instanceof User u)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để tiếp tục.");
        }
        boolean isAuthorized = (u.getUserId() != null && (
                userRepository.hasActiveAdminRole(u.getUserId())
                || userRepository.hasActivePermission(u.getUserId(), "RECEPTION_MEMBERSHIPS")
                || userRepository.hasActivePermission(u.getUserId(), "PATIENT_PROFILE_MANAGE")
                || userRepository.hasActivePermission(u.getUserId(), "CUSTOMER_CARE_MANAGE")
        ));
        if (!isAuthorized) {
            Object roleNames = session.getAttribute("roleNames");
            isAuthorized = roleNames instanceof Collection<?> c
                    && c.stream().anyMatch(r -> {
                String s = String.valueOf(r).toUpperCase();
                return s.contains("ADMIN");
            });
        }
        if (!isAuthorized) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền truy cập thông tin thẻ thành viên.");
        }
        return u;
    }

    /**
     * [Hàm hỗ trợ]: Lấy danh sách chi nhánh mà nhân viên được phép truy cập dữ liệu (Admin xem tất cả; nhân viên xem theo phân công chi nhánh đang hoạt động).
     */
    private List<Branch> resolveAllowedBranches(Long userId) {
        if (userRepository.isSystemAdmin(userId)) {
            return branchRepository.findAll();
        }
        java.util.LinkedHashSet<Long> branchIds = new java.util.LinkedHashSet<>(userRepository.findManagedBranchIds(userId));
        staffProfileRepository.findByUserUserId(userId)
                .ifPresent(sp -> branchIds.addAll(sp.getActiveBranchIds()));
        if (branchIds.isEmpty()) {
            return List.of();
        }
        return branchRepository.findAllById(branchIds);
    }

    /**
     * [Chức năng]: Xử lý trang GET /reception/memberships để tìm kiếm, lọc và sắp xếp danh sách thẻ thành viên bệnh nhân.
     * [Mục đích]: Xác thực nhân viên, giới hạn phạm vi chi nhánh theo phân quyền, gọi LoyaltyService.searchMemberCards rồi lọc theo mã hạng, khoảng điểm, mức chi tiêu và sắp xếp trước khi trả về view reception/memberships/search.
     */
    @GetMapping
    public String searchMemberships(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false) String tierCode,
            @RequestParam(required = false) String pointRange,
            @RequestParam(required = false) String spentRange,
            @RequestParam(required = false) String sortBy,
            Model model,
            HttpSession session
    ) {
        User user;
        try {
            user = getAuthenticatedStaff(session);
        } catch (ResponseStatusException e) {
            if (e.getStatusCode() == HttpStatus.UNAUTHORIZED) {
                return "redirect:/login";
            }
            throw e;
        }

        addLayoutAttributes(session, model);

        boolean isAdmin = userRepository.hasActiveAdminRole(user.getUserId());
        boolean isSysAdmin = userRepository.isSystemAdmin(user.getUserId());
        List<Branch> allowedBranches = resolveAllowedBranches(user.getUserId());
        List<Long> allowedBranchIds = allowedBranches.stream().map(Branch::getBranchId).toList();

        Long effectiveBranchId = branchId;
        if (!isSysAdmin) {
            if (allowedBranchIds.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản nhân viên chưa được phân công chi nhánh hợp lệ.");
            }
            if (effectiveBranchId == null) {
                // Không cho người dùng bỏ branchId để xem mọi chi nhánh ngoài quyền -> mặc định về chi nhánh phân công
                effectiveBranchId = allowedBranchIds.get(0);
            } else if (!allowedBranchIds.contains(effectiveBranchId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền truy cập dữ liệu tại chi nhánh ID: " + effectiveBranchId);
            }
        }

        List<MemberCardDTO> cards = loyaltyService.searchMemberCards(keyword, effectiveBranchId);

        // Filter by tierCode
        if (tierCode != null && !tierCode.trim().isEmpty() && !"ALL".equalsIgnoreCase(tierCode.trim())) {
            String targetTier = tierCode.trim();
            cards = cards.stream()
                    .filter(c -> c.getTierCode() != null && c.getTierCode().equalsIgnoreCase(targetTier))
                    .toList();
        }

        // Filter by pointRange
        if (pointRange != null && !pointRange.trim().isEmpty() && !"ALL".equalsIgnoreCase(pointRange.trim())) {
            String pRange = pointRange.trim();
            cards = cards.stream().filter(c -> {
                int pts = c.getCurrentPoints() != null ? c.getCurrentPoints() : 0;
                return switch (pRange) {
                    case "HAS_POINTS" -> pts > 0;
                    case "HIGH_POINTS" -> pts >= 500;
                    case "ZERO_POINTS" -> pts == 0;
                    default -> true;
                };
            }).toList();
        }

        // Filter by spentRange
        if (spentRange != null && !spentRange.trim().isEmpty() && !"ALL".equalsIgnoreCase(spentRange.trim())) {
            String sRange = spentRange.trim();
            cards = cards.stream().filter(c -> {
                java.math.BigDecimal spent = c.getTotalSpentAmount() != null ? c.getTotalSpentAmount() : java.math.BigDecimal.ZERO;
                return switch (sRange) {
                    case "HAS_SPENT" -> spent.compareTo(java.math.BigDecimal.ZERO) > 0;
                    case "GT_5M" -> spent.compareTo(new java.math.BigDecimal("5000000")) >= 0;
                    case "GT_20M" -> spent.compareTo(new java.math.BigDecimal("20000000")) >= 0;
                    case "GT_50M" -> spent.compareTo(new java.math.BigDecimal("50000000")) >= 0;
                    default -> true;
                };
            }).toList();
        }

        // Sorting
        if (sortBy != null && !sortBy.trim().isEmpty() && !"DEFAULT".equalsIgnoreCase(sortBy.trim())) {
            List<MemberCardDTO> mutableCards = new java.util.ArrayList<>(cards);
            switch (sortBy.trim()) {
                case "POINTS_DESC" -> mutableCards.sort((a, b) -> Integer.compare(
                        b.getCurrentPoints() != null ? b.getCurrentPoints() : 0,
                        a.getCurrentPoints() != null ? a.getCurrentPoints() : 0));
                case "SPENT_DESC" -> mutableCards.sort((a, b) -> {
                    java.math.BigDecimal sa = a.getTotalSpentAmount() != null ? a.getTotalSpentAmount() : java.math.BigDecimal.ZERO;
                    java.math.BigDecimal sb = b.getTotalSpentAmount() != null ? b.getTotalSpentAmount() : java.math.BigDecimal.ZERO;
                    return sb.compareTo(sa);
                });
                case "NAME_ASC" -> mutableCards.sort((a, b) -> {
                    String na = a.getFullName() != null ? a.getFullName() : "";
                    String nb = b.getFullName() != null ? b.getFullName() : "";
                    return na.compareToIgnoreCase(nb);
                });
                default -> {}
            }
            cards = mutableCards;
        }

        model.addAttribute("branches", allowedBranches);
        model.addAttribute("selectedBranchId", effectiveBranchId);
        model.addAttribute("keyword", keyword);
        model.addAttribute("isAdmin", isAdmin);
        model.addAttribute("tiers", promotionRepository != null
                ? promotionRepository.findByRecordKindAndIsActiveTrueOrderByMinAccumulatedSpendAsc(PromotionRecordKind.MEMBERSHIP_TIER)
                : java.util.Collections.emptyList());
        model.addAttribute("memberCards", cards);
        model.addAttribute("selectedTierCode", tierCode);
        model.addAttribute("selectedPointRange", pointRange);
        model.addAttribute("selectedSpentRange", spentRange);
        model.addAttribute("selectedSortBy", sortBy);

        return "reception/memberships/search";
    }

    /**
     * [Chức năng]: Xử lý trang GET /reception/memberships/{profileId} hiển thị chi tiết thẻ thành viên và lịch sử giao dịch điểm của một bệnh nhân.
     * [Mục đích]: Kiểm tra quyền truy cập theo chi nhánh ưu tiên của bệnh nhân (với tài khoản không phải Admin), tải MemberCardDTO và PointTransaction qua LoyaltyService để render view reception/memberships/detail.
     */
    @GetMapping("/{profileId}")
    public String viewMemberDetail(
            @PathVariable Long profileId,
            Model model,
            HttpSession session
    ) {
        User user;
        try {
            user = getAuthenticatedStaff(session);
        } catch (ResponseStatusException e) {
            if (e.getStatusCode() == HttpStatus.UNAUTHORIZED) {
                return "redirect:/login";
            }
            throw e;
        }

        addLayoutAttributes(session, model);

        boolean isAdmin = userRepository.hasActiveAdminRole(user.getUserId());
        if (!userRepository.isSystemAdmin(user.getUserId())) {
            List<Long> allowedBranchIds = resolveAllowedBranches(user.getUserId()).stream().map(Branch::getBranchId).toList();
            com.cvdcms.entity.PatientProfile patient = patientProfileRepository.findById(profileId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy hồ sơ bệnh nhân ID: " + profileId));
            Long preferredBranchId = patient.getPreferredBranch() != null ? patient.getPreferredBranch().getBranchId() : null;
            if (preferredBranchId == null || !allowedBranchIds.contains(preferredBranchId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem thông tin thẻ thành viên của bệnh nhân thuộc chi nhánh khác.");
            }
        }

        MemberCardDTO card = loyaltyService.getMemberCard(profileId);
        List<PatientLoyaltyLedger> history = loyaltyService.getPointHistory(profileId);

        model.addAttribute("card", card);
        model.addAttribute("pointHistory", history);
        model.addAttribute("adjustForm", new PointAdjustmentDTO());
        model.addAttribute("isAdmin", isAdmin);

        return "reception/memberships/detail";
    }

    /**
     * [Chức năng]: Xử lý POST /reception/memberships/{profileId}/adjust-points để cộng hoặc trừ điểm thủ công cho ví điểm bệnh nhân.
     * [Mục đích]: Thực thi quy tắc FT19 chỉ cho phép Admin điều chỉnh điểm, kiểm tra hợp lệ PointAdjustmentDTO, gọi LoyaltyService.adjustPoints và chuyển hướng về trang chi tiết kèm thông báo kết quả.
     */
    @PostMapping("/{profileId}/adjust-points")
    public String adjustPoints(
            @PathVariable Long profileId,
            @Valid @ModelAttribute("adjustForm") PointAdjustmentDTO dto,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes,
            HttpSession session
    ) {
        User user;
        try {
            user = getAuthenticatedStaff(session);
        } catch (ResponseStatusException e) {
            if (e.getStatusCode() == HttpStatus.UNAUTHORIZED) {
                return "redirect:/login";
            }
            throw e;
        }

        // FT19: Chỉ Admin mới có quyền điều chỉnh điểm tích lũy
        boolean isAdmin = userRepository.hasActiveAdminRole(user.getUserId());
        if (!isAdmin) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Theo quy định FT19, chỉ Quản trị viên (Admin) mới có quyền điều chỉnh điểm tích lũy của bệnh nhân.");
        }

        dto.setProfileId(profileId);

        if (bindingResult.hasErrors()) {
            String errorMsg = bindingResult.getFieldErrors().stream()
                    .map(e -> e.getDefaultMessage())
                    .findFirst().orElse("Dữ liệu điều chỉnh điểm không hợp lệ.");
            redirectAttributes.addFlashAttribute("errorMessage", errorMsg);
            return "redirect:/reception/memberships/" + profileId;
        }

        try {
            loyaltyService.adjustPoints(dto, user.getUserId());
            String text = dto.getPoints() > 0 ? "Cộng " + dto.getPoints() : "Trừ " + Math.abs(dto.getPoints());
            redirectAttributes.addFlashAttribute("successMessage", text + " điểm thành công. Lý do: " + dto.getReason());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
        }

        return "redirect:/reception/memberships/" + profileId;
    }
}
