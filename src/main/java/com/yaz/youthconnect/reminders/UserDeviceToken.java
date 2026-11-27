package com.yaz.youthconnect.reminders;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.yaz.youthconnect.common.Activatable;
import com.yaz.youthconnect.common.BaseEntity;
import com.yaz.youthconnect.users.User;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.UserDeviceToken. */
@Getter
@Setter
@Entity
@Table(name = "user_device_token")
public class UserDeviceToken extends BaseEntity implements Activatable {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String token;

    /** android or ios. */
    @Column(nullable = false, length = 20)
    private String deviceType = "android";

    @Column(nullable = false)
    private boolean isActive = true;
}
