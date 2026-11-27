package com.yaz.youthconnect.courses;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserQuizAttemptRepository extends JpaRepository<UserQuizAttempt, Long>, JpaSpecificationExecutor<UserQuizAttempt> {

    Optional<UserQuizAttempt> findFirstByUserIdAndQuizTypeAndCourseId(Long userId, String quizType, Long courseId);

    Optional<UserQuizAttempt> findFirstByUserIdAndQuizTypeAndModuleId(Long userId, String quizType, Long moduleId);

    List<UserQuizAttempt> findByUserIdOrderByCreatedAtDesc(Long userId);

    @Modifying
    @Query("delete from UserQuizAttempt a where a.user.id = :userId and a.course.id = :courseId")
    void deleteByUserAndCourse(@Param("userId") Long userId, @Param("courseId") Long courseId);
}
