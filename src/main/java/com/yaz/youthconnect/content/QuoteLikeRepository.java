package com.yaz.youthconnect.content;

import java.util.Optional;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QuoteLikeRepository extends JpaRepository<QuoteLike, Long>, JpaSpecificationExecutor<QuoteLike> {

    Optional<QuoteLike> findByUserIdAndQuoteId(Long userId, Long quoteId);

    @Query("select l.quote.id from QuoteLike l where l.user.id = :userId")
    Set<Long> findQuoteIdsLikedBy(@Param("userId") Long userId);
}
