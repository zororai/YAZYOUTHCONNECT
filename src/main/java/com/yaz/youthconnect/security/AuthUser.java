package com.yaz.youthconnect.security;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.yaz.youthconnect.users.User;

/** Spring Security principal wrapping the {@link User} entity. */
public class AuthUser implements UserDetails {

    private final User user;

    public AuthUser(User user) {
        this.user = user;
    }

    public User getUser() {
        return user;
    }

    public Long getId() {
        return user.getId();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        List<GrantedAuthority> roles = new ArrayList<>();
        roles.add(new SimpleGrantedAuthority("ROLE_USER"));
        if (user.isStaff()) {
            roles.add(new SimpleGrantedAuthority("ROLE_STAFF"));
        }
        if (user.isSuperuser()) {
            roles.add(new SimpleGrantedAuthority("ROLE_SUPERUSER"));
        }
        return roles;
    }

    @Override
    public String getPassword() {
        return user.getPassword();
    }

    @Override
    public String getUsername() {
        return user.displayName();
    }

    @Override
    public boolean isEnabled() {
        return user.isActive();
    }
}
