package com.yaz.youthconnect.reminders;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import com.yaz.youthconnect.common.ApiException;
import com.yaz.youthconnect.common.ApiResponse;
import com.yaz.youthconnect.common.Crud;
import com.yaz.youthconnect.common.FieldErrors;
import com.yaz.youthconnect.common.Json;
import com.yaz.youthconnect.common.RequestData;
import com.yaz.youthconnect.integrations.FirebaseService;
import com.yaz.youthconnect.security.CurrentUser;
import com.yaz.youthconnect.users.User;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Device tokens, medication reminders and medication notifications. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "App - Reminders & Notifications")
public class AppReminderController {

    record TokenBody(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String token,
                     @Schema(allowableValues = {"android", "ios"}) String device_type) {
    }

    record ReminderBody(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String medicine_name, String strength,
                        @Schema(allowableValues = {"daily", "custom"}) String frequency,
                        @Schema(example = "2026-12-01", description = "Required for custom") String start_date,
                        @Schema(example = "2026-12-31", description = "Required for custom") String end_date,
                        @Schema(example = "Africa/Harare") String timezone,
                        @Schema(example = "[\"morning\", \"evening\"]", requiredMode = Schema.RequiredMode.REQUIRED)
                        List<String> preferred_schedules,
                        Boolean is_active) {
    }

    private final UserDeviceTokenRepository tokens;
    private final MedicationReminderRepository reminders;
    private final MedicationNotificationRepository notifications;
    private final FirebaseService firebase;

    public AppReminderController(UserDeviceTokenRepository tokens, MedicationReminderRepository reminders,
                                 MedicationNotificationRepository notifications, FirebaseService firebase) {
        this.tokens = tokens;
        this.reminders = reminders;
        this.notifications = notifications;
        this.firebase = firebase;
    }

    // ------------------------------------------------------------ device tokens

    @PostMapping("/device-tokens/")
    @Operation(summary = "Register (or replace) the FCM token for this user and device type",
            requestBody = @RequestBody(content = @Content(mediaType = "application/json",
                    schema = @Schema(implementation = TokenBody.class))))
    public ResponseEntity<Object> registerToken(RequestData data) {
        User user = CurrentUser.get();
        Map<String, Object> errors = new LinkedHashMap<>();
        String token = data.getString("token");
        if (!data.has("token")) {
            errors.put("token", List.of("This field is required."));
        } else if (token == null || token.isBlank()) {
            errors.put("token", List.of("This field may not be blank."));
        } else if (token.trim().length() > 255) {
            errors.put("token", List.of("Ensure this field has no more than 255 characters."));
        } else if (token.trim().length() < 10) {
            errors.put("token", List.of("Invalid device token format"));
        }
        String deviceType = data.has("device_type") ? data.getString("device_type") : "android";
        if (!"android".equals(deviceType) && !"ios".equals(deviceType)) {
            errors.put("device_type", List.of("\"" + deviceType + "\" is not a valid choice."));
        }
        if (!errors.isEmpty()) {
            return ApiResponse.failure(400).message("Invalid data provided.").put("errors", errors).build();
        }
        boolean[] r = firebase.registerDeviceToken(user, token.trim(), deviceType);
        if (!r[0]) {
            return ApiResponse.error(500, "Failed to register device token.");
        }
        String action = r[1] ? "created" : "updated";
        return ApiResponse.success(r[1] ? 201 : 200).message("Device token " + action + " successfully.")
                .put("action", action).build();
    }

    @DeleteMapping("/device-tokens/delete/")
    @Transactional
    @Operation(summary = "Delete all active device tokens of the user (e.g. on logout)")
    public ResponseEntity<Object> deleteTokens() {
        User user = CurrentUser.get();
        tokens.deleteActiveForUser(user.getId());
        return ApiResponse.ok("Successfully deleted device tokens.");
    }

    // ------------------------------------------------------------ reminders

    /** MedicationReminderSerializer. */
    private static Map<String, Object> reminder(MedicationReminder r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("user", r.getUser().getId());
        m.put("user_name", r.getUser().getFullName());
        m.put("user_email", r.getUser().getEmail());
        m.put("medicine_name", r.getMedicineName());
        m.put("strength", r.getStrength());
        m.put("start_date", Json.date(r.getStartDate()));
        m.put("end_date", Json.date(r.getEndDate()));
        m.put("frequency", r.getFrequency());
        m.put("frequency_display", r.getFrequencyDisplay());
        m.put("timezone", r.getTimezone());
        m.put("preferred_schedules", r.getPreferredSchedules());
        m.put("preferred_schedules_display", r.getPreferredSchedulesDisplay());
        m.put("is_active", r.isActive());
        m.put("is_reminder", true);
        m.put("created_at", Json.dt(r.getCreatedAt()));
        m.put("updated_at", Json.dt(r.getUpdatedAt()));
        return m;
    }

    @PostMapping("/medication-reminders/")
    @Operation(summary = "Create a medication reminder", requestBody = @RequestBody(content =
            @Content(mediaType = "application/json", schema = @Schema(implementation = ReminderBody.class))))
    public ResponseEntity<Object> create(RequestData data) {
        User user = CurrentUser.get();
        MedicationReminder r = new MedicationReminder();
        r.setUser(user);
        apply(r, data, false);
        reminders.save(r);
        return ApiResponse.created("Medication reminder created successfully.", reminder(r));
    }

    @GetMapping("/medication-reminders/{pk}/")
    @Operation(summary = "Retrieve one of the user's active reminders")
    public ResponseEntity<Object> get(@PathVariable Long pk) {
        User user = CurrentUser.get();
        return ApiResponse.ok("Medication reminder retrieved successfully.", reminder(find(pk, user)));
    }

    @RequestMapping(value = "/medication-reminders/{pk}/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Update a reminder (PUT = full, PATCH = partial)", requestBody = @RequestBody(content =
            @Content(mediaType = "application/json", schema = @Schema(implementation = ReminderBody.class))))
    public ResponseEntity<Object> update(@PathVariable Long pk, RequestData data, HttpServletRequest request) {
        User user = CurrentUser.get();
        MedicationReminder r = find(pk, user);
        apply(r, data, Crud.isPartial(request));
        reminders.save(r);
        return ApiResponse.ok("Medication reminder updated successfully.", reminder(r));
    }

    @RequestMapping(value = "/medication-reminders/{pk}/", method = RequestMethod.DELETE)
    @Operation(summary = "Delete a reminder")
    public ResponseEntity<Object> delete(@PathVariable Long pk) {
        User user = CurrentUser.get();
        reminders.delete(find(pk, user));
        return ApiResponse.ok("Medication reminder deleted successfully.");
    }

    private MedicationReminder find(Long pk, User user) {
        return reminders.findByIdAndUserIdAndIsActiveTrue(pk, user.getId()).orElseThrow(ApiException::notFound);
    }

    private static void apply(MedicationReminder r, RequestData d, boolean partial) {
        FieldErrors e = new FieldErrors();
        String name = e.string(d, "medicine_name", true, false, 255, partial);
        String strength = e.string(d, "strength", false, true, 100, partial);
        LocalDate start = e.date(d, "start_date", false, true, partial);
        LocalDate end = e.date(d, "end_date", false, true, partial);
        String frequency = d.has("frequency")
                ? e.choice(d, "frequency", List.of("daily", "custom"), false, partial) : null;
        String timezone = e.string(d, "timezone", false, false, 50, partial);
        Boolean active = e.bool(d, "is_active");
        List<String> schedules = null;
        if (!d.has("preferred_schedules")) {
            if (!partial) {
                e.add(FieldErrors.REQUIRED);
            }
        } else if (!(d.get("preferred_schedules") instanceof List<?> raw)) {
            e.add("Expected a list of items but got type \"str\".");
        } else if (raw.isEmpty()) {
            e.add("This list may not be empty.");
        } else {
            LinkedHashSet<String> unique = new LinkedHashSet<>();
            for (Object item : raw) {
                String s = String.valueOf(item);
                if (!MedicationReminder.SCHEDULES.containsKey(s)) {
                    e.add("\"" + s + "\" is not a valid choice.");
                }
                unique.add(s);
            }
            schedules = new ArrayList<>(unique);
        }
        e.throwIfAny();

        // validate(): uses the submitted values only
        if ("custom".equals(frequency)) {
            if (start == null || end == null) {
                throw ApiException.badRequest("Start date and end date are required for custom frequency");
            }
            if (start.isAfter(end)) {
                throw ApiException.badRequest("Start date cannot be after end date");
            }
        }
        if (name != null) {
            r.setMedicineName(name);
        }
        if (d.has("strength")) {
            r.setStrength(strength);
        }
        if (d.has("start_date")) {
            r.setStartDate(start);
        }
        if (d.has("end_date")) {
            r.setEndDate(end);
        }
        if (frequency != null) {
            r.setFrequency(frequency);
        }
        if ("daily".equals(frequency)) {
            r.setStartDate(null);
            r.setEndDate(null);
        }
        if (timezone != null) {
            r.setTimezone(timezone);
        }
        if (schedules != null) {
            r.setPreferredSchedules(schedules);
        }
        if (active != null) {
            r.setActive(active);
        }
    }

    // ------------------------------------------------------------ notifications

    @GetMapping("/medication-notifications/")
    @Operation(summary = "The user's medication notifications (?is_read, ?page, ?page_size) with unread count")
    public ResponseEntity<Object> notifications(HttpServletRequest request) {
        User user = CurrentUser.get();
        String isRead = request.getParameter("is_read");
        Specification<MedicationNotification> spec = (r, q, cb) -> cb.equal(r.get("user").get("id"), user.getId());
        if (isRead != null) {
            boolean value = List.of("true", "1", "yes").contains(isRead.toLowerCase());
            spec = spec.and((r, q, cb) -> cb.equal(r.get("isRead"), value));
        }
        Instant now = Instant.now();
        ResponseEntity<Object> page = Crud.page(notifications, spec, Crud.NEWEST_FIRST, request, n -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", n.getId());
            m.put("title", n.getTitle());
            m.put("body", n.getBody());
            m.put("medication_data", n.getMedicationData());
            m.put("is_read", n.isRead());
            m.put("created_at", Json.dt(n.getCreatedAt()));
            m.put("time_ago", timesince(n.getCreatedAt(), now));
            return m;
        });
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("unread_count", notifications.countByUserIdAndIsReadFalse(user.getId()));
        meta.put("total_count", notifications.count(spec));
        // "data" holds the whole paginated envelope, as in the Django view
        return ApiResponse.success(200).message("Medication notifications retrieved successfully.")
                .data(page.getBody()).put("meta", meta).build();
    }

    /** django.utils.timesince.timesince (depth 2, non-breaking spaces). */
    static String timesince(Instant from, Instant now) {
        if (from == null) {
            return "0 minutes";
        }
        LocalDate d1 = from.atOffset(ZoneOffset.UTC).toLocalDate();
        LocalDate d2 = now.atOffset(ZoneOffset.UTC).toLocalDate();
        long leap = leapDays(d1.getYear(), d2.getYear());
        if (leap != 0) {
            if (d1.isLeapYear()) {
                leap -= 1;
            } else if (d2.isLeapYear()) {
                leap += 1;
            }
        }
        long since = Duration.between(from, now).minusDays(leap).getSeconds();
        if (since <= 0) {
            return "0 minutes";
        }
        long[] seconds = {31_536_000L, 2_592_000L, 604_800L, 86_400L, 3_600L, 60L};
        String[] names = {"year", "month", "week", "day", "hour", "minute"};
        int i = 0;
        while (i < seconds.length && since / seconds[i] == 0) {
            i++;
        }
        if (i == seconds.length) {
            return "0 minutes";
        }
        List<String> parts = new ArrayList<>();
        while (i < seconds.length && parts.size() < 2) {
            long count = since / seconds[i];
            if (count == 0) {
                break;
            }
            parts.add(count + " " + names[i] + (count == 1 ? "" : "s"));
            since -= seconds[i] * count;
            i++;
        }
        return String.join(", ", parts);
    }

    /** calendar.leapdays(y1, y2): leap years in [y1, y2). */
    private static long leapDays(int y1, int y2) {
        y1--;
        y2--;
        return (y2 / 4 - y1 / 4) - (y2 / 100 - y1 / 100) + (y2 / 400 - y1 / 400);
    }
}
