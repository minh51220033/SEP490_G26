package com.cvdcms.entity;

import com.cvdcms.entity.enums.SenderType;
import com.cvdcms.entity.vo.ChatMessageAttachmentVO;
import com.cvdcms.entity.vo.ChatMessageUserStateVO;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Entity
@Table(name = "chat_messages")
@Getter
@Setter
@NoArgsConstructor
public class ChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "message_id")
    private Long messageId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false)
    private ChatConversation conversation;

    @Enumerated(EnumType.STRING)
    @Column(name = "sender_type", nullable = false, length = 20)
    private SenderType senderType;

    @Column(name = "sender_id")
    private Long senderId;

    @Column(name = "message_text", nullable = false, columnDefinition = "TEXT")
    private String messageText;

    @Column(name = "is_read", nullable = false)
    private Boolean isRead = false;

    @Column(name = "is_edited")
    private Boolean isEdited = false;

    @Column(name = "edited_at")
    private LocalDateTime editedAt;

    @Column(name = "is_recalled")
    private Boolean isRecalled = false;

    @Column(name = "recalled_at")
    private LocalDateTime recalledAt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "attachments_json", columnDefinition = "json")
    private List<ChatMessageAttachmentVO> attachments = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "read_by_json", columnDefinition = "json")
    private Map<String, ChatMessageUserStateVO> readBy = new LinkedHashMap<>();

    @CreationTimestamp
    @Column(name = "sent_at", nullable = false, updatable = false)
    private LocalDateTime sentAt;

    public ChatMessageUserStateVO getUserState(Long userId) {
        if (userId == null || readBy == null) {
            return null;
        }
        return readBy.get(String.valueOf(userId));
    }

    public void putUserState(Long userId, ChatMessageUserStateVO state) {
        if (userId == null) {
            return;
        }
        if (readBy == null) {
            readBy = new LinkedHashMap<>();
        }
        readBy.put(String.valueOf(userId), state);
    }
}
