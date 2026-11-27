package com.yaz.youthconnect.courses;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserModuleProgressRepository extends JpaRepository<UserModuleProgress, Long>, JpaSpecificationExecutor<UserModuleProgress> {

    Optional<UserModuleProgress> findFirstByUserIdAndModuleId(Long userId, Long moduleId);

    @Query("select count(p) from UserModuleProgress p where p.user.id = :userId and p.module.course.id = :courseId and p.isCompleted = true")
    long countCompletedInCourse(@Param("userId") Long userId, @Param("courseId") Long courseId);

    @Modifying
    @Query("update UserModuleProgress p set p.isCompleted = false, p.completedAt = null where p.user.id = :userId "
            + "and p.module.id in (select m.id from CourseModule m where m.course.id = :courseId)")
    void resetForCourse(@Param("userId") Long userId, @Param("courseId") Long courseId);
}
