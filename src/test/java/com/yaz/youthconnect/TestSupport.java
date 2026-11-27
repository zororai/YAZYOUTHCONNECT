package com.yaz.youthconnect;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.yaz.youthconnect.security.JwtService;
import com.yaz.youthconnect.users.User;
import com.yaz.youthconnect.users.UserRepository;

/** Helpers shared by the integration tests. */
public final class TestSupport {

    private TestSupport() {
    }

    public static MockMvc mvc(WebApplicationContext context) {
        return MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    public static User user(UserRepository users, PasswordEncoder encoder, String email, boolean superuser,
                            boolean staff) {
        return users.findFirstByEmail(email).orElseGet(() -> {
            User u = new User();
            u.setEmail(email);
            u.setFullName(email.substring(0, email.indexOf('@')));
            u.setPassword(encoder.encode("Secret123"));
            u.setSuperuser(superuser);
            u.setStaff(staff);
            u.setVerified(true);
            return users.save(u);
        });
    }

    public static String bearer(JwtService jwt, User user) {
        return "Bearer " + jwt.createAccessToken(user);
    }
}
