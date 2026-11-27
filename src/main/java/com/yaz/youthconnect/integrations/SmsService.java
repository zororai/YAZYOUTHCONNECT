package com.yaz.youthconnect.integrations;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

/**
 * Port of utils/sms_service.py. Sends SMS through Twilio's REST API
 * (POST /2010-04-01/Accounts/{sid}/Messages.json). Failures are logged and
 * return false, like the Django service.
 */
@Service
public class SmsService {

    private static final Logger log = LoggerFactory.getLogger(SmsService.class);
    private static final Map<String, String> PURPOSE_DISPLAY = Map.of(
            "verification", "account verification",
            "reset_password", "password reset");

    private final String accountSid;
    private final String authToken;
    private final String fromNumber;
    private final RestClient client;

    public SmsService(@Value("${app.twilio.account-sid}") String accountSid,
                      @Value("${app.twilio.auth-token}") String authToken,
                      @Value("${app.twilio.phone-number}") String fromNumber) {
        this.accountSid = accountSid;
        this.authToken = authToken;
        this.fromNumber = fromNumber;
        this.client = RestClient.builder().baseUrl("https://api.twilio.com").build();
    }

    public boolean sendSms(String to, String message) {
        if (isBlank(accountSid) || isBlank(authToken) || isBlank(fromNumber)) {
            log.error("Twilio credentials not configured in settings");
            return false;
        }
        if (!to.startsWith("+")) {
            log.warn("Phone number {} may not be in E.164 format", to);
        }
        try {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("To", to);
            form.add("From", fromNumber);
            form.add("Body", message);
            String basic = Base64.getEncoder()
                    .encodeToString((accountSid + ":" + authToken).getBytes(StandardCharsets.UTF_8));
            client.post()
                    .uri("/2010-04-01/Accounts/{sid}/Messages.json", accountSid)
                    .header("Authorization", "Basic " + basic)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .toBodilessEntity();
            log.info("SMS sent successfully to {}", to);
            return true;
        } catch (Exception e) {
            log.error("Failed to send SMS to {}: {}", to, e.getMessage());
            return false;
        }
    }

    public boolean sendOtpSms(String countryCode, String phoneNumber, String otpCode, String purpose) {
        String full = formatPhoneNumber(countryCode, phoneNumber);
        String display = PURPOSE_DISPLAY.getOrDefault(purpose, "verification");
        String message = "Your Youth Connect OTP for " + display + " is: " + otpCode
                + ". This code will expire in 10 minutes. Do not share this code with anyone.";
        return sendSms(full, message);
    }

    /** Country code + number in E.164 format; defaults to +1 like the Django code. */
    public static String formatPhoneNumber(String countryCode, String phoneNumber) {
        String cc;
        if (countryCode != null && !countryCode.isBlank()) {
            cc = countryCode.trim();
            if (!cc.startsWith("+")) {
                cc = "+" + cc;
            }
        } else {
            cc = "+1";
        }
        String number = phoneNumber == null ? "" : phoneNumber.trim()
                .replace(" ", "").replace("-", "").replace("(", "").replace(")", "");
        return cc + number;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
