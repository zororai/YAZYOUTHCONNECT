package com.yaz.youthconnect.locations;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import com.yaz.youthconnect.common.Activatable;
import com.yaz.youthconnect.common.BaseEntity;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.ServiceLocatorService. */
@Getter
@Setter
@Entity
@Table(name = "service_locator_service",
        uniqueConstraints = @UniqueConstraint(columnNames = {"service_locator_id", "service_name"}))
public class ServiceLocatorService extends BaseEntity implements Activatable {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_locator_id", nullable = false)
    private ServiceLocator serviceLocator;

    private String serviceName;

    @Column(nullable = false)
    private boolean isActive = true;
}
