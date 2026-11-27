package com.yaz.youthconnect.integrations;

import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.Notification;
import com.google.firebase.messaging.SendResponse;
import com.yaz.youthconnect.reminders.MedicationNotification;
import com.yaz.youthconnect.reminders.MedicationNotificationRepository;
import com.yaz.youthconnect.reminders.UserDeviceToken;
import com.yaz.youthconnect.reminders.UserDeviceTokenRepository;
import com.yaz.youthconnect.users.User;

import tools.jackson.databind.ObjectMapper;

/**
 * Port of utils/firebase_service.py. The Firebase app is initialised lazily
 * from FIREBASE_CREDENTIALS_PATH (or Google application default credentials),
 * so the API starts even when push notifications are not configured.
 */
@Service
public class FirebaseService {

    private static final Logger log = LoggerFactory.getLogger(FirebaseService.class);
    private static final int BATCH_SIZE = 500;
    private static final int MAX_ATTEMPTS = 3;

    private final String credentialsPath;
    private final UserDeviceTokenRepository tokens;
    private final MedicationNotificationRepository notifications;
    private final ObjectMapper json;
    private volatile FirebaseApp app;

    public FirebaseService(@Value("${app.firebase.credentials-path}") String credentialsPath,
                           UserDeviceTokenRepository tokens, MedicationNotificationRepository notifications,
                           ObjectMapper json) {
        this.credentialsPath = credentialsPath;
        this.tokens = tokens;
        this.notifications = notifications;
        this.json = json;
    }

    private synchronized FirebaseApp app() {
        if (app != null) {
            return app;
        }
        try {
            if (!FirebaseApp.getApps().isEmpty()) {
                app = FirebaseApp.getInstance();
                return app;
            }
            GoogleCredentials credentials;
            if (credentialsPath != null && Files.exists(Path.of(credentialsPath))) {
                try (InputStream in = new FileInputStream(credentialsPath)) {
                    credentials = GoogleCredentials.fromStream(in);
                }
            } else {
                credentials = GoogleCredentials.getApplicationDefault();
            }
            app = FirebaseApp.initializeApp(FirebaseOptions.builder().setCredentials(credentials).build());
            return app;
        } catch (Exception e) {
            log.error("Failed to initialize Firebase Admin SDK: {}", e.getMessage());
            return null;
        }
    }

    public Map<String, Object> sendToTokens(List<String> deviceTokens, String title, String body,
                                            Map<String, String> data) {
        if (deviceTokens.isEmpty()) {
            return result(false, "No tokens provided", 0, 0, List.of());
        }
        FirebaseApp firebase = app();
        if (firebase == null) {
            log.error("Firebase app is unavailable; skip notification send");
            List<Map<String, String>> failed = deviceTokens.stream()
                    .map(t -> Map.of("token", t, "error", "app_unavailable")).toList();
            return result(false, "Firebase app not initialized", 0, deviceTokens.size(), failed);
        }
        int success = 0;
        int failure = 0;
        List<Map<String, String>> failed = new ArrayList<>();
        for (int start = 0; start < deviceTokens.size(); start += BATCH_SIZE) {
            List<String> batch = deviceTokens.subList(start, Math.min(start + BATCH_SIZE, deviceTokens.size()));
            MulticastMessage message = MulticastMessage.builder()
                    .setNotification(Notification.builder().setTitle(title).setBody(body).build())
                    .putAllData(data == null ? Map.of() : data)
                    .addAllTokens(batch)
                    .build();
            for (int attempt = 1; ; attempt++) {
                try {
                    BatchResponse response = FirebaseMessaging.getInstance(firebase).sendEachForMulticast(message);
                    List<SendResponse> responses = response.getResponses();
                    for (int i = 0; i < responses.size(); i++) {
                        if (responses.get(i).isSuccessful()) {
                            success++;
                        } else {
                            failure++;
                            var ex = responses.get(i).getException();
                            failed.add(Map.of("token", batch.get(i), "error",
                                    ex == null ? "unknown_error" : String.valueOf(ex.getMessagingErrorCode() != null
                                            ? ex.getMessagingErrorCode() : ex.getMessage())));
                        }
                    }
                    break;
                } catch (Exception e) {
                    boolean deadline = e.getMessage() != null && e.getMessage().toLowerCase().contains("deadline");
                    if (deadline && attempt < MAX_ATTEMPTS) {
                        sleep((long) (800 * Math.pow(2, attempt - 1)));
                        continue;
                    }
                    log.error("Unexpected error while sending multicast: {}", e.getMessage());
                    failure += batch.size();
                    String reason = deadline ? "deadline_exceeded"
                            : (e.getMessage() == null ? "unhandled_exception" : e.getMessage());
                    batch.forEach(t -> failed.add(Map.of("token", t, "error", reason)));
                    break;
                }
            }
        }
        return result(success > 0 && failure == 0,
                "Successfully sent " + success + " notifications, failed " + failure, success, failure,
                failed.subList(0, Math.min(10, failed.size())));
    }

    /** Sends to all active tokens of a user; medication reminders are also stored as notifications. */
    public Map<String, Object> sendToUser(User user, String title, String body, Map<String, String> data,
                                          Map<String, Object> dbData) {
        List<String> userTokens = tokens.activeTokens(user.getId());
        MedicationNotification saved = null;
        if ("Medication Reminder".equals(title)) {
            try {
                MedicationNotification n = new MedicationNotification();
                n.setUser(user);
                n.setTitle(title);
                n.setBody(body);
                n.setMedicationData(dbData != null ? dbData : (data == null ? Map.of() : data));
                saved = notifications.save(n);
            } catch (Exception e) {
                log.error("Failed to save medication notification to database: {}", e.getMessage());
            }
        }
        Map<String, Object> result = userTokens.isEmpty()
                ? result(false, "No active device tokens found for user", 0, 0, List.of())
                : sendToTokens(userTokens, title, body, data);
        if (saved != null) {
            saved.setSent(Boolean.TRUE.equals(result.get("success")));
            notifications.save(saved);
        }
        return result;
    }

    /** send_medication_reminder: one notification listing every medicine due now. */
    public Map<String, Object> sendMedicationReminder(User user, List<Map<String, Object>> medications) {
        if (medications.isEmpty()) {
            return result(false, "No medications to remind about", 0, 0, List.of());
        }
        List<String> lines = new ArrayList<>();
        for (Map<String, Object> med : medications) {
            String text = String.valueOf(med.get("medicine_name"));
            Object strength = med.get("strength");
            if (strength != null && !String.valueOf(strength).isEmpty()) {
                text += " (" + strength + ")";
            }
            lines.add(text);
        }
        String body = "Time to take your medications:\n- " + String.join("\n- ", lines);
        Map<String, String> push = new LinkedHashMap<>();
        push.put("type", "medication_reminder");
        push.put("medication_count", String.valueOf(medications.size()));
        push.put("medications", json.writeValueAsString(medications));
        Map<String, Object> db = new LinkedHashMap<>();
        db.put("type", "medication_reminder");
        db.put("medication_count", medications.size());
        db.put("medications", medications);
        return sendToUser(user, "Medication Reminder", body, push, db);
    }

    /** register_device_token: one token per (user, device_type); returns [success, created]. */
    public boolean[] registerDeviceToken(User user, String token, String deviceType) {
        try {
            var existing = tokens.findFirstByUserIdAndDeviceType(user.getId(), deviceType);
            UserDeviceToken t = existing.orElseGet(UserDeviceToken::new);
            t.setUser(user);
            t.setDeviceType(deviceType);
            t.setToken(token);
            t.setActive(true);
            tokens.save(t);
            log.info("Device token {} for user {} ({} device)", existing.isEmpty() ? "created" : "updated",
                    user.getId(), deviceType);
            return new boolean[]{true, existing.isEmpty()};
        } catch (Exception e) {
            log.error("Error registering device token: {}", e.getMessage());
            return new boolean[]{false, false};
        }
    }

    private static Map<String, Object> result(boolean success, String message, int ok, int failed,
                                              List<Map<String, String>> failedTokens) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("success", success);
        r.put("message", message);
        r.put("success_count", ok);
        r.put("failure_count", failed);
        r.put("failed_tokens", failedTokens);
        return r;
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
