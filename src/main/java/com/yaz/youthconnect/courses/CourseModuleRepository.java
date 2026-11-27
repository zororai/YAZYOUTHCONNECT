package com.yaz.youthconnect.courses;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CourseModuleRepository extends JpaRepository<CourseModule, Long>, JpaSpecificationExecutor<CourseModule> {

    Optional<CourseModule> findByIdAndIsActiveTrue(Long id);

    @Query("select coalesce(max(m.order), 0) from CourseModule m where m.course.id = :courseId")
    int maxOrder(@Param("courseId") Long courseId);

    @Query("select m from CourseModule m where m.course.id = :courseId and m.isActive = true order by m.order asc")
    List<CourseModule> findActiveByCourse(@Param("courseId") Long courseId);

    long countByCourseIdAndIsActiveTrue(Long courseId);
}
