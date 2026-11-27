package com.yaz.youthconnect.courses;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.yaz.youthconnect.common.BaseEntity;
import com.yaz.youthconnect.users.User;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.UserQuizAttempt (only the latest attempt per quiz is kept). */
@Getter
@Setter
@Entity
@Table(name = "user_quiz_attempt")
public class UserQuizAttempt extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** "course" or "module". */
    @Column(nullable = false, length = 10)
    private String quizType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id")
    private Course course;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "module_id")
    private CourseModule module;

    /** Number of correct answers. */
    @Column(nullable = false)
    private int score;

    @Column(nullable = false)
    private int totalQuestions;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal percentage;

    /** True if percentage >= 50. */
    @Column(nullable = false)
    private boolean passed = false;

    public String getQuizTypeDisplay() {
        return "course".equals(quizType) ? "Course Quiz" : "module".equals(quizType) ? "Module Quiz" : quizType;
    }
}
