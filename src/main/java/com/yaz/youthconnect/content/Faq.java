package com.yaz.youthconnect.content;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.yaz.youthconnect.common.Activatable;
import com.yaz.youthconnect.common.BaseEntity;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.FAQ. */
@Getter
@Setter
@Entity
@Table(name = "faq")
public class Faq extends BaseEntity implements Activatable {

    @Column(nullable = false, columnDefinition = "TEXT")
    private String question;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String answer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private FaqCategory category;

    @Column(nullable = false)
    private boolean isActive = true;
}
