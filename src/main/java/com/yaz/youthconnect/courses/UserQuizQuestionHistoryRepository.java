package com.yaz.youthconnect.courses;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserQuizQuestionHistoryRepository extends JpaRepository<UserQuizQuestionHistory, Long>, JpaSpecificationExecutor<UserQuizQuestionHistory> {

    @Query("select h.courseQuestion.id from UserQuizQuestionHistory h where h.user.id = :userId and h.courseQuestion.course.id = :courseId")
    List<Long> seenCourseQuestionIds(@Param("userId") Long userId, @Param("courseId") Long courseId);

    @Query("select h.moduleQuestion.id from UserQuizQuestionHistory h where h.user.id = :userId and h.moduleQuestion.module.id = :moduleId")
    List<Long> seenModuleQuestionIds(@Param("userId") Long userId, @Param("moduleId") Long moduleId);

    boolean existsByUserIdAndCourseQuestionId(Long userId, Long questionId);

    boolean existsByUserIdAndModuleQuestionId(Long userId, Long questionId);

    @Modifying
    @Query("delete from UserQuizQuestionHistory h where h.user.id = :userId and h.courseQuestion.id in "
            + "(select q.id from CourseQuizQuestion q where q.course.id = :courseId)")
    void deleteCourseHistory(@Param("userId") Long userId, @Param("courseId") Long courseId);

    @Modifying
    @Query("delete from UserQuizQuestionHistory h where h.user.id = :userId and h.moduleQuestion.id in "
            + "(select q.id from ModuleQuizQuestion q where q.module.id = :moduleId)")
    void deleteModuleHistory(@Param("userId") Long userId, @Param("moduleId") Long moduleId);

    @Modifying
    @Query("delete from UserQuizQuestionHistory h where h.user.id = :userId and h.moduleQuestion.id in "
            + "(select q.id from ModuleQuizQuestion q where q.module.course.id = :courseId)")
    void deleteModuleHistoryForCourse(@Param("userId") Long userId, @Param("courseId") Long courseId);
}
