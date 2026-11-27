package com.yaz.youthconnect.reminders;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserDeviceTokenRepository extends JpaRepository<UserDeviceToken, Long>, JpaSpecificationExecutor<UserDeviceToken> {

    Optional<UserDeviceToken> findFirstByUserIdAndDeviceType(Long userId, String deviceType);

    @Query("select t.token from UserDeviceToken t where t.user.id = :userId and t.isActive = true")
    List<String> activeTokens(@Param("userId") Long userId);

    @Modifying
    @Query("delete from UserDeviceToken t where t.user.id = :userId and t.isActive = true")
    void deleteActiveForUser(@Param("userId") Long userId);
}
