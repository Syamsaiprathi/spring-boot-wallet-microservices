package com.banking.transaction_service.client;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

import java.util.UUID;

@HttpExchange("/api/v1/wallets")
public interface WalletServiceClient {

    @GetExchange("/{userId}")
    WalletResponse getWallet(@PathVariable("userId") UUID userId);

    @PostExchange("/{userId}/debit")
    WalletResponse debit(@PathVariable("userId") UUID userId, @RequestBody WalletOperationRequest request);

    @PostExchange("/{userId}/credit")
    WalletResponse credit(@PathVariable("userId") UUID userId, @RequestBody WalletOperationRequest request);
}