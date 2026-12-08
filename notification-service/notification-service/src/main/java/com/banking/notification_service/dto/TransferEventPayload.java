package com.banking.notification_service.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransferEventPayload(
        UUID eventId,
        String eventType,
        UUID transactionId,
        UUID sourceWalletId,
        UUID destinationWalletId,
        BigDecimal amount,
        String currency,
        String status,
        String failureReason,
        Instant occurredAt
) {
}