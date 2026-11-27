package com.yaz.youthconnect.chat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.yaz.youthconnect.common.BaseEntity;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.ChatMessage. */
@Getter
@Setter
@Entity
@Table(name = "chat_message")
public class ChatMessage extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "chat_id", nullable = false)
    private Chat chat;

    /** user, assistant or system. */
    @Column(nullable = false, length = 10)
    private String role;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    /** True if content was filtered/modified. */
    @Column(nullable = false)
    private boolean isFiltered = false;

    @Column(columnDefinition = "TEXT")
    private String originalContent;

    /** Token usage for cost monitoring. */
    @Column(nullable = false)
    private int tokensUsed = 0;
}
