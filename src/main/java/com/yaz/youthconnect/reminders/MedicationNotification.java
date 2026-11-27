package com.yaz.youthconnect.reminders;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.yaz.youthconnect.common.BaseEntity;
import com.yaz.youthconnect.common.JsonColumnConverter;
import com.yaz.youthconnect.users.User;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.MedicationNotification. */
@Getter
@Setter
@Entity
@Table(name = "medication_notification")
public class MedicationNotification extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String title = "Medication Reminder";

    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    /** JSONField(default=dict): medication details. */
    @Convert(converter = JsonColumnConverter.class)
    @Column(nullable = false, columnDefinition = "TEXT")
    private Object medicationData = new java.util.LinkedHashMap<>();

    @Column(nullable = false)
    private boolean isRead = false;

    @Column(nullable = false)
    private boolean isSent = false;
}
