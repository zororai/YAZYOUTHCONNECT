package com.yaz.youthconnect.users;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.yaz.youthconnect.common.RequestData;
import com.yaz.youthconnect.security.CurrentUser;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Port of users/urls.py, mounted at /api/v1/auth/. */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Auth", description = "Registration, login, profile, OTP and password reset")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/register/")
    @SecurityRequirements
    @Operation(summary = "Register a user and send an OTP (email or SMS)",
            requestBody = @RequestBody(content = {
                    @Content(mediaType = "application/json", schema = @Schema(implementation = AuthDocs.Register.class)),
                    @Content(mediaType = "multipart/form-data", schema = @Schema(implementation = AuthDocs.Register.class))}))
    public ResponseEntity<Object> register(RequestData data) {
        return auth.register(data);
    }

    @PostMapping("/login/")
    @SecurityRequirements
    @Operation(summary = "App user login (email or phone). Returns data.access when verified",
            requestBody = @RequestBody(content = @Content(mediaType = "application/json",
                    schema = @Schema(implementation = AuthDocs.Login.class))))
    public ResponseEntity<Object> login(RequestData data) {
        return auth.login(data);
    }

    @PostMapping("/admin-login/")
    @SecurityRequirements
    @Operation(summary = "Admin panel login for superusers and staff",
            requestBody = @RequestBody(content = @Content(mediaType = "application/json",
                    schema = @Schema(implementation = AuthDocs.AdminLogin.class))))
    public ResponseEntity<Object> adminLogin(RequestData data) {
        return auth.adminLogin(data);
    }

    @GetMapping("/profile/")
    @Operation(summary = "Get the logged-in user's profile")
    public ResponseEntity<Object> profile() {
        return auth.getProfile(CurrentUser.get());
    }

    @PutMapping("/profile/")
    @Operation(summary = "Update full_name and/or profile_image (partial)",
            requestBody = @RequestBody(content = {
                    @Content(mediaType = "multipart/form-data", schema = @Schema(implementation = AuthDocs.ProfileUpdate.class)),
                    @Content(mediaType = "application/json", schema = @Schema(implementation = AuthDocs.ProfileUpdate.class))}))
    public ResponseEntity<Object> updateProfile(RequestData data) {
        return auth.updateProfile(CurrentUser.get(), data);
    }

    @PostMapping("/change-password/")
    @Operation(summary = "Change password (requires old_password)",
            requestBody = @RequestBody(content = @Content(mediaType = "application/json",
                    schema = @Schema(implementation = AuthDocs.ChangePassword.class))))
    public ResponseEntity<Object> changePassword(RequestData data) {
        return auth.changePassword(CurrentUser.get(), data);
    }

    @PostMapping("/otp-verify/")
    @SecurityRequirements
    @Operation(summary = "Verify an OTP. verification -> activates account + access token; reset_password -> access token",
            requestBody = @RequestBody(content = @Content(mediaType = "application/json",
                    schema = @Schema(implementation = AuthDocs.OtpVerify.class))))
    public ResponseEntity<Object> verifyOtp(RequestData data) {
        return auth.verifyOtp(data);
    }

    @PostMapping("/send-otp/")
    @SecurityRequirements
    @Operation(summary = "Send (or resend) an OTP to a registered email or phone",
            requestBody = @RequestBody(content = @Content(mediaType = "application/json",
                    schema = @Schema(implementation = AuthDocs.SendOtp.class))))
    public ResponseEntity<Object> sendOtp(RequestData data) {
        return auth.sendOtp(data);
    }

    @PostMapping("/reset-password/")
    @SecurityRequirements
    @Operation(summary = "Reset password using the access token from otp-verify",
            requestBody = @RequestBody(content = @Content(mediaType = "application/json",
                    schema = @Schema(implementation = AuthDocs.ResetPassword.class))))
    public ResponseEntity<Object> resetPassword(RequestData data) {
        return auth.resetPassword(data);
    }
}
