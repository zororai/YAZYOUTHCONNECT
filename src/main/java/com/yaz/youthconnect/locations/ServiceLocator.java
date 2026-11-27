package com.yaz.youthconnect.locations;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import com.yaz.youthconnect.common.Activatable;
import com.yaz.youthconnect.common.BaseEntity;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.ServiceLocator. */
@Getter
@Setter
@Entity
@Table(name = "service_locator")
public class ServiceLocator extends BaseEntity implements Activatable {

    @Column(nullable = false)
    private String name;

    @Column(length = 100)
    private String logo;

    private String contactPerson;

    @Column(length = 20)
    private String phoneNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "province_id", nullable = false)
    private Province province;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "district_id")
    private District district;

    @Column(precision = 10, scale = 8)
    private BigDecimal latitude;

    @Column(precision = 11, scale = 8)
    private BigDecimal longitude;

    @Column(length = 200)
    private String whatsappUrl;

    @Column(length = 200)
    private String facebookUrl;

    @Column(length = 200)
    private String twitterUrl;

    @Column(length = 200)
    private String youtubeUrl;

    @Column(nullable = false)
    private boolean whatsappActive = false;

    @Column(nullable = false)
    private boolean facebookActive = false;

    @Column(nullable = false)
    private boolean twitterActive = false;

    @Column(nullable = false)
    private boolean youtubeActive = false;

    @Column(nullable = false)
    private boolean isActive = true;

    @OneToMany(mappedBy = "serviceLocator", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt DESC")
    private List<ServiceLocatorService> services = new ArrayList<>();

    @OneToMany(mappedBy = "serviceLocator", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("dayOfWeek ASC")
    private List<ServiceLocatorOperatingHours> operatingHours = new ArrayList<>();
}
