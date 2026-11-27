package com.yaz.youthconnect.content;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import org.hibernate.annotations.Formula;

import com.yaz.youthconnect.common.Activatable;
import com.yaz.youthconnect.common.BaseEntity;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.KnowledgeBaseTopic. */
@Getter
@Setter
@Entity
@Table(name = "knowledge_base_topic")
public class KnowledgeBaseTopic extends BaseEntity implements Activatable {

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private KnowledgeBaseCategory category;

    @Column(nullable = false)
    private boolean isActive = true;

    /** Read-only count, like the serializer's obj.<related>.count(). */
    @Formula("(select count(*) from knowledge_base_topic_like l where l.topic_id = id)")
    private long totalLikes;
}
