package com.yaz.youthconnect.content;

import java.util.Optional;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface KnowledgeBaseTopicLikeRepository extends JpaRepository<KnowledgeBaseTopicLike, Long>, JpaSpecificationExecutor<KnowledgeBaseTopicLike> {

    Optional<KnowledgeBaseTopicLike> findByUserIdAndTopicId(Long userId, Long topicId);

    @Query("select l.topic.id from KnowledgeBaseTopicLike l where l.user.id = :userId")
    Set<Long> findTopicIdsLikedBy(@Param("userId") Long userId);
}
