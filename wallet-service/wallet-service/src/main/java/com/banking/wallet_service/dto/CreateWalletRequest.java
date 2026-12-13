package com.banking.wallet_service.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateWalletRequest(
    @NotNull(message = "User ID is required")
    UUID userId,

    @Size(
        min = 3,
        max = 3,
        message = "Currency must be a 3-letter ISO code (e.g., USD, INR)"
    )
    String currency
) {}
