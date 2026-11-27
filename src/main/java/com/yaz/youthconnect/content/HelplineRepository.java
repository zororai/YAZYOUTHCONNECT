package com.yaz.youthconnect.content;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface HelplineRepository extends JpaRepository<Helpline, Long>, JpaSpecificationExecutor<Helpline> {

    /** Helpline.objects.first() with Meta ordering -created_at. */
    Optional<Helpline> findFirstByOrderByCreatedAtDesc();
}
