package com.yaz.youthconnect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

import com.jayway.jsonpath.JsonPath;
import com.yaz.youthconnect.integrations.FirebaseService;
import com.yaz.youthconnect.reminders.MedicationNotificationRepository;
import com.yaz.youthconnect.reminders.MedicationReminder;
import com.yaz.youthconnect.reminders.MedicationReminderRepository;
import com.yaz.youthconnect.reminders.MedicationReminderScheduler;
import com.yaz.youthconnect.security.JwtService;
import com.yaz.youthconnect.users.User;
import com.yaz.youthconnect.users.UserRepository;

@SpringBootTest
@ActiveProfiles("test")
class Phase6ApiTests {

    @Autowired WebApplicationContext context;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtService jwt;
    @Autowired MedicationReminderRepository reminders;
    @Autowired MedicationNotificationRepository notifications;
    @Autowired FirebaseService firebase;
    @Autowired com.yaz.youthconnect.reminders.UserDeviceTokenRepository deviceTokens;

    MockMvc mvc;
    String admin;
    String app;
    User appUser;

    @BeforeEach
    void setUp() {
        mvc = TestSupport.mvc(context);
        admin = TestSupport.bearer(jwt, TestSupport.user(users, encoder, "root6@yc.test", true, true));
        appUser = TestSupport.user(users, encoder, "patient@yc.test", false, false);
        app = TestSupport.bearer(jwt, appUser);
    }

    @Test
    void deviceTokensAndReminders() throws Exception {
        mvc.perform(post("/api/v1/device-tokens/").header("Authorization", app)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"token\":\"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.token[0]").value("Invalid device token format"));
        mvc.perform(post("/api/v1/device-tokens/").header("Authorization", app)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"token\":\"fcm-token-123456\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.action").value("created"));
        mvc.perform(post("/api/v1/device-tokens/").header("Authorization", app)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"token\":\"fcm-token-999999\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Device token updated successfully."));

        mvc.perform(post("/api/v1/medication-reminders/").header("Authorization", app)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"medicine_name\":\"ARV\",\"frequency\":\"custom\",\"preferred_schedules\":[\"morning\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Start date and end date are required for custom frequency"));
        mvc.perform(post("/api/v1/medication-reminders/").header("Authorization", app)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"medicine_name\":\"ARV\",\"preferred_schedules\":[]}"))
                .andExpect(jsonPath("$.message").value("This list may not be empty."));

        String created = mvc.perform(post("/api/v1/medication-reminders/").header("Authorization", app)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"medicine_name\":\"ARV\",\"strength\":\"300mg\",\"frequency\":\"daily\","
                                + "\"timezone\":\"Africa/Harare\",\"preferred_schedules\":[\"evening\",\"morning\",\"evening\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.preferred_schedules", hasSize(2)))
                .andExpect(jsonPath("$.data.preferred_schedules_display").value("Evening (7:00 PM), Morning (7:00 AM)"))
                .andExpect(jsonPath("$.data.frequency_display").value("Daily"))
                .andExpect(jsonPath("$.data.is_reminder").value(true))
                .andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(created, "$.data.id");

        mvc.perform(patch("/api/v1/medication-reminders/" + id + "/").header("Authorization", app)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"strength\":\"600mg\"}"))
                .andExpect(jsonPath("$.data.strength").value("600mg"));

        mvc.perform(delete("/api/v1/device-tokens/delete/").header("Authorization", app))
                .andExpect(jsonPath("$.message").value("Successfully deleted device tokens."));
        assertThat(deviceTokens.activeTokens(appUser.getId())).isEmpty();

        mvc.perform(delete("/api/v1/medication-reminders/" + id + "/").header("Authorization", app))
                .andExpect(jsonPath("$.message").value("Medication reminder deleted successfully."));
        mvc.perform(get("/api/v1/medication-reminders/" + id + "/").header("Authorization", app))
                .andExpect(status().isNotFound());
    }

    @Test
    void schedulerStoresNotificationsAndListsThem() throws Exception {
        MedicationReminder r = new MedicationReminder();
        r.setUser(appUser);
        r.setMedicineName("PrEP");
        r.setStrength("200mg");
        r.setTimezone("Africa/Harare");
        r.setPreferredSchedules(List.of("morning"));
        reminders.save(r);

        MedicationReminderScheduler scheduler = new MedicationReminderScheduler(reminders, notifications, firebase);
        Instant at0702 = ZonedDateTime.of(2026, 11, 27, 7, 2, 0, 0, ZoneId.of("Africa/Harare")).toInstant();
        Instant at0930 = ZonedDateTime.of(2026, 11, 27, 9, 30, 0, 0, ZoneId.of("Africa/Harare")).toInstant();

        scheduler.sendDueReminders(at0930);
        long before = notifications.countByUserId(appUser.getId());
        Map<String, Integer> result = scheduler.sendDueReminders(at0702);
        assertThat(result.get("users_processed")).isGreaterThanOrEqualTo(1);
        assertThat(notifications.countByUserId(appUser.getId())).isEqualTo(before + 1);

        mvc.perform(get("/api/v1/medication-notifications/?is_read=false").header("Authorization", app))
                .andExpect(jsonPath("$.message").value("Medication notifications retrieved successfully."))
                .andExpect(jsonPath("$.data.message").value("Paginated results"))
                .andExpect(jsonPath("$.data.data.records[0].body").value("Time to take your medications:\n- PrEP (200mg)"))
                .andExpect(jsonPath("$.data.data.records[0].medication_data.medications[0].reminder_id").value(r.getId().intValue()))
                .andExpect(jsonPath("$.data.data.records[0].time_ago").exists())
                .andExpect(jsonPath("$.meta.unread_count").value(1));
    }

    @Test
    void staffManagementAndDashboard() throws Exception {
        String created = mvc.perform(post("/api/v1/admin/staff/").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role_title\":\"Content Manager\",\"email\":\"editor@yc.test\",\"password\":\"secret1\","
                                + "\"permissions\":[{\"module_name\":\"quote_management\",\"can_view\":true,\"can_create\":true}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.full_name").value("editor"))
                .andExpect(jsonPath("$.data.permissions[0].can_create").value(true))
                .andReturn().getResponse().getContentAsString();
        Integer staffId = JsonPath.read(created, "$.data.id");

        mvc.perform(post("/api/v1/admin/staff/").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role_title\":\"X\",\"email\":\"x@yc.test\",\"password\":\"123\",\"permissions\":[{\"module_name\":\"nope\"}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Ensure this field has at least 6 characters. Invalid module name: nope"));

        String login = mvc.perform(post("/api/v1/auth/admin-login/").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"editor@yc.test\",\"password\":\"secret1\"}"))
                .andExpect(jsonPath("$.data.user_type").value("staff"))
                .andExpect(jsonPath("$.data.permissions[0].module_display_name").value("Quote Management"))
                .andReturn().getResponse().getContentAsString();
        String staffToken = "Bearer " + JsonPath.read(login, "$.data.access");

        mvc.perform(get("/api/v1/admin/staff/permissions/").header("Authorization", staffToken))
                .andExpect(jsonPath("$.data.role_title").value("Content Manager"));
        mvc.perform(get("/api/v1/admin/quotes/").header("Authorization", staffToken))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/dashboard/").header("Authorization", staffToken))
                .andExpect(status().isForbidden());

        mvc.perform(put("/api/v1/admin/staff/" + staffId + "/").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permissions\":[{\"module_name\":\"word_management\",\"can_view\":true}]}"))
                .andExpect(jsonPath("$.data.permissions", hasSize(1)))
                .andExpect(jsonPath("$.data.permissions[0].module_name").value("word_management"));
        mvc.perform(get("/api/v1/admin/quotes/").header("Authorization", staffToken))
                .andExpect(status().isForbidden());

        mvc.perform(put("/api/v1/admin/staff/" + staffId + "/toggle-status/").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"is_active\":false}"))
                .andExpect(jsonPath("$.message").value("Staff member deactivated successfully."));
        mvc.perform(get("/api/v1/admin/staff/permissions/").header("Authorization", staffToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("User is inactive"));

        mvc.perform(get("/api/v1/admin/staff/?search=editor").header("Authorization", admin))
                .andExpect(jsonPath("$.data.records[0].email").value("editor@yc.test"));

        mvc.perform(get("/api/v1/admin/dashboard/?chart_type=jobs").header("Authorization", admin))
                .andExpect(jsonPath("$.data.charts.total_jobs.data", hasSize(12)))
                .andExpect(jsonPath("$.data.charts.total_scholarships.data", hasSize(0)))
                .andExpect(jsonPath("$.data.charts.total_scholarships.updated").value(false));
        mvc.perform(get("/api/v1/admin/dashboard/?year=abc").header("Authorization", admin))
                .andExpect(status().isBadRequest());

        mvc.perform(delete("/api/v1/admin/staff/" + staffId + "/").header("Authorization", admin))
                .andExpect(jsonPath("$.message").value("Staff member deleted successfully."));
        assertThat(users.findFirstByEmail("editor@yc.test")).isEmpty();
    }
}
