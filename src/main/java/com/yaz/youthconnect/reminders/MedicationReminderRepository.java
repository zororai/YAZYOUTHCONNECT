package com.yaz.youthconnect.reminders;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface MedicationReminderRepository extends JpaRepository<MedicationReminder, Long>, JpaSpecificationExecutor<MedicationReminder> {

    List<MedicationReminder> findByUserIdAndIsActiveTrue(Long userId);

    java.util.Optional<MedicationReminder> findByIdAndUserIdAndIsActiveTrue(Long id, Long userId);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"user"})
    List<MedicationReminder> findByIsActiveTrue();
}
