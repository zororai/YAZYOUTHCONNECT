package com.yaz.youthconnect.content;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import com.yaz.youthconnect.common.Activatable;
import com.yaz.youthconnect.common.BaseEntity;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.Helpline. */
@Getter
@Setter
@Entity
@Table(name = "helpline")
public class Helpline extends BaseEntity implements Activatable {

    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private boolean isActive = true;
}
