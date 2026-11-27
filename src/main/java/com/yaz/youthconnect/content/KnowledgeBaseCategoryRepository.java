package com.yaz.youthconnect.content;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface KnowledgeBaseCategoryRepository extends JpaRepository<KnowledgeBaseCategory, Long>, JpaSpecificationExecutor<KnowledgeBaseCategory> {

    List<KnowledgeBaseCategory> findByIsActiveTrueOrderByCreatedAtDesc();
}
