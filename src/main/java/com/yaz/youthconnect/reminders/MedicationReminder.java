package com.yaz.youthconnect.reminders;

import java.time.LocalDate;
import java.util.ArrayList;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.yaz.youthconnect.common.Activatable;
import com.yaz.youthconnect.common.BaseEntity;
import com.yaz.youthconnect.common.JsonColumnConverter;
import com.yaz.youthconnect.users.User;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.MedicationReminder. */
@Getter
@Setter
@Entity
@Table(name = "medication_reminder")
public class MedicationReminder extends BaseEntity implements Activatable {

    public static final java.util.Map<String, String> FREQUENCIES = java.util.Map.of(
            "daily", "Daily", "custom", "Custom Date Range");

    /** value -> display, in the Django order. */
    public static final java.util.Map<String, String> SCHEDULES = new java.util.LinkedHashMap<>();

    /** value -> local notification time. */
    public static final java.util.Map<String, String> SCHEDULE_TIMES = java.util.Map.of(
            "morning", "07:00", "afternoon", "12:00", "evening", "19:00");

    static {
        SCHEDULES.put("morning", "Morning (7:00 AM)");
        SCHEDULES.put("afternoon", "Afternoon (12:00 PM)");
        SCHEDULES.put("evening", "Evening (7:00 PM)");
    }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String medicineName;

    @Column(length = 100)
    private String strength;

    @Column(nullable = false, length = 20)
    private String frequency = "daily";

    private LocalDate startDate;

    private LocalDate endDate;

    @Column(nullable = false, length = 50)
    private String timezone = "UTC";

    /** JSONField(default=list), e.g. ["morning", "evening"]. */
    @Convert(converter = JsonColumnConverter.class)
    @Column(nullable = false, columnDefinition = "TEXT")
    private Object preferredSchedules = new java.util.ArrayList<>();

    @Column(nullable = false)
    private boolean isActive = true;

    public String getFrequencyDisplay() {
        return FREQUENCIES.getOrDefault(frequency, frequency);
    }

    /** Preferred schedules as strings (the JSON value may be any list). */
    public java.util.List<String> schedules() {
        if (preferredSchedules instanceof java.util.List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return java.util.List.of();
    }

    /** get_preferred_schedules_display(): "Morning (7:00 AM), Evening (7:00 PM)". */
    public String getPreferredSchedulesDisplay() {
        return String.join(", ", schedules().stream().map(s -> SCHEDULES.getOrDefault(s, s)).toList());
    }

    /** get_notification_times(): ["07:00", "19:00"]. */
    public java.util.List<String> notificationTimes() {
        return schedules().stream().map(SCHEDULE_TIMES::get).filter(java.util.Objects::nonNull).toList();
    }
}
