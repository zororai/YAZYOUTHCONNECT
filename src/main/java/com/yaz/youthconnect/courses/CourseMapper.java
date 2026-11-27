package com.yaz.youthconnect.courses;

import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.yaz.youthconnect.common.Json;
import com.yaz.youthconnect.common.MediaStorage;

/** Ports of the course / module / quiz / certificate serializers. */
@Component
public class CourseMapper {

    private final MediaStorage media;

    public CourseMapper(MediaStorage media) {
        this.media = media;
    }

    // ------------------------------------------------------------ admin

    /** admin CourseModuleSerializer. */
    public Map<String, Object> adminModule(CourseModule m) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("id", m.getId());
        r.put("title", m.getTitle());
        r.put("description", m.getDescription());
        r.put("image", media.url(m.getImage()));
        r.put("order", m.getOrder());
        r.put("is_active", m.isActive());
        r.put("created_at", Json.dt(m.getCreatedAt()));
        r.put("updated_at", Json.dt(m.getUpdatedAt()));
        return r;
    }

    /** admin CourseListSerializer. */
    public Map<String, Object> adminCourseRow(Course c) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("id", c.getId());
        r.put("title", c.getTitle());
        r.put("description", c.getDescription());
        r.put("image", media.url(c.getImage()));
        r.put("is_active", c.isActive());
        r.put("modules_count", c.getModulesCount());
        r.put("created_at", Json.dt(c.getCreatedAt()));
        r.put("updated_at", Json.dt(c.getUpdatedAt()));
        return r;
    }

    /** admin CourseSerializer (with modules). */
    public Map<String, Object> adminCourse(Course c) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("id", c.getId());
        r.put("title", c.getTitle());
        r.put("description", c.getDescription());
        r.put("image", media.url(c.getImage()));
        r.put("is_active", c.isActive());
        r.put("modules_count", c.getModules().size());
        r.put("modules", c.getModules().stream().map(this::adminModule).toList());
        r.put("created_at", Json.dt(c.getCreatedAt()));
        r.put("updated_at", Json.dt(c.getUpdatedAt()));
        return r;
    }

    // ------------------------------------------------------------ app

    /** api CourseModuleAPISerializer. */
    public Map<String, Object> appModule(CourseModule m) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("id", m.getId());
        r.put("title", m.getTitle());
        r.put("description", m.getDescription());
        r.put("image", media.url(m.getImage()));
        r.put("order", m.getOrder());
        r.put("created_at", Json.dt(m.getCreatedAt()));
        return r;
    }

    /** api CourseListAPISerializer. */
    public Map<String, Object> appCourseRow(Course c) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("id", c.getId());
        r.put("title", c.getTitle());
        r.put("description", c.getDescription());
        r.put("image", media.url(c.getImage()));
        r.put("modules_count", c.getModulesCount());
        r.put("created_at", Json.dt(c.getCreatedAt()));
        return r;
    }

    /** api CourseAPISerializer (all modules, as the related manager returns them). */
    public Map<String, Object> appCourse(Course c) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("id", c.getId());
        r.put("title", c.getTitle());
        r.put("description", c.getDescription());
        r.put("image", media.url(c.getImage()));
        r.put("modules_count", c.getModules().size());
        r.put("modules", c.getModules().stream().map(this::appModule).toList());
        r.put("created_at", Json.dt(c.getCreatedAt()));
        return r;
    }

    /** Course/ModuleQuizQuestionSerializer: options in Meta order (-created_at). */
    public Map<String, Object> courseQuestion(CourseQuizQuestion q) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("id", q.getId());
        r.put("question_text", q.getQuestionText());
        r.put("options", q.getOptions().stream().map(o -> option(o.getId(), o.getOptionText(), o.isCorrect())).toList());
        r.put("explanation", q.getExplanation());
        return r;
    }

    public Map<String, Object> moduleQuestion(ModuleQuizQuestion q) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("id", q.getId());
        r.put("question_text", q.getQuestionText());
        r.put("options", q.getOptions().stream().map(o -> option(o.getId(), o.getOptionText(), o.isCorrect())).toList());
        r.put("explanation", q.getExplanation());
        return r;
    }

    private static Map<String, Object> option(Long id, String text, boolean correct) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("id", id);
        r.put("option_text", text);
        r.put("is_correct", correct);
        return r;
    }

    /** UserQuizAttemptSerializer (percentage as a DecimalField string). */
    public Map<String, Object> attempt(UserQuizAttempt a) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("id", a.getId());
        r.put("quiz_type", a.getQuizType());
        r.put("quiz_type_display", a.getQuizTypeDisplay());
        r.put("quiz_name", "course".equals(a.getQuizType())
                ? (a.getCourse() != null ? a.getCourse().getTitle() : "Unknown Course")
                : (a.getModule() != null ? a.getModule().getTitle() : "Unknown Module"));
        r.put("score", a.getScore());
        r.put("total_questions", a.getTotalQuestions());
        r.put("percentage", Json.decimal(a.getPercentage(), 2));
        r.put("passed", a.isPassed());
        r.put("created_at", Json.dt(a.getCreatedAt()));
        return r;
    }

    /** quiz_score block of the progress view (percentage as a float). */
    public Map<String, Object> quizScore(UserQuizAttempt a) {
        if (a == null) {
            return null;
        }
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("score", a.getScore());
        r.put("total_questions", a.getTotalQuestions());
        r.put("percentage", a.getPercentage() == null ? null
                : a.getPercentage().setScale(2, RoundingMode.HALF_EVEN).doubleValue());
        r.put("passed", a.isPassed());
        r.put("attempted_at", Json.dt(a.getCreatedAt()));
        return r;
    }

    /** CourseCertificateSerializer. */
    public Map<String, Object> certificate(CourseCertificate c) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("id", c.getId());
        r.put("course", c.getCourse().getId());
        r.put("course_title", c.getCourse().getTitle());
        r.put("course_image", media.url(c.getCourse().getImage()));
        r.put("user_name", c.getUser().getFullName());
        r.put("user_email", c.getUser().getEmail());
        r.put("certificate_number", c.getCertificateNumber());
        r.put("issued_at", Json.dt(c.getIssuedAt()));
        r.put("is_active", c.isActive());
        return r;
    }

    public String relativeImage(String name) {
        return media.relativeUrl(name);
    }

    public String absoluteImage(String name) {
        return media.url(name);
    }

    public static <T> List<T> safe(List<T> list) {
        return list == null ? List.of() : list;
    }
}
