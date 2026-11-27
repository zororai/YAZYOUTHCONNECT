package com.yaz.youthconnect.users;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.jayway.jsonpath.JsonPath;

import com.yaz.youthconnect.security.DjangoPasswordEncoder;

@SpringBootTest
@ActiveProfiles("test")
class AuthFlowTests {

    @Autowired
    WebApplicationContext context;

    @Autowired
    OtpVerificationRepository otps;

    @Autowired
    UserRepository users;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private String otpFor(String email) {
        return otps.findAll().stream().filter(o -> email.equals(o.getEmail()))
                .reduce((a, b) -> b).orElseThrow().getOtpCode();
    }

    @Test
    void registerVerifyLoginProfileChangePasswordDelete() throws Exception {
        mvc.perform(post("/api/v1/auth/register/").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"full_name\":\"Tendai Moyo\",\"email\":\"tendai@example.com\",\"password\":\"Secret123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.status_code").value(201))
                .andExpect(jsonPath("$.data.otp_sent_to").value("email"))
                .andExpect(jsonPath("$.data.is_verified").value(false))
                .andExpect(jsonPath("$.data.is_reactivation").value(false));

        // Unverified: login works but no access token yet
        mvc.perform(post("/api/v1/auth/login/").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"tendai@example.com\",\"password\":\"Secret123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.access").doesNotExist());

        String verify = mvc.perform(post("/api/v1/auth/otp-verify/").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"tendai@example.com\",\"otp_code\":\"" + otpFor("tendai@example.com")
                                + "\",\"purpose\":\"verification\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("User verified successfully."))
                .andExpect(jsonPath("$.data.is_verified").value(true))
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(verify, "$.data.access");

        mvc.perform(get("/api/v1/auth/profile/").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").doesNotExist())
                .andExpect(jsonPath("$.data.full_name").value("Tendai Moyo"));

        mvc.perform(put("/api/v1/auth/profile/").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"full_name\":\"T. Moyo\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.full_name").value("T. Moyo"));

        mvc.perform(post("/api/v1/auth/change-password/").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"old_password\":\"wrong\",\"new_password\":\"New12345\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Old password is incorrect."));

        mvc.perform(post("/api/v1/auth/change-password/").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"old_password\":\"Secret123\",\"new_password\":\"New12345\"}"))
                .andExpect(status().isOk());

        mvc.perform(post("/api/v1/auth/login/").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"tendai@example.com\",\"password\":\"New12345\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.access").exists());

        mvc.perform(delete("/api/v1/delete-account/").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Account deactivated successfully."));

        mvc.perform(get("/api/v1/auth/profile/").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("User is inactive"));
    }

    @Test
    void passwordResetFlow() throws Exception {
        mvc.perform(post("/api/v1/auth/register/").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"full_name\":\"Rudo\",\"email\":\"rudo@example.com\",\"password\":\"Secret123\"}"))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/v1/auth/send-otp/").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"rudo@example.com\",\"purpose\":\"reset_password\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.otp_sent_to").value("email"));

        String body = mvc.perform(post("/api/v1/auth/otp-verify/").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"rudo@example.com\",\"otp_code\":\"" + otpFor("rudo@example.com")
                                + "\",\"purpose\":\"reset_password\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String access = JsonPath.read(body, "$.data.access");

        mvc.perform(post("/api/v1/auth/reset-password/").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"rudo@example.com\",\"new_password\":\"Secret123\",\"access_token\":\"" + access + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("New password cannot be the same as the last password."));

        mvc.perform(post("/api/v1/auth/reset-password/").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"rudo@example.com\",\"new_password\":\"Other999\",\"access_token\":\"" + access + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password reset successfully."));
    }

    @Test
    void validationMessagesMatchDjango() throws Exception {
        mvc.perform(post("/api/v1/auth/login/").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The 'Password' fields are required and cannot be blank."));

        mvc.perform(post("/api/v1/auth/register/").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"full_name\":\"X\",\"password\":\"p\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Either email or phone number must be provided."));

        mvc.perform(get("/api/v1/auth/profile/"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication credentials were not provided."));
    }

    @Test
    void acceptsDjangoPasswordHashes() {
        // Hash produced by Django 3.2 make_password("Secret123", salt="abcdefghijklmnopqrstuv")
        DjangoPasswordEncoder encoder = new DjangoPasswordEncoder();
        String django = "pbkdf2_sha256$260000$abcdefghijklmnopqrstuv$CoNWQcJQ+2PQCUMa6yxGySkPCnmUd7DRtQHrrrOEEK8=";
        assertThat(encoder.matches("Secret123", django)).isTrue();
        assertThat(encoder.matches("Secret124", django)).isFalse();

        String encoded = encoder.encode("Secret123");
        assertThat(encoded).startsWith("pbkdf2_sha256$260000$");
        assertThat(encoder.matches("Secret123", encoded)).isTrue();
        assertThat(encoder.matches("wrong", encoded)).isFalse();
    }
}
