package com.yaz.youthconnect.integrations;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import jakarta.mail.internet.MimeMessage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

/**
 * Port of utils/email_service.py. Sends HTML emails rendered from Thymeleaf
 * templates, with a plain-text fallback. Failures are logged and return false
 * (the request still succeeds), exactly like the Django service.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    private static final Map<String, String> PURPOSE_DISPLAY = Map.of(
            "verification", "Account Verification",
            "reset_password", "Password Reset");

    private final JavaMailSender mailSender;
    private final TemplateEngine templateEngine;
    private final String defaultFrom;
    private final String adminEmail;

    public EmailService(JavaMailSender mailSender, TemplateEngine templateEngine,
                        @Value("${app.email.from}") String defaultFrom,
                        @Value("${app.email.admin}") String adminEmail) {
        this.mailSender = mailSender;
        this.templateEngine = templateEngine;
        this.defaultFrom = defaultFrom;
        this.adminEmail = adminEmail;
    }

    public String getAdminEmail() {
        return adminEmail;
    }

    public boolean sendEmail(String subject, List<String> to, String template, Map<String, Object> variables) {
        try {
            Context ctx = new Context(Locale.ENGLISH);
            ctx.setVariables(variables);
            String html = templateEngine.process(template, ctx);
            String text = html.replaceAll("(?s)<style.*?</style>", "").replaceAll("<[^>]+>", "")
                    .replaceAll("[ \\t]+\\n", "\n").replaceAll("\\n{3,}", "\n\n").trim();

            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            if (defaultFrom != null && !defaultFrom.isBlank()) {
                helper.setFrom(defaultFrom);
            }
            helper.setTo(to.toArray(String[]::new));
            helper.setSubject(subject);
            helper.setText(text, html);
            mailSender.send(message);
            log.info("Email sent successfully to {}", to);
            return true;
        } catch (Exception e) {
            log.error("Failed to send email to {}: {}", to, e.getMessage());
            return false;
        }
    }

    public boolean sendOtpEmail(String email, String otpCode, String userName, String purpose) {
        String purposeDisplay = PURPOSE_DISPLAY.getOrDefault(purpose, "Verification");
        Map<String, Object> vars = new HashMap<>();
        vars.put("user_name", userName);
        vars.put("user_email", email);
        vars.put("otp_code", otpCode);
        vars.put("purpose_display", purposeDisplay);
        vars.put("expiry_minutes", 10);
        vars.put("current_time", DateTimeFormatter.ofPattern("MMMM dd, yyyy 'at' hh:mm a", Locale.ENGLISH)
                .withZone(ZoneOffset.UTC).format(Instant.now()));
        vars.put("year", java.time.Year.now(ZoneOffset.UTC).getValue());
        return sendEmail("Youth Connect - Your OTP for " + purposeDisplay, List.of(email),
                "emails/otp_verification", vars);
    }
}
