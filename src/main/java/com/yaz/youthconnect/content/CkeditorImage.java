package com.yaz.youthconnect.content;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import com.yaz.youthconnect.common.Activatable;
import com.yaz.youthconnect.common.BaseEntity;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.Images (CKEditor uploads). */
@Getter
@Setter
@Entity
@Table(name = "ckeditor_image")
public class CkeditorImage extends BaseEntity implements Activatable {

    @Column(nullable = false, length = 100)
    private String image;

    @Column(nullable = false)
    private boolean isActive = true;
}
