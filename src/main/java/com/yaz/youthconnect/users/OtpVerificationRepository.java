package com.yaz.youthconnect.users;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OtpVerificationRepository extends JpaRepository<OtpVerification, Long> {

    /** Django model ordering is -created_at, so .first() is the newest matching OTP. */
    Optional<OtpVerification> findFirstByEmailAndOtpCodeAndPurposeAndIsUsedFalseOrderByCreatedAtDesc(
            String email, String otpCode, String purpose);

    Optional<OtpVerification> findFirstByPhoneNumberAndOtpCodeAndPurposeAndIsUsedFalseOrderByCreatedAtDesc(
            String phoneNumber, String otpCode, String purpose);
}
