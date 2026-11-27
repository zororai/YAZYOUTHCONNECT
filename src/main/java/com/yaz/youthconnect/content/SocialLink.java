package com.yaz.youthconnect.content;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import com.yaz.youthconnect.common.Activatable;
import com.yaz.youthconnect.common.BaseEntity;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.SocialLink. platform: facebook, twitter, whatsapp, youtube. */
@Getter
@Setter
@Entity
@Table(name = "helpline_social_link")
public class SocialLink extends BaseEntity implements Activatable {

    public static final java.util.List<String> PLATFORMS = java.util.List.of("facebook", "twitter", "whatsapp", "youtube");

    @Column(nullable = false, length = 20)
    private String platform;

    @Column(nullable = false, length = 200)
    private String url;

    @Column(nullable = false)
    private boolean isActive = true;
}
