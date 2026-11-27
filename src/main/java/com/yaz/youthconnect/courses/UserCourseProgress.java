package com.yaz.youthconnect.courses;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import com.yaz.youthconnect.common.BaseEntity;
import com.yaz.youthconnect.users.User;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.UserCourseProgress. */
@Getter
@Setter
@Entity
@Table(name = "user_course_progress",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "course_id"}))
public class UserCourseProgress extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @Column(nullable = false)
    private boolean isCompleted = false;

    private Instant completedAt;

    /** True after course completion. */
    @Column(nullable = false)
    private boolean canRestart = false;

    /** save(): completed_at is set the first time the course is completed. */
    public void markCompleted() {
        isCompleted = true;
        if (completedAt == null) {
            completedAt = Instant.now();
        }
    }
}
