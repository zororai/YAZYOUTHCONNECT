package com.yaz.youthconnect.quiz;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.hibernate.annotations.Formula;

import com.yaz.youthconnect.common.Activatable;
import com.yaz.youthconnect.common.BaseEntity;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.QuizCategory. */
@Getter
@Setter
@Entity
@Table(name = "quiz_category")
public class QuizCategory extends BaseEntity implements Activatable {

    @Column(nullable = false)
    private String name;

    @Column(length = 100)
    private String image;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private boolean isActive = true;

    /** Read-only count, like the serializer's obj.<related>.count(). */
    @Formula("(select count(*) from quiz_question q where q.category_id = id)")
    private long questionCount;

    /** Read-only count, like the serializer's obj.<related>.count(). */
    @Formula("(select count(*) from quiz_question q where q.category_id = id and q.is_active = true)")
    private long activeQuestionCount;
}
