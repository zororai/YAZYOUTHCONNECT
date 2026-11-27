package com.yaz.youthconnect.quiz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.yaz.youthconnect.common.Json;
import com.yaz.youthconnect.common.MediaStorage;

/** Ports of the quiz serializers (admin_panel + api). */
@Component
public class QuizMapper {

    private final MediaStorage media;

    public QuizMapper(MediaStorage media) {
        this.media = media;
    }

    /** admin QuizCategorySerializer (question_count = all questions). */
    public Map<String, Object> adminCategory(QuizCategory c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("name", c.getName());
        m.put("image", media.url(c.getImage()));
        m.put("description", c.getDescription());
        m.put("is_active", c.isActive());
        m.put("question_count", c.getQuestionCount());
        m.put("created_at", Json.dt(c.getCreatedAt()));
        return m;
    }

    /** api QuizCategorySerializer (question_count = active questions). */
    public Map<String, Object> appCategory(QuizCategory c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("name", c.getName());
        m.put("image", media.url(c.getImage()));
        m.put("description", c.getDescription());
        m.put("question_count", c.getActiveQuestionCount());
        m.put("created_at", Json.dt(c.getCreatedAt()));
        return m;
    }

    /** QuizOption Meta ordering: -created_at (newest first). */
    public static List<QuizOption> ordered(List<QuizOption> options) {
        List<QuizOption> list = new ArrayList<>(options);
        list.sort(java.util.Comparator.comparing(QuizOption::getCreatedAt,
                        java.util.Comparator.nullsLast(java.util.Comparator.<java.time.Instant>naturalOrder()))
                .thenComparing(QuizOption::getId, java.util.Comparator.nullsLast(java.util.Comparator.<Long>naturalOrder()))
                .reversed());
        return list;
    }

    public Map<String, Object> option(QuizOption o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("option_text", o.getOptionText());
        m.put("is_correct", o.isCorrect());
        return m;
    }

    /** admin QuestionSerializer. */
    public Map<String, Object> adminQuestion(QuizQuestion q) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", q.getId());
        m.put("category", q.getCategory().getId());
        m.put("category_name", q.getCategory().getName());
        m.put("question_text", q.getQuestionText());
        m.put("explanation", q.getExplanation());
        m.put("options", ordered(q.getOptions()).stream().map(this::option).toList());
        return m;
    }

    /** admin QuestionListSerializer. */
    public Map<String, Object> adminQuestionRow(QuizQuestion q) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", q.getId());
        m.put("category", q.getCategory().getId());
        m.put("category_name", q.getCategory().getName());
        m.put("question_text", q.getQuestionText());
        m.put("explanation", q.getExplanation());
        m.put("is_active", q.isActive());
        m.put("created_at", Json.dt(q.getCreatedAt()));
        return m;
    }

    /** api QuestionSerializer: options are shuffled on every call. */
    public Map<String, Object> appQuestion(QuizQuestion q) {
        List<QuizOption> options = new ArrayList<>(q.getOptions());
        Collections.shuffle(options);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", q.getId());
        m.put("question_text", q.getQuestionText());
        m.put("options", options.stream().map(this::option).toList());
        m.put("explanation", q.getExplanation());
        return m;
    }

    /** api UserScoreSerializer. */
    public Map<String, Object> score(UserScore s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("user", s.getUser().getId());
        m.put("user_full_name", s.getUser().getFullName());
        m.put("user_email", s.getUser().getEmail());
        m.put("user_phone_number", s.getUser().getPhoneNumber());
        m.put("score", s.getScore());
        return m;
    }
}
