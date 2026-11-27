package com.yaz.youthconnect.content;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface KnowledgeBaseTopicRepository extends JpaRepository<KnowledgeBaseTopic, Long>, JpaSpecificationExecutor<KnowledgeBaseTopic> {

    List<KnowledgeBaseTopic> findByIsActiveTrueOrderByCreatedAtDesc();

    Optional<KnowledgeBaseTopic> findByIdAndIsActiveTrue(Long id);
}
