package com.yaz.youthconnect.content;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface QuoteBookmarkRepository extends JpaRepository<QuoteBookmark, Long>, JpaSpecificationExecutor<QuoteBookmark> {

    Optional<QuoteBookmark> findByUserIdAndQuoteId(Long userId, Long quoteId);

    List<QuoteBookmark> findByUserId(Long userId);
}
