package com.yaz.youthconnect.reminders;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MedicationNotificationRepository extends JpaRepository<MedicationNotification, Long>, JpaSpecificationExecutor<MedicationNotification> {

    long countByUserIdAndIsReadFalse(Long userId);

    long countByUserId(Long userId);

    @Query("select n.medicationData from MedicationNotification n where n.createdAt >= :since and n.isSent = true")
    List<Object> recentSentData(@Param("since") java.time.Instant since);
}
