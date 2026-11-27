package com.yaz.youthconnect.dialaservice;

import java.util.ArrayList;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import com.yaz.youthconnect.common.Activatable;
import com.yaz.youthconnect.common.BaseEntity;
import com.yaz.youthconnect.common.JsonColumnConverter;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.Service (a dial-a-service category with a JSON list of services). */
@Getter
@Setter
@Entity
@Table(name = "service")
public class ServiceCategory extends BaseEntity implements Activatable {

    @Column(nullable = false)
    private String name;

    /** JSONField(default=list). */
    @Convert(converter = JsonColumnConverter.class)
    @Column(nullable = false, columnDefinition = "TEXT")
    private Object services = new java.util.ArrayList<>();

    @Column(nullable = false)
    private boolean isActive = true;
}
