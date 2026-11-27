package com.yaz.youthconnect.users;

import java.time.Duration;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import com.yaz.youthconnect.common.BaseEntity;

import lombok.Getter;
import lombok.Setter;

/** Port of users.models.OtpVerification (table users_otp_verifications). */
@Getter
@Setter
@Entity
@Table(name = "users_otp_verifications")
public class OtpVerification extends BaseEntity {

    public static final String PURPOSE_VERIFICATION = "verification";
    public static final String PURPOSE_RESET_PASSWORD = "reset_password";

    /** Default expiry: 10 minutes from creation. */
    public static final Duration EXPIRY = Duration.ofMinutes(10);

    @Column(length = 15)
    private String phoneNumber;

    @Column(length = 254)
    private String email;

    @Column(nullable = false, length = 10)
    private String otpCode;

    @Column(nullable = false, length = 30)
    private String purpose;

    @Column(nullable = false)
    private boolean isUsed = false;

    private Instant expiryTime;

    @PrePersist
    void defaultExpiry() {
        if (expiryTime == null) {
            expiryTime = Instant.now().plus(EXPIRY);
        }
    }

    public static OtpVerification forEmail(String email, String code, String purpose) {
        OtpVerification otp = new OtpVerification();
        otp.setEmail(email);
        otp.setOtpCode(code);
        otp.setPurpose(purpose);
        return otp;
    }

    public static OtpVerification forPhone(String phone, String code, String purpose) {
        OtpVerification otp = new OtpVerification();
        otp.setPhoneNumber(phone);
        otp.setOtpCode(code);
        otp.setPurpose(purpose);
        return otp;
    }
}
