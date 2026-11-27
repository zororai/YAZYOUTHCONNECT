package com.yaz.youthconnect;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

import com.jayway.jsonpath.JsonPath;
import com.yaz.youthconnect.ai.OpenAiClient;
import com.yaz.youthconnect.security.JwtService;
import com.yaz.youthconnect.users.UserRepository;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties =
        "spring.datasource.url=jdbc:h2:mem:phase5;MODE=MySQL;DATABASE_TO_LOWER=TRUE;NON_KEYWORDS=ORDER,VALUE,USER;DB_CLOSE_DELAY=-1")
class Phase5ApiTests {

    private static final Pattern COUNT = Pattern.compile("Create (\\d+) multiple choice");

    @Autowired WebApplicationContext context;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtService jwt;

    @MockitoBean OpenAiClient openAi;

    MockMvc mvc;
    String admin;
    String app;

    @BeforeEach
    void setUp() {
        mvc = TestSupport.mvc(context);
        admin = TestSupport.bearer(jwt, TestSupport.user(users, encoder, "root5@yc.test", true, true));
        app = TestSupport.bearer(jwt, TestSupport.user(users, encoder, "learner@yc.test", false, false));
        // Fake OpenAI: N questions whose first option is always correct; chatbot replies with a fixed text.
        when(openAi.complete(anyList(), anyInt(), anyDouble())).thenAnswer(inv -> {
            List<Map<String, String>> messages = inv.getArgument(0);
            String prompt = messages.get(messages.size() - 1).get("content");
            Matcher m = COUNT.matcher(prompt);
            if (!m.find()) {
                return new OpenAiClient.Completion("Use condoms and get tested regularly.", 42);
            }
            int n = Integer.parseInt(m.group(1));
            List<String> qs = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                qs.add("{\"question\":\"Q" + i + " " + System.nanoTime() + "?\",\"options\":[\"right\",\"wrong\",\"nope\"],"
                        + "\"correct_answer\":0,\"explanation\":\"because\"}");
            }
            return new OpenAiClient.Completion("Here you go:\n{\"questions\":[" + String.join(",", qs) + "]}", 900);
        });
    }

    /** Answers every question with the option marked is_correct. */
    private static String answers(String quizJson) {
        List<Map<String, Object>> questions = JsonPath.read(quizJson, "$.data");
        List<String> parts = new ArrayList<>();
        for (Map<String, Object> q : questions) {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> options = (List<Map<String, Object>>) q.get("options");
            Object correct = options.stream().filter(o -> Boolean.TRUE.equals(o.get("is_correct")))
                    .findFirst().orElseThrow().get("id");
            parts.add("{\"question_id\":" + q.get("id") + ",\"selected_option_id\":" + correct + "}");
        }
        return "[" + String.join(",", parts) + "]";
    }

    @Test
    void fullLearningJourney() throws Exception {
        MockMultipartFile image = new MockMultipartFile("image", "srh.png", "image/png", new byte[]{1});
        String course = mvc.perform(multipart("/api/v1/admin/courses/").file(image).header("Authorization", admin)
                        .param("title", "Sexual Health 101").param("description", "Basics of SRH."))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.modules", hasSize(0)))
                .andExpect(jsonPath("$.data.image", startsWith("http://localhost/media/courses/srh")))
                .andReturn().getResponse().getContentAsString();
        Integer courseId = JsonPath.read(course, "$.data.id");

        List<Integer> moduleIds = new ArrayList<>();
        for (String title : List.of("Contraception", "STIs")) {
            String m = mvc.perform(post("/api/v1/admin/courses/" + courseId + "/modules/").header("Authorization", admin)
                            .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"" + title + "\"}"))
                    .andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString();
            moduleIds.add(JsonPath.read(m, "$.data.id"));
        }
        mvc.perform(get("/api/v1/admin/courses/" + courseId + "/modules/").header("Authorization", admin))
                .andExpect(jsonPath("$.data.data.records[0].order").value(1))
                .andExpect(jsonPath("$.data.data.records[1].order").value(2));
        mvc.perform(get("/api/v1/admin/courses/99999/modules/").header("Authorization", admin))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Course not found."));

        mvc.perform(get("/api/v1/courses/").header("Authorization", app))
                .andExpect(jsonPath("$.data.data.records[0].modules_count").value(2));
        mvc.perform(get("/api/v1/courses/" + courseId + "/").header("Authorization", app))
                .andExpect(jsonPath("$.data.modules[0].title").value("Contraception"));

        // Course quiz is locked until every module is completed
        mvc.perform(get("/api/v1/courses/" + courseId + "/quiz/").header("Authorization", app))
                .andExpect(status().isForbidden());

        for (Integer moduleId : moduleIds) {
            String quiz = mvc.perform(get("/api/v1/modules/" + moduleId + "/quiz/").header("Authorization", app))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data", hasSize(10)))
                    .andExpect(jsonPath("$.data[0].options", hasSize(3)))
                    .andReturn().getResponse().getContentAsString();
            mvc.perform(post("/api/v1/quiz/submit/").header("Authorization", app)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"quiz_type\":\"module\",\"module_id\":" + moduleId + ",\"answers\":" + answers(quiz) + "}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.score").value(10))
                    .andExpect(jsonPath("$.data.percentage").value(100.0))
                    .andExpect(jsonPath("$.data.passed").value(true))
                    .andExpect(jsonPath("$.data.certificate_created").value(false));
        }

        String courseQuiz = mvc.perform(get("/api/v1/courses/" + courseId + "/quiz/").header("Authorization", app))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(15)))
                .andReturn().getResponse().getContentAsString();
        String submitted = mvc.perform(post("/api/v1/quiz/submit/").header("Authorization", app)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quiz_type\":\"course\",\"course_id\":" + courseId + ",\"answers\":" + answers(courseQuiz) + "}"))
                .andExpect(jsonPath("$.data.passed").value(true))
                .andExpect(jsonPath("$.data.certificate_created").value(true))
                .andExpect(jsonPath("$.data.certificate_number", startsWith("CERT-")))
                .andReturn().getResponse().getContentAsString();
        Integer certificateId = JsonPath.read(submitted, "$.data.certificate_id");

        mvc.perform(get("/api/v1/courses/" + courseId + "/progress/").header("Authorization", app))
                .andExpect(jsonPath("$.data.course.is_completed").value(true))
                .andExpect(jsonPath("$.data.course.certificate.id").value(certificateId))
                .andExpect(jsonPath("$.data.progress_summary.completed_modules").value(2))
                .andExpect(jsonPath("$.data.progress_summary.overall_completion_percentage").value(100.0))
                .andExpect(jsonPath("$.data.modules[0].quiz_score.percentage").value(100.0));

        mvc.perform(get("/api/v1/quiz/history/").header("Authorization", app))
                .andExpect(jsonPath("$.data", hasSize(3)))
                .andExpect(jsonPath("$.data[0].quiz_type_display").value("Course Quiz"))
                .andExpect(jsonPath("$.data[0].percentage").value("100.00"));

        mvc.perform(get("/api/v1/course-status/").header("Authorization", app))
                .andExpect(jsonPath("$.data.completed_courses[0].status").value("passed"));

        mvc.perform(get("/api/v1/certificates/").header("Authorization", app))
                .andExpect(jsonPath("$.data.data.records[0].course_title").value("Sexual Health 101"));

        mvc.perform(get("/api/v1/certificates/" + certificateId + "/pdf/").header("Authorization", app))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(content().string(startsWith("%PDF")));

        mvc.perform(post("/api/v1/courses/" + courseId + "/restart/").header("Authorization", app))
                .andExpect(jsonPath("$.message").value("Course restarted successfully."));
        mvc.perform(get("/api/v1/courses/" + courseId + "/progress/").header("Authorization", app))
                .andExpect(jsonPath("$.data.course.is_completed").value(false))
                .andExpect(jsonPath("$.data.progress_summary.completed_modules").value(0));

        mvc.perform(delete("/api/v1/admin/courses/" + courseId + "/").header("Authorization", admin))
                .andExpect(jsonPath("$.message").value("Course deleted successfully."));
    }

    @Test
    void quizSubmitValidation() throws Exception {
        mvc.perform(post("/api/v1/quiz/submit/").header("Authorization", app)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quiz_type\":\"course\",\"answers\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid data provided."))
                .andExpect(jsonPath("$.errors.non_field_errors[0]").value("course_id is required for course quiz"));
        mvc.perform(post("/api/v1/quiz/submit/").header("Authorization", app)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quiz_type\":\"exam\"}"))
                .andExpect(jsonPath("$.errors.quiz_type[0]").value("\"exam\" is not a valid choice."))
                .andExpect(jsonPath("$.errors.answers[0]").value("This field is required."));
    }

    @Test
    void chatbot() throws Exception {
        mvc.perform(post("/api/v1/chatbot/message/").header("Authorization", app)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"message\":\"What is the weather?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.is_out_of_scope").value(true))
                .andExpect(jsonPath("$.data.assistant_message.tokens_used").value(0));

        mvc.perform(post("/api/v1/chatbot/message/").header("Authorization", app)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"message\":\"How do I prevent HIV?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Response generated successfully"))
                .andExpect(jsonPath("$.data.user_message.role").value("user"))
                .andExpect(jsonPath("$.data.assistant_message.content").value("Use condoms and get tested regularly."))
                .andExpect(jsonPath("$.data.assistant_message.tokens_used").value(42));

        mvc.perform(get("/api/v1/chat/messages/").header("Authorization", app))
                .andExpect(jsonPath("$.message").value("Messages retrieved successfully."))
                .andExpect(jsonPath("$.data.total_items").value(4))
                .andExpect(jsonPath("$.data.records[0].content").value("What is the weather?"))
                .andExpect(jsonPath("$.data.records[3].role").value("assistant"));

        mvc.perform(post("/api/v1/chatbot/message/").header("Authorization", app)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.message[0]").value("This field is required."));

        mvc.perform(delete("/api/v1/chat/delete/").header("Authorization", app))
                .andExpect(jsonPath("$.message").value("Chat deleted successfully"));
        mvc.perform(get("/api/v1/chat/messages/").header("Authorization", app))
                .andExpect(jsonPath("$.data.total_items").value(0));
    }
}
