package com.yaz.youthconnect.locations;

import java.time.LocalTime;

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

/** Port of admin_panel.models.ServiceLocatorOperatingHours. */
@Getter
@Setter
@Entity
@Table(name = "service_locator_operating_hours",
        uniqueConstraints = @UniqueConstraint(columnNames = {"service_locator_id", "day_of_week"}))
public class ServiceLocatorOperatingHours extends BaseEntity implements Activatable {

    /** value -> display, in weekday order. */
    public static final java.util.Map<String, String> DAYS = new java.util.LinkedHashMap<>();

    static {
        DAYS.put("monday", "Monday");
        DAYS.put("tuesday", "Tuesday");
        DAYS.put("wednesday", "Wednesday");
        DAYS.put("thursday", "Thursday");
        DAYS.put("friday", "Friday");
        DAYS.put("saturday", "Saturday");
        DAYS.put("sunday", "Sunday");
    }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_locator_id", nullable = false)
    private ServiceLocator serviceLocator;

    @Column(nullable = false, length = 10)
    private String dayOfWeek;

    @Column(nullable = false)
    private LocalTime startTime = LocalTime.MIDNIGHT;

    @Column(nullable = false)
    private LocalTime endTime = LocalTime.MIDNIGHT;

    @Column(nullable = false)
    private boolean isActive = true;

    public String getDayDisplay() {
        return DAYS.getOrDefault(dayOfWeek, dayOfWeek);
    }

    /** Monday = 0 ... Sunday = 6, unknown = 7 (serializer sort key). */
    public int weekdayIndex() {
        int i = 0;
        for (String d : DAYS.keySet()) {
            if (d.equals(dayOfWeek)) {
                return i;
            }
            i++;
        }
        return 7;
    }
}
