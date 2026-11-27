package com.yaz.youthconnect.reminders;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.yaz.youthconnect.integrations.FirebaseService;
import com.yaz.youthconnect.users.User;

/**
 * Replaces the Celery beat task utils.notification_tasks.send_medication_reminders.
 * Runs every 5 minutes (UTC) and pushes a reminder when it is within 5 minutes of
 * a preferred schedule (morning 07:00, afternoon 12:00, evening 19:00) in the
 * reminder's own time zone. Reminders sent in the last 50 minutes are skipped.
 */
@Component
@ConditionalOnProperty(name = "app.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class MedicationReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(MedicationReminderScheduler.class);
    private static final Map<String, int[]> SCHEDULE_TIMES = Map.of(
            "morning", new int[]{7, 0}, "afternoon", new int[]{12, 0}, "evening", new int[]{19, 0});

    private final MedicationReminderRepository reminders;
    private final MedicationNotificationRepository notifications;
    private final FirebaseService firebase;

    public MedicationReminderScheduler(MedicationReminderRepository reminders,
                                       MedicationNotificationRepository notifications, FirebaseService firebase) {
        this.reminders = reminders;
        this.notifications = notifications;
        this.firebase = firebase;
    }

    @Scheduled(cron = "0 0/5 * * * *", zone = "UTC")
    public void run() {
        Map<String, Integer> result = sendDueReminders(Instant.now());
        log.info("Medication reminder task completed. Sent: {}, Failed: {}", result.get("total_sent"),
                result.get("total_failed"));
    }

    /** The task body; {@code now} is a parameter so it can be tested. */
    public Map<String, Integer> sendDueReminders(Instant now) {
        record Due(MedicationReminder reminder, String schedule) {
        }
        List<Due> due = new ArrayList<>();
        for (MedicationReminder r : reminders.findByIsActiveTrue()) {
            ZoneId zone;
            try {
                zone = ZoneId.of(r.getTimezone() == null || r.getTimezone().isBlank() ? "UTC" : r.getTimezone());
            } catch (DateTimeException e) {
                log.warn("Skipping reminder {} due to unknown timezone '{}'", r.getId(), r.getTimezone());
                continue;
            }
            ZonedDateTime local = now.atZone(zone);
            LocalDate today = local.toLocalDate();
            if (!"daily".equals(r.getFrequency())) {
                if (r.getStartDate() == null || r.getEndDate() == null
                        || today.isBefore(r.getStartDate()) || today.isAfter(r.getEndDate())) {
                    continue;
                }
            }
            for (String schedule : r.schedules()) {
                int[] t = SCHEDULE_TIMES.get(schedule);
                if (t != null && t[0] == local.getHour() && Math.abs(local.getMinute() - t[1]) <= 5) {
                    due.add(new Due(r, schedule));
                    break;
                }
            }
        }

        // Skip reminders already notified in the last 50 minutes
        Set<Object> recent = new HashSet<>();
        for (Object data : notifications.recentSentData(now.minus(Duration.ofMinutes(50)))) {
            if (data instanceof Map<?, ?> m && m.get("medications") instanceof List<?> meds) {
                for (Object med : meds) {
                    if (med instanceof Map<?, ?> mm && mm.get("reminder_id") instanceof Number n) {
                        recent.add(n.longValue());
                    }
                }
            }
        }

        Map<Long, Map<String, List<MedicationReminder>>> byUser = new LinkedHashMap<>();
        for (Due d : due) {
            if (recent.contains(d.reminder().getId())) {
                continue;
            }
            byUser.computeIfAbsent(d.reminder().getUser().getId(), k -> new LinkedHashMap<>())
                    .computeIfAbsent(d.schedule(), k -> new ArrayList<>()).add(d.reminder());
        }

        int sent = 0;
        int failed = 0;
        for (Map.Entry<Long, Map<String, List<MedicationReminder>>> userEntry : byUser.entrySet()) {
            for (List<MedicationReminder> group : userEntry.getValue().values()) {
                try {
                    List<Map<String, Object>> meds = new ArrayList<>();
                    for (MedicationReminder r : group) {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("id", r.getId());
                        m.put("medicine_name", r.getMedicineName());
                        m.put("strength", r.getStrength());
                        m.put("reminder_id", r.getId());
                        meds.add(m);
                    }
                    User user = group.get(0).getUser();
                    Map<String, Object> result = firebase.sendMedicationReminder(user, meds);
                    if (Boolean.TRUE.equals(result.get("success"))) {
                        sent += (Integer) result.get("success_count");
                        failed += (Integer) result.get("failure_count");
                        log.info("Sent medication reminder to user {} for {} medications", userEntry.getKey(), meds.size());
                    } else {
                        Object count = result.get("failure_count");
                        failed += count instanceof Integer i ? i : meds.size();
                        log.error("Failed to send medication reminder to user {}: {}", userEntry.getKey(),
                                result.get("message"));
                    }
                } catch (Exception e) {
                    failed += group.size();
                    log.error("Error sending reminder to user {}: {}", userEntry.getKey(), e.getMessage());
                }
            }
        }
        Map<String, Integer> totals = new LinkedHashMap<>();
        totals.put("total_sent", sent);
        totals.put("total_failed", failed);
        totals.put("users_processed", byUser.size());
        return totals;
    }
}
