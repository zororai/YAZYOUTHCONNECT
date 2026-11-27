package com.yaz.youthconnect.users;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Replacement for Django's {@code manage.py createsuperuser}.
 * Set ADMIN_BOOTSTRAP_EMAIL and ADMIN_BOOTSTRAP_PASSWORD; on startup a
 * superuser is created if no user with that email exists yet.
 */
@Component
public class SuperuserBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SuperuserBootstrap.class);

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final String email;
    private final String password;
    private final String fullName;

    public SuperuserBootstrap(UserRepository users, PasswordEncoder encoder,
                              @Value("${ADMIN_BOOTSTRAP_EMAIL:}") String email,
                              @Value("${ADMIN_BOOTSTRAP_PASSWORD:}") String password,
                              @Value("${ADMIN_BOOTSTRAP_NAME:Admin}") String fullName) {
        this.users = users;
        this.encoder = encoder;
        this.email = email;
        this.password = password;
        this.fullName = fullName;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank() || users.existsByEmail(email)) {
            return;
        }
        User admin = new User();
        admin.setEmail(email);
        admin.setFullName(fullName);
        admin.setPassword(encoder.encode(password));
        admin.setSuperuser(true);
        admin.setStaff(true);
        admin.setVerified(true);
        users.save(admin);
        log.info("Created superuser {}", email);
    }
}
