package com.yaz.youthconnect.quiz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.yaz.youthconnect.common.ApiResponse;
import com.yaz.youthconnect.common.FieldErrors;
import com.yaz.youthconnect.common.RequestData;
import com.yaz.youthconnect.security.CurrentUser;
import com.yaz.youthconnect.users.User;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Mobile app quiz game: categories, questions, score and leaderboard. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "App - Quiz")
public class AppQuizController {

    record ScoreBody(@Schema(example = "120", requiredMode = Schema.RequiredMode.REQUIRED) Integer score) {
    }

    private final QuizCategoryRepository categories;
    private final QuizQuestionRepository questions;
    private final UserScoreRepository scores;
    private final QuizMapper mapper;

    public AppQuizController(QuizCategoryRepository categories, QuizQuestionRepository questions,
                             UserScoreRepository scores, QuizMapper mapper) {
        this.categories = categories;
        this.questions = questions;
        this.scores = scores;
        this.mapper = mapper;
    }

    @GetMapping("/quiz-categories/")
    @Operation(summary = "Active quiz categories ordered by name")
    public ResponseEntity<Object> categories() {
        CurrentUser.get();
        return ApiResponse.ok("Quiz categories retrieved successfully.",
                categories.findByIsActiveTrueOrderByNameAsc().stream().map(mapper::appCategory).toList());
    }

    @GetMapping("/questions/{category_id}/")
    @Operation(summary = "Active questions of a category, in random order with shuffled options")
    public ResponseEntity<Object> questions(@PathVariable("category_id") Long categoryId) {
        CurrentUser.get();
        List<QuizQuestion> list = new ArrayList<>(
                questions.findByCategoryIdAndIsActiveTrueOrderByQuestionTextAsc(categoryId));
        Collections.shuffle(list);
        return ApiResponse.success(200).data(list.stream().map(mapper::appQuestion).toList()).build();
    }

    @GetMapping("/submit-score/")
    @Operation(summary = "The logged-in user's quiz score")
    public ResponseEntity<Object> getScore() {
        User user = CurrentUser.get();
        Optional<UserScore> score = scores.findFirstByUserId(user.getId());
        if (score.isEmpty()) {
            return ApiResponse.error(404, "User score not found.");
        }
        return ApiResponse.ok("User score retrieved successfully.", scoreData(score.get()));
    }

    @PostMapping("/submit-score/")
    @Operation(summary = "Create or replace the logged-in user's score", requestBody = @RequestBody(content =
            @Content(mediaType = "application/json", schema = @Schema(implementation = ScoreBody.class))))
    public ResponseEntity<Object> submitScore(RequestData data) {
        User user = CurrentUser.get();
        FieldErrors e = new FieldErrors();
        Integer value = e.integer(data, "score", true, false);
        e.throwIfAny();
        Optional<UserScore> existing = scores.findFirstByUserId(user.getId());
        UserScore score = existing.orElseGet(() -> {
            UserScore s = new UserScore();
            s.setUser(user);
            return s;
        });
        score.setScore(value);
        scores.save(score);
        return ApiResponse.ok(existing.isPresent() ? "User score updated successfully."
                : "User score created successfully.", scoreData(score));
    }

    private static Map<String, Object> scoreData(UserScore s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("user_id", s.getUser().getId());
        m.put("score", s.getScore());
        return m;
    }

    @GetMapping("/leaderboard/")
    @Operation(summary = "Top 10 active users by score")
    public ResponseEntity<Object> leaderboard() {
        CurrentUser.get();
        return ApiResponse.success(200)
                .data(scores.leaderboard(PageRequest.of(0, 10)).stream().map(mapper::score).toList()).build();
    }
}
