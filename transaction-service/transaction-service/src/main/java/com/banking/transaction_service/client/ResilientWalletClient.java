package com.banking.transaction_service.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Resilience4j-protected wrapper around {@link WalletServiceClient}.
 */
@Component
public class ResilientWalletClient {

    private final WalletServiceClient walletServiceClient;

    /**
     * Constructs a resilient wrapper for the wallet HTTP client.
     *
     * @param walletServiceClient the underlying HTTP exchange client
     */
    public ResilientWalletClient(WalletServiceClient walletServiceClient) {
        this.walletServiceClient = walletServiceClient;
    }

    /**
     * Fetches wallet details with circuit breaker and retry protection.
     *
     * @param userId the user identifier
     * @return wallet details response
     */
    @CircuitBreaker(name = "walletService")
    @Retry(name = "walletServiceRead")
    public WalletResponse getWallet(UUID userId) {
        return walletServiceClient.getWallet(userId);
    }

    /**
     * Debits a wallet with circuit breaker protection (no retries).
     *
     * @param userId  the user identifier
     * @param request the debit operation payload
     * @return updated wallet details response
     */
    @CircuitBreaker(name = "walletService")
    public WalletResponse debit(UUID userId, WalletOperationRequest request) {
        return walletServiceClient.debit(userId, request);
    }

    /**
     * Credits a wallet with circuit breaker protection (no retries).
     *
     * @param userId  the user identifier
     * @param request the credit operation payload
     * @return updated wallet details response
     */
    @CircuitBreaker(name = "walletService")
    public WalletResponse credit(UUID userId, WalletOperationRequest request) {
        return walletServiceClient.credit(userId, request);
    }
}