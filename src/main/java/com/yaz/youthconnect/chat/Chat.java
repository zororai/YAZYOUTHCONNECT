package com.yaz.youthconnect.chat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import com.yaz.youthconnect.common.Activatable;
import com.yaz.youthconnect.common.BaseEntity;
import com.yaz.youthconnect.users.User;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.Chat (one chat per user). */
@Getter
@Setter
@Entity
@Table(name = "chat")
public class Chat extends BaseEntity implements Activatable {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(nullable = false)
    private String title = "Health Chat";

    @Column(nullable = false)
    private boolean isActive = true;
}
