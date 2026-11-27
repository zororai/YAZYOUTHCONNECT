package com.yaz.youthconnect.users;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import com.yaz.youthconnect.common.Activatable;
import com.yaz.youthconnect.common.BaseEntity;

import lombok.Getter;
import lombok.Setter;

/** Port of users.models.User (table users_user). */
@Getter
@Setter
@Entity
@Table(name = "users_user")
public class User extends BaseEntity implements Activatable {

    public static final String GENDER_MALE = "male";
    public static final String GENDER_FEMALE = "female";
    public static final String GENDER_OTHER = "other";

    @Column(nullable = false, length = 128)
    private String password;

    private Instant lastLogin;

    @Column(nullable = false)
    private boolean isSuperuser = false;

    @Column(nullable = false)
    private String fullName;

    @Column(unique = true, length = 254)
    private String email;

    @Column(length = 10)
    private String countryCode;

    @Column(unique = true, length = 20)
    private String phoneNumber;

    /** Relative media path, e.g. users/profile_images/photo.jpg */
    @Column(length = 100)
    private String profileImage;

    @Column(length = 10)
    private String gender;

    @Column(columnDefinition = "TEXT")
    private String address;

    private LocalDate dateOfBirth;

    @Column(nullable = false)
    private boolean isActive = true;

    /** Staff can log in to the admin panel. */
    @Column(nullable = false)
    private boolean isStaff = false;

    /** Email / phone verified via OTP. */
    @Column(nullable = false)
    private boolean isVerified = false;

    /** Display name used by Django's __str__. */
    public String displayName() {
        return email != null ? email : phoneNumber;
    }
}
