package com.banking.transaction_service.client;

import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

/**
 * Declarative HTTP client for communicating with wallet-service.
 */
@HttpExchange("/api/v1/wallets")
public interface WalletServiceClient {

    /**
     * Fetches wallet details for the given user.
     *
     * @param userId the user identifier
     * @return wallet details response
     */
    @GetExchange("/{userId}")
    WalletResponse getWallet(@PathVariable("userId") UUID userId);

    /**
     * Debits the specified amount from the user's wallet.
     *
     * @param userId  the user identifier
     * @param request the debit operation payload
     * @return updated wallet details response
     */
    @PostExchange("/{userId}/debit")
    WalletResponse debit(
            @PathVariable("userId") UUID userId,
            @RequestBody WalletOperationRequest request);

    /**
     * Credits the specified amount to the user's wallet.
     *
     * @param userId  the user identifier
     * @param request the credit operation payload
     * @return updated wallet details response
     */
    @PostExchange("/{userId}/credit")
    WalletResponse credit(
            @PathVariable("userId") UUID userId,
            @RequestBody WalletOperationRequest request);
}