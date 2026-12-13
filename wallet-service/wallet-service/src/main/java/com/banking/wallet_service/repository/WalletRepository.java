package com.banking.wallet_service.repository;

import com.banking.wallet_service.entity.Wallet;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Provides persistence operations for wallets.
 */
public interface WalletRepository extends JpaRepository<Wallet, Long> {

    /**
     * Finds a wallet by its owning user's identifier.
     *
     * @param userId the user's identifier
     * @return the matching wallet, if one exists
     */
    Optional<Wallet> findByUserId(UUID userId);

    /**
     * Checks whether a wallet exists for the given user.
     *
     * @param userId the user's identifier
     * @return {@code true} if a wallet exists for the user
     */
    boolean existsByUserId(UUID userId);
}
