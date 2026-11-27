package com.yaz.youthconnect.quiz;

import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import com.yaz.youthconnect.common.ApiResponse;
import com.yaz.youthconnect.common.Cascade;
import com.yaz.youthconnect.common.Crud;
import com.yaz.youthconnect.common.Pagination;
import com.yaz.youthconnect.common.RequestData;
import com.yaz.youthconnect.common.Specs;
import com.yaz.youthconnect.security.AdminModule;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.tags.Tag;

import tools.jackson.databind.ObjectMapper;

/** Quiz categories and questions (module "quiz_management"). */
@RestController
@RequestMapping("/api/v1/admin/quiz")
@AdminModule("quiz_management")
@Tag(name = "Admin - Quiz")
public class AdminQuizController {

    record OptionBody(@Schema(example = "Use a condom") String text, Boolean is_correct) {
    }

    record QuestionBody(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Long category,
                        @Schema(description = "Question text", requiredMode = Schema.RequiredMode.REQUIRED)
                        String question, String explanation, List<OptionBody> options) {
    }

    record ToggleBody(Boolean is_active) {
    }

    private final QuizCategoryRepository categories;
    private final QuizQuestionRepository questions;
    private final QuizMapper mapper;
    private final Cascade cascade;
    private final ObjectMapper json;

    public AdminQuizController(QuizCategoryRepository categories, QuizQuestionRepository questions,
                               QuizMapper mapper, Cascade cascade, ObjectMapper json) {
        this.categories = categories;
        this.questions = questions;
        this.mapper = mapper;
        this.cascade = cascade;
        this.json = json;
    }

    @GetMapping("/categories/")
    @Operation(summary = "List quiz categories (?search, ?is_active)")
    public ResponseEntity<Object> categories(HttpServletRequest request) {
        return ApiResponse.admin(200, "Quiz categories retrieved successfully.",
                Crud.list(categories, Specs.<QuizCategory>bool(request, "is_active", "isActive")
                        .and(Specs.search(request, "name")), Crud.NEWEST_FIRST, mapper::adminCategory));
    }

    @GetMapping("/question/")
    @Operation(summary = "List questions (?search on question text, ?category, ?is_active=true|false, ?page)")
    public ResponseEntity<Object> list(HttpServletRequest request) {
        String search = request.getParameter("search");
        String category = request.getParameter("category");
        String active = request.getParameter("is_active");
        Specification<QuizQuestion> spec = Specs.all();
        if (search != null && !search.isEmpty()) {
            String like = "%" + search.toLowerCase() + "%";
            spec = spec.and((r, q, cb) -> cb.like(cb.lower(r.get("questionText").as(String.class)), like));
        }
        if (category != null && !category.isEmpty()) {
            Long id = parseId(category);
            spec = spec.and((r, q, cb) -> cb.equal(r.get("category").get("id"), id));
        }
        if (active != null) {
            if (active.equalsIgnoreCase("true")) {
                spec = spec.and((r, q, cb) -> cb.isTrue(r.get("isActive")));
            } else if (active.equalsIgnoreCase("false")) {
                spec = spec.and((r, q, cb) -> cb.isFalse(r.get("isActive")));
            }
        }
        return Pagination.response(questions.findAll(spec, Pagination.pageable(request, Crud.NEWEST_FIRST)),
                mapper::adminQuestionRow);
    }

    private static Long parseId(String raw) {
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            throw com.yaz.youthconnect.common.ApiException.badRequest(
                    "Field 'id' expected a number but got '" + raw + "'.");
        }
    }

    @PostMapping("/question/")
    @Transactional
    @Operation(summary = "Create a question with options", requestBody = @RequestBody(content =
            @Content(mediaType = "application/json", schema = @Schema(implementation = QuestionBody.class))))
    public ResponseEntity<Object> create(RequestData data) {
        Long categoryId = safeId(data.getString("category"));
        QuizCategory category = categoryId == null ? null : categories.findById(categoryId).orElse(null);
        if (category == null) {
            return ApiResponse.failure(400).message("Invalid category.").withoutStatusCode().build();
        }
        String text = data.getString("question");
        if (text == null) {
            return ApiResponse.failure(400).message("The 'Question' fields are required and cannot be blank.")
                    .withoutStatusCode().build();
        }
        QuizQuestion q = new QuizQuestion();
        q.setCategory(category);
        q.setQuestionText(text);
        q.setExplanation(data.getString("explanation"));
        setOptions(q, options(data));
        questions.saveAndFlush(q);
        return ApiResponse.admin(201, "Question created successfully.", mapper.adminQuestion(reload(q)));
    }

    @GetMapping("/question/{pk}/")
    @Operation(summary = "Retrieve a question with its options")
    public ResponseEntity<Object> get(@PathVariable Long pk) {
        return ApiResponse.admin(200, "Quiz question retrieved successfully.",
                mapper.adminQuestion(Crud.get(questions, pk)));
    }

    @RequestMapping(value = "/question/{pk}/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Transactional
    @Operation(summary = "Update question / explanation / category; 'options' replaces all options",
            requestBody = @RequestBody(content = @Content(mediaType = "application/json",
                    schema = @Schema(implementation = QuestionBody.class))))
    public ResponseEntity<Object> update(@PathVariable Long pk, RequestData data) {
        QuizQuestion q = Crud.get(questions, pk);
        if (data.getString("question") != null) {
            q.setQuestionText(data.getString("question"));
        }
        if (data.getString("explanation") != null) {
            q.setExplanation(data.getString("explanation"));
        }
        Long categoryId = data.isBlank("category") ? null : safeId(data.getString("category"));
        if (categoryId != null) {
            categories.findById(categoryId).ifPresent(q::setCategory);
        }
        if (data.has("options") && data.get("options") != null) {
            q.getOptions().clear();
            questions.saveAndFlush(q);
            setOptions(q, options(data));
        }
        questions.saveAndFlush(q);
        return ApiResponse.admin(200, "Quiz question updated successfully.", mapper.adminQuestion(reload(q)));
    }

    @DeleteMapping("/question/{pk}/")
    @Operation(summary = "Delete a question and its options")
    public ResponseEntity<Object> delete(@PathVariable Long pk) {
        Crud.get(questions, pk);
        cascade.delete(pk,
                "delete from QuizOption o where o.question.id = :id",
                "delete from QuizQuestion q where q.id = :id");
        return ApiResponse.admin(200, "Quiz question deleted successfully.");
    }

    @RequestMapping(value = "/question/{pk}/toggle-status/", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @Operation(summary = "Set is_active", requestBody = @RequestBody(content = @Content(mediaType = "application/json",
            schema = @Schema(implementation = ToggleBody.class))))
    public ResponseEntity<Object> toggle(@PathVariable Long pk, RequestData data) {
        return Crud.toggle(questions, pk, data, "Quiz question status updated successfully.");
    }

    private QuizQuestion reload(QuizQuestion q) {
        questions.flush();
        return q;
    }

    private static Long safeId(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private List<Object> options(RequestData data) {
        Object raw = data.get("options");
        if (raw instanceof String s && !s.isBlank()) {
            try {
                raw = json.readValue(s, Object.class);
            } catch (Exception e) {
                return List.of();
            }
        }
        return raw instanceof List<?> l ? List.copyOf(l) : List.of();
    }

    /** Options are created one by one in the given order (the mapper lists them newest first). */
    private void setOptions(QuizQuestion q, List<Object> options) {
        for (Object item : options) {
            if (!(item instanceof Map<?, ?> m)) {
                continue;
            }
            QuizOption o = new QuizOption();
            o.setQuestion(q);
            Object text = m.get("text");
            o.setOptionText(text == null ? "" : String.valueOf(text));
            Object correct = m.get("is_correct");
            o.setCorrect(correct != null && RequestData.coerceBool(correct));
            q.getOptions().add(o);
        }
    }
}
