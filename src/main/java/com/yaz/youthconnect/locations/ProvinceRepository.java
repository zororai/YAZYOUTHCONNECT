package com.yaz.youthconnect.locations;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;

public interface ProvinceRepository extends JpaRepository<Province, Long>, JpaSpecificationExecutor<Province> {

    @EntityGraph(attributePaths = {"districts"})
    @Query("select distinct p from Province p where p.isActive = true order by p.id")
    List<Province> findActiveWithDistricts();
}
