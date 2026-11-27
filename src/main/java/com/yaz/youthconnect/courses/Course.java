package com.yaz.youthconnect.courses;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import org.hibernate.annotations.Formula;

import com.yaz.youthconnect.common.Activatable;
import com.yaz.youthconnect.common.BaseEntity;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.Course. */
@Getter
@Setter
@Entity
@Table(name = "course")
public class Course extends BaseEntity implements Activatable {

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(length = 100)
    private String image;

    @Column(nullable = false)
    private boolean isActive = true;

    /** Meta ordering of CourseModule: order, -created_at. */
    @OneToMany(mappedBy = "course")
    @OrderBy("order ASC, createdAt DESC")
    private List<CourseModule> modules = new ArrayList<>();

    /** Read-only count, like the serializer's obj.<related>.count(). */
    @Formula("(select count(*) from course_module m where m.course_id = id)")
    private long modulesCount;
}
