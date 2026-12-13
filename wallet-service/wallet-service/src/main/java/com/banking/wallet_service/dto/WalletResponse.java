package com.banking.wallet_service.dto;

import com.banking.wallet_service.entity.Wallet;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record WalletResponse(
    Long id,
    UUID userId,
    String currency,
    BigDecimal balance,
    Instant updatedAt
) {
    /**
     * Creates a response from a wallet entity.
     *
     * @param wallet the wallet entity
     * @return the wallet response
     */
    public static WalletResponse from(Wallet wallet) {
        return new WalletResponse(
            wallet.getId(),
            wallet.getUserId(),
            wallet.getCurrency(),
            wallet.getBalance(),
            wallet.getUpdatedAt()
        );
    }
}
