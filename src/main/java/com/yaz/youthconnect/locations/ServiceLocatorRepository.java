package com.yaz.youthconnect.locations;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import org.springframework.data.jpa.repository.EntityGraph;

public interface ServiceLocatorRepository extends JpaRepository<ServiceLocator, Long>, JpaSpecificationExecutor<ServiceLocator> {

    @EntityGraph(attributePaths = {"province", "district"})
    List<ServiceLocator> findByIsActiveTrueOrderByCreatedAtDesc();
}
