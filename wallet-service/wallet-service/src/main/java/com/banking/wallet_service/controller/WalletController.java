package com.banking.wallet_service.controller;

import com.banking.wallet_service.dto.BalanceUpdateRequest;
import com.banking.wallet_service.dto.CreateWalletRequest;
import com.banking.wallet_service.dto.WalletResponse;
import com.banking.wallet_service.service.WalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;
import java.util.List;

@RestController
@RequestMapping("/api/v1/wallets")
@RequiredArgsConstructor
public class WalletController {

    private final WalletService walletService;

    /**
     * Creates a wallet for the supplied user.
     *
     * @param request wallet creation details
     * @return the created wallet
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WalletResponse createWallet(@Valid @RequestBody CreateWalletRequest request) {
        return walletService.createWallet(request);
    }

    /**
     * Retrieves the wallet belonging to a user.
     *
     * @param userId the user's identifier
     * @return the user's wallet
     */
    @GetMapping("/{userId}")
    public WalletResponse getWallet(@PathVariable UUID userId) {
        return walletService.getWalletByUserId(userId);
    }

    /**
     * Retrieves all wallets.
     *
     * @return all wallets
     */
    @GetMapping
    public List<WalletResponse> getAllWallets() {
        return walletService.getAllWallets();
    }

    /**
     * Deletes the wallet belonging to a user.
     *
     * @param userId the user's identifier
     */
    @DeleteMapping("/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteWallet(@PathVariable UUID userId) {
        walletService.deleteWallet(userId);
    }

    /**
     * Adds funds to a user's wallet.
     *
     * @param userId the user's identifier
     * @param request the amount to add
     * @return the updated wallet
     */
    @PostMapping("/{userId}/credit")
    public WalletResponse credit(
        @PathVariable UUID userId,
        @Valid @RequestBody BalanceUpdateRequest request
    ) {
        return walletService.credit(userId, request.amount());
    }

    /**
     * Removes funds from a user's wallet.
     *
     * @param userId the user's identifier
     * @param request the amount to remove
     * @return the updated wallet
     */
    @PostMapping("/{userId}/debit")
    public WalletResponse debit(
        @PathVariable UUID userId,
        @Valid @RequestBody BalanceUpdateRequest request
    ) {
        return walletService.debit(userId, request.amount());
    }
}
