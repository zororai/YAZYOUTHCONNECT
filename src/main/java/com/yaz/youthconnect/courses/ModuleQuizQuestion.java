package com.yaz.youthconnect.courses;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import com.yaz.youthconnect.common.Activatable;
import com.yaz.youthconnect.common.BaseEntity;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.ModuleQuizQuestion. */
@Getter
@Setter
@Entity
@Table(name = "module_quiz_question")
public class ModuleQuizQuestion extends BaseEntity implements Activatable {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "module_id", nullable = false)
    private CourseModule module;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String questionText;

    @Column(columnDefinition = "TEXT")
    private String explanation;

    @Column(nullable = false)
    private boolean isActive = true;

    /** Meta ordering of the options: -created_at. */
    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt DESC, id DESC")
    private List<ModuleQuizOption> options = new ArrayList<>();
}
