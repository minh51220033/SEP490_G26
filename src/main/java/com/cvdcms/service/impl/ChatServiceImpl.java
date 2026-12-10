package com.cvdcms.service.impl;

import com.cvdcms.DTO.ChatConversationDTO;
import com.cvdcms.DTO.ChatMessageDTO;
import com.cvdcms.DTO.ChatSendRequestDTO;
import com.cvdcms.DTO.ChatUserSearchItemDTO;
import com.cvdcms.entity.*;
import com.cvdcms.entity.enums.ChatChannel;
import com.cvdcms.entity.enums.ChatStatus;
import com.cvdcms.entity.enums.SenderType;
import com.cvdcms.entity.enums.StaffStatus;
import com.cvdcms.entity.enums.UserType;
import com.cvdcms.entity.vo.ChatConversationUserStateVO;
import com.cvdcms.entity.vo.ChatMessageUserStateVO;
import com.cvdcms.repository.*;
import com.cvdcms.service.ChatService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Triển khai nghiệp vụ Realtime Chat theo Cơ sở cho CV-DCMS.
 * Quy tắc phân quyền cốt lõi:
 * 1. Chỉ duy nhất ADMIN được quyền xem và trả lời tin nhắn của tất cả các cơ sở.
 * 2. Các vai trò nhân viên khác (LE_TAN, BAC_SI, QUAN_LY_KHO, KE_TOAN) được phân ở cơ sở nào thì CHỈ được xem và nhắn tin trong phạm vi cơ sở đó.
 * 3. Người nhận được tin nhắn của Bệnh nhân (BENH_NHAN) để tiếp nhận và phản hồi CHỈ bao gồm: Lễ tân (LE_TAN), Bác sĩ (BAC_SI) cùng cơ sở và Admin (ADMIN).
 *    Quản lý kho (QUAN_LY_KHO) và Kế toán (KE_TOAN) không được xem hoặc phản hồi tin nhắn của Bệnh nhân (chỉ nhắn tin nội bộ với các tài khoản nhân viên cùng cơ sở).
 * 4. Hỗ trợ 1 tài khoản User liên kết với nhiều hồ sơ bệnh nhân (PatientProfile): tìm kiếm theo tên/mã BN/SĐT của bất kỳ hồ sơ nào, hiển thị ngữ cảnh hồ sơ mà không tạo tài khoản chat trùng lặp hay lộ thông tin bệnh án nhạy cảm.
 * 5. Quản lý trạng thái Đã đọc / Chưa đọc và Xóa phía tôi độc lập theo từng tài khoản (User ID).
 * 6. Hỗ trợ Chỉnh sửa và Thu hồi tin nhắn đã gửi trong vòng 10 phút.
 */
@Service
public class ChatServiceImpl implements ChatService {

    private static final int MAX_MESSAGE_LENGTH = 2000;

    private final ChatConversationRepository conversationRepository;
    private final ChatMessageRepository messageRepository;
    private final UserRepository userRepository;
    private final BranchRepository branchRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final PatientProfileRepository patientProfileRepository;

    // Bộ nhớ đệm LRU giới hạn kích thước chống gửi trùng tin nhắn (clientMessageId)
    private final Map<String, ChatMessageDTO> recentClientMessages = Collections.synchronizedMap(
            new LinkedHashMap<>(256, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, ChatMessageDTO> eldest) {
                    return size() > 1000;
                }
            }
    );

    @org.springframework.beans.factory.annotation.Autowired
    public ChatServiceImpl(
            ChatConversationRepository conversationRepository,
            ChatMessageRepository messageRepository,
            UserRepository userRepository,
            BranchRepository branchRepository,
            StaffProfileRepository staffProfileRepository,
            PatientProfileRepository patientProfileRepository) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.branchRepository = branchRepository;
        this.staffProfileRepository = staffProfileRepository;
        this.patientProfileRepository = patientProfileRepository;
    }

    // =========================================================================
    // 1. XÁC ĐỊNH VAI TRÒ, TÊN HIỂN THỊ VÀ PHẠM VI CƠ SỞ (ROLE & BRANCH SCOPE)
    // =========================================================================

    private User requireActiveUser(Long userId) {
        if (userId == null || userId <= 0) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Phiên đăng nhập không hợp lệ. Vui lòng đăng nhập lại.");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Không tìm thấy tài khoản đăng nhập."));
        if (Boolean.FALSE.equals(user.getIsActive())
                || (user.getStatus() != null && !"ACTIVE".equalsIgnoreCase(user.getStatus()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản của bạn đã bị khóa hoặc ngưng hoạt động.");
        }
        return user;
    }

    private boolean canHandlePatientMessages(String roleCode) {
        return "ADMIN".equalsIgnoreCase(roleCode)
                || "LE_TAN".equalsIgnoreCase(roleCode)
                || "BAC_SI".equalsIgnoreCase(roleCode);
    }

    @Override
    @Transactional(readOnly = true)
    public String resolvePrimaryRoleCode(Long userId) {
        if (userId == null || userId <= 0) {
            return "BENH_NHAN";
        }
        if (userRepository.hasActiveAdminRole(userId)) {
            return "ADMIN";
        }
        List<String> rawRoles = conversationRepository.findActiveRoleNamesByUserId(userId);
        if (rawRoles != null && !rawRoles.isEmpty()) {
            String normalized = resolveRoleFromRoleNames(rawRoles);
            if (normalized != null) {
                return normalized;
            }
        }
        Optional<StaffProfile> staffOpt = staffProfileRepository.findByUser_UserId(userId);
        if (staffOpt.isPresent() && staffOpt.get().getStatus() == StaffStatus.ACTIVE) {
            return inferStaffRoleFromProfile(staffOpt.get());
        }
        Optional<User> userOpt = userRepository.findById(userId);
        if (userOpt.isPresent()) {
            User u = userOpt.get();
            if (u.getRoles() != null && !u.getRoles().isEmpty()) {
                List<String> entityRoleNames = u.getRoles().stream()
                        .filter(r -> r != null && r.getRoleName() != null && !Boolean.FALSE.equals(r.getIsActive()))
                        .map(r -> r.getRoleName().trim().toUpperCase())
                        .toList();
                String resolved = resolveRoleFromRoleNames(entityRoleNames);
                if (resolved != null) {
                    return resolved;
                }
            }
            if (u.getUserType() == UserType.STAFF) {
                return "LE_TAN";
            }
        }
        return "BENH_NHAN";
    }

    private String resolveRoleFromRoleNames(Collection<String> rawRoles) {
        if (rawRoles == null || rawRoles.isEmpty()) {
            return null;
        }
        Set<String> normalized = new HashSet<>();
        for (String r : rawRoles) {
            if (r == null) continue;
            String clean = r.trim().toUpperCase();
            if (clean.startsWith("ROLE_")) {
                clean = clean.substring(5);
            }
            normalized.add(clean);
        }
        if (normalized.contains("ADMIN")) {
            return "ADMIN";
        }
        if (normalized.contains("BAC_SI") || normalized.contains("DOCTOR")) {
            return "BAC_SI";
        }
        if (normalized.contains("LE_TAN") || normalized.contains("RECEPTIONIST") || normalized.contains("CSKH")) {
            return "LE_TAN";
        }
        if (normalized.contains("QUAN_LY_KHO") || normalized.contains("WAREHOUSE")
                || normalized.contains("INVENTORY_MANAGER")) {
            return "QUAN_LY_KHO";
        }
        if (normalized.contains("KE_TOAN") || normalized.contains("ACCOUNTANT") || normalized.contains("THU_NGAN")) {
            return "KE_TOAN";
        }
        if (normalized.contains("BENH_NHAN") || normalized.contains("PATIENT") || normalized.contains("CUSTOMER")) {
            return "BENH_NHAN";
        }
        return null;
    }

    private String inferStaffRoleFromProfile(StaffProfile sp) {
        String combined = ((sp.getDepartment() != null ? sp.getDepartment() : "") + " "
                + (sp.getPositionTitle() != null ? sp.getPositionTitle() : "") + " "
                + (sp.getStaffCode() != null ? sp.getStaffCode() : "")).toLowerCase(Locale.ROOT);
        if (combined.contains("bác sĩ") || combined.contains("bac si") || combined.contains("dr.")
                || combined.contains("bs") || combined.contains("lâm sàng")) {
            return "BAC_SI";
        }
        if (combined.contains("kho") || combined.contains("vật tư") || combined.contains("vat tu")) {
            return "QUAN_LY_KHO";
        }
        if (combined.contains("kế toán") || combined.contains("ke toan") || combined.contains("thu ngân") || combined.contains("tài chính")) {
            return "KE_TOAN";
        }
        return "LE_TAN";
    }

    @Override
    public String toRoleLabel(String roleCode) {
        if (roleCode == null) {
            return "Bệnh nhân";
        }
        return switch (roleCode.trim().toUpperCase()) {
            case "ADMIN" -> "Admin";
            case "BAC_SI" -> "Bác sĩ";
            case "LE_TAN" -> "Lễ tân";
            case "QUAN_LY_KHO" -> "Quản lý kho";
            case "KE_TOAN" -> "Kế toán";
            default -> "Bệnh nhân";
        };
    }

    @Override
    @Transactional(readOnly = true)
    public String requireInboxAccess(Long userId) {
        requireActiveUser(userId);
        String roleCode = resolvePrimaryRoleCode(userId);
        if ("BENH_NHAN".equals(roleCode)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Bệnh nhân không có quyền truy cập Hộp thư nhân viên hoặc tìm kiếm tài khoản trong cơ sở."
            );
        }
        return roleCode;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isAdminUser(Long userId) {
        if (userId == null || userId <= 0) {
            return false;
        }
        return "ADMIN".equals(resolvePrimaryRoleCode(userId));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean canAccessBranchTopic(Long userId, Long branchId) {
        if (userId == null || branchId == null) {
            return false;
        }
        try {
            String roleCode = requireInboxAccess(userId);
            if (!canHandlePatientMessages(roleCode)) {
                return false;
            }
            if ("ADMIN".equals(roleCode)) {
                return true;
            }
            List<Branch> allowed = resolveExplicitStaffBranches(userId, roleCode);
            return allowed.stream().anyMatch(b -> Objects.equals(b.getBranchId(), branchId));
        } catch (Exception ex) {
            return false;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<Branch> getAccessibleBranchesForInbox(Long userId) {
        String roleCode = requireInboxAccess(userId);
        return resolveStaffAllowedBranches(userId, roleCode);
    }

    private List<Branch> getAllActiveBranches() {
        List<Branch> active = branchRepository.findByIsActiveTrueOrderByBranchNameAsc();
        if (active == null || active.isEmpty()) {
            active = branchRepository.findAllByOrderByBranchNameAsc();
        }
        return active != null ? active : List.of();
    }

    private List<Branch> resolveExplicitStaffBranches(Long userId, String roleCode) {
        List<Branch> allActive = getAllActiveBranches();
        if ("ADMIN".equals(roleCode)) {
            return allActive;
        }

        Set<Long> allowedSet = new LinkedHashSet<>();
        Optional<User> userOpt = userRepository.findById(userId);
        if (userOpt.isPresent()) {
            Branch userBranch = userOpt.get().getBranch();
            if (userBranch != null && userBranch.getBranchId() != null && !Boolean.FALSE.equals(userBranch.getIsActive())) {
                allowedSet.add(userBranch.getBranchId());
            }
        }

        List<Long> explicitIds = conversationRepository.findExplicitBranchIdsByUserId(userId);
        if (explicitIds != null && !explicitIds.isEmpty()) {
            explicitIds.stream().filter(Objects::nonNull).forEach(allowedSet::add);
        }

        if (allowedSet.isEmpty()) {
            return List.of();
        }
        return allActive.stream()
                .filter(b -> b.getBranchId() != null
                        && !Boolean.FALSE.equals(b.getIsActive())
                        && allowedSet.contains(b.getBranchId()))
                .toList();
    }

    private List<Branch> resolveStaffAllowedBranches(Long userId, String roleCode) {
        return resolveExplicitStaffBranches(userId, roleCode);
    }

    private List<PatientProfile> loadPatientProfilesForUser(Long userId) {
        if (userId == null) {
            return List.of();
        }
        List<PatientProfile> profiles = patientProfileRepository.findByUser_UserIdOrderByIsDefaultDescProfileIdDesc(userId);
        if (profiles != null && !profiles.isEmpty()) {
            return profiles;
        }
        Optional<PatientProfile> defaultProfile = patientProfileRepository.findFirstByUser_UserIdAndIsDefaultTrue(userId);
        return defaultProfile.map(List::of).orElse(List.of());
    }

    private Branch resolveUserHomeBranch(User user, String roleCode) {
        if (user.getBranch() != null && user.getBranch().getBranchId() != null
                && !Boolean.FALSE.equals(user.getBranch().getIsActive())) {
            Optional<Branch> branchOpt = branchRepository.findById(user.getBranch().getBranchId())
                    .filter(b -> !Boolean.FALSE.equals(b.getIsActive()));
            if (branchOpt.isPresent()) {
                return branchOpt.get();
            }
        }

        if ("BENH_NHAN".equals(roleCode)) {
            List<PatientProfile> profiles = loadPatientProfilesForUser(user.getUserId());
            for (PatientProfile p : profiles) {
                if (p.getPreferredBranch() != null) {
                    return p.getPreferredBranch();
                }
            }
            List<Branch> activeBranches = getAllActiveBranches();
            if (!activeBranches.isEmpty()) {
                return activeBranches.get(0);
            }
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Tài khoản của bạn chưa gắn với cơ sở nha khoa nào. Vui lòng cập nhật cơ sở trong trang Thông tin cá nhân."
            );
        }

        if ("ADMIN".equals(roleCode)) {
            List<Branch> activeBranches = getAllActiveBranches();
            return activeBranches.isEmpty() ? null : activeBranches.get(0);
        }

        List<Branch> staffBranches = resolveExplicitStaffBranches(user.getUserId(), roleCode);
        return staffBranches.isEmpty() ? null : staffBranches.get(0);
    }

    private List<Branch> resolveAccountBranches(User account, String accountRoleCode) {
        if ("ADMIN".equals(accountRoleCode)) {
            return getAllActiveBranches();
        }
        if ("BENH_NHAN".equals(accountRoleCode)) {
            Map<Long, Branch> branchMap = new LinkedHashMap<>();
            if (account.getBranch() != null && account.getBranch().getBranchId() != null) {
                Branch b = branchRepository.findById(account.getBranch().getBranchId()).orElse(account.getBranch());
                branchMap.put(b.getBranchId(), b);
            }
            for (PatientProfile p : loadPatientProfilesForUser(account.getUserId())) {
                if (p.getPreferredBranch() != null && p.getPreferredBranch().getBranchId() != null) {
                    branchMap.putIfAbsent(p.getPreferredBranch().getBranchId(), p.getPreferredBranch());
                }
            }
            if (!branchMap.isEmpty()) {
                return new ArrayList<>(branchMap.values());
            }
            try {
                Branch home = resolveUserHomeBranch(account, accountRoleCode);
                return home != null ? List.of(home) : List.of();
            } catch (Exception ex) {
                return List.of();
            }
        }
        return resolveStaffAllowedBranches(account.getUserId(), accountRoleCode);
    }

    private String resolveDisplayName(User user) {
        if (user == null) {
            return "Người dùng";
        }
        Long uid = user.getUserId();
        if (uid != null) {
            Optional<StaffProfile> staffOpt = staffProfileRepository.findByUser_UserId(uid);
            if (staffOpt.isPresent() && staffOpt.get().getFullName() != null && !staffOpt.get().getFullName().isBlank()) {
                return staffOpt.get().getFullName().trim();
            }
            List<PatientProfile> patientList = loadPatientProfilesForUser(uid);
            for (PatientProfile p : patientList) {
                if (p.getFullName() != null && !p.getFullName().isBlank()) {
                    return p.getFullName().trim();
                }
            }
        }
        return user.getUsername() != null ? user.getUsername() : "Người dùng #" + uid;
    }

    // =========================================================================
    // 1B. HELPER KIỂM TRA TRẠNG THÁI ĐỌC / XÓA THEO TỪNG TÀI KHOẢN & 10 PHÚT SỬA/THU HỒI
    // =========================================================================

    /**
     * Kiểm tra tin nhắn còn nằm trong cửa sổ thời gian cho phép chỉnh sửa / thu hồi ({@value #EDIT_RECALL_WINDOW_MINUTES} phút)
     * kể từ {@code sentAt} và chưa bị thu hồi trước đó.
     */
    private boolean isWithinEditRecallWindow(ChatMessage message) {
        if (message == null || message.getSentAt() == null) {
            return false;
        }
        if (Boolean.TRUE.equals(message.getIsRecalled())) {
            return false;
        }
        LocalDateTime deadline = message.getSentAt().plusMinutes(EDIT_RECALL_WINDOW_MINUTES);
        return !LocalDateTime.now().isAfter(deadline);
    }

    /**
     * Kiểm tra một tin nhắn có bị ẩn/xóa ở phía tài khoản hiện tại hay không:
     * trả về {@code true} nếu trạng thái {@link ChatMessageUserStateVO} có {@code isDeleted = true}
     * hoặc {@code sentAt <= convState.clearedAt} (người dùng đã xóa toàn bộ hội thoại ở phía mình).
     */
    private boolean isMessageDeletedForUser(
            ChatMessage m,
            ChatConversationUserStateVO convState,
            ChatMessageUserStateVO msgState) {
        if (m == null) {
            return true;
        }
        if (msgState != null && Boolean.TRUE.equals(msgState.getIsDeleted())) {
            return true;
        }
        if (convState != null) {
            if (convState.getClearedMessageId() != null && m.getMessageId() != null) {
                if (m.getMessageId() <= convState.getClearedMessageId()) {
                    return true;
                }
            } else if (convState.getClearedAt() != null && m.getSentAt() != null) {
                if (!m.getSentAt().isAfter(convState.getClearedAt())) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Kiểm tra một tin nhắn m trong cuộc hội thoại c có đang ở trạng thái CHƯA ĐỌC đối với tài khoản viewerUserId hay không.
     * - Tin nhắn do chính viewerUserId gửi KHÔNG BAO GIỜ tính là chưa đọc cho viewerUserId.
     * - Tin nhắn đã xóa ở phía viewerUserId hoặc đã bị thu hồi không tính là chưa đọc.
     * - Trạng thái đọc của từng tài khoản hoàn toàn độc lập: Lễ tân đọc không làm mất trạng thái chưa đọc của Admin/Bác sĩ.
     */
    private boolean isMessageUnreadForUser(
            ChatConversation c,
            ChatMessage m,
            Long viewerUserId,
            ChatConversationUserStateVO convState,
            ChatMessageUserStateVO msgState) {
        if (c == null || m == null || viewerUserId == null) {
            return false;
        }
        if (m.getSenderType() == SenderType.BOT) {
            return false;
        }
        if (Boolean.TRUE.equals(m.getIsRecalled())) {
            return false;
        }
        if (isMessageDeletedForUser(m, convState, msgState)) {
            return false;
        }
        if (Objects.equals(m.getSenderId(), viewerUserId)) {
            return false;
        }

        User initiator = c.getUser();
        Long initiatorId = initiator != null ? initiator.getUserId() : null;
        User recipient = c.getRecipientUser();
        boolean isDirect = recipient != null;

        if (isDirect) {
            Long recipientId = recipient.getUserId();
            boolean isParticipant = Objects.equals(initiatorId, viewerUserId)
                    || Objects.equals(recipientId, viewerUserId);
            if (!isParticipant) {
                return false;
            }
        } else {
            // Hội thoại chung của cơ sở do Bệnh nhân khởi tạo
            if (Objects.equals(initiatorId, viewerUserId)) {
                // Người xem là Bệnh nhân khởi tạo -> tin nhắn từ nhân viên/Admin là tin nhắn đến
            } else {
                // Người xem là Nhân viên/Admin -> tin nhắn từ Bệnh nhân khởi tạo là tin nhắn cần tiếp nhận
                boolean fromInitiator = Objects.equals(m.getSenderId(), initiatorId)
                        || m.getSenderType() == SenderType.PATIENT;
                if (!fromInitiator) {
                    return false;
                }
            }
        }

        // Kiểm tra trạng thái đã đọc riêng của tài khoản viewerUserId
        if (msgState != null && Boolean.TRUE.equals(msgState.getIsRead())) {
            return false;
        }
        if (convState != null) {
            if (convState.getLastReadMessageId() != null && m.getMessageId() != null) {
                if (m.getMessageId() <= convState.getLastReadMessageId()) {
                    return false;
                }
            } else if (convState.getLastReadAt() != null && m.getSentAt() != null) {
                if (!m.getSentAt().isAfter(convState.getLastReadAt())) {
                    return false;
                }
            }
        }
        // Tương thích dữ liệu cũ trước khi nâng cấp: nếu chưa có bản ghi state nào nhưng cột is_read cũ đã = true
        if (convState == null && msgState == null && Boolean.TRUE.equals(m.getIsRead())) {
            return false;
        }

        return true;
    }

    // =========================================================================
    // 2. TÌM KIẾM TÀI KHOẢN TRONG CÙNG CƠ SỞ & KHỞI TẠO HỘI THOẠI VỚI NGƯỜI NHẬN
    // =========================================================================

    /**
     * Tìm kiếm tài khoản người nhận hợp lệ trong cùng cơ sở cho nhân viên / Admin.
     * Tự động ẩn Bệnh nhân nếu người gọi là {@code QUAN_LY_KHO} hoặc {@code KE_TOAN}, đồng thời gom tóm tắt
     * nhiều hồ sơ bệnh nhân ({@link PatientProfile}) trên cùng một tài khoản {@link User}.
     */
    @Override
    @Transactional(readOnly = true)
    public List<ChatUserSearchItemDTO> searchRecipientUsers(
            Long currentUserId,
            String keyword,
            String roleFilter,
            Long branchId) {

        String currentRole = requireInboxAccess(currentUserId);
        boolean canChatWithPatient = canHandlePatientMessages(currentRole);

        List<Branch> callerAllowedBranches = resolveStaffAllowedBranches(currentUserId, currentRole);
        Set<Long> callerAllowedBranchIds = callerAllowedBranches.stream()
                .map(Branch::getBranchId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (!"ADMIN".equals(currentRole)) {
            if (callerAllowedBranchIds.isEmpty()) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Tài khoản của bạn chưa được phân công cơ sở làm việc."
                );
            }
            if (branchId != null && !callerAllowedBranchIds.contains(branchId)) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Bạn chỉ được phép tìm kiếm các tài khoản thuộc cùng cơ sở của mình."
                );
            }
        }

        Set<Long> targetBranchScope = (branchId != null)
                ? Set.of(branchId)
                : callerAllowedBranchIds;

        String cleanKeyword = keyword != null ? keyword.trim().toLowerCase(Locale.ROOT) : "";
        String cleanRoleFilter = roleFilter != null ? roleFilter.trim().toUpperCase(Locale.ROOT) : "";
        if ("ALL".equals(cleanRoleFilter) || "TAT_CA".equals(cleanRoleFilter)) {
            cleanRoleFilter = "";
        }

        if (!canChatWithPatient && "BENH_NHAN".equalsIgnoreCase(cleanRoleFilter)) {
            return List.of();
        }

        List<User> allUsers = userRepository.findAll();
        if (allUsers == null || allUsers.isEmpty()) {
            return List.of();
        }

        List<ChatConversation> allConversations = conversationRepository.findAllConversationsWithUserAndBranch();

        List<ChatUserSearchItemDTO> results = new ArrayList<>();
        for (User candidate : allUsers) {
            if (candidate == null || candidate.getUserId() == null) {
                continue;
            }
            if (Objects.equals(candidate.getUserId(), currentUserId)) {
                continue;
            }
            if (Boolean.FALSE.equals(candidate.getIsActive())
                    || (candidate.getStatus() != null && !"ACTIVE".equalsIgnoreCase(candidate.getStatus()))) {
                continue;
            }

            String candidateRole = resolvePrimaryRoleCode(candidate.getUserId());

            if (!canChatWithPatient && "BENH_NHAN".equalsIgnoreCase(candidateRole)) {
                continue;
            }

            if (!cleanRoleFilter.isEmpty() && !cleanRoleFilter.equalsIgnoreCase(candidateRole)) {
                continue;
            }

            List<Branch> candidateBranches = resolveAccountBranches(candidate, candidateRole);
            Branch matchedBranch = null;
            for (Branch cb : candidateBranches) {
                if (cb != null && cb.getBranchId() != null && targetBranchScope.contains(cb.getBranchId())) {
                    matchedBranch = cb;
                    break;
                }
            }
            if (matchedBranch == null) {
                continue;
            }

            List<PatientProfile> patientProfiles = "BENH_NHAN".equals(candidateRole)
                    ? loadPatientProfilesForUser(candidate.getUserId())
                    : List.of();

            String fullName = resolveDisplayName(candidate);
            String username = candidate.getUsername() != null ? candidate.getUsername() : "";
            String phone = candidate.getPhoneNumber() != null ? candidate.getPhoneNumber() : "";
            String email = candidate.getEmail() != null ? candidate.getEmail() : "";
            String roleLabel = toRoleLabel(candidateRole);

            String primaryPatientCode = null;
            String patientProfilesSummary = null;
            if (!patientProfiles.isEmpty()) {
                PatientProfile firstProfile = patientProfiles.get(0);
                primaryPatientCode = firstProfile.getPatientCode();
                if (phone.isEmpty() && firstProfile.getPhoneNumber() != null) {
                    phone = firstProfile.getPhoneNumber();
                }
                List<String> profileLabels = new ArrayList<>();
                for (PatientProfile pp : patientProfiles) {
                    String pName = pp.getFullName() != null ? pp.getFullName().trim() : "";
                    String pCode = pp.getPatientCode() != null ? pp.getPatientCode().trim() : "";
                    if (!pName.isEmpty() && !pCode.isEmpty()) {
                        profileLabels.add(pName + " (" + pCode + ")");
                    } else if (!pName.isEmpty()) {
                        profileLabels.add(pName);
                    } else if (!pCode.isEmpty()) {
                        profileLabels.add(pCode);
                    }
                }
                if (!profileLabels.isEmpty()) {
                    patientProfilesSummary = String.join(", ", profileLabels);
                }
                if (!cleanKeyword.isEmpty() && patientProfiles.size() > 1) {
                    for (PatientProfile pp : patientProfiles) {
                        boolean subMatched = (pp.getFullName() != null && pp.getFullName().toLowerCase(Locale.ROOT).contains(cleanKeyword))
                                || (pp.getPatientCode() != null && pp.getPatientCode().toLowerCase(Locale.ROOT).contains(cleanKeyword));
                        if (subMatched && pp.getFullName() != null && !pp.getFullName().equalsIgnoreCase(fullName)) {
                            fullName = pp.getFullName().trim() + " (TK: " + resolveDisplayName(candidate) + ")";
                            primaryPatientCode = pp.getPatientCode();
                            break;
                        }
                    }
                }
            }

            if (!cleanKeyword.isEmpty()) {
                boolean matched = fullName.toLowerCase(Locale.ROOT).contains(cleanKeyword)
                        || username.toLowerCase(Locale.ROOT).contains(cleanKeyword)
                        || phone.toLowerCase(Locale.ROOT).contains(cleanKeyword)
                        || email.toLowerCase(Locale.ROOT).contains(cleanKeyword)
                        || roleLabel.toLowerCase(Locale.ROOT).contains(cleanKeyword)
                        || (patientProfilesSummary != null && patientProfilesSummary.toLowerCase(Locale.ROOT).contains(cleanKeyword));
                if (!matched && !patientProfiles.isEmpty()) {
                    for (PatientProfile pp : patientProfiles) {
                        if ((pp.getFullName() != null && pp.getFullName().toLowerCase(Locale.ROOT).contains(cleanKeyword))
                                || (pp.getPatientCode() != null && pp.getPatientCode().toLowerCase(Locale.ROOT).contains(cleanKeyword))
                                || (pp.getPhoneNumber() != null && pp.getPhoneNumber().toLowerCase(Locale.ROOT).contains(cleanKeyword))) {
                            matched = true;
                            break;
                        }
                    }
                }
                if (!matched) {
                    continue;
                }
            }

            Long existingConvId = findExistingConversationIdInMemory(
                    allConversations, currentUserId, candidate.getUserId(), candidateRole, matchedBranch.getBranchId()
            );

            results.add(ChatUserSearchItemDTO.builder()
                    .userId(candidate.getUserId())
                    .username(username)
                    .fullName(fullName)
                    .phoneNumber(phone)
                    .email(email)
                    .roleCode(candidateRole)
                    .roleLabel(roleLabel)
                    .branchId(matchedBranch.getBranchId())
                    .branchCode(matchedBranch.getBranchCode())
                    .branchName(matchedBranch.getBranchName())
                    .patientCode(primaryPatientCode)
                    .patientProfileCount(patientProfiles.isEmpty() ? null : patientProfiles.size())
                    .patientProfilesSummary(patientProfilesSummary)
                    .existingConversationId(existingConvId)
                    .build());
        }

        results.sort(Comparator
                .comparing((ChatUserSearchItemDTO u) -> "BENH_NHAN".equals(u.getRoleCode()) ? 1 : 0)
                .thenComparing(u -> u.getFullName() != null ? u.getFullName().toLowerCase(Locale.ROOT) : ""));

        return results;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ChatUserSearchItemDTO> searchRecipientUsersPage(
            Long currentUserId,
            String keyword,
            String roleFilter,
            Long branchId,
            Pageable pageable) {
        List<ChatUserSearchItemDTO> all = searchRecipientUsers(currentUserId, keyword, roleFilter, branchId);
        int total = all.size();
        int start = (int) pageable.getOffset();
        if (start >= total) {
            return new PageImpl<>(List.of(), pageable, total);
        }
        int end = Math.min(start + pageable.getPageSize(), total);
        return new PageImpl<>(all.subList(start, end), pageable, total);
    }

    private Long findExistingConversationIdInMemory(
            List<ChatConversation> allConversations,
            Long currentUserId,
            Long targetUserId,
            String targetRoleCode,
            Long branchId) {
        if (allConversations == null || allConversations.isEmpty()) {
            return null;
        }
        for (ChatConversation c : allConversations) {
            if (c.getStatus() == ChatStatus.CLOSED || c.getUser() == null) {
                continue;
            }
            if ("BENH_NHAN".equals(targetRoleCode)) {
                if (c.getRecipientUser() == null
                        && Objects.equals(c.getUser().getUserId(), targetUserId)
                        && (c.getBranch() == null || Objects.equals(c.getBranch().getBranchId(), branchId))) {
                    return c.getConversationId();
                }
            } else {
                if (c.getRecipientUser() != null) {
                    Long uId = c.getUser().getUserId();
                    Long rId = c.getRecipientUser().getUserId();
                    if ((Objects.equals(uId, currentUserId) && Objects.equals(rId, targetUserId))
                            || (Objects.equals(uId, targetUserId) && Objects.equals(rId, currentUserId))) {
                        return c.getConversationId();
                    }
                }
            }
        }
        return null;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> startOrGetConversationWithRecipient(
            Long currentUserId,
            Long targetUserId,
            Long requestedBranchId) {

        User currentUser = requireActiveUser(currentUserId);
        String currentRole = requireInboxAccess(currentUserId);

        if (targetUserId == null || targetUserId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vui lòng chọn tài khoản người nhận hợp lệ.");
        }
        if (Objects.equals(currentUserId, targetUserId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Không thể tự tạo cuộc hội thoại với chính mình.");
        }

        ChatConversation conversation = resolveOrCreateConversationForRecipient(
                currentUser, currentRole, targetUserId, requestedBranchId
        );
        return getConversationMessages(currentUserId, conversation.getConversationId());
    }

    private ChatConversation resolveOrCreateConversationForRecipient(
            User sender,
            String senderRole,
            Long targetUserId,
            Long requestedBranchId) {

        List<Branch> senderBranches = resolveStaffAllowedBranches(sender.getUserId(), senderRole);
        Set<Long> senderBranchIds = senderBranches.stream()
                .map(Branch::getBranchId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (!"ADMIN".equals(senderRole)) {
            if (senderBranchIds.isEmpty()) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Tài khoản của bạn chưa được phân công cơ sở làm việc nên không thể tạo cuộc hội thoại."
                );
            }
            if (requestedBranchId != null && !senderBranchIds.contains(requestedBranchId)) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Bạn không được phép tạo cuộc hội thoại ở cơ sở khác."
                );
            }
        }

        User targetUser = requireActiveUser(targetUserId);
        String targetRole = resolvePrimaryRoleCode(targetUserId);

        if ("BENH_NHAN".equals(targetRole) && !canHandlePatientMessages(senderRole)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Chỉ Lễ tân, Bác sĩ thuộc cơ sở và Admin mới có quyền tiếp nhận và phản hồi tin nhắn của Bệnh nhân."
            );
        }

        List<Branch> targetBranches = resolveAccountBranches(targetUser, targetRole);
        Branch sharedBranch = null;

        if (requestedBranchId != null) {
            for (Branch tb : targetBranches) {
                if (tb != null && Objects.equals(tb.getBranchId(), requestedBranchId)) {
                    sharedBranch = tb;
                    break;
                }
            }
        } else {
            for (Branch tb : targetBranches) {
                if (tb != null && tb.getBranchId() != null && senderBranchIds.contains(tb.getBranchId())) {
                    sharedBranch = tb;
                    break;
                }
            }
        }

        if (sharedBranch == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Tài khoản người nhận không thuộc cùng cơ sở làm việc với bạn."
            );
        }

        if ("BENH_NHAN".equals(targetRole)) {
            return getOrCreateConversationForInitiator(targetUser, sharedBranch);
        }

        return getOrCreateDirectConversation(sender, targetUser, sharedBranch);
    }

    private void lockUserForUpdate(Long userId) {
        if (userId != null && userId > 0) {
            userRepository.findByIdForUpdate(userId);
        }
    }

    private ChatConversation getOrCreateDirectConversation(User userA, User userB, Branch sharedBranch) {
        Long idA = userA.getUserId();
        Long idB = userB.getUserId();
        if (idA != null && idB != null) {
            long firstLock = Math.min(idA, idB);
            long secondLock = Math.max(idA, idB);
            lockUserForUpdate(firstLock);
            if (secondLock != firstLock) {
                lockUserForUpdate(secondLock);
            }
        }
        List<ChatConversation> existingList = conversationRepository.findActiveDirectConversationsBetweenUsers(
                userA.getUserId(), userB.getUserId()
        );
        if (existingList != null && !existingList.isEmpty()) {
            ChatConversation existing = existingList.get(0);
            if (existing.getConversationId() != null) {
                existing = conversationRepository.findByIdForUpdate(existing.getConversationId()).orElse(existing);
            }
            if (existing.getBranch() == null) {
                existing.setBranch(sharedBranch);
            }
            if (existing.getStatus() == ChatStatus.BOT_HANDLING) {
                existing.setStatus(ChatStatus.STAFF_HANDLING);
            }
            return conversationRepository.save(existing);
        }

        ChatConversation created = new ChatConversation();
        created.setUser(userA);
        created.setRecipientUser(userB);
        created.setBranch(sharedBranch);
        created.setChannel(ChatChannel.WEB_WIDGET);
        created.setStatus(ChatStatus.STAFF_HANDLING);

        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        created.setCreatedAt(now);
        created.setLastMessageAt(now);
        return conversationRepository.save(created);
    }

    // =========================================================================
    // 3. NGỮ CẢNH CHAT, TỔNG TIN CHƯA ĐỌC & KHUNG CHAT NỔI (FLOATING WIDGET)
    // =========================================================================

    /**
     * Đếm tổng số tin nhắn chưa đọc độc lập theo từng tài khoản (sử dụng {@code user_states_json}
     * và {@code read_by_json}, không phụ thuộc hay sửa đổi {@code ChatMessage.isRead}).
     */
    @Override
    @Transactional(readOnly = true)
    public long getTotalUnreadCount(Long currentUserId) {
        if (currentUserId == null || currentUserId <= 0) {
            return 0L;
        }
        User user = requireActiveUser(currentUserId);
        String roleCode = resolvePrimaryRoleCode(currentUserId);

        if ("BENH_NHAN".equals(roleCode)) {
            Branch homeBranch = resolveUserHomeBranch(user, roleCode);
            ChatConversation conv = findActiveConversationForUserAndBranch(user, homeBranch);
            if (conv == null) {
                return 0L;
            }
            Long cid = conv.getConversationId();
            List<ChatMessage> rawMessages = messageRepository.findByConversationIdOrderBySentAtAsc(cid);
            ChatConversationUserStateVO convState = conv.getUserState(currentUserId);

            long count = 0L;
            for (ChatMessage m : rawMessages) {
                if (isMessageUnreadForUser(conv, m, currentUserId, convState, m.getUserState(currentUserId))) {
                    count++;
                }
            }
            return count;
        }

        boolean canHandlePatient = canHandlePatientMessages(roleCode);
        List<Branch> allowedBranches = resolveStaffAllowedBranches(currentUserId, roleCode);
        Set<Long> allowedBranchIds = allowedBranches.stream()
                .map(Branch::getBranchId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (!"ADMIN".equals(roleCode) && allowedBranchIds.isEmpty()) {
            return 0L;
        }

        List<ChatConversation> allConversations = conversationRepository.findAllConversationsWithUserAndBranch();
        if (allConversations == null || allConversations.isEmpty()) {
            return 0L;
        }

        Map<Long, String> userRoleCache = new HashMap<>();
        List<ChatConversation> accessible = new ArrayList<>();
        for (ChatConversation c : allConversations) {
            if (c.getUser() == null) {
                continue;
            }
            Branch convBranch = c.getBranch() != null ? c.getBranch() : c.getUser().getBranch();
            Long convBranchId = convBranch != null ? convBranch.getBranchId() : null;
            if (!"ADMIN".equals(roleCode)) {
                if (convBranchId == null || !allowedBranchIds.contains(convBranchId)) {
                    continue;
                }
            }
            User initiator = c.getUser();
            User recipient = c.getRecipientUser();
            boolean isDirect = recipient != null;
            String initRoleCode = userRoleCache.computeIfAbsent(initiator.getUserId(), this::resolvePrimaryRoleCode);

            if (isDirect) {
                boolean isParticipant = Objects.equals(initiator.getUserId(), currentUserId)
                        || Objects.equals(recipient.getUserId(), currentUserId);
                if (!isParticipant) {
                    continue;
                }
                if (!canHandlePatient) {
                    String recRoleCode = userRoleCache.computeIfAbsent(recipient.getUserId(), this::resolvePrimaryRoleCode);
                    if ("BENH_NHAN".equals(initRoleCode) || "BENH_NHAN".equals(recRoleCode)) {
                        continue;
                    }
                }
            } else {
                if (!canHandlePatient) {
                    continue;
                }
            }
            accessible.add(c);
        }

        if (accessible.isEmpty()) {
            return 0L;
        }

        List<Long> convIds = accessible.stream().map(ChatConversation::getConversationId).toList();
        Map<Long, ChatConversation> convMap = accessible.stream()
                .collect(Collectors.toMap(ChatConversation::getConversationId, c -> c, (a, b) -> a));

        List<ChatMessage> allMessages = messageRepository.findAllByConversationIdsOrderBySentAtAsc(convIds);
        long totalUnread = 0L;
        for (ChatMessage m : allMessages) {
            Long cid = m.getConversation() != null ? m.getConversation().getConversationId() : null;
            ChatConversation conv = cid != null ? convMap.get(cid) : null;
            if (conv != null && isMessageUnreadForUser(
                    conv, m, currentUserId, conv.getUserState(currentUserId), m.getUserState(currentUserId))) {
                totalUnread++;
            }
        }
        return totalUnread;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getUserChatContext(Long userId) {
        User user = requireActiveUser(userId);
        String roleCode = resolvePrimaryRoleCode(userId);
        String roleLabel = toRoleLabel(roleCode);
        String displayName = resolveDisplayName(user);
        boolean isAdmin = "ADMIN".equals(roleCode);
        boolean canAccessInbox = !"BENH_NHAN".equals(roleCode);
        boolean canHandlePatient = canHandlePatientMessages(roleCode);

        Branch homeBranch = resolveUserHomeBranch(user, roleCode);
        List<Map<String, Object>> accessibleBranches = new ArrayList<>();
        if (canAccessInbox) {
            for (Branch b : resolveStaffAllowedBranches(userId, roleCode)) {
                Map<String, Object> bm = new LinkedHashMap<>();
                bm.put("branchId", b.getBranchId());
                bm.put("branchCode", b.getBranchCode());
                bm.put("branchName", b.getBranchName());
                accessibleBranches.add(bm);
            }
        }

        long totalUnreadCount = getTotalUnreadCount(userId);

        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("authenticated", true);
        ctx.put("userId", user.getUserId());
        ctx.put("username", user.getUsername());
        ctx.put("fullName", displayName);
        ctx.put("roleCode", roleCode);
        ctx.put("roleLabel", roleLabel);
        ctx.put("isAdmin", isAdmin);
        ctx.put("canAccessInbox", canAccessInbox);
        ctx.put("canSearchRecipients", canAccessInbox);
        ctx.put("canHandlePatients", canHandlePatient);
        ctx.put("branchId", homeBranch != null ? homeBranch.getBranchId() : null);
        ctx.put("branchCode", homeBranch != null ? homeBranch.getBranchCode() : null);
        ctx.put("branchName", homeBranch != null ? homeBranch.getBranchName() : "Chưa gắn cơ sở");
        ctx.put("accessibleBranches", accessibleBranches);
        ctx.put("totalUnreadCount", totalUnreadCount);
        ctx.put("greetingMessage", GREETING_MESSAGE);
        ctx.put("firstMessageSystemNotice", FIRST_MESSAGE_SYSTEM_NOTICE);
        return ctx;
    }

    @Override
    @Transactional
    public Map<String, Object> getOrInitMyWidgetConversation(Long userId) {
        User user = requireActiveUser(userId);
        String roleCode = resolvePrimaryRoleCode(userId);
        Branch homeBranch = resolveUserHomeBranch(user, roleCode);

        ChatConversation conversation = null;
        List<ChatMessageDTO> messages = List.of();
        long unreadCount = 0L;

        if (homeBranch != null && ("BENH_NHAN".equals(roleCode) || canHandlePatientMessages(roleCode))) {
            conversation = findActiveConversationForUserAndBranch(user, homeBranch);
            if (conversation != null) {
                if (conversation.getStatus() == ChatStatus.BOT_HANDLING) {
                    conversation.setStatus(ChatStatus.STAFF_HANDLING);
                    conversationRepository.save(conversation);
                }
                Long cid = conversation.getConversationId();
                List<ChatMessage> rawMessages = messageRepository.findByConversationIdOrderBySentAtAsc(cid);
                ChatConversationUserStateVO convState = conversation.getUserState(userId);

                messages = mapMessagesToDTOsForViewer(conversation, rawMessages, userId, convState);
                for (ChatMessage m : rawMessages) {
                    if (isMessageUnreadForUser(conversation, m, userId, convState, m.getUserState(userId))) {
                        unreadCount++;
                    }
                }
            }
        }

        long totalUnreadCount = "BENH_NHAN".equals(roleCode) ? unreadCount : getTotalUnreadCount(userId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("userId", user.getUserId());
        result.put("username", user.getUsername());
        result.put("fullName", resolveDisplayName(user));
        result.put("roleCode", roleCode);
        result.put("roleLabel", toRoleLabel(roleCode));
        result.put("canSearchRecipients", !"BENH_NHAN".equals(roleCode));
        result.put("canHandlePatients", canHandlePatientMessages(roleCode) && homeBranch != null);
        result.put("branchId", homeBranch != null ? homeBranch.getBranchId() : null);
        result.put("branchName", homeBranch != null ? homeBranch.getBranchName() : "Chưa gắn cơ sở");
        result.put("conversationId", conversation != null ? conversation.getConversationId() : null);
        result.put("unreadCount", unreadCount);
        result.put("totalUnreadCount", totalUnreadCount);
        result.put("greetingMessage", GREETING_MESSAGE);
        result.put("firstMessageSystemNotice", FIRST_MESSAGE_SYSTEM_NOTICE);
        result.put("messages", messages);
        return result;
    }

    private ChatConversation findActiveConversationForUserAndBranch(User user, Branch branch) {
        List<ChatConversation> activeList = conversationRepository.findActiveByUserIdAndBranchId(
                user.getUserId(), branch.getBranchId()
        );
        if (activeList != null && !activeList.isEmpty()) {
            return activeList.get(0);
        }
        List<ChatConversation> legacyNullBranch = conversationRepository.findActiveByUserIdWithNullBranch(user.getUserId());
        if (legacyNullBranch != null && !legacyNullBranch.isEmpty()) {
            ChatConversation legacy = legacyNullBranch.get(0);
            legacy.setBranch(branch);
            legacy.setStatus(ChatStatus.STAFF_HANDLING);
            return conversationRepository.save(legacy);
        }
        return null;
    }

    private ChatConversation getOrCreateConversationForInitiator(User user, Branch branch) {
        lockUserForUpdate(user.getUserId());
        ChatConversation existing = findActiveConversationForUserAndBranch(user, branch);
        if (existing != null) {
            if (existing.getConversationId() != null) {
                existing = conversationRepository.findByIdForUpdate(existing.getConversationId()).orElse(existing);
            }
            if (existing.getStatus() == ChatStatus.BOT_HANDLING) {
                existing.setStatus(ChatStatus.STAFF_HANDLING);
                existing = conversationRepository.save(existing);
            }
            return existing;
        }

        ChatConversation created = new ChatConversation();
        created.setUser(user);
        created.setRecipientUser(null);
        created.setBranch(branch);
        created.setChannel(ChatChannel.WEB_WIDGET);
        created.setStatus(ChatStatus.STAFF_HANDLING);

        List<PatientProfile> profiles = loadPatientProfilesForUser(user.getUserId());
        if (!profiles.isEmpty()) {
            created.setPatientProfile(profiles.get(0));
        }

        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        created.setCreatedAt(now);
        created.setLastMessageAt(now);
        return conversationRepository.save(created);
    }

    // =========================================================================
    // 4. TÌM KIẾM, LỌC THEO VAI TRÒ & CƠ SỞ TRONG HỘP THƯ (/chat)
    // =========================================================================

    /**
     * Tìm kiếm, lọc theo cơ sở / vai trò / từ khóa / trạng thái chưa đọc và phân trang danh sách hội thoại
     * cho trang Hộp thư ({@code /chat}), tự động ẩn các hội thoại mà người dùng đã xóa ở phía mình
     * nếu chưa phát sinh tin nhắn mới sau mốc {@code clearedAt}.
     */
    @Override
    @Transactional(readOnly = true)
    public Page<ChatConversationDTO> searchInboxConversations(
            Long currentUserId,
            String keyword,
            String initiatorRole,
            Long branchId,
            Boolean unreadOnly,
            Pageable pageable) {

        String currentRole = requireInboxAccess(currentUserId);
        boolean canHandlePatient = canHandlePatientMessages(currentRole);

        List<Branch> allowedBranches = resolveStaffAllowedBranches(currentUserId, currentRole);
        Set<Long> allowedBranchIds = allowedBranches.stream()
                .map(Branch::getBranchId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (!"ADMIN".equals(currentRole)) {
            if (allowedBranchIds.isEmpty()) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Tài khoản của bạn chưa được phân công cơ sở làm việc nên không thể xem hộp thư."
                );
            }
            if (branchId != null && !allowedBranchIds.contains(branchId)) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Bạn chỉ được quyền xem tin nhắn thuộc cơ sở mình được phân công."
                );
            }
        }

        List<ChatConversation> allConversations = conversationRepository.findAllConversationsWithUserAndBranch();
        if (allConversations == null || allConversations.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, 0);
        }

        Map<Long, String> userRoleCache = new HashMap<>();

        List<ChatConversation> branchFiltered = new ArrayList<>();
        for (ChatConversation c : allConversations) {
            if (c.getUser() == null) {
                continue;
            }
            Branch convBranch = c.getBranch();
            if (convBranch == null) {
                convBranch = c.getUser().getBranch();
            }
            Long convBranchId = convBranch != null ? convBranch.getBranchId() : null;

            if ("ADMIN".equals(currentRole)) {
                if (branchId != null && !Objects.equals(convBranchId, branchId)) {
                    continue;
                }
            } else {
                if (convBranchId == null || !allowedBranchIds.contains(convBranchId)) {
                    continue;
                }
                if (branchId != null && !Objects.equals(convBranchId, branchId)) {
                    continue;
                }
            }

            User initiator = c.getUser();
            User recipient = c.getRecipientUser();
            boolean isDirect = recipient != null;
            String initRoleCode = userRoleCache.computeIfAbsent(initiator.getUserId(), this::resolvePrimaryRoleCode);

            if (isDirect) {
                if (!"ADMIN".equals(currentRole)) {
                    boolean isParticipant = Objects.equals(initiator.getUserId(), currentUserId)
                            || Objects.equals(recipient.getUserId(), currentUserId);
                    if (!isParticipant) {
                        continue;
                    }
                }
                if (!canHandlePatient) {
                    String recRoleCode = userRoleCache.computeIfAbsent(recipient.getUserId(), this::resolvePrimaryRoleCode);
                    if ("BENH_NHAN".equals(initRoleCode) || "BENH_NHAN".equals(recRoleCode)) {
                        continue;
                    }
                }
            } else {
                if (!canHandlePatient) {
                    continue;
                }
            }

            branchFiltered.add(c);
        }

        if (branchFiltered.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, 0);
        }

        List<Long> convIds = branchFiltered.stream().map(ChatConversation::getConversationId).toList();

        List<ChatMessage> allMessagesForConvs = messageRepository.findAllByConversationIdsOrderBySentAtAsc(convIds);
        Map<Long, List<ChatMessage>> messagesByConvId = new HashMap<>();
        for (ChatMessage m : allMessagesForConvs) {
            if (m.getSenderType() == SenderType.BOT || m.getConversation() == null) {
                continue;
            }
            Long cid = m.getConversation().getConversationId();
            messagesByConvId.computeIfAbsent(cid, k -> new ArrayList<>()).add(m);
        }

        String cleanKeyword = keyword != null ? keyword.trim().toLowerCase(Locale.ROOT) : "";
        String cleanRoleFilter = initiatorRole != null ? initiatorRole.trim().toUpperCase(Locale.ROOT) : "";
        if ("ALL".equals(cleanRoleFilter) || "TAT_CA".equals(cleanRoleFilter)) {
            cleanRoleFilter = "";
        }

        Map<Long, String> userNameCache = new HashMap<>();

        List<ChatConversationDTO> matchedDTOs = new ArrayList<>();
        for (ChatConversation c : branchFiltered) {
            Long cid = c.getConversationId();
            ChatConversationUserStateVO convState = c.getUserState(currentUserId);
            List<ChatMessage> rawConvMessages = messagesByConvId.getOrDefault(cid, List.of());

            List<ChatMessage> visibleMessages = new ArrayList<>();
            long unreadCount = 0L;
            boolean keywordMatchedInVisibleMessages = false;

            for (ChatMessage m : rawConvMessages) {
                ChatMessageUserStateVO ms = m.getUserState(currentUserId);
                if (isMessageDeletedForUser(m, convState, ms)) {
                    continue;
                }
                visibleMessages.add(m);
                if (isMessageUnreadForUser(c, m, currentUserId, convState, ms)) {
                    unreadCount++;
                }
                if (!cleanKeyword.isEmpty() && !Boolean.TRUE.equals(m.getIsRecalled())
                        && m.getMessageText() != null
                        && m.getMessageText().toLowerCase(Locale.ROOT).contains(cleanKeyword)) {
                    keywordMatchedInVisibleMessages = true;
                }
            }

            // Nếu người dùng đã bấm "Xóa cuộc trò chuyện ở phía tôi" và chưa có tin nhắn mới nào sau thời điểm xóa -> ẩn khỏi danh sách của người dùng này
            if (convState != null && convState.getClearedAt() != null && visibleMessages.isEmpty()) {
                continue;
            }

            User initiator = c.getUser();
            Long initiatorId = initiator.getUserId();
            String initRoleCode = userRoleCache.computeIfAbsent(initiatorId, this::resolvePrimaryRoleCode);
            String initFullName = userNameCache.computeIfAbsent(initiatorId, id -> resolveDisplayName(initiator));
            String initUsername = initiator.getUsername() != null ? initiator.getUsername() : "";
            String initPhone = initiator.getPhoneNumber() != null ? initiator.getPhoneNumber() : "";

            User recipient = c.getRecipientUser();
            boolean isDirect = recipient != null;
            Long recipientId = isDirect ? recipient.getUserId() : null;
            String recRoleCode = isDirect ? userRoleCache.computeIfAbsent(recipientId, this::resolvePrimaryRoleCode) : null;
            String recFullName = isDirect ? userNameCache.computeIfAbsent(recipientId, id -> resolveDisplayName(recipient)) : null;
            String recUsername = isDirect && recipient.getUsername() != null ? recipient.getUsername() : "";
            String recPhone = isDirect && recipient.getPhoneNumber() != null ? recipient.getPhoneNumber() : "";

            boolean currentIsInitiator = isDirect && Objects.equals(initiatorId, currentUserId);
            Long counterpartId = currentIsInitiator ? recipientId : initiatorId;
            String counterpartFullName = currentIsInitiator ? recFullName : initFullName;
            String counterpartUsername = currentIsInitiator ? recUsername : initUsername;
            String counterpartPhone = currentIsInitiator ? recPhone : initPhone;
            String counterpartRoleCode = currentIsInitiator ? recRoleCode : initRoleCode;

            if (!cleanRoleFilter.isEmpty()) {
                boolean roleMatch = cleanRoleFilter.equalsIgnoreCase(initRoleCode)
                        || (isDirect && cleanRoleFilter.equalsIgnoreCase(counterpartRoleCode));
                if (!roleMatch) {
                    continue;
                }
            }

            if (Boolean.TRUE.equals(unreadOnly) && unreadCount <= 0) {
                continue;
            }

            ChatMessage lastMsg = visibleMessages.isEmpty() ? null : visibleMessages.get(visibleMessages.size() - 1);
            String lastMsgText = "";
            if (lastMsg != null) {
                lastMsgText = Boolean.TRUE.equals(lastMsg.getIsRecalled())
                        ? RECALLED_MESSAGE_PLACEHOLDER
                        : (lastMsg.getMessageText() != null ? lastMsg.getMessageText() : "");
            }

            if (!cleanKeyword.isEmpty()) {
                boolean nameMatch = initFullName.toLowerCase(Locale.ROOT).contains(cleanKeyword)
                        || initUsername.toLowerCase(Locale.ROOT).contains(cleanKeyword)
                        || initPhone.toLowerCase(Locale.ROOT).contains(cleanKeyword)
                        || (isDirect && recFullName != null && recFullName.toLowerCase(Locale.ROOT).contains(cleanKeyword))
                        || (isDirect && recUsername.toLowerCase(Locale.ROOT).contains(cleanKeyword))
                        || (isDirect && recPhone.toLowerCase(Locale.ROOT).contains(cleanKeyword))
                        || String.valueOf(c.getConversationId()).contains(cleanKeyword);
                if (!nameMatch && "BENH_NHAN".equals(initRoleCode)) {
                    for (PatientProfile pp : loadPatientProfilesForUser(initiatorId)) {
                        if ((pp.getFullName() != null && pp.getFullName().toLowerCase(Locale.ROOT).contains(cleanKeyword))
                                || (pp.getPatientCode() != null && pp.getPatientCode().toLowerCase(Locale.ROOT).contains(cleanKeyword))
                                || (pp.getPhoneNumber() != null && pp.getPhoneNumber().toLowerCase(Locale.ROOT).contains(cleanKeyword))) {
                            nameMatch = true;
                            break;
                        }
                    }
                }
                if (!nameMatch && !keywordMatchedInVisibleMessages) {
                    continue;
                }
            }

            Branch convBranch = c.getBranch() != null ? c.getBranch() : initiator.getBranch();
            String lastSenderName = null;
            if (lastMsg != null && lastMsg.getSenderId() != null) {
                Long sid = lastMsg.getSenderId();
                lastSenderName = userNameCache.computeIfAbsent(sid, id ->
                        userRepository.findById(id).map(this::resolveDisplayName).orElse("Người dùng #" + id)
                );
            }

            LocalDateTime effectiveLastAt = lastMsg != null && lastMsg.getSentAt() != null
                    ? lastMsg.getSentAt()
                    : (c.getLastMessageAt() != null ? c.getLastMessageAt() : c.getCreatedAt());

            ChatConversationDTO dto = ChatConversationDTO.builder()
                    .conversationId(c.getConversationId())
                    .initiatorUserId(initiatorId)
                    .initiatorUsername(initUsername)
                    .initiatorFullName(initFullName)
                    .initiatorPhone(initPhone)
                    .initiatorRoleCode(initRoleCode)
                    .initiatorRoleLabel(toRoleLabel(initRoleCode))
                    .directConversation(isDirect)
                    .recipientUserId(recipientId)
                    .recipientUsername(recUsername)
                    .recipientFullName(recFullName)
                    .recipientPhone(recPhone)
                    .recipientRoleCode(recRoleCode)
                    .recipientRoleLabel(recRoleCode != null ? toRoleLabel(recRoleCode) : null)
                    .counterpartUserId(counterpartId)
                    .counterpartUsername(counterpartUsername)
                    .counterpartFullName(counterpartFullName)
                    .counterpartPhone(counterpartPhone)
                    .counterpartRoleCode(counterpartRoleCode)
                    .counterpartRoleLabel(toRoleLabel(counterpartRoleCode))
                    .branchId(convBranch != null ? convBranch.getBranchId() : null)
                    .branchCode(convBranch != null ? convBranch.getBranchCode() : null)
                    .branchName(convBranch != null ? convBranch.getBranchName() : "Chưa gắn cơ sở")
                    .status(c.getStatus() != null ? c.getStatus().name() : ChatStatus.STAFF_HANDLING.name())
                    .lastMessageText(lastMsgText)
                    .lastMessageSenderId(lastMsg != null ? lastMsg.getSenderId() : null)
                    .lastMessageSenderName(lastSenderName)
                    .lastMessageAt(effectiveLastAt)
                    .createdAt(c.getCreatedAt())
                    .unreadCount(unreadCount)
                    .unread(unreadCount > 0)
                    .build();

            matchedDTOs.add(dto);
        }

        matchedDTOs.sort((a, b) -> {
            LocalDateTime t1 = a.getLastMessageAt() != null ? a.getLastMessageAt() : LocalDateTime.MIN;
            LocalDateTime t2 = b.getLastMessageAt() != null ? b.getLastMessageAt() : LocalDateTime.MIN;
            int cmp = t2.compareTo(t1);
            if (cmp != 0) {
                return cmp;
            }
            Long id1 = a.getConversationId() != null ? a.getConversationId() : 0L;
            Long id2 = b.getConversationId() != null ? b.getConversationId() : 0L;
            return id2.compareTo(id1);
        });

        int total = matchedDTOs.size();
        int start = (int) pageable.getOffset();
        if (start >= total) {
            return new PageImpl<>(List.of(), pageable, total);
        }
        int end = Math.min(start + pageable.getPageSize(), total);
        return new PageImpl<>(matchedDTOs.subList(start, end), pageable, total);
    }

    // =========================================================================
    // 5. XEM CHI TIẾT TIN NHẮN, GỬI, ĐỌC, SỬA, THU HỒI & XÓA Ở PHÍA TÔI
    // =========================================================================

    /**
     * Xác thực quyền truy cập cuộc hội thoại của tài khoản hiện tại theo đúng cơ sở và vai trò:
     * ADMIN được xem tất cả; Bệnh nhân chỉ xem hội thoại chung do chính mình khởi tạo;
     * nhân viên chỉ xem hội thoại thuộc cơ sở được phân công (hội thoại 1-1 yêu cầu là một trong hai bên tham gia,
     * hội thoại bệnh nhân chỉ cho phép {@code LE_TAN} và {@code BAC_SI}).
     */
    private ChatConversation requireConversationAccess(Long currentUserId, Long conversationId) {
        User currentUser = requireActiveUser(currentUserId);
        ChatConversation conversation = conversationRepository.findByIdWithDetails(conversationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy cuộc hội thoại #" + conversationId));
        return authorizeConversationAccess(currentUser, conversation);
    }

    private ChatConversation requireConversationAccessForUpdate(Long currentUserId, Long conversationId) {
        User currentUser = requireActiveUser(currentUserId);
        ChatConversation conversation = conversationRepository.findByIdForUpdate(conversationId)
                .or(() -> conversationRepository.findByIdWithDetails(conversationId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy cuộc hội thoại #" + conversationId));
        return authorizeConversationAccess(currentUser, conversation);
    }

    private ChatConversation authorizeConversationAccess(User currentUser, ChatConversation conversation) {
        Long currentUserId = currentUser.getUserId();
        String currentRole = resolvePrimaryRoleCode(currentUserId);
        User initiator = conversation.getUser();
        User recipient = conversation.getRecipientUser();

        if ("ADMIN".equals(currentRole)) {
            return conversation;
        }

        if ("BENH_NHAN".equals(currentRole)) {
            if (recipient == null && initiator != null && Objects.equals(initiator.getUserId(), currentUser.getUserId())) {
                return conversation;
            }
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Bạn không có quyền xem hoặc gửi tin nhắn vào cuộc hội thoại của người dùng khác."
            );
        }

        List<Branch> allowedBranches = resolveStaffAllowedBranches(currentUserId, currentRole);
        Set<Long> allowedBranchIds = allowedBranches.stream()
                .map(Branch::getBranchId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Branch convBranch = conversation.getBranch() != null
                ? conversation.getBranch()
                : (initiator != null ? initiator.getBranch() : null);
        Long convBranchId = convBranch != null ? convBranch.getBranchId() : null;

        if (convBranchId == null || !allowedBranchIds.contains(convBranchId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Bạn chỉ được phép xem và trả lời tin nhắn thuộc cơ sở mình được phân công."
            );
        }

        if (recipient != null) {
            boolean isParticipant = (initiator != null && Objects.equals(initiator.getUserId(), currentUserId))
                    || Objects.equals(recipient.getUserId(), currentUserId);
            if (!isParticipant) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Đây là cuộc hội thoại trực tiếp riêng giữa hai tài khoản khác."
                );
            }
            return conversation;
        }

        if (!canHandlePatientMessages(currentRole)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Chỉ Lễ tân, Bác sĩ thuộc cơ sở và Admin mới có quyền tiếp nhận và phản hồi tin nhắn của Bệnh nhân."
            );
        }

        return conversation;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getConversationMessages(Long currentUserId, Long conversationId) {
        ChatConversation conversation = requireConversationAccess(currentUserId, conversationId);
        List<ChatMessage> rawMessages = messageRepository.findByConversationIdOrderBySentAtAsc(conversationId);

        ChatConversationUserStateVO convState = conversation.getUserState(currentUserId);

        List<ChatMessageDTO> messageDTOs = mapMessagesToDTOsForViewer(
                conversation, rawMessages, currentUserId, convState
        );

        User initiator = conversation.getUser();
        String initiatorRoleCode = initiator != null ? resolvePrimaryRoleCode(initiator.getUserId()) : "BENH_NHAN";
        String initiatorFullName = initiator != null ? resolveDisplayName(initiator) : "Người dùng";

        User recipient = conversation.getRecipientUser();
        boolean isDirect = recipient != null;
        String recipientRoleCode = isDirect ? resolvePrimaryRoleCode(recipient.getUserId()) : null;
        String recipientFullName = isDirect ? resolveDisplayName(recipient) : null;

        boolean currentIsInitiator = isDirect && initiator != null && Objects.equals(initiator.getUserId(), currentUserId);
        User counterpart = currentIsInitiator ? recipient : initiator;
        String counterpartRoleCode = currentIsInitiator ? recipientRoleCode : initiatorRoleCode;
        String counterpartFullName = currentIsInitiator ? recipientFullName : initiatorFullName;

        Branch branch = conversation.getBranch() != null
                ? conversation.getBranch()
                : (initiator != null ? initiator.getBranch() : null);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("conversationId", conversation.getConversationId());
        response.put("directConversation", isDirect);
        response.put("status", conversation.getStatus() != null ? conversation.getStatus().name() : ChatStatus.STAFF_HANDLING.name());
        response.put("branchId", branch != null ? branch.getBranchId() : null);
        response.put("branchName", branch != null ? branch.getBranchName() : "Chưa gắn cơ sở");
        response.put("initiatorUserId", initiator != null ? initiator.getUserId() : null);
        response.put("initiatorUsername", initiator != null ? initiator.getUsername() : null);
        response.put("initiatorFullName", initiatorFullName);
        response.put("initiatorPhone", initiator != null ? initiator.getPhoneNumber() : null);
        response.put("initiatorRoleCode", initiatorRoleCode);
        response.put("initiatorRoleLabel", toRoleLabel(initiatorRoleCode));
        response.put("recipientUserId", isDirect ? recipient.getUserId() : null);
        response.put("recipientUsername", isDirect ? recipient.getUsername() : null);
        response.put("recipientFullName", recipientFullName);
        response.put("recipientPhone", isDirect ? recipient.getPhoneNumber() : null);
        response.put("recipientRoleCode", recipientRoleCode);
        response.put("recipientRoleLabel", recipientRoleCode != null ? toRoleLabel(recipientRoleCode) : null);
        response.put("counterpartUserId", counterpart != null ? counterpart.getUserId() : null);
        response.put("counterpartUsername", counterpart != null ? counterpart.getUsername() : null);
        response.put("counterpartFullName", counterpartFullName);
        response.put("counterpartPhone", counterpart != null ? counterpart.getPhoneNumber() : null);
        response.put("counterpartRoleCode", counterpartRoleCode);
        response.put("counterpartRoleLabel", counterpartRoleCode != null ? toRoleLabel(counterpartRoleCode) : "Bệnh nhân");
        response.put("messages", messageDTOs);
        return response;
    }

    /**
     * Lưu tin nhắn mới vào MySQL (chống trùng theo {@code clientMessageId} trong {@code recentClientMessages}),
     * ghi nhận trạng thái đã đọc cho chính người gửi vào {@code read_by_json} và trả về
     * {@link ChatMessageDTO} với {@code eventType = "NEW"} để phát realtime qua STOMP.
     */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ChatMessageDTO sendMessage(Long currentUserId, ChatSendRequestDTO request) {
        User sender = requireActiveUser(currentUserId);
        if (request == null || request.getMessageText() == null || request.getMessageText().trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nội dung tin nhắn không được để trống.");
        }

        String trimmedText = request.getMessageText().trim();
        if (trimmedText.length() > MAX_MESSAGE_LENGTH) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Nội dung tin nhắn vượt quá giới hạn cho phép (" + MAX_MESSAGE_LENGTH + " ký tự)."
            );
        }

        String clientMessageId = request.getClientMessageId() != null ? request.getClientMessageId().trim() : null;
        String dedupKey = (clientMessageId != null && !clientMessageId.isEmpty())
                ? (currentUserId + ":" + clientMessageId)
                : null;
        if (dedupKey != null) {
            ChatMessageDTO cached = recentClientMessages.get(dedupKey);
            if (cached != null) {
                return cached;
            }
        }

        String senderRoleCode = resolvePrimaryRoleCode(currentUserId);
        String senderRoleLabel = toRoleLabel(senderRoleCode);
        String senderFullName = resolveDisplayName(sender);

        ChatConversation conversation;
        if (request.getConversationId() != null && request.getConversationId() > 0) {
            conversation = requireConversationAccessForUpdate(currentUserId, request.getConversationId());
            if (conversation.getStatus() == ChatStatus.CLOSED || conversation.getStatus() == ChatStatus.BOT_HANDLING) {
                conversation.setStatus(ChatStatus.STAFF_HANDLING);
            }
            if (conversation.getBranch() == null) {
                User initiator = conversation.getUser() != null ? conversation.getUser() : sender;
                String initRole = resolvePrimaryRoleCode(initiator.getUserId());
                Branch fallbackBranch = resolveUserHomeBranch(initiator, initRole);
                if (fallbackBranch != null) {
                    conversation.setBranch(fallbackBranch);
                }
            }
        } else if (request.getRecipientUserId() != null && request.getRecipientUserId() > 0) {
            if ("BENH_NHAN".equals(senderRoleCode)) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Bệnh nhân chỉ được phép gửi tin nhắn tới hộp thư chung của cơ sở, không chọn người nhận cụ thể."
                );
            }
            conversation = resolveOrCreateConversationForRecipient(sender, senderRoleCode, request.getRecipientUserId(), null);
        } else {
            if (!"BENH_NHAN".equals(senderRoleCode) && !canHandlePatientMessages(senderRoleCode)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Vui lòng bấm 'Tìm người nhận' để chọn tài khoản trong cùng cơ sở mà bạn muốn gửi tin nhắn."
                );
            }
            Branch homeBranch = resolveUserHomeBranch(sender, senderRoleCode);
            if (homeBranch == null) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Tài khoản của bạn chưa được phân công cơ sở làm việc."
                );
            }
            conversation = getOrCreateConversationForInitiator(sender, homeBranch);
        }

        // Double-check sau khi đã giữ khóa PESSIMISTIC_WRITE trên hội thoại/người dùng để chống gửi trùng đồng thời
        if (dedupKey != null) {
            ChatMessageDTO cachedAfterLock = recentClientMessages.get(dedupKey);
            if (cachedAfterLock != null) {
                return cachedAfterLock;
            }
        }

        long existingMessageCount = messageRepository.countByConversation_ConversationId(conversation.getConversationId());
        User initiator = conversation.getUser() != null ? conversation.getUser() : sender;
        User recipient = conversation.getRecipientUser();
        boolean isDirect = recipient != null;
        boolean isInitiatorSending = Objects.equals(initiator.getUserId(), sender.getUserId());
        boolean isFirstMessage = !isDirect && existingMessageCount == 0 && isInitiatorSending;

        SenderType senderType = "BENH_NHAN".equals(senderRoleCode) ? SenderType.PATIENT : SenderType.STAFF;

        if (!isInitiatorSending && !isDirect) {
            staffProfileRepository.findByUser_UserId(sender.getUserId())
                    .ifPresent(conversation::setAssignedStaff);
        }

        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        conversation.setLastMessageAt(now);
        conversation.setStatus(ChatStatus.STAFF_HANDLING);
        conversationRepository.save(conversation);

        ChatMessage message = new ChatMessage();
        message.setConversation(conversation);
        message.setSenderType(senderType);
        message.setSenderId(sender.getUserId());
        message.setMessageText(trimmedText);
        message.setIsRead(false);
        message.setIsEdited(false);
        message.setIsRecalled(false);
        message.setSentAt(now);
        // Ghi nhận trạng thái đã đọc cho chính người gửi đối với tin nhắn vừa tạo
        message.putUserState(sender.getUserId(), ChatMessageUserStateVO.builder()
                .isRead(true)
                .readAt(now)
                .isDeleted(false)
                .build());
        ChatMessage savedMessage = messageRepository.save(message);

        String initiatorRoleCode = resolvePrimaryRoleCode(initiator.getUserId());
        String recipientRoleCode = isDirect ? resolvePrimaryRoleCode(recipient.getUserId()) : null;
        Branch convBranch = conversation.getBranch();

        ChatMessageDTO dto = ChatMessageDTO.builder()
                .messageId(savedMessage.getMessageId())
                .conversationId(conversation.getConversationId())
                .branchId(convBranch != null ? convBranch.getBranchId() : null)
                .branchName(convBranch != null ? convBranch.getBranchName() : "Chưa gắn cơ sở")
                .senderId(sender.getUserId())
                .senderUsername(sender.getUsername())
                .senderFullName(senderFullName)
                .senderRoleCode(senderRoleCode)
                .senderRoleLabel(senderRoleLabel)
                .senderType(senderType.name())
                .initiatorUserId(initiator.getUserId())
                .initiatorUsername(initiator.getUsername())
                .initiatorFullName(resolveDisplayName(initiator))
                .initiatorRoleCode(initiatorRoleCode)
                .initiatorRoleLabel(toRoleLabel(initiatorRoleCode))
                .directConversation(isDirect)
                .recipientUserId(isDirect ? recipient.getUserId() : null)
                .recipientUsername(isDirect ? recipient.getUsername() : null)
                .recipientFullName(isDirect ? resolveDisplayName(recipient) : null)
                .recipientRoleCode(recipientRoleCode)
                .recipientRoleLabel(recipientRoleCode != null ? toRoleLabel(recipientRoleCode) : null)
                .messageText(savedMessage.getMessageText())
                .isRead(false)
                .sentAt(savedMessage.getSentAt() != null ? savedMessage.getSentAt() : now)
                .isEdited(false)
                .isRecalled(false)
                .canEditOrRecall(true)
                .eventType("NEW")
                .clientMessageId(clientMessageId)
                .firstMessageInConversation(isFirstMessage)
                .systemNotice(isFirstMessage ? FIRST_MESSAGE_SYSTEM_NOTICE : null)
                .build();

        if (dedupKey != null) {
            recentClientMessages.put(dedupKey, dto);
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                final String keyToClean = dedupKey;
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {
                        if (status != STATUS_COMMITTED) {
                            recentClientMessages.remove(keyToClean);
                        }
                    }
                });
            }
        }

        return dto;
    }

    private void updateRecentClientMessageCache(ChatMessageDTO updatedDto) {
        if (updatedDto == null || updatedDto.getMessageId() == null) {
            return;
        }
        synchronized (recentClientMessages) {
            for (Map.Entry<String, ChatMessageDTO> entry : recentClientMessages.entrySet()) {
                ChatMessageDTO existing = entry.getValue();
                if (existing != null && Objects.equals(existing.getMessageId(), updatedDto.getMessageId())) {
                    updatedDto.setClientMessageId(existing.getClientMessageId());
                    entry.setValue(updatedDto);
                }
            }
        }
    }

    /**
     * Đánh dấu cuộc hội thoại là đã đọc chỉ riêng cho tài khoản {@code currentUserId} bằng cách cập nhật
     * {@code read_by_json} trên tin nhắn và mốc {@code lastReadAt}/{@code lastReadMessageId} trong {@code user_states_json} của cuộc hội thoại
     * (không thay đổi {@code ChatMessage.isRead} để không ảnh hưởng tới trạng thái chưa đọc của nhân viên khác).
     */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> markConversationAsRead(Long currentUserId, Long conversationId) {
        ChatConversation conversation = requireConversationAccessForUpdate(currentUserId, conversationId);
        List<ChatMessage> rawMessages = messageRepository.findByConversationIdOrderBySentAtAsc(conversationId);

        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        LocalDateTime maxReadAt = now;
        long maxMessageId = 0L;
        for (ChatMessage m : rawMessages) {
            if (m.getSentAt() != null && m.getSentAt().isAfter(maxReadAt)) {
                maxReadAt = m.getSentAt();
            }
            if (m.getMessageId() != null && m.getMessageId() > maxMessageId) {
                maxMessageId = m.getMessageId();
            }
        }

        ChatConversationUserStateVO convState = conversation.getUserState(currentUserId);
        if (convState == null) {
            convState = new ChatConversationUserStateVO();
        }

        int updatedCount = 0;
        List<ChatMessage> toSave = new ArrayList<>();
        for (ChatMessage m : rawMessages) {
            ChatMessageUserStateVO ms = m.getUserState(currentUserId);
            if (isMessageUnreadForUser(conversation, m, currentUserId, convState, ms)) {
                if (ms == null) {
                    ms = new ChatMessageUserStateVO();
                    ms.setIsDeleted(false);
                }
                ms.setIsRead(true);
                ms.setReadAt(now);
                m.putUserState(currentUserId, ms);
                toSave.add(m);
                updatedCount++;
            }
        }

        if (!toSave.isEmpty()) {
            messageRepository.saveAll(toSave);
        }

        convState.setLastReadAt(maxReadAt);
        convState.setLastReadMessageId(maxMessageId);
        conversation.putUserState(currentUserId, convState);
        conversationRepository.save(conversation);

        long totalUnreadCount = getTotalUnreadCount(currentUserId);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("conversationId", conversationId);
        res.put("updatedCount", updatedCount);
        res.put("unreadCount", 0);
        res.put("totalUnreadCount", totalUnreadCount);
        return res;
    }

    /**
     * Chỉnh sửa nội dung tin nhắn chính chủ trong cửa sổ 10 phút kể từ lúc gửi; trả về DTO mang {@code eventType = "EDIT"}
     * để controller phát cập nhật realtime tới các bên liên quan.
     */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ChatMessageDTO editMessage(Long currentUserId, Long messageId, String newMessageText) {
        requireActiveUser(currentUserId);
        if (messageId == null || messageId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mã tin nhắn không hợp lệ.");
        }
        if (newMessageText == null || newMessageText.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nội dung tin nhắn chỉnh sửa không được để trống.");
        }
        String trimmed = newMessageText.trim();
        if (trimmed.length() > MAX_MESSAGE_LENGTH) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Nội dung tin nhắn vượt quá giới hạn cho phép (" + MAX_MESSAGE_LENGTH + " ký tự)."
            );
        }

        Optional<Long> lockedConvIdOpt = messageRepository.findConversationIdByMessageId(messageId);
        ChatConversation conversation = null;
        if (lockedConvIdOpt.isPresent()) {
            conversation = requireConversationAccessForUpdate(currentUserId, lockedConvIdOpt.get());
        }
        ChatMessage message = messageRepository.findByIdWithConversation(messageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy tin nhắn #" + messageId));
        if (conversation == null) {
            conversation = requireConversationAccessForUpdate(currentUserId, message.getConversation().getConversationId());
        }

        if (!Objects.equals(message.getSenderId(), currentUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn chỉ được phép chỉnh sửa tin nhắn do chính mình gửi.");
        }
        if (Boolean.TRUE.equals(message.getIsRecalled())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Không thể chỉnh sửa tin nhắn đã bị thu hồi.");
        }
        if (!isWithinEditRecallWindow(message)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Đã quá thời hạn " + EDIT_RECALL_WINDOW_MINUTES + " phút kể từ khi gửi, không thể chỉnh sửa tin nhắn này."
            );
        }

        message.setMessageText(trimmed);
        message.setIsEdited(true);
        message.setEditedAt(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
        ChatMessage saved = messageRepository.save(message);

        ChatMessageDTO dto = toSingleMessageDTO(conversation, saved, currentUserId);
        dto.setEventType("EDIT");
        updateRecentClientMessageCache(dto);
        return dto;
    }

    /**
     * Thu hồi tin nhắn chính chủ trong cửa sổ 10 phút (đặt {@code isRecalled = true}, {@code recalledAt = now});
     * trả về DTO mang {@code eventType = "RECALL"} và nội dung thay thế {@link #RECALLED_MESSAGE_PLACEHOLDER}.
     */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ChatMessageDTO recallMessage(Long currentUserId, Long messageId) {
        requireActiveUser(currentUserId);
        if (messageId == null || messageId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mã tin nhắn không hợp lệ.");
        }

        Optional<Long> lockedConvIdOpt = messageRepository.findConversationIdByMessageId(messageId);
        ChatConversation conversation = null;
        if (lockedConvIdOpt.isPresent()) {
            conversation = requireConversationAccessForUpdate(currentUserId, lockedConvIdOpt.get());
        }
        ChatMessage message = messageRepository.findByIdWithConversation(messageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy tin nhắn #" + messageId));
        if (conversation == null) {
            conversation = requireConversationAccessForUpdate(currentUserId, message.getConversation().getConversationId());
        }

        if (!Objects.equals(message.getSenderId(), currentUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn chỉ được phép thu hồi tin nhắn do chính mình gửi.");
        }
        if (Boolean.TRUE.equals(message.getIsRecalled())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tin nhắn này đã được thu hồi trước đó.");
        }
        if (!isWithinEditRecallWindow(message)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Đã quá thời hạn " + EDIT_RECALL_WINDOW_MINUTES + " phút kể từ khi gửi, không thể thu hồi tin nhắn này."
            );
        }

        message.setIsRecalled(true);
        message.setRecalledAt(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
        ChatMessage saved = messageRepository.save(message);

        ChatMessageDTO dto = toSingleMessageDTO(conversation, saved, currentUserId);
        dto.setEventType("RECALL");
        updateRecentClientMessageCache(dto);
        return dto;
    }

    /**
     * Xóa (ẩn) một tin nhắn chỉ ở phía tài khoản {@code currentUserId} bằng cách đặt {@code isDeleted = true}
     * trong {@code read_by_json}, không ảnh hưởng tới dữ liệu hiển thị của các tài khoản khác.
     */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> deleteMessageForUser(Long currentUserId, Long messageId) {
        requireActiveUser(currentUserId);
        if (messageId == null || messageId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mã tin nhắn không hợp lệ.");
        }

        Optional<Long> lockedConvIdOpt = messageRepository.findConversationIdByMessageId(messageId);
        if (lockedConvIdOpt.isPresent()) {
            requireConversationAccessForUpdate(currentUserId, lockedConvIdOpt.get());
        }
        ChatMessage message = messageRepository.findByIdWithConversation(messageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy tin nhắn #" + messageId));
        Long conversationId = message.getConversation().getConversationId();
        if (lockedConvIdOpt.isEmpty()) {
            requireConversationAccessForUpdate(currentUserId, conversationId);
        }

        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        ChatMessageUserStateVO state = message.getUserState(currentUserId);
        if (state == null) {
            state = new ChatMessageUserStateVO();
        }
        state.setIsDeleted(true);
        state.setDeletedAt(now);
        state.setIsRead(true);
        if (state.getReadAt() == null) {
            state.setReadAt(now);
        }
        message.putUserState(currentUserId, state);
        messageRepository.save(message);

        long totalUnreadCount = getTotalUnreadCount(currentUserId);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("messageId", messageId);
        res.put("conversationId", conversationId);
        res.put("deletedForUserId", currentUserId);
        res.put("totalUnreadCount", totalUnreadCount);
        return res;
    }

    /**
     * Xóa (ẩn) toàn bộ cuộc hội thoại đến thời điểm hiện tại chỉ ở phía tài khoản {@code currentUserId}
     * bằng cách cập nhật mốc {@code clearedAt}/{@code clearedMessageId} và {@code lastReadAt}/{@code lastReadMessageId} trong {@code user_states_json}.
     */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Map<String, Object> deleteConversationForUser(Long currentUserId, Long conversationId) {
        requireActiveUser(currentUserId);
        if (conversationId == null || conversationId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mã cuộc hội thoại không hợp lệ.");
        }
        ChatConversation conversation = requireConversationAccessForUpdate(currentUserId, conversationId);

        List<ChatMessage> rawMessages = messageRepository.findByConversationIdOrderBySentAtAsc(conversationId);
        LocalDateTime clearMark = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        long maxMessageId = 0L;
        for (ChatMessage m : rawMessages) {
            if (m.getSentAt() != null && m.getSentAt().isAfter(clearMark)) {
                clearMark = m.getSentAt();
            }
            if (m.getMessageId() != null && m.getMessageId() > maxMessageId) {
                maxMessageId = m.getMessageId();
            }
        }

        ChatConversationUserStateVO convState = conversation.getUserState(currentUserId);
        if (convState == null) {
            convState = new ChatConversationUserStateVO();
        }
        convState.setClearedAt(clearMark);
        convState.setClearedMessageId(maxMessageId);
        convState.setLastReadAt(clearMark);
        convState.setLastReadMessageId(maxMessageId);
        conversation.putUserState(currentUserId, convState);
        conversationRepository.save(conversation);

        long totalUnreadCount = getTotalUnreadCount(currentUserId);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("conversationId", conversationId);
        res.put("deletedForUserId", currentUserId);
        res.put("totalUnreadCount", totalUnreadCount);
        return res;
    }

    private ChatMessageDTO toSingleMessageDTO(ChatConversation conversation, ChatMessage m, Long viewerUserId) {
        List<ChatMessageDTO> list = mapMessagesToDTOsForViewer(
                conversation, List.of(m), viewerUserId, null
        );
        return list.isEmpty() ? null : list.get(0);
    }

    private List<ChatMessageDTO> mapMessagesToDTOsForViewer(
            ChatConversation conversation,
            List<ChatMessage> rawMessages,
            Long viewerUserId,
            ChatConversationUserStateVO convState) {
        if (rawMessages == null || rawMessages.isEmpty()) {
            return List.of();
        }

        User initiator = conversation.getUser();
        Long initiatorId = initiator != null ? initiator.getUserId() : null;
        String initiatorUsername = initiator != null ? initiator.getUsername() : null;
        String initiatorFullName = initiator != null ? resolveDisplayName(initiator) : "Người dùng";
        String initiatorRoleCode = initiatorId != null ? resolvePrimaryRoleCode(initiatorId) : "BENH_NHAN";
        String initiatorRoleLabel = toRoleLabel(initiatorRoleCode);

        User recipient = conversation.getRecipientUser();
        boolean isDirect = recipient != null;
        Long recipientId = isDirect ? recipient.getUserId() : null;
        String recipientUsername = isDirect ? recipient.getUsername() : null;
        String recipientFullName = isDirect ? resolveDisplayName(recipient) : null;
        String recipientRoleCode = isDirect ? resolvePrimaryRoleCode(recipientId) : null;
        String recipientRoleLabel = recipientRoleCode != null ? toRoleLabel(recipientRoleCode) : null;

        Branch branch = conversation.getBranch() != null
                ? conversation.getBranch()
                : (initiator != null ? initiator.getBranch() : null);
        Long branchId = branch != null ? branch.getBranchId() : null;
        String branchName = branch != null ? branch.getBranchName() : "Chưa gắn cơ sở";

        Map<Long, User> userCache = new HashMap<>();
        if (initiator != null && initiatorId != null) {
            userCache.put(initiatorId, initiator);
        }
        if (recipient != null && recipientId != null) {
            userCache.put(recipientId, recipient);
        }
        Map<Long, String> nameCache = new HashMap<>();
        Map<Long, String> roleCache = new HashMap<>();
        if (initiatorId != null) {
            nameCache.put(initiatorId, initiatorFullName);
            roleCache.put(initiatorId, initiatorRoleCode);
        }
        if (recipientId != null) {
            nameCache.put(recipientId, recipientFullName);
            roleCache.put(recipientId, recipientRoleCode);
        }

        List<ChatMessageDTO> result = new ArrayList<>(rawMessages.size());
        boolean firstInitiatorMsgMarked = false;

        for (ChatMessage m : rawMessages) {
            if (m.getSenderType() == SenderType.BOT) {
                continue;
            }
            ChatMessageUserStateVO ms = viewerUserId != null ? m.getUserState(viewerUserId) : null;
            if (isMessageDeletedForUser(m, convState, ms)) {
                continue;
            }

            Long sid = m.getSenderId() != null ? m.getSenderId() : initiatorId;
            User senderUser = sid != null
                    ? userCache.computeIfAbsent(sid, id -> userRepository.findById(id).orElse(null))
                    : null;

            String sFullName = sid != null
                    ? nameCache.computeIfAbsent(sid, id -> senderUser != null ? resolveDisplayName(senderUser) : "Người dùng #" + id)
                    : "Người dùng";
            String sRoleCode = sid != null
                    ? roleCache.computeIfAbsent(sid, this::resolvePrimaryRoleCode)
                    : "BENH_NHAN";
            String sUsername = senderUser != null ? senderUser.getUsername() : "";

            boolean isFirstInitiatorMsg = false;
            if (!isDirect && !firstInitiatorMsgMarked && Objects.equals(sid, initiatorId)) {
                firstInitiatorMsgMarked = true;
                isFirstInitiatorMsg = true;
            }

            boolean recalled = Boolean.TRUE.equals(m.getIsRecalled());
            boolean edited = Boolean.TRUE.equals(m.getIsEdited()) && !recalled;
            boolean canModify = viewerUserId != null
                    && Objects.equals(sid, viewerUserId)
                    && isWithinEditRecallWindow(m);

            boolean isUnreadForViewer = viewerUserId != null
                    && isMessageUnreadForUser(conversation, m, viewerUserId, convState, ms);

            result.add(ChatMessageDTO.builder()
                    .messageId(m.getMessageId())
                    .conversationId(conversation.getConversationId())
                    .branchId(branchId)
                    .branchName(branchName)
                    .senderId(sid)
                    .senderUsername(sUsername)
                    .senderFullName(sFullName)
                    .senderRoleCode(sRoleCode)
                    .senderRoleLabel(toRoleLabel(sRoleCode))
                    .senderType(m.getSenderType() != null ? m.getSenderType().name() : SenderType.PATIENT.name())
                    .initiatorUserId(initiatorId)
                    .initiatorUsername(initiatorUsername)
                    .initiatorFullName(initiatorFullName)
                    .initiatorRoleCode(initiatorRoleCode)
                    .initiatorRoleLabel(initiatorRoleLabel)
                    .directConversation(isDirect)
                    .recipientUserId(recipientId)
                    .recipientUsername(recipientUsername)
                    .recipientFullName(recipientFullName)
                    .recipientRoleCode(recipientRoleCode)
                    .recipientRoleLabel(recipientRoleLabel)
                    .messageText(recalled ? RECALLED_MESSAGE_PLACEHOLDER : m.getMessageText())
                    .isRead(!isUnreadForViewer)
                    .sentAt(m.getSentAt())
                    .isEdited(edited)
                    .editedAt(m.getEditedAt())
                    .isRecalled(recalled)
                    .recalledAt(m.getRecalledAt())
                    .canEditOrRecall(canModify)
                    .eventType("NEW")
                    .firstMessageInConversation(isFirstInitiatorMsg)
                    .systemNotice(isFirstInitiatorMsg ? FIRST_MESSAGE_SYSTEM_NOTICE : null)
                    .build());
        }

        return result;
    }
}
