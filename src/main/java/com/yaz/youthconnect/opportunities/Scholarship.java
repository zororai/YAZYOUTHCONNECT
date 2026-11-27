package com.yaz.youthconnect.opportunities;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import com.yaz.youthconnect.common.BaseEntity;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.Scholarship. */
@Getter
@Setter
@Entity
@Table(name = "scholarship")
public class Scholarship extends BaseEntity implements Opportunity.Funded {

    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(precision = 10, scale = 2)
    private BigDecimal amount;

    private LocalDate deadline;

    private String applyLink;

    private String learnMoreLink;

    @Column(length = 100)
    private String logo;

    @Column(nullable = false)
    private boolean isActive = true;
}
