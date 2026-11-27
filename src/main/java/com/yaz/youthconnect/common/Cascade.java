package com.yaz.youthconnect.common;

import jakarta.persistence.EntityManager;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Django emulates ON DELETE CASCADE in Python, so the existing MySQL foreign
 * keys have no database-level cascade. This runs ordered JPQL deletes
 * (children first) inside one transaction.
 */
@Component
public class Cascade {

    private final EntityManager em;

    public Cascade(EntityManager em) {
        this.em = em;
    }

    /**
     * Each step is a JPQL delete with a single ":id" parameter, executed in order.
     */
    @Transactional
    public void delete(Long id, String... jpqlDeletes) {
        for (String jpql : jpqlDeletes) {
            em.createQuery(jpql).setParameter("id", id).executeUpdate();
        }
        em.clear();
    }
}
