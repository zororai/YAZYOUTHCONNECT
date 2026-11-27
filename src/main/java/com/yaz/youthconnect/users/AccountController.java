package com.yaz.youthconnect.users;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.yaz.youthconnect.security.CurrentUser;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** /api/v1/delete-account/ (declared in api/urls.py in the Django app). */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Account")
public class AccountController {

    private final AuthService auth;

    public AccountController(AuthService auth) {
        this.auth = auth;
    }

    @DeleteMapping("/delete-account/")
    @Operation(summary = "Deactivate the logged-in user's account (soft delete)")
    public ResponseEntity<Object> deleteAccount() {
        return auth.deactivate(CurrentUser.get());
    }
}
