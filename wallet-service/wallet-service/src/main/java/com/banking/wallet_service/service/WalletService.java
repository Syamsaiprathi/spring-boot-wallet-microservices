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

@Service
@RequiredArgsConstructor
public class WalletService {

    private final WalletRepository walletRepository;

    @Transactional
    public WalletResponse createWallet(CreateWalletRequest request) {
        if (walletRepository.existsByUserId(request.userId())) {
            throw new IllegalArgumentException("Wallet already exists for user: " + request.userId());
        }

        Wallet wallet = Wallet.builder()
            .userId(request.userId())
            .currency(request.currency() != null ? request.currency().toUpperCase() : "USD")
            .balance(BigDecimal.ZERO)
            .build();

        return WalletResponse.from(walletRepository.save(wallet));
    }

    @Transactional(readOnly = true)
    public WalletResponse getWalletByUserId(UUID userId) {
        Wallet wallet = findWalletOrThrow(userId);
        return WalletResponse.from(wallet);
    }

    // READ (All)
    @Transactional(readOnly = true)
    public List<WalletResponse> getAllWallets() {
        return walletRepository.findAll()
            .stream()
            .map(WalletResponse::from)
            .toList();
    }

    // DELETE
    @Transactional
    public void deleteWallet(UUID userId) {
        Wallet wallet = findWalletOrThrow(userId);
        walletRepository.delete(wallet);
    }

    @Transactional
    public WalletResponse credit(UUID userId, BigDecimal amount) {
        validatePositiveAmount(amount);
        Wallet wallet = findWalletOrThrow(userId);
        wallet.setBalance(wallet.getBalance().add(amount));
        return WalletResponse.from(walletRepository.save(wallet));
    }

    @Transactional
    public WalletResponse debit(UUID userId, BigDecimal amount) {
        validatePositiveAmount(amount);
        Wallet wallet = findWalletOrThrow(userId);
        if (wallet.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException("Insufficient funds in wallet for user: " + userId);
        }
        wallet.setBalance(wallet.getBalance().subtract(amount));
        return WalletResponse.from(walletRepository.save(wallet));
    }

    private void validatePositiveAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }
    }

    private Wallet findWalletOrThrow(UUID userId) {
        return walletRepository.findByUserId(userId)
            .orElseThrow(() -> new WalletNotFoundException("Wallet not found for user: " + userId));
    }
}