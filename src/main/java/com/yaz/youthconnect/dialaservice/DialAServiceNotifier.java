package com.yaz.youthconnect.dialaservice;

import java.time.Year;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.yaz.youthconnect.integrations.EmailService;

/**
 * Port of admin_panel/signals.py: emails ADMIN_EMAIL when a new
 * dial-a-service request is created. Failures never break the request.
 */
@Component
public class DialAServiceNotifier {

    private static final Logger log = LoggerFactory.getLogger(DialAServiceNotifier.class);
    private static final DateTimeFormatter SERVICE_DATE = DateTimeFormatter.ofPattern("MMMM dd, yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter REQUEST_DATE =
            DateTimeFormatter.ofPattern("MMMM dd, yyyy 'at' h:mm a", Locale.ENGLISH).withZone(ZoneOffset.UTC);

    private final EmailService email;

    public DialAServiceNotifier(EmailService email) {
        this.email = email;
    }

    public void newRequest(DialAService d) {
        String admin = email.getAdminEmail();
        if (admin == null || admin.isBlank()) {
            log.warn("ADMIN_EMAIL not configured. Skipping email notification.");
            return;
        }
        try {
            Map<String, Object> dial = new LinkedHashMap<>();
            dial.put("id", d.getId());
            dial.put("name", d.getName());
            dial.put("phone_number", d.getPhoneNumber());
            dial.put("service", d.getService());
            Map<String, Object> user = new LinkedHashMap<>();
            user.put("full_name", d.getUser().getFullName());
            user.put("email", d.getUser().getEmail());

            Map<String, Object> vars = new HashMap<>();
            vars.put("dial_service", dial);
            vars.put("user", user);
            vars.put("category", Map.of("name", d.getCategory().getName()));
            vars.put("province", d.getProvince() == null ? null : Map.of("name", d.getProvince().getName()));
            vars.put("district", d.getDistrict() == null ? null : Map.of("name", d.getDistrict().getName()));
            vars.put("service_date", SERVICE_DATE.format(d.getPickADate()));
            vars.put("request_date", REQUEST_DATE.format(d.getCreatedAt()));
            vars.put("year", Year.now(ZoneOffset.UTC).getValue());

            boolean ok = email.sendEmail("New Dial-A-Service Request - " + d.getCategory().getName(), List.of(admin),
                    "emails/dial_a_service_notification", vars);
            if (ok) {
                log.info("Dial-a-service notification email sent for request #{}", d.getId());
            } else {
                log.error("Failed to send dial-a-service notification email for request #{}", d.getId());
            }
        } catch (Exception e) {
            log.error("Error sending dial-a-service notification email: {}", e.getMessage());
        }
    }
}
