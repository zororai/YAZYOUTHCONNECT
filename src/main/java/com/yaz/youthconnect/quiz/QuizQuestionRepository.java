package com.yaz.youthconnect.quiz;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface QuizQuestionRepository extends JpaRepository<QuizQuestion, Long>, JpaSpecificationExecutor<QuizQuestion> {

    List<QuizQuestion> findByCategoryIdAndIsActiveTrueOrderByQuestionTextAsc(Long categoryId);
}
