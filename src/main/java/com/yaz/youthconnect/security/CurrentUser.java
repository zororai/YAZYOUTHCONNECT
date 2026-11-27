package com.yaz.youthconnect.security;

import java.util.Optional;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import com.yaz.youthconnect.common.ApiException;
import com.yaz.youthconnect.users.User;

/** Static access to {@code request.user}. */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static Optional<User> optional() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthUser au) {
            return Optional.of(au.getUser());
        }
        return Optional.empty();
    }

    /** The logged-in user, or 401 "Authentication credentials were not provided." */
    public static User get() {
        return optional().orElseThrow(
                () -> ApiException.unauthorized("Authentication credentials were not provided."));
    }

    public static boolean isAuthenticated() {
        return optional().isPresent();
    }
}
