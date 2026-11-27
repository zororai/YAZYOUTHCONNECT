package com.yaz.youthconnect;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

import com.jayway.jsonpath.JsonPath;
import com.yaz.youthconnect.quiz.QuizCategory;
import com.yaz.youthconnect.quiz.QuizCategoryRepository;
import com.yaz.youthconnect.reminders.MedicationReminder;
import com.yaz.youthconnect.reminders.MedicationReminderRepository;
import com.yaz.youthconnect.security.JwtService;
import com.yaz.youthconnect.users.User;
import com.yaz.youthconnect.users.UserRepository;

@SpringBootTest
@ActiveProfiles("test")
class Phase4ApiTests {

    @Autowired WebApplicationContext context;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtService jwt;
    @Autowired QuizCategoryRepository quizCategories;
    @Autowired MedicationReminderRepository reminders;

    MockMvc mvc;
    String admin;
    String app;
    User appUser;

    @BeforeEach
    void setUp() {
        mvc = TestSupport.mvc(context);
        admin = TestSupport.bearer(jwt, TestSupport.user(users, encoder, "root4@yc.test", true, true));
        appUser = TestSupport.user(users, encoder, "app4@yc.test", false, false);
        app = TestSupport.bearer(jwt, appUser);
    }

    @Test
    void quizAdminAndGame() throws Exception {
        QuizCategory cat = new QuizCategory();
        cat.setName("HIV Basics");
        quizCategories.save(cat);

        mvc.perform(post("/api/v1/admin/quiz/question/").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"category\":99999,\"question\":\"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid category."));

        String q = mvc.perform(post("/api/v1/admin/quiz/question/").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category\":" + cat.getId() + ",\"question\":\"What does HIV attack?\","
                                + "\"options\":[{\"text\":\"Immune system\",\"is_correct\":true},{\"text\":\"Bones\"}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.category_name").value("HIV Basics"))
                .andExpect(jsonPath("$.data.options", hasSize(2)))
                .andExpect(jsonPath("$.data.options[0].option_text").value("Bones"))
                .andReturn().getResponse().getContentAsString();
        Integer qid = JsonPath.read(q, "$.data.id");

        mvc.perform(get("/api/v1/admin/quiz/question/?category=" + cat.getId() + "&is_active=true&search=hiv")
                        .header("Authorization", admin))
                .andExpect(jsonPath("$.data.total_items").value(1));

        mvc.perform(put("/api/v1/admin/quiz/question/" + qid + "/").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"options\":[{\"text\":\"A\"},{\"text\":\"B\"},{\"text\":\"C\",\"is_correct\":true}]}"))
                .andExpect(jsonPath("$.data.options", hasSize(3)))
                .andExpect(jsonPath("$.data.question_text").value("What does HIV attack?"));

        mvc.perform(get("/api/v1/questions/" + cat.getId() + "/").header("Authorization", app))
                .andExpect(jsonPath("$.data[0].options", hasSize(3)));

        mvc.perform(get("/api/v1/quiz-categories/").header("Authorization", app))
                .andExpect(jsonPath("$.data[?(@.name=='HIV Basics')].question_count").value(1));

        mvc.perform(get("/api/v1/submit-score/").header("Authorization", app))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/submit-score/").header("Authorization", app)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"score\":40}"))
                .andExpect(jsonPath("$.message").value("User score created successfully."));
        mvc.perform(post("/api/v1/submit-score/").header("Authorization", app)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"score\":75}"))
                .andExpect(jsonPath("$.message").value("User score updated successfully."))
                .andExpect(jsonPath("$.data.score").value(75));
        mvc.perform(get("/api/v1/leaderboard/").header("Authorization", app))
                .andExpect(jsonPath("$.data[0].user_email").value("app4@yc.test"));
    }

    @Test
    void jobsScholarshipsAndPins() throws Exception {
        MockMultipartFile logo = new MockMultipartFile("logo", "acme.png", "image/png", new byte[]{9});
        String first = mvc.perform(multipart("/api/v1/admin/jobs/").file(logo).header("Authorization", admin)
                        .param("title", "Nurse").param("is_trending", "true"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.logo", startsWith("http://localhost/media/job_files/acme")))
                .andExpect(jsonPath("$.data.is_trending").value(true))
                .andReturn().getResponse().getContentAsString();
        Integer older = JsonPath.read(first, "$.data.id");
        mvc.perform(post("/api/v1/admin/jobs/").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Teacher\"}"))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/v1/jobs/bookmarks/" + older + "/").header("Authorization", app))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Job pinned successfully."));
        mvc.perform(get("/api/v1/jobs/").header("Authorization", app))
                .andExpect(jsonPath("$.data.records[0].id").value(older))
                .andExpect(jsonPath("$.data.records[0].is_bookmarked").value(true));

        mvc.perform(put("/api/v1/admin/jobs/trending/" + older + "/toggle-status/").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"is_trending\":false}"))
                .andExpect(jsonPath("$.data.is_trending").value(false));

        mvc.perform(post("/api/v1/admin/scholarships/").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"STEM\",\"amount\":\"1500.5\",\"deadline\":\"2027-01-31\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.amount").value("1500.50"))
                .andExpect(jsonPath("$.data.deadline").value("2027-01-31"));
        mvc.perform(post("/api/v1/admin/ngo-grants/").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"deadline\":\"31/01/2027\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Date has wrong format. Use one of these formats instead: YYYY-MM-DD."));
        mvc.perform(get("/api/v1/scholarships/").header("Authorization", app))
                .andExpect(jsonPath("$.data.records[0].title").value("STEM"));

        mvc.perform(delete("/api/v1/admin/jobs/" + older + "/").header("Authorization", admin))
                .andExpect(jsonPath("$.message").value("Job deleted successfully."));
    }

    @Test
    void dialAServiceWithReminders() throws Exception {
        String svc = mvc.perform(post("/api/v1/admin/services/").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Counselling\",\"services\":[\"Individual\",\"Group\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.services[1]").value("Group"))
                .andReturn().getResponse().getContentAsString();
        Integer category = JsonPath.read(svc, "$.data.id");

        mvc.perform(get("/api/v1/services/").header("Authorization", app))
                .andExpect(jsonPath("$.data[?(@.name=='Counselling')].services[0]").value("Individual"));

        String date = LocalDate.now().plusDays(3).toString();
        mvc.perform(post("/api/v1/dial-a-service/").header("Authorization", app)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Tino\",\"phone_number\":\"0771\",\"category\":" + category
                                + ",\"service\":\"Group\",\"pick_a_date\":\"" + date + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status_code").value(201))
                .andExpect(jsonPath("$.data.is_reminder").value(false))
                .andExpect(jsonPath("$.data.province").isEmpty())
                .andExpect(jsonPath("$.data.province_name").doesNotExist());

        MedicationReminder r = new MedicationReminder();
        r.setUser(appUser);
        r.setMedicineName("ARV");
        r.setPreferredSchedules(List.of("morning", "evening"));
        reminders.save(r);

        mvc.perform(get("/api/v1/dial-a-service/").header("Authorization", app))
                .andExpect(jsonPath("$.data", hasSize(0)));
        mvc.perform(get("/api/v1/dial-a-service/?date=" + date).header("Authorization", app))
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].is_reminder").value(true))
                .andExpect(jsonPath("$.data[0].name").value("💊 ARV"))
                .andExpect(jsonPath("$.data[0].reminder_data.preferred_schedules_display")
                        .value("Morning (7:00 AM), Evening (7:00 PM)"))
                .andExpect(jsonPath("$.data[0].category_name").doesNotExist());

        mvc.perform(get("/api/v1/admin/dial-service-requests/?category_id=" + category).header("Authorization", admin))
                .andExpect(jsonPath("$.message").value("DialAService requests retrieved successfully."))
                .andExpect(jsonPath("$.data.data.records[0].user_email").value("app4@yc.test"));

        mvc.perform(delete("/api/v1/admin/services/" + category + "/").header("Authorization", admin))
                .andExpect(jsonPath("$.message").value("Dial A Service deleted successfully."));
    }
}
