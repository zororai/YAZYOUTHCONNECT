package com.yaz.youthconnect.locations;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.yaz.youthconnect.common.Json;
import com.yaz.youthconnect.common.MediaStorage;

/** Ports of the province / district / service locator serializers. */
@Component
public class LocationMapper {

    private final MediaStorage media;

    public LocationMapper(MediaStorage media) {
        this.media = media;
    }

    /** ProvinceSerializer. */
    public Map<String, Object> province(Province p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("name", p.getName());
        m.put("code", p.getCode());
        m.put("is_active", p.isActive());
        m.put("created_at", Json.dt(p.getCreatedAt()));
        return m;
    }

    /** DistrictSerializer. */
    public Map<String, Object> district(District d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("name", d.getName());
        m.put("code", d.getCode());
        m.put("province", d.getProvince().getId());
        m.put("province_name", d.getProvince().getName());
        m.put("is_active", d.isActive());
        m.put("created_at", Json.dt(d.getCreatedAt()));
        return m;
    }

    /** DistrictWithoutProvinceSerializer. */
    public Map<String, Object> districtShort(District d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("name", d.getName());
        m.put("code", d.getCode());
        m.put("is_active", d.isActive());
        m.put("created_at", Json.dt(d.getCreatedAt()));
        return m;
    }

    /** ProvinceWithDistrictsSerializer. */
    public Map<String, Object> provinceWithDistricts(Province p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("name", p.getName());
        m.put("code", p.getCode());
        m.put("is_active", p.isActive());
        m.put("districts", p.getDistricts().stream().map(this::districtShort).toList());
        m.put("district_count", p.getDistricts().size());
        m.put("created_at", Json.dt(p.getCreatedAt()));
        return m;
    }

    /** ServiceLocatorServiceSerializer. */
    public Map<String, Object> service(ServiceLocatorService s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("service_name", s.getServiceName());
        m.put("is_active", s.isActive());
        return m;
    }

    /** ServiceLocatorOperatingHoursSerializer (times as HH:MM). */
    public Map<String, Object> hours(ServiceLocatorOperatingHours h) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", h.getId());
        m.put("day_of_week", h.getDayOfWeek());
        m.put("day_display", h.getDayDisplay());
        m.put("start_time", Json.hm(h.getStartTime()));
        m.put("end_time", Json.hm(h.getEndTime()));
        m.put("is_active", h.isActive());
        return m;
    }

    public static List<ServiceLocatorOperatingHours> byWeekday(List<ServiceLocatorOperatingHours> hours) {
        return hours.stream().sorted(Comparator.comparingInt(ServiceLocatorOperatingHours::weekdayIndex)).toList();
    }

    /** ServiceLocatorSerializer (admin). */
    public Map<String, Object> serviceLocator(ServiceLocator s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("name", s.getName());
        m.put("logo", media.url(s.getLogo()));
        m.put("contact_person", s.getContactPerson());
        m.put("phone_number", s.getPhoneNumber());
        m.put("province", s.getProvince().getId());
        m.put("province_name", s.getProvince().getName());
        m.put("district", s.getDistrict() == null ? null : s.getDistrict().getId());
        if (s.getDistrict() != null) {
            // DRF omits CharField(source="district.name") when district is null
            m.put("district_name", s.getDistrict().getName());
        }
        m.put("latitude", Json.decimal(s.getLatitude(), 8));
        m.put("longitude", Json.decimal(s.getLongitude(), 8));
        m.put("whatsapp_url", s.getWhatsappUrl());
        m.put("facebook_url", s.getFacebookUrl());
        m.put("twitter_url", s.getTwitterUrl());
        m.put("youtube_url", s.getYoutubeUrl());
        m.put("whatsapp_active", s.isWhatsappActive());
        m.put("facebook_active", s.isFacebookActive());
        m.put("twitter_active", s.isTwitterActive());
        m.put("youtube_active", s.isYoutubeActive());
        m.put("is_active", s.isActive());
        m.put("created_at", Json.dt(s.getCreatedAt()));
        m.put("service_locator_services", s.getServices().stream().map(this::service).toList());
        m.put("service_locator_operating_hours", byWeekday(s.getOperatingHours()).stream().map(this::hours).toList());
        return m;
    }
}
