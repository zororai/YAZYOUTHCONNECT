package com.yaz.youthconnect.quiz;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserScoreRepository extends JpaRepository<UserScore, Long>, JpaSpecificationExecutor<UserScore> {

    Optional<UserScore> findFirstByUserId(Long userId);

    @Query("select s from UserScore s join fetch s.user u where u.isActive = true order by s.score desc, u.fullName asc")
    List<UserScore> leaderboard(Pageable pageable);
}
