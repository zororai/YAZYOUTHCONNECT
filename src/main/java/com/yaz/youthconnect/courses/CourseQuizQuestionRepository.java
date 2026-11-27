package com.yaz.youthconnect.courses;


import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface CourseQuizQuestionRepository extends JpaRepository<CourseQuizQuestion, Long>, JpaSpecificationExecutor<CourseQuizQuestion> {
}
