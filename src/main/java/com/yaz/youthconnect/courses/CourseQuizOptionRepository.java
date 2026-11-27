package com.yaz.youthconnect.courses;


import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface CourseQuizOptionRepository extends JpaRepository<CourseQuizOption, Long>, JpaSpecificationExecutor<CourseQuizOption> {
}
