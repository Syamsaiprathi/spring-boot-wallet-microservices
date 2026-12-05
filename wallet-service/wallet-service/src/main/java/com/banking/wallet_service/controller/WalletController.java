package com.banking.wallet_service.controller;

import com.banking.wallet_service.dto.BalanceUpdateRequest;
import com.banking.wallet_service.dto.CreateWalletRequest;
import com.banking.wallet_service.dto.WalletResponse;
import com.banking.wallet_service.service.WalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;
import java.util.List;

@RestController
@RequestMapping("/api/v1/wallets")
@RequiredArgsConstructor
public class WalletController {

    private final WalletService walletService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WalletResponse createWallet(@Valid @RequestBody CreateWalletRequest request) {
        return walletService.createWallet(request);
    }

    @GetMapping("/{userId}")
    public WalletResponse getWallet(@PathVariable UUID userId) {
        return walletService.getWalletByUserId(userId);
    }

    @GetMapping
    public List<WalletResponse> getAllWallets() {
        return walletService.getAllWallets();
    }

    @DeleteMapping("/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteWallet(@PathVariable UUID userId) {
        walletService.deleteWallet(userId);
    }

    @PostMapping("/{userId}/credit")
    public WalletResponse credit(@PathVariable UUID userId, @Valid @RequestBody BalanceUpdateRequest request) {
        return walletService.credit(userId, request.amount());
    }

    @PostMapping("/{userId}/debit")
    public WalletResponse debit(@PathVariable UUID userId, @Valid @RequestBody BalanceUpdateRequest request) {
        return walletService.debit(userId, request.amount());
    }
}