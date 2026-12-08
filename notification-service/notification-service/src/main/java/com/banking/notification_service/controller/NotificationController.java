package com.banking.notification_service.controller;

import com.banking.notification_service.entity.Notification;
import com.banking.notification_service.service.NotificationService;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public List<Notification> getAllNotifications() {
        return notificationService.getAllNotifications();
    }

    @GetMapping("/wallet/{walletId}")
    public List<Notification> getNotificationsForWallet(@PathVariable UUID walletId) {
        return notificationService.getNotificationsForWallet(walletId);
    }
}