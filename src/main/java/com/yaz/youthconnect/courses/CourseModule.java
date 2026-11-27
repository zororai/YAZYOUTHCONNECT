package com.yaz.youthconnect.courses;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.yaz.youthconnect.common.Activatable;
import com.yaz.youthconnect.common.BaseEntity;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.CourseModule. */
@Getter
@Setter
@Entity
@Table(name = "course_module")
public class CourseModule extends BaseEntity implements Activatable {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(length = 100)
    private String image;

    /** "order" is a reserved word, so the column name is quoted. */
    @Column(name = "`order`", nullable = false)
    private int order = 1;

    @Column(nullable = false)
    private boolean isActive = true;
}
