package com.yaz.youthconnect.opportunities;

import java.util.Optional;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JobBookmarkRepository extends JpaRepository<JobBookmark, Long>, JpaSpecificationExecutor<JobBookmark> {

    Optional<JobBookmark> findByUserIdAndJobId(Long userId, Long jobId);

    @Query("select b.job.id from JobBookmark b where b.user.id = :userId")
    Set<Long> findJobIdsBookmarkedBy(@Param("userId") Long userId);
}
