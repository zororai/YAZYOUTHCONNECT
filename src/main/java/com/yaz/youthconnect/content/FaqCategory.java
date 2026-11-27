package com.yaz.youthconnect.content;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.hibernate.annotations.Formula;

import com.yaz.youthconnect.common.Activatable;
import com.yaz.youthconnect.common.BaseEntity;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.FAQCategory. */
@Getter
@Setter
@Entity
@Table(name = "faq_category")
public class FaqCategory extends BaseEntity implements Activatable {

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private boolean isActive = true;

    /** Read-only count, like the serializer's obj.<related>.count(). */
    @Formula("(select count(*) from faq f where f.category_id = id)")
    private long faqCount;
}
