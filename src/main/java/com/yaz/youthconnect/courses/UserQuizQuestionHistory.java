package com.yaz.youthconnect.courses;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.yaz.youthconnect.common.BaseEntity;
import com.yaz.youthconnect.users.User;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.UserQuizQuestionHistory (questions a user has already seen). */
@Getter
@Setter
@Entity
@Table(name = "user_quiz_question_history")
public class UserQuizQuestionHistory extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_question_id")
    private CourseQuizQuestion courseQuestion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "module_question_id")
    private ModuleQuizQuestion moduleQuestion;
}
