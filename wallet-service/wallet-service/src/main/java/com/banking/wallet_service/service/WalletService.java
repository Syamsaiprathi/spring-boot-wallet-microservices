package com.banking.wallet_service.service;

import com.banking.wallet_service.dto.CreateWalletRequest;
import com.banking.wallet_service.dto.WalletResponse;
import com.banking.wallet_service.entity.Wallet;
import com.banking.wallet_service.exception.InsufficientFundsException;
import com.banking.wallet_service.exception.WalletNotFoundException;
import com.banking.wallet_service.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.List;

/**
 * Provides wallet creation, retrieval, and balance operations.
 */
@Service
@RequiredArgsConstructor
public class WalletService {

    private final WalletRepository walletRepository;

    /**
     * Creates a wallet for the specified user.
     *
     * @param request the wallet creation details
     * @return the created wallet
     * @throws IllegalArgumentException if the user already has a wallet
     */
    @Transactional
    public WalletResponse createWallet(CreateWalletRequest request) {
        if (walletRepository.existsByUserId(request.userId())) {
            throw new IllegalArgumentException(
                "Wallet already exists for user: " + request.userId());
        }

        Wallet wallet = Wallet.builder()
            .userId(request.userId())
            .currency(request.currency() != null
                ? request.currency().toUpperCase()
                : "USD")
            .balance(BigDecimal.ZERO)
            .build();

        return WalletResponse.from(walletRepository.save(wallet));
    }

    /**
     * Retrieves a wallet by its owning user's identifier.
     *
     * @param userId the user's identifier
     * @return the user's wallet
     * @throws WalletNotFoundException if the user has no wallet
     */
    @Transactional(readOnly = true)
    public WalletResponse getWalletByUserId(UUID userId) {
        Wallet wallet = findWalletOrThrow(userId);
        return WalletResponse.from(wallet);
    }

    // READ (All)
    /**
     * Retrieves all wallets.
     *
     * @return all wallets
     */
    @Transactional(readOnly = true)
    public List<WalletResponse> getAllWallets() {
        return walletRepository.findAll()
            .stream()
            .map(WalletResponse::from)
            .toList();
    }

    // DELETE
    /**
     * Deletes the wallet belonging to the specified user.
     *
     * @param userId the user's identifier
     * @throws WalletNotFoundException if the user has no wallet
     */
    @Transactional
    public void deleteWallet(UUID userId) {
        Wallet wallet = findWalletOrThrow(userId);
        walletRepository.delete(wallet);
    }

    /**
     * Adds funds to the specified user's wallet.
     *
     * @param userId the user's identifier
     * @param amount the amount to add; must be positive
     * @return the updated wallet
     * @throws IllegalArgumentException if the amount is not positive
     * @throws WalletNotFoundException if the user has no wallet
     */
    @Transactional
    public WalletResponse credit(UUID userId, BigDecimal amount) {
        validatePositiveAmount(amount);
        Wallet wallet = findWalletOrThrow(userId);
        wallet.setBalance(wallet.getBalance().add(amount));
        return WalletResponse.from(walletRepository.save(wallet));
    }

    /**
     * Removes funds from the specified user's wallet.
     *
     * @param userId the user's identifier
     * @param amount the amount to remove; must be positive
     * @return the updated wallet
     * @throws IllegalArgumentException if the amount is not positive
     * @throws InsufficientFundsException if the wallet balance is too low
     * @throws WalletNotFoundException if the user has no wallet
     */
    @Transactional
    public WalletResponse debit(UUID userId, BigDecimal amount) {
        validatePositiveAmount(amount);
        Wallet wallet = findWalletOrThrow(userId);
        if (wallet.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException(
                "Insufficient funds in wallet for user: " + userId);
        }
        wallet.setBalance(wallet.getBalance().subtract(amount));
        return WalletResponse.from(walletRepository.save(wallet));
    }

    /**
     * Ensures that a transaction amount is positive.
     *
     * @param amount the amount to validate
     * @throws IllegalArgumentException if the amount is null or not positive
     */
    private void validatePositiveAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }
    }

    /**
     * Finds a wallet for a user or throws if none exists.
     *
     * @param userId the user's identifier
     * @return the user's wallet
     * @throws WalletNotFoundException if the user has no wallet
     */
    private Wallet findWalletOrThrow(UUID userId) {
        return walletRepository.findByUserId(userId)
            .orElseThrow(() -> new WalletNotFoundException(
                "Wallet not found for user: " + userId));
    }
}
