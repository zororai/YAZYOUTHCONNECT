package com.yaz.youthconnect.courses;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import com.yaz.youthconnect.common.Activatable;
import com.yaz.youthconnect.common.BaseEntity;
import com.yaz.youthconnect.users.User;

import lombok.Getter;
import lombok.Setter;

/** Port of admin_panel.models.CourseCertificate. */
@Getter
@Setter
@Entity
@Table(name = "course_certificate",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "course_id"}))
public class CourseCertificate extends BaseEntity implements Activatable {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @Column(nullable = false, unique = true, length = 50)
    private String certificateNumber;

    @Column(nullable = false)
    private Instant issuedAt;

    @Column(nullable = false)
    private boolean isActive = true;

    @jakarta.persistence.PrePersist
    void defaults() {
        if (certificateNumber == null || certificateNumber.isEmpty()) {
            // CERT-<unix time>-<8 upper-case uuid chars>
            certificateNumber = "CERT-" + (System.currentTimeMillis() / 1000) + "-"
                    + java.util.UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        }
        if (issuedAt == null) {
            issuedAt = Instant.now();
        }
    }
}
