package com.yaz.youthconnect.staff;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import com.yaz.youthconnect.common.Activatable;
import com.yaz.youthconnect.common.BaseEntity;
import com.yaz.youthconnect.users.User;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.StaffMember (table staff_member). */
@Getter
@Setter
@Entity
@Table(name = "staff_member")
public class StaffMember extends BaseEntity implements Activatable {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    /** e.g. "Basic", "Content Manager". */
    @Column(nullable = false)
    private String roleTitle;

    @Column(nullable = false)
    private boolean isActive = true;

    @OneToMany(mappedBy = "staffMember", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("moduleName ASC")
    private List<ModulePermission> permissions = new ArrayList<>();
}
