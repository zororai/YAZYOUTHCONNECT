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

/** Port of admin_panel.models.ModuleQuizOption. */
@Getter
@Setter
@Entity
@Table(name = "module_quiz_option")
public class ModuleQuizOption extends BaseEntity implements Activatable {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private ModuleQuizQuestion question;

    @Column(nullable = false, length = 500)
    private String optionText;

    @Column(nullable = false)
    private boolean isCorrect = false;

    @Column(nullable = false)
    private boolean isActive = true;
}
