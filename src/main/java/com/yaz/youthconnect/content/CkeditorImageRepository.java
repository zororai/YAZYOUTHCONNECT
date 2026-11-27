package com.yaz.youthconnect.content;


import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface CkeditorImageRepository extends JpaRepository<CkeditorImage, Long>, JpaSpecificationExecutor<CkeditorImage> {
}
