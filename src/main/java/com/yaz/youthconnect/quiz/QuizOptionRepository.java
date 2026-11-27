package com.yaz.youthconnect.quiz;


import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface QuizOptionRepository extends JpaRepository<QuizOption, Long>, JpaSpecificationExecutor<QuizOption> {
}
