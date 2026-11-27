package com.yaz.youthconnect.users;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.yaz.youthconnect.common.ApiException;
import com.yaz.youthconnect.common.ApiResponse;
import com.yaz.youthconnect.common.FieldErrors;
import com.yaz.youthconnect.common.MediaStorage;
import com.yaz.youthconnect.common.RequestData;
import com.yaz.youthconnect.common.Validators;
import com.yaz.youthconnect.integrations.EmailService;
import com.yaz.youthconnect.integrations.SmsService;
import com.yaz.youthconnect.security.JwtService;

import io.jsonwebtoken.JwtException;

/** Port of users/views.py and users/serializers.py. */
@Service
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final java.util.List<String> OTP_PURPOSES =
            java.util.List.of(OtpVerification.PURPOSE_VERIFICATION, OtpVerification.PURPOSE_RESET_PASSWORD);

    private final UserRepository users;
    private final OtpVerificationRepository otps;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwt;
    private final UserMapper mapper;
    private final EmailService email;
    private final SmsService sms;
    private final MediaStorage media;

    public AuthService(UserRepository users, OtpVerificationRepository otps, PasswordEncoder passwordEncoder,
                       JwtService jwt, UserMapper mapper, EmailService email, SmsService sms, MediaStorage media) {
        this.users = users;
        this.otps = otps;
        this.passwordEncoder = passwordEncoder;
        this.jwt = jwt;
        this.mapper = mapper;
        this.email = email;
        this.sms = sms;
        this.media = media;
    }

    /** users/utils.generate_otp: 6 random digits. */
    static String generateOtp() {
        StringBuilder sb = new StringBuilder(6);
        for (int i = 0; i < 6; i++) {
            sb.append(RANDOM.nextInt(10));
        }
        return sb.toString();
    }

    private static String emptyToNull(String s) {
        return (s == null || s.isEmpty()) ? null : s;
    }

    // ------------------------------------------------------------------ register

    @Transactional
    public ResponseEntity<Object> register(RequestData data) {
        Validators.validateBlankFields(data, "full_name", "password");
        if (!data.isBlank("email")) {
            Validators.validateEmailFormat(data, "email");
        }

        FieldErrors errors = new FieldErrors();
        String fullName = errors.requiredString(data, "full_name", 255);
        String mail = emptyToNull(errors.email(data, "email", false, true, false));
        String password = errors.requiredString(data, "password", 128);
        String countryCode = emptyToNull(errors.optionalString(data, "country_code", 10));
        String phone = emptyToNull(errors.optionalString(data, "phone_number", 20));
        errors.throwIfAny();

        if (mail == null && phone == null) {
            throw ApiException.badRequest("Either email or phone number must be provided.");
        }

        User existingInactive = null;
        if (mail != null) {
            Optional<User> existing = users.findFirstByEmail(mail);
            if (existing.isPresent() && existing.get().isActive()) {
                throw ApiException.badRequest("A user with this email already exists.");
            }
            if (existing.isPresent()) {
                existingInactive = existing.get();
            }
        }
        if (phone != null) {
            Optional<User> existing = users.findFirstByPhoneNumber(phone);
            if (existing.isPresent() && existing.get().isActive()) {
                throw ApiException.badRequest("A user with this phone number already exists.");
            }
            if (existing.isPresent()) {
                existingInactive = existing.get();
            }
        }

        User user;
        String messagePrefix = "";
        if (existingInactive != null) {
            // Reactivation flow: stays inactive until the OTP is verified.
            user = existingInactive;
            user.setFullName(fullName != null ? fullName : user.getFullName());
            user.setPassword(passwordEncoder.encode(password));
            user.setVerified(false);
            users.save(user);
            messagePrefix = "Welcome back! ";
        } else {
            user = new User();
            user.setFullName(fullName);
            // Phone-only users get an internal email to satisfy the unique constraint.
            user.setEmail(mail == null ? phone + "@phone.youth-connect.local" : mail);
            user.setPassword(passwordEncoder.encode(password));
            user.setCountryCode(countryCode);
            user.setPhoneNumber(phone);
            user.setStaff(false);
            users.save(user);
        }

        boolean reactivation = existingInactive != null;
        String otpCode = generateOtp();
        String otpSentTo;
        String message;
        if (mail != null) {
            otps.save(OtpVerification.forEmail(mail, otpCode, OtpVerification.PURPOSE_VERIFICATION));
            email.sendOtpEmail(mail, otpCode, user.getFullName(), OtpVerification.PURPOSE_VERIFICATION);
            otpSentTo = "email";
            message = reactivation
                    ? messagePrefix + "Please check your email for OTP verification to reactivate your account."
                    : "User registered successfully. Please check your email for OTP verification.";
        } else {
            otps.save(OtpVerification.forPhone(phone, otpCode, OtpVerification.PURPOSE_VERIFICATION));
            sms.sendOtpSms(data.has("country_code") ? countryCode : "+1", phone, otpCode,
                    OtpVerification.PURPOSE_VERIFICATION);
            otpSentTo = "phone";
            message = reactivation
                    ? messagePrefix + "Please check your phone for OTP verification to reactivate your account."
                    : "User registered successfully. Please check your phone for OTP verification.";
        }

        Map<String, Object> body = mapper.profile(user);
        body.put("otp_sent_to", otpSentTo);
        body.put("is_reactivation", reactivation);
        return ApiResponse.created(message, body);
    }

    // ------------------------------------------------------------------ login

    @Transactional(readOnly = true)
    public ResponseEntity<Object> login(RequestData data) {
        Validators.validateBlankFields(data, "password");
        FieldErrors errors = new FieldErrors();
        String identifier = errors.requiredString(data, "identifier", 0);
        errors.throwIfAny();
        String password = data.getString("password");

        User user = users.findFirstByEmailAndIsSuperuserFalseAndIsStaffFalse(identifier)
                .or(() -> users.findFirstByPhoneNumberAndIsSuperuserFalseAndIsStaffFalse(identifier))
                .orElseThrow(() -> ApiException.badRequest("Invalid credentials."));
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw ApiException.badRequest("Invalid credentials.");
        }
        if (!user.isActive()) {
            throw ApiException.badRequest(
                    "Your account has been deleted or disabled by admin. You can no longer access the app.");
        }

        Map<String, Object> body = mapper.profile(user);
        if (user.isVerified() || user.isStaff()) {
            body.put("access", jwt.createAccessToken(user));
        }
        return ApiResponse.ok("User logged in successfully.", body);
    }

    @Transactional(readOnly = true)
    public ResponseEntity<Object> adminLogin(RequestData data) {
        Validators.validateBlankFields(data, "identifier", "password");
        String identifier = data.getString("identifier").trim();
        String password = data.getString("password");

        User user = users.findFirstByEmail(identifier)
                .filter(u -> u.isSuperuser() || u.isStaff())
                .orElseThrow(() -> ApiException.badRequest("Invalid credentials."));
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw ApiException.badRequest("Invalid credentials.");
        }
        if (!user.isActive()) {
            throw ApiException.badRequest("Your account has been disabled. Please contact the administrator.");
        }

        Map<String, Object> body = mapper.adminProfile(user);
        body.put("access", jwt.createAccessToken(user));
        String message = user.isSuperuser() ? "Superuser logged in successfully."
                : user.isStaff() ? "Staff logged in successfully." : "Logged in successfully.";
        return ApiResponse.ok(message, body);
    }

    // ------------------------------------------------------------------ profile

    public ResponseEntity<Object> getProfile(User user) {
        return ApiResponse.success(200).data(mapper.profile(user)).build();
    }

    @Transactional
    public ResponseEntity<Object> updateProfile(User current, RequestData data) {
        User user = users.findById(current.getId()).orElseThrow(ApiException::notFound);
        FieldErrors errors = new FieldErrors();
        String fullName = errors.string(data, "full_name", true, false, 255, true);
        MultipartFile image = errors.image(data, "profile_image");
        errors.throwIfAny();

        if (fullName != null) {
            user.setFullName(fullName);
        }
        if (image != null) {
            user.setProfileImage(media.save(image, "users/profile_images/"));
        } else if (data.has("profile_image") && !data.hasFile("profile_image")
                && (data.isBlankValue("profile_image") || "null".equals(data.getString("profile_image")))) {
            user.setProfileImage(null);
        }
        users.save(user);
        return ApiResponse.ok("Profile updated successfully.", mapper.profile(user));
    }

    @Transactional
    public ResponseEntity<Object> changePassword(User current, RequestData data) {
        Validators.validateBlankFields(data, "old_password", "new_password");
        User user = users.findById(current.getId()).orElseThrow(ApiException::notFound);
        if (!passwordEncoder.matches(data.getString("old_password"), user.getPassword())) {
            return ApiResponse.error(400, "Old password is incorrect.");
        }
        user.setPassword(passwordEncoder.encode(data.getString("new_password")));
        users.save(user);
        return ApiResponse.ok("Password changed successfully.");
    }

    // ------------------------------------------------------------------ OTP

    @Transactional
    public ResponseEntity<Object> sendOtp(RequestData data) {
        Validators.validateBlankFields(data, "purpose");
        String mail = emptyToNull(data.getString("email"));
        String phone = emptyToNull(data.getString("phone_number"));
        String purpose = data.getString("purpose");

        if (mail == null && phone == null) {
            return ApiResponse.error(400, "Either email or phone number must be provided.");
        }
        if (mail != null) {
            Validators.validateEmailFormat(data, "email");
            if (!users.existsByEmail(mail)) {
                return ApiResponse.error(400, "User with this email is not registered.");
            }
        }
        if (phone != null && !users.existsByPhoneNumber(phone)) {
            return ApiResponse.error(400, "User with this phone number is not registered.");
        }

        String otpCode = generateOtp();
        Map<String, Object> body = new LinkedHashMap<>();
        String message;
        if (mail != null) {
            String userName = users.findFirstByEmail(mail).map(User::getFullName).orElse("User");
            otps.save(OtpVerification.forEmail(mail, otpCode, purpose));
            email.sendOtpEmail(mail, otpCode, userName, purpose);
            body.put("otp_sent_to", "email");
            message = "OTP sent successfully to your email.";
        } else {
            String countryCode = users.findFirstByPhoneNumber(phone).map(User::getCountryCode).orElse("+1");
            otps.save(OtpVerification.forPhone(phone, otpCode, purpose));
            sms.sendOtpSms(countryCode, phone, otpCode, purpose);
            body.put("otp_sent_to", "phone");
            message = "OTP sent successfully to your phone number.";
        }
        return ApiResponse.ok(message, body);
    }

    @Transactional
    public ResponseEntity<Object> verifyOtp(RequestData data) {
        Validators.validateBlankFields(data, "otp_code", "purpose");
        FieldErrors errors = new FieldErrors();
        String mail = emptyToNull(errors.email(data, "email", false, true, false));
        String phone = emptyToNull(errors.optionalString(data, "phone_number", 15));
        String otpCode = errors.requiredString(data, "otp_code", 10);
        String purpose = errors.choice(data, "purpose", OTP_PURPOSES, true, false);
        errors.throwIfAny();
        if (mail == null && phone == null) {
            throw ApiException.badRequest("Either email or phone number must be provided.");
        }

        Optional<OtpVerification> record;
        Optional<User> user = Optional.empty();
        if (mail != null) {
            record = otps.findFirstByEmailAndOtpCodeAndPurposeAndIsUsedFalseOrderByCreatedAtDesc(mail, otpCode, purpose);
            if (record.isPresent()) {
                user = users.findFirstByEmail(mail);
            }
        } else {
            record = otps.findFirstByPhoneNumberAndOtpCodeAndPurposeAndIsUsedFalseOrderByCreatedAtDesc(phone, otpCode, purpose);
            if (record.isPresent()) {
                user = users.findFirstByPhoneNumber(phone);
            }
        }

        if (record.isEmpty() || (record.get().getExpiryTime() != null
                && record.get().getExpiryTime().isBefore(Instant.now()))) {
            return ApiResponse.error(400, "Invalid or expired OTP.");
        }

        ApiResponse response = ApiResponse.success(200);
        if (user.isPresent() && OtpVerification.PURPOSE_VERIFICATION.equals(purpose)) {
            User u = user.get();
            u.setActive(true);   // reactivate a deactivated account
            u.setVerified(true);
            users.save(u);
            Map<String, Object> body = mapper.profile(u);
            body.put("access", jwt.createAccessToken(u));
            response.message("User verified successfully.").data(body);
        } else if (user.isPresent() && OtpVerification.PURPOSE_RESET_PASSWORD.equals(purpose)) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("access", jwt.createAccessToken(user.get()));
            response.message("OTP verified successfully.").data(body);
        } else {
            response.message("OTP verified successfully.");
        }
        otps.delete(record.get());
        return response.build();
    }

    @Transactional
    public ResponseEntity<Object> resetPassword(RequestData data) {
        Validators.validateBlankFields(data, "new_password", "access_token");
        String mail = emptyToNull(data.getString("email"));
        String phone = emptyToNull(data.getString("phone_number"));
        if (mail == null && phone == null) {
            throw ApiException.badRequest("Either email or phone number must be provided.");
        }

        Long userId;
        try {
            userId = jwt.parseUserId(data.getString("access_token"));
        } catch (JwtException | IllegalArgumentException e) {
            return ApiResponse.error(401, "Invalid access token.");
        }
        Optional<User> found = users.findById(userId);
        if (found.isEmpty()) {
            return ApiResponse.error(404, "User not found.");
        }
        User user = found.get();
        if (mail != null && !mail.equals(user.getEmail())) {
            return ApiResponse.error(400, "Unauthorized user. Please login again.");
        }
        if (phone != null && !phone.equals(user.getPhoneNumber())) {
            return ApiResponse.error(400, "Unauthorized user. Please login again.");
        }
        String newPassword = data.getString("new_password");
        if (passwordEncoder.matches(newPassword, user.getPassword())) {
            return ApiResponse.error(400, "New password cannot be the same as the last password.");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        users.save(user);
        return ApiResponse.ok("Password reset successfully.");
    }

    // ------------------------------------------------------------------ account

    /** Deactivates instead of deleting (DeleteAccountAPIView). */
    @Transactional
    public ResponseEntity<Object> deactivate(User current) {
        User user = users.findById(current.getId()).orElseThrow(ApiException::notFound);
        user.setActive(false);
        users.save(user);
        return ApiResponse.ok("Account deactivated successfully.");
    }
}
