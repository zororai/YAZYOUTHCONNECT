package com.yaz.youthconnect.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.yaz.youthconnect.courses.Course;
import com.yaz.youthconnect.courses.CourseModule;
import com.yaz.youthconnect.courses.CourseQuizOption;
import com.yaz.youthconnect.courses.CourseQuizQuestion;
import com.yaz.youthconnect.courses.CourseQuizQuestionRepository;
import com.yaz.youthconnect.courses.ModuleQuizOption;
import com.yaz.youthconnect.courses.ModuleQuizQuestion;
import com.yaz.youthconnect.courses.ModuleQuizQuestionRepository;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Port of ChatGPTQuizService: generates course/module quiz questions with 3 options each. */
@Service
public class QuizGenerationService {

    private static final Logger log = LoggerFactory.getLogger(QuizGenerationService.class);
    private static final String SYSTEM =
            "You are an expert quiz creator. Create educational quiz questions based on the given topic.";
    private static final Pattern JSON_OBJECT = Pattern.compile("\\{.*\\}", Pattern.DOTALL);

    private final OpenAiClient openAi;
    private final CourseQuizQuestionRepository courseQuestions;
    private final ModuleQuizQuestionRepository moduleQuestions;
    private final ObjectMapper json;

    public QuizGenerationService(OpenAiClient openAi, CourseQuizQuestionRepository courseQuestions,
                                 ModuleQuizQuestionRepository moduleQuestions, ObjectMapper json) {
        this.openAi = openAi;
        this.courseQuestions = courseQuestions;
        this.moduleQuestions = moduleQuestions;
        this.json = json;
    }

    /** _trim_description: keep at most 200 chars, cutting at a sentence end when possible. */
    static String trimDescription(String description) {
        int max = 200;
        if (description == null || description.isEmpty()) {
            return "";
        }
        if (description.length() <= max) {
            return description;
        }
        String trimmed = description.substring(0, max);
        int end = Math.max(trimmed.lastIndexOf('.'), Math.max(trimmed.lastIndexOf('?'), trimmed.lastIndexOf('!')));
        if (end > max * 0.7) {
            return trimmed.substring(0, end + 1);
        }
        return trimmed + "...";
    }

    static String prompt(String title, String description, int n, String quizType) {
        return "\nCreate " + n + " multiple choice quiz questions about \"" + title + "\".\n\n"
                + "Context: " + trimDescription(description) + "\n\n"
                + "Requirements:\n"
                + "- Each question should have exactly 3 options\n"
                + "- Only one option should be correct\n"
                + "- Questions should be relevant to the topic\n"
                + "- Make questions challenging but fair\n"
                + "- Include a brief explanation for each correct answer\n"
                + "- Format the response as JSON with the following structure:\n\n"
                + "{\n    \"questions\": [\n        {\n            \"question\": \"Question text here?\",\n"
                + "            \"options\": [\n                \"Option text\",\n                \"Option text\", \n"
                + "                \"Option text\"\n            ],\n            \"correct_answer\": 0,\n"
                + "            \"explanation\": \"Brief explanation of why this answer is correct\"\n        }\n    ]\n}\n\n"
                + "Generate " + n + " questions about " + quizType + ": " + title + "\n";
    }

    private List<JsonNode> parse(String text) {
        try {
            Matcher m = JSON_OBJECT.matcher(text);
            JsonNode root = json.readTree(m.find() ? m.group() : text);
            List<JsonNode> list = new ArrayList<>();
            root.path("questions").forEach(list::add);
            return list;
        } catch (Exception e) {
            log.warn("Error parsing ChatGPT response: {}", e.getMessage());
            return List.of();
        }
    }

    private List<JsonNode> ask(String title, String description, int n, String quizType, int maxTokens) {
        OpenAiClient.Completion c = openAi.complete(List.of(
                Map.of("role", "system", "content", SYSTEM),
                Map.of("role", "user", "content", prompt(title, description, n, quizType))), maxTokens, 0.7);
        return parse(c.content());
    }

    /**
     * Generates and stores questions. Throws if the API key is missing (like the
     * Django service constructor); API errors are logged and yield nothing.
     */
    @Transactional
    public int generateCourseQuestions(Course course, int n) {
        openAi.requireKey();
        List<JsonNode> items;
        try {
            items = ask(course.getTitle(), course.getDescription(), n, "course", 2000);
        } catch (Exception e) {
            log.error("Error generating course quiz questions: {}", e.getMessage());
            return 0;
        }
        int created = 0;
        for (JsonNode item : items) {
            if (item.path("options").size() != 3) {
                continue;
            }
            CourseQuizQuestion q = new CourseQuizQuestion();
            q.setCourse(course);
            q.setQuestionText(item.path("question").asString(""));
            q.setExplanation(item.path("explanation").asString(""));
            int correct = item.path("correct_answer").asInt(0);
            for (int i = 0; i < 3; i++) {
                CourseQuizOption o = new CourseQuizOption();
                o.setQuestion(q);
                o.setOptionText(item.path("options").path(i).asString(""));
                o.setCorrect(i == correct);
                q.getOptions().add(o);
            }
            courseQuestions.save(q);
            created++;
        }
        return created;
    }

    @Transactional
    public int generateModuleQuestions(CourseModule module, int n) {
        openAi.requireKey();
        List<JsonNode> items;
        try {
            items = ask(module.getTitle(), module.getDescription(), n, "module", 1500);
        } catch (Exception e) {
            log.error("Error generating module quiz questions: {}", e.getMessage());
            return 0;
        }
        int created = 0;
        for (JsonNode item : items) {
            if (item.path("options").size() != 3) {
                continue;
            }
            ModuleQuizQuestion q = new ModuleQuizQuestion();
            q.setModule(module);
            q.setQuestionText(item.path("question").asString(""));
            q.setExplanation(item.path("explanation").asString(""));
            int correct = item.path("correct_answer").asInt(0);
            for (int i = 0; i < 3; i++) {
                ModuleQuizOption o = new ModuleQuizOption();
                o.setQuestion(q);
                o.setOptionText(item.path("options").path(i).asString(""));
                o.setCorrect(i == correct);
                q.getOptions().add(o);
            }
            moduleQuestions.save(q);
            created++;
        }
        return created;
    }
}
