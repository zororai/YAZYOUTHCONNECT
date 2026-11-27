package com.yaz.youthconnect.content;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface SocialLinkRepository extends JpaRepository<SocialLink, Long>, JpaSpecificationExecutor<SocialLink> {

    List<SocialLink> findAllByOrderByCreatedAtDesc();

    List<SocialLink> findByIsActiveTrueOrderByCreatedAtDesc();
}
