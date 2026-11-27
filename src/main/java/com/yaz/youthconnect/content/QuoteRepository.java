package com.yaz.youthconnect.content;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface QuoteRepository extends JpaRepository<Quote, Long>, JpaSpecificationExecutor<Quote> {

    List<Quote> findByIsActiveTrueOrderByCreatedAtDesc();

    Optional<Quote> findByIdAndIsActiveTrue(Long id);
}
