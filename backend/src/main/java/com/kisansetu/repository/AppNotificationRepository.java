package com.kisansetu.repository;

import com.kisansetu.entity.AppNotification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AppNotificationRepository extends JpaRepository<AppNotification, Long> {
    List<AppNotification> findTop50ByRecipientUserIdOrderByCreatedAtDescIdDesc(Long recipientUserId);
    List<AppNotification> findByRecipientUserIdAndIsReadFalse(Long recipientUserId);
    long countByRecipientUserIdAndIsReadFalse(Long recipientUserId);
    Optional<AppNotification> findByIdAndRecipientUserId(Long id, Long recipientUserId);
    boolean existsByRecipientUserIdAndEventKey(Long recipientUserId, String eventKey);
}
