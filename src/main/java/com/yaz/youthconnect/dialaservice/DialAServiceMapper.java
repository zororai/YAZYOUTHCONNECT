package com.yaz.youthconnect.dialaservice;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.yaz.youthconnect.common.Json;
import com.yaz.youthconnect.reminders.MedicationReminder;

/**
 * Ports of the dial-a-service serializers. A DRF CharField(source="province.name")
 * is left out of the output when the relation is null, so those keys are only
 * added when present.
 */
@Component
public class DialAServiceMapper {

    /** admin DialAServiceSerializer (a service category). */
    public Map<String, Object> category(ServiceCategory s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("name", s.getName());
        m.put("services", s.getServices());
        m.put("is_active", s.isActive());
        m.put("created_at", Json.dt(s.getCreatedAt()));
        return m;
    }

    /** api ServiceSerializer. */
    public Map<String, Object> appCategory(ServiceCategory s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("name", s.getName());
        m.put("services", s.getServices());
        return m;
    }

    /** admin DialAServiceRequestSerializer. */
    public Map<String, Object> adminRequest(DialAService d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("name", d.getName());
        m.put("phone_number", d.getPhoneNumber());
        m.put("user", d.getUser().getId());
        m.put("user_name", d.getUser().getFullName());
        m.put("user_email", d.getUser().getEmail());
        m.put("category", d.getCategory().getId());
        m.put("category_name", d.getCategory().getName());
        m.put("service", d.getService());
        m.put("pick_a_date", Json.date(d.getPickADate()));
        putLocation(m, d);
        m.put("is_active", d.isActive());
        m.put("created_at", Json.dt(d.getCreatedAt()));
        return m;
    }

    /** api DialAServiceWithRemindersSerializer for a real request. */
    public Map<String, Object> appRequest(DialAService d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("name", d.getName());
        m.put("phone_number", d.getPhoneNumber());
        m.put("category", d.getCategory().getId());
        m.put("category_name", d.getCategory().getName());
        m.put("service", d.getService());
        m.put("pick_a_date", Json.date(d.getPickADate()));
        putLocation(m, d);
        m.put("is_reminder", false);
        m.put("reminder_data", null);
        m.put("created_at", Json.dt(d.getCreatedAt()));
        return m;
    }

    private static void putLocation(Map<String, Object> m, DialAService d) {
        m.put("province", d.getProvince() == null ? null : d.getProvince().getId());
        if (d.getProvince() != null) {
            m.put("province_name", d.getProvince().getName());
        }
        m.put("district", d.getDistrict() == null ? null : d.getDistrict().getId());
        if (d.getDistrict() != null) {
            m.put("district_name", d.getDistrict().getName());
        }
    }

    /**
     * The pseudo object the Django view builds for a medication reminder. Its
     * category/province/district are None, so their *_name keys are omitted.
     */
    public Map<String, Object> reminderItem(MedicationReminder r, java.time.LocalDate today) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", r.getId());
        data.put("medicine_name", r.getMedicineName());
        data.put("strength", r.getStrength());
        data.put("frequency", r.getFrequency());
        data.put("frequency_display", r.getFrequencyDisplay());
        data.put("preferred_schedules", r.getPreferredSchedules());
        data.put("preferred_schedules_display", r.getPreferredSchedulesDisplay());
        data.put("timezone", r.getTimezone());
        data.put("start_date", Json.date(r.getStartDate()));
        data.put("end_date", Json.date(r.getEndDate()));
        data.put("created_at", Json.dt(r.getCreatedAt()));
        data.put("updated_at", Json.dt(r.getUpdatedAt()));

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("name", "💊 " + r.getMedicineName());
        m.put("phone_number", "");
        m.put("category", null);
        m.put("service", "Take medication");
        m.put("pick_a_date", Json.date(r.getStartDate() != null ? r.getStartDate() : today));
        m.put("province", null);
        m.put("district", null);
        m.put("is_reminder", true);
        m.put("reminder_data", data);
        m.put("created_at", Json.dt(r.getCreatedAt()));
        return m;
    }
}
