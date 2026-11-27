package com.yaz.youthconnect.content;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface FaqCategoryRepository extends JpaRepository<FaqCategory, Long>, JpaSpecificationExecutor<FaqCategory> {

    List<FaqCategory> findByIsActiveTrueOrderByCreatedAtDesc();
}
