package com.yaz.youthconnect.courses;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface UserCourseProgressRepository extends JpaRepository<UserCourseProgress, Long>, JpaSpecificationExecutor<UserCourseProgress> {

    Optional<UserCourseProgress> findByUserIdAndCourseId(Long userId, Long courseId);

    List<UserCourseProgress> findByUserId(Long userId);
}
