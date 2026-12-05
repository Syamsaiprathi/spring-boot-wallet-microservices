package com.banking.transaction_service.client;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record WalletResponse(
        Long id,
        UUID userId,
        BigDecimal balance,
        String currency,
        Instant updatedAt
) {}
