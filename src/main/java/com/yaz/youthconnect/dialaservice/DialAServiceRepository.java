package com.yaz.youthconnect.dialaservice;


import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface DialAServiceRepository extends JpaRepository<DialAService, Long>, JpaSpecificationExecutor<DialAService> {
}
