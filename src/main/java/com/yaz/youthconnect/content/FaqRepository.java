package com.yaz.youthconnect.content;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import org.springframework.data.jpa.repository.Query;

public interface FaqRepository extends JpaRepository<Faq, Long>, JpaSpecificationExecutor<Faq> {

    @Query("select f from Faq f join fetch f.category where f.isActive = true order by f.createdAt desc")
    List<Faq> findActive();
}
