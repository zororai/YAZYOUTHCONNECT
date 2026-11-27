package com.yaz.youthconnect.opportunities;


import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface NgoGrantRepository extends JpaRepository<NgoGrant, Long>, JpaSpecificationExecutor<NgoGrant> {
}
