package com.yaz.youthconnect.content;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import com.yaz.youthconnect.common.BaseEntity;
import com.yaz.youthconnect.users.User;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.KnowledgeBaseTopicLike. */
@Getter
@Setter
@Entity
@Table(name = "knowledge_base_topic_like",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "topic_id"}))
public class KnowledgeBaseTopicLike extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "topic_id", nullable = false)
    private KnowledgeBaseTopic topic;
}
