package com.banking.notification_service.repository;

import com.banking.notification_service.entity.Notification;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    List<Notification> findByWalletIdOrderByCreatedAtDesc(UUID walletId);

    List<Notification> findAllByOrderByCreatedAtDesc();
}