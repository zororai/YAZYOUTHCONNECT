package com.yaz.youthconnect.courses;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface CourseCertificateRepository extends JpaRepository<CourseCertificate, Long>, JpaSpecificationExecutor<CourseCertificate> {

    Optional<CourseCertificate> findByUserIdAndCourseId(Long userId, Long courseId);

    Optional<CourseCertificate> findByIdAndUserIdAndIsActiveTrue(Long id, Long userId);

    Optional<CourseCertificate> findByUserIdAndCourseIdAndIsActiveTrue(Long userId, Long courseId);
}
