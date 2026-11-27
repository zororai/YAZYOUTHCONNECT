package com.yaz.youthconnect.locations;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import com.yaz.youthconnect.common.Activatable;
import com.yaz.youthconnect.common.BaseEntity;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.Province. */
@Getter
@Setter
@Entity
@Table(name = "province")
public class Province extends BaseEntity implements Activatable {

    @Column(nullable = false, unique = true)
    private String name;

    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(nullable = false)
    private boolean isActive = true;

    @OneToMany(mappedBy = "province")
    @OrderBy("id ASC")
    private List<District> districts = new ArrayList<>();
}
