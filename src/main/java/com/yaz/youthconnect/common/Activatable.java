package com.yaz.youthconnect.common;

/** Entities with an is_active flag (used by the toggle-status endpoints). */
public interface Activatable {

    Long getId();

    boolean isActive();

    void setActive(boolean active);
}
