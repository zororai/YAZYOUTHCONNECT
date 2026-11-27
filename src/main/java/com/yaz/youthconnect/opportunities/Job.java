package com.yaz.youthconnect.opportunities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import com.yaz.youthconnect.common.BaseEntity;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.Job. */
@Getter
@Setter
@Entity
@Table(name = "job")
public class Job extends BaseEntity implements Opportunity {

    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    private String applyLink;

    private String learnMoreLink;

    @Column(length = 100)
    private String logo;

    @Column(nullable = false)
    private boolean isTrending = false;

    @Column(nullable = false)
    private boolean isActive = true;
}
