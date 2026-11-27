package com.yaz.youthconnect.locations;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import com.yaz.youthconnect.common.ApiResponse;
import com.yaz.youthconnect.common.Crud;
import com.yaz.youthconnect.common.FieldErrors;
import com.yaz.youthconnect.common.MediaStorage;
import com.yaz.youthconnect.common.RequestData;
import com.yaz.youthconnect.common.Specs;
import com.yaz.youthconnect.security.AdminModule;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.tags.Tag;

import tools.jackson.databind.ObjectMapper;

/** Provinces, districts and service locators (module "service_locator"). */
@RestController
@RequestMapping("/api/v1/admin")
@AdminModule("service_locator")
@Tag(name = "Admin - Service Locator")
public class AdminLocationController {

    private static final Sort BY_ID = Sort.by("id");
    private static final String[] BOOL_FIELDS = {"whatsapp_active", "facebook_active", "twitter_active",
            "youtube_active", "is_active"};

    record HoursBody(@Schema(allowableValues = {"monday", "tuesday", "wednesday", "thursday", "friday", "saturday",
            "sunday"}) String day_of_week, @Schema(example = "08:00") String start_time,
                     @Schema(example = "17:00") String end_time, Boolean is_active) {
    }

    @Schema(description = "multipart/form-data: send 'services' and 'operating_hours' as JSON strings")
    record ServiceLocatorBody(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
                              @Schema(type = "string", format = "binary") String logo,
                              String contact_person, String phone_number,
                              @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Long province, Long district,
                              String latitude, String longitude,
                              String whatsapp_url, String facebook_url, String twitter_url, String youtube_url,
                              Boolean whatsapp_active, Boolean facebook_active, Boolean twitter_active,
                              Boolean youtube_active, Boolean is_active,
                              @Schema(example = "[\"HIV testing\", \"Counselling\"]") List<String> services,
                              List<HoursBody> operating_hours) {
    }

    record ToggleBody(Boolean is_active) {
    }

    private final ProvinceRepository provinces;
    private final DistrictRepository districts;
    private final ServiceLocatorRepository locators;
    private final LocationMapper mapper;
    private final MediaStorage media;
    private final ObjectMapper json;

    public AdminLocationController(ProvinceRepository provinces, DistrictRepository districts,
                                   ServiceLocatorRepository locators, LocationMapper mapper, MediaStorage media,
                                   ObjectMapper json) {
        this.provinces = provinces;
        this.districts = districts;
        this.locators = locators;
        this.mapper = mapper;
        this.media = media;
        this.json = json;
    }

    // ------------------------------------------------------------ provinces / districts

    @GetMapping("/provinces/")
    @Operation(summary = "List provinces (?search, ?is_active)")
    public ResponseEntity<Object> provinces(HttpServletRequest request) {
        return ApiResponse.admin(200, "Provinces retrieved successfully.",
                Crud.list(provinces, Specs.<Province>bool(request, "is_active", "isActive")
                        .and(Specs.search(request, "name", "code")), BY_ID, mapper::province));
    }

    @GetMapping("/districts/")
    @Operation(summary = "List districts (?search, ?is_active, ?province)")
    public ResponseEntity<Object> districts(HttpServletRequest request) {
        return ApiResponse.admin(200, "Districts retrieved successfully.",
                Crud.list(districts, Specs.<District>bool(request, "is_active", "isActive")
                        .and(Specs.fk(request, "province", "province", provinces::existsById))
                        .and(Specs.search(request, "name", "code", "province.name")), BY_ID, mapper::district));
    }

    @GetMapping("/provinces-with-districts/")
    @Operation(summary = "List provinces with their districts (?search, ?is_active)")
    public ResponseEntity<Object> provincesWithDistricts(HttpServletRequest request) {
        return ApiResponse.admin(200, "Provinces with districts retrieved successfully.",
                Crud.list(provinces, Specs.<Province>bool(request, "is_active", "isActive")
                        .and(Specs.search(request, "name", "code")), BY_ID, mapper::provinceWithDistricts));
    }

    // ------------------------------------------------------------ service locators

    @GetMapping("/service-locators/")
    @Operation(summary = "List service locators (?search, ?is_active, ?province, ?district, ?start_date, ?end_date, ?page)")
    public ResponseEntity<Object> list(HttpServletRequest request) {
        return Crud.wrappedPage(locators, Specs.<ServiceLocator>bool(request, "is_active", "isActive")
                        .and(Specs.fk(request, "province", "province", provinces::existsById))
                        .and(Specs.fk(request, "district", "district", districts::existsById))
                        .and(Specs.search(request, "name", "contactPerson", "phoneNumber"))
                        .and(Specs.createdBetween(request)),
                Crud.NEWEST_FIRST, request, mapper::serviceLocator, "Service locators retrieved successfully.");
    }

    @PostMapping("/service-locators/")
    @Transactional
    @Operation(summary = "Create a service locator", requestBody = @RequestBody(content = {
            @Content(mediaType = "multipart/form-data", schema = @Schema(implementation = ServiceLocatorBody.class)),
            @Content(mediaType = "application/json", schema = @Schema(implementation = ServiceLocatorBody.class))}))
    public ResponseEntity<Object> create(RequestData data) {
        ServiceLocator s = new ServiceLocator();
        apply(s, clean(data), false);
        locators.save(s);
        return ApiResponse.admin(201, "Service locator created successfully.", mapper.serviceLocator(s));
    }

    @GetMapping("/service-locators/{pk}/")
    @Operation(summary = "Retrieve a service locator")
    public ResponseEntity<Object> get(@PathVariable Long pk) {
        return ApiResponse.admin(200, "Service locator retrieved successfully.",
                mapper.serviceLocator(Crud.get(locators, pk)));
    }

    @RequestMapping(value = "/service-locators/{pk}/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Transactional
    @Operation(summary = "Update a service locator (services and operating_hours are replaced)",
            requestBody = @RequestBody(content = {
                    @Content(mediaType = "multipart/form-data", schema = @Schema(implementation = ServiceLocatorBody.class)),
                    @Content(mediaType = "application/json", schema = @Schema(implementation = ServiceLocatorBody.class))}))
    public ResponseEntity<Object> update(@PathVariable Long pk, RequestData data, HttpServletRequest request) {
        ServiceLocator s = Crud.get(locators, pk);
        apply(s, clean(data), Crud.isPartial(request));
        locators.save(s);
        return ApiResponse.admin(200, "Service locator updated successfully.", mapper.serviceLocator(s));
    }

    @DeleteMapping("/service-locators/{pk}/")
    @Transactional
    @Operation(summary = "Delete a service locator")
    public ResponseEntity<Object> delete(@PathVariable Long pk) {
        locators.delete(Crud.get(locators, pk)); // services + hours removed via cascade
        return ApiResponse.admin(200, "Service locator deleted successfully.");
    }

    @RequestMapping(value = "/service-locators/{pk}/toggle-status/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Set is_active", requestBody = @RequestBody(content = @Content(mediaType = "application/json",
            schema = @Schema(implementation = ToggleBody.class))))
    public ResponseEntity<Object> toggle(@PathVariable Long pk, RequestData data) {
        return Crud.toggle(locators, pk, data, "Service locator status updated successfully.");
    }

    /**
     * Port of MultipartJSONMixin._build_clean_data: parse the JSON fields
     * "services" / "operating_hours" (default []) and coerce the boolean flags.
     */
    private RequestData clean(RequestData data) {
        Map<String, Object> clean = new LinkedHashMap<>(data.asMap());
        for (String key : new String[]{"services", "operating_hours"}) {
            Object raw = clean.get(key);
            if (raw == null) {
                clean.put(key, new ArrayList<>());
            } else if (raw instanceof String s) {
                try {
                    clean.put(key, json.readValue(s, Object.class));
                } catch (Exception e) {
                    clean.put(key, data.getList(key));
                }
            }
        }
        for (String key : BOOL_FIELDS) {
            if (clean.get(key) != null) {
                clean.put(key, RequestData.coerceBool(clean.get(key)));
            }
        }
        RequestData result = new RequestData(clean, null, data.hasFile("logo")
                ? Map.of("logo", data.getFile("logo")) : null);
        return result;
    }

    private void apply(ServiceLocator s, RequestData d, boolean partial) {
        FieldErrors e = new FieldErrors();
        String name = e.string(d, "name", true, false, 255, partial);
        FieldErrors.ImageUpdate logo = e.imageUpdate(d, "logo");
        String contact = e.string(d, "contact_person", false, true, 255, partial);
        String phone = e.string(d, "phone_number", false, true, 20, partial);
        Province province = e.fk(d, "province", provinces, true, false, partial);
        District district = e.fk(d, "district", districts, false, true, partial);
        BigDecimal latitude = e.decimal(d, "latitude", 10, 8, false, partial);
        BigDecimal longitude = e.decimal(d, "longitude", 11, 8, false, partial);
        String whatsapp = e.url(d, "whatsapp_url", false, 200, partial);
        String facebook = e.url(d, "facebook_url", false, 200, partial);
        String twitter = e.url(d, "twitter_url", false, 200, partial);
        String youtube = e.url(d, "youtube_url", false, 200, partial);
        Boolean wa = e.bool(d, "whatsapp_active");
        Boolean fb = e.bool(d, "facebook_active");
        Boolean tw = e.bool(d, "twitter_active");
        Boolean yt = e.bool(d, "youtube_active");
        Boolean active = e.bool(d, "is_active");

        List<String> services = new ArrayList<>();
        for (Object item : d.getList("services")) {
            String v = item == null ? "" : String.valueOf(item).trim();
            if (v.isEmpty()) {
                e.add(FieldErrors.BLANK);
            } else if (v.length() > 255) {
                e.add("Ensure this field has no more than 255 characters.");
            } else {
                services.add(v);
            }
        }
        List<ServiceLocatorOperatingHours> hours = new ArrayList<>();
        for (Object item : d.getList("operating_hours")) {
            if (!(item instanceof Map<?, ?> raw)) {
                e.add("Invalid data. Expected a dictionary, but got str.");
                continue;
            }
            @SuppressWarnings("unchecked")
            RequestData h = RequestData.of((Map<String, Object>) raw);
            ServiceLocatorOperatingHours oh = new ServiceLocatorOperatingHours();
            String day = e.choice(h, "day_of_week", new ArrayList<>(ServiceLocatorOperatingHours.DAYS.keySet()),
                    true, false);
            oh.setDayOfWeek(day);
            oh.setStartTime(e.time(h, "start_time", true));
            oh.setEndTime(e.time(h, "end_time", true));
            Boolean ha = e.bool(h, "is_active");
            oh.setActive(ha == null || ha);
            hours.add(oh);
        }
        e.throwIfAny();

        if (name != null) {
            s.setName(name);
        }
        s.setLogo(media.apply(logo, s.getLogo(), "service_locators/"));
        if (d.has("contact_person")) {
            s.setContactPerson(contact);
        }
        if (d.has("phone_number")) {
            s.setPhoneNumber(phone);
        }
        if (province != null) {
            s.setProvince(province);
        }
        if (d.has("district")) {
            s.setDistrict(district);
        }
        if (d.has("latitude")) {
            s.setLatitude(latitude);
        }
        if (d.has("longitude")) {
            s.setLongitude(longitude);
        }
        if (d.has("whatsapp_url")) {
            s.setWhatsappUrl(whatsapp);
        }
        if (d.has("facebook_url")) {
            s.setFacebookUrl(facebook);
        }
        if (d.has("twitter_url")) {
            s.setTwitterUrl(twitter);
        }
        if (d.has("youtube_url")) {
            s.setYoutubeUrl(youtube);
        }
        if (wa != null) {
            s.setWhatsappActive(wa);
        }
        if (fb != null) {
            s.setFacebookActive(fb);
        }
        if (tw != null) {
            s.setTwitterActive(tw);
        }
        if (yt != null) {
            s.setYoutubeActive(yt);
        }
        if (active != null) {
            s.setActive(active);
        }

        // Like the Django serializer (clean data always carries both lists): replace children.
        s.getServices().clear();
        s.getOperatingHours().clear();
        if (s.getId() != null) {
            locators.saveAndFlush(s); // delete old children before inserting (unique constraints)
        }
        for (String serviceName : services) {
            ServiceLocatorService sv = new ServiceLocatorService();
            sv.setServiceLocator(s);
            sv.setServiceName(serviceName);
            s.getServices().add(sv);
        }
        for (ServiceLocatorOperatingHours oh : hours) {
            oh.setServiceLocator(s);
            s.getOperatingHours().add(oh);
        }
    }
}
