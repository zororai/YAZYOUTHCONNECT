package com.yaz.youthconnect.users;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Request body schemas shown in Swagger. Field names are the exact JSON keys
 * of the Django API (snake_case). Endpoints also accept multipart/form-data.
 */
@SuppressWarnings("unused")
final class AuthDocs {

    private AuthDocs() {
    }

    @Schema(name = "RegisterRequest", description = "Provide email OR phone_number (or both).")
    record Register(
            @Schema(example = "Tendai Moyo", requiredMode = Schema.RequiredMode.REQUIRED) String full_name,
            @Schema(example = "tendai@example.com") String email,
            @Schema(example = "+263") String country_code,
            @Schema(example = "771234567") String phone_number,
            @Schema(example = "Secret123!", requiredMode = Schema.RequiredMode.REQUIRED) String password) {
    }

    @Schema(name = "LoginRequest")
    record Login(
            @Schema(description = "Email or phone number", example = "tendai@example.com",
                    requiredMode = Schema.RequiredMode.REQUIRED) String identifier,
            @Schema(example = "Secret123!", requiredMode = Schema.RequiredMode.REQUIRED) String password) {
    }

    @Schema(name = "AdminLoginRequest")
    record AdminLogin(
            @Schema(description = "Admin / staff email", example = "admin@example.com",
                    requiredMode = Schema.RequiredMode.REQUIRED) String identifier,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String password) {
    }

    @Schema(name = "ProfileUpdateRequest", description = "Partial update. Send multipart/form-data to upload profile_image.")
    record ProfileUpdate(
            @Schema(example = "Tendai Moyo") String full_name,
            @Schema(type = "string", format = "binary") String profile_image) {
    }

    @Schema(name = "ChangePasswordRequest")
    record ChangePassword(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String old_password,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String new_password) {
    }

    @Schema(name = "SendOtpRequest", description = "Provide email OR phone_number.")
    record SendOtp(
            String email,
            String phone_number,
            @Schema(allowableValues = {"verification", "reset_password"},
                    requiredMode = Schema.RequiredMode.REQUIRED) String purpose) {
    }

    @Schema(name = "OtpVerifyRequest", description = "Provide email OR phone_number.")
    record OtpVerify(
            String email,
            String phone_number,
            @Schema(example = "123456", requiredMode = Schema.RequiredMode.REQUIRED) String otp_code,
            @Schema(allowableValues = {"verification", "reset_password"},
                    requiredMode = Schema.RequiredMode.REQUIRED) String purpose) {
    }

    @Schema(name = "ResetPasswordRequest", description = "access_token comes from /auth/otp-verify/ with purpose=reset_password.")
    record ResetPassword(
            String email,
            String phone_number,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String new_password,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String access_token) {
    }
}
