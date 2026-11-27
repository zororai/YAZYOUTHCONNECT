package com.yaz.youthconnect.dialaservice;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.yaz.youthconnect.common.ApiException;
import com.yaz.youthconnect.common.ApiResponse;
import com.yaz.youthconnect.common.FieldErrors;
import com.yaz.youthconnect.common.RequestData;
import com.yaz.youthconnect.locations.District;
import com.yaz.youthconnect.locations.DistrictRepository;
import com.yaz.youthconnect.locations.Province;
import com.yaz.youthconnect.locations.ProvinceRepository;
import com.yaz.youthconnect.reminders.MedicationReminder;
import com.yaz.youthconnect.reminders.MedicationReminderRepository;
import com.yaz.youthconnect.security.CurrentUser;
import com.yaz.youthconnect.users.User;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Mobile app dial-a-service: request a service and see the calendar (with medication reminders). */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "App - Dial A Service")
public class AppDialAServiceController {

    record RequestBodyDoc(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
                          @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String phone_number,
                          @Schema(description = "Service category id", requiredMode = Schema.RequiredMode.REQUIRED)
                          Long category,
                          @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String service,
                          @Schema(example = "2026-12-01", requiredMode = Schema.RequiredMode.REQUIRED)
                          String pick_a_date,
                          Long province, Long district) {
    }

    private final DialAServiceRepository requests;
    private final ServiceCategoryRepository categories;
    private final ProvinceRepository provinces;
    private final DistrictRepository districts;
    private final MedicationReminderRepository reminders;
    private final DialAServiceMapper mapper;
    private final DialAServiceNotifier notifier;

    public AppDialAServiceController(DialAServiceRepository requests, ServiceCategoryRepository categories,
                                     ProvinceRepository provinces, DistrictRepository districts,
                                     MedicationReminderRepository reminders, DialAServiceMapper mapper,
                                     DialAServiceNotifier notifier) {
        this.requests = requests;
        this.categories = categories;
        this.provinces = provinces;
        this.districts = districts;
        this.reminders = reminders;
        this.mapper = mapper;
        this.notifier = notifier;
    }

    @GetMapping("/services/")
    @Operation(summary = "Active dial-a-service categories ordered by name")
    public ResponseEntity<Object> services() {
        CurrentUser.get();
        return ApiResponse.success(200)
                .data(categories.findByIsActiveTrueOrderByNameAsc().stream().map(mapper::appCategory).toList())
                .build();
    }

    @GetMapping("/dial-a-service/")
    @Operation(summary = "The user's requests plus medication reminders for ?date=YYYY-MM-DD, or ?month / ?year "
            + "(nothing is returned without a filter)")
    public ResponseEntity<Object> list(HttpServletRequest request) {
        User user = CurrentUser.get();
        String month = blankToNull(request.getParameter("month"));
        String year = blankToNull(request.getParameter("year"));
        String date = blankToNull(request.getParameter("date"));
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        List<Item> items = new ArrayList<>();
        if (month != null || year != null || date != null) {
            Specification<DialAService> mine = (r, q, cb) -> cb.and(
                    cb.isTrue(r.get("isActive")), cb.equal(r.get("user").get("id"), user.getId()));
            Specification<DialAService> when;
            if (date == null && year == null) {
                // month only: pick_a_date__month (that month in any year)
                int m = parseInt(month);
                when = (r, q, cb) -> cb.equal(cb.function("month", Integer.class, r.get("pickADate")), m);
            } else {
                // date: exact day; month+year: that month; year: that year
                LocalDate[] window = range(month, year, date, today);
                when = (r, q, cb) -> cb.between(r.get("pickADate"), window[0], window[1]);
            }
            for (DialAService d : requests.findAll(mine.and(when))) {
                items.add(new Item(d.getCreatedAt(), mapper.appRequest(d)));
            }
            for (MedicationReminder r : reminders.findByUserIdAndIsActiveTrue(user.getId())) {
                if (includeReminder(r, month, year, date, today)) {
                    items.add(new Item(r.getCreatedAt(), mapper.reminderItem(r, today)));
                }
            }
        }
        items.sort(Comparator.comparing(Item::createdAt, Comparator.nullsLast(Comparator.reverseOrder())));
        return ApiResponse.ok("Dial A Service and reminders retrieved successfully.",
                items.stream().map(Item::body).toList());
    }

    private record Item(java.time.Instant createdAt, Map<String, Object> body) {
    }

    /** Date window used for both requests and reminders. */
    private static LocalDate[] range(String month, String year, String date, LocalDate today) {
        if (date != null) {
            LocalDate d = parseDate(date);
            return new LocalDate[]{d, d};
        }
        if (month != null && year != null) {
            YearMonth ym = YearMonth.of(parseInt(year), parseInt(month));
            return new LocalDate[]{ym.atDay(1), ym.atEndOfMonth()};
        }
        if (month != null) {
            YearMonth ym = YearMonth.of(today.getYear(), parseInt(month));
            return new LocalDate[]{ym.atDay(1), ym.atEndOfMonth()};
        }
        int y = parseInt(year);
        return new LocalDate[]{LocalDate.of(y, 1, 1), LocalDate.of(y, 12, 31)};
    }

    /** Database filter + _should_include_reminder from the Django view. */
    private static boolean includeReminder(MedicationReminder r, String month, String year, String date,
                                           LocalDate today) {
        if ("daily".equals(r.getFrequency())) {
            return true;
        }
        if (!"custom".equals(r.getFrequency()) || r.getStartDate() == null || r.getEndDate() == null) {
            return false;
        }
        LocalDate[] window = range(month, year, date, today);
        if (r.getStartDate().isAfter(window[1]) || r.getEndDate().isBefore(window[0])) {
            return false;
        }
        LocalDate s = r.getStartDate();
        LocalDate e = r.getEndDate();
        if (date != null) {
            LocalDate d = window[0];
            return !s.isAfter(d) && !e.isBefore(d);
        }
        if (month != null) {
            int y = year != null ? parseInt(year) : today.getYear();
            int m = parseInt(month);
            return s.getYear() <= y && y <= e.getYear() && s.getMonthValue() <= m && m <= e.getMonthValue();
        }
        int y = parseInt(year);
        return s.getYear() <= y && y <= e.getYear();
    }

    @PostMapping("/dial-a-service/")
    @Operation(summary = "Request a service (emails the admin)", requestBody = @RequestBody(content =
            @Content(mediaType = "application/json", schema = @Schema(implementation = RequestBodyDoc.class))))
    public ResponseEntity<Object> create(RequestData data) {
        User user = CurrentUser.get();
        FieldErrors e = new FieldErrors();
        String name = e.requiredString(data, "name", 255);
        String phone = e.requiredString(data, "phone_number", 20);
        ServiceCategory category = e.fk(data, "category", categories, true, false, false);
        String service = e.requiredString(data, "service", 255);
        LocalDate pickADate = e.date(data, "pick_a_date", true, false, false);
        Province province = e.fk(data, "province", provinces, false, true, false);
        District district = e.fk(data, "district", districts, false, true, false);
        e.throwIfAny();

        DialAService d = new DialAService();
        d.setUser(user);
        d.setName(name);
        d.setPhoneNumber(phone);
        d.setCategory(category);
        d.setService(service);
        d.setPickADate(pickADate);
        d.setProvince(province);
        d.setDistrict(district);
        requests.save(d);
        notifier.newRequest(d);
        return ApiResponse.created("Dial A Service created successfully.", mapper.appRequest(d));
    }

    private static String blankToNull(String s) {
        return s == null || s.isEmpty() ? null : s;
    }

    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException ex) {
            throw ApiException.badRequest("Invalid month/year value.");
        }
    }

    private static LocalDate parseDate(String s) {
        try {
            return LocalDate.parse(s.trim());
        } catch (DateTimeParseException ex) {
            throw ApiException.badRequest("Invalid date format. Use 'YYYY-MM-DD'.");
        }
    }
}
