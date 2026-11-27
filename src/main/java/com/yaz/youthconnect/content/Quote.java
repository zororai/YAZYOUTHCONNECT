package com.yaz.youthconnect.content;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.hibernate.annotations.Formula;

import com.yaz.youthconnect.common.Activatable;
import com.yaz.youthconnect.common.BaseEntity;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.Quote. */
@Getter
@Setter
@Entity
@Table(name = "quote")
public class Quote extends BaseEntity implements Activatable {

    @Column(nullable = false, columnDefinition = "TEXT")
    private String text;

    private String author;

    @Column(nullable = false)
    private boolean isActive = true;

    /** Read-only count, like the serializer's obj.<related>.count(). */
    @Formula("(select count(*) from quote_like l where l.quote_id = id)")
    private long totalLikes;
}
