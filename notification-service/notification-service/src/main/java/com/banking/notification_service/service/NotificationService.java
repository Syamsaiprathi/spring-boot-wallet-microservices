package com.banking.notification_service.service;

import com.banking.notification_service.dto.TransferEventPayload;
import com.banking.notification_service.entity.Notification;
import com.banking.notification_service.repository.NotificationRepository;
import com.banking.notification_service.repository.ProcessedEventRepository;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final ProcessedEventRepository processedEventRepository;
    private final NotificationRepository notificationRepository;

    public NotificationService(
            ProcessedEventRepository processedEventRepository,
            NotificationRepository notificationRepository) {
        this.processedEventRepository = processedEventRepository;
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public void processTransferEvent(TransferEventPayload event) {
        if (event.eventId() == null || event.eventType() == null || event.transactionId() == null) {
            throw new IllegalArgumentException("Invalid transfer event payload: missing required identifiers");
        }

        int inserted = processedEventRepository.insertIfAbsent(event.eventId(), event.eventType());
        if (inserted == 0) {
            log.info("Duplicate event {} ignored (transaction {})", event.eventId(), event.transactionId());
            return;
        }

        List<Notification> notifications = buildNotifications(event);
        notificationRepository.saveAll(notifications);

        for (Notification notification : notifications) {
            log.info("Notification saved [wallet={}, eventType={}]: {}",
                    notification.getWalletId(), notification.getEventType(), notification.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public List<Notification> getAllNotifications() {
        return notificationRepository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public List<Notification> getNotificationsForWallet(UUID walletId) {
        return notificationRepository.findByWalletIdOrderByCreatedAtDesc(walletId);
    }

    private List<Notification> buildNotifications(TransferEventPayload event) {
        if ("TRANSFER_COMPLETED".equals(event.eventType())) {
            Notification senderNotice = Notification.create(
                    event.eventId(),
                    event.transactionId(),
                    event.sourceWalletId(),
                    event.eventType(),
                    String.format("Transfer sent: %s %s to wallet %s (tx: %s)",
                            event.amount(), event.currency(), event.destinationWalletId(), event.transactionId())
            );
            Notification recipientNotice = Notification.create(
                    event.eventId(),
                    event.transactionId(),
                    event.destinationWalletId(),
                    event.eventType(),
                    String.format("Transfer received: %s %s from wallet %s (tx: %s)",
                            event.amount(), event.currency(), event.sourceWalletId(), event.transactionId())
            );
            return List.of(senderNotice, recipientNotice);
        }

        if ("TRANSFER_FAILED".equals(event.eventType())) {
            String reason = event.failureReason() != null ? event.failureReason() : "Unknown reason";
            Notification failureNotice = Notification.create(
                    event.eventId(),
                    event.transactionId(),
                    event.sourceWalletId(),
                    event.eventType(),
                    String.format("Transfer of %s %s failed: %s (tx: %s)",
                            event.amount(), event.currency(), reason, event.transactionId())
            );
            return List.of(failureNotice);
        }

        throw new IllegalArgumentException("Unsupported eventType: " + event.eventType());
    }
}