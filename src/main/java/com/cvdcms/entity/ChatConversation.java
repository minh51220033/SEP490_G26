package com.cvdcms.entity;

import com.cvdcms.entity.enums.ChatChannel;
import com.cvdcms.entity.enums.ChatStatus;
import com.cvdcms.entity.vo.ChatConversationUserStateVO;
import com.cvdcms.entity.vo.ChatHandoverLogVO;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "chat_conversations")
@Getter
@Setter
@NoArgsConstructor
public class ChatConversation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "conversation_id")
    private Long conversationId;

    @Column(name = "conversation_code", length = 40)
    private String conversationCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "profile_id")
    private PatientProfile patientProfile;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    /**
     * Người nhận cụ thể trong cuộc hội thoại trực tiếp giữa các nhân viên / Admin trong cùng cơ sở.
     * Nếu null: đây là cuộc hội thoại chung của người dùng gửi tới hộp thư cơ sở.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recipient_user_id")
    private User recipientUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "branch_id")
    private Branch branch;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 20)
    private ChatChannel channel = ChatChannel.WEB_WIDGET;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ChatStatus status = ChatStatus.STAFF_HANDLING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_staff_id")
    private StaffProfile assignedStaff;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "user_states_json", columnDefinition = "json")
    private Map<String, ChatConversationUserStateVO> userStates = new LinkedHashMap<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "handover_logs_json", columnDefinition = "json")
    private List<ChatHandoverLogVO> handoverLogs = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "last_message_at", nullable = false)
    private LocalDateTime lastMessageAt;

    @PrePersist
    protected void onCreate() {
        if (conversationCode == null || conversationCode.isBlank()) {
            conversationCode = "CHAT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        }
    }

    public ChatConversationUserStateVO getUserState(Long userId) {
        if (userId == null || userStates == null) {
            return null;
        }
        return userStates.get(String.valueOf(userId));
    }

    public void putUserState(Long userId, ChatConversationUserStateVO state) {
        if (userId == null) {
            return;
        }
        if (userStates == null) {
            userStates = new LinkedHashMap<>();
        }
        userStates.put(String.valueOf(userId), state);
    }
}
