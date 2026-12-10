package com.banking.transaction_service.service;

import com.banking.transaction_service.client.WalletOperationRequest;
import com.banking.transaction_service.client.WalletServiceClient;
import com.banking.transaction_service.dto.TransactionResponse;
import com.banking.transaction_service.dto.TransferEventPayload;
import com.banking.transaction_service.dto.TransferRequest;
import com.banking.transaction_service.entity.*;
import com.banking.transaction_service.exception.IdempotencyConflictException;
import com.banking.transaction_service.exception.InvalidTransferException;
import com.banking.transaction_service.repository.LedgerEntryRepository;
import com.banking.transaction_service.repository.OutboxEventRepository;
import com.banking.transaction_service.repository.TransactionRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClientException;
import org.springframework.data.domain.Sort;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final WalletServiceClient walletServiceClient;
    private final TransactionTemplate transactionTemplate;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public TransactionResponse transfer(String idempotencyKey, TransferRequest request) {
        if (request.sourceWalletId().equals(request.destinationWalletId())) {
            throw new InvalidTransferException("Source and destination wallets must be different");
        }

        // 1. Idempotency check
        Optional<Transaction> existing = transactionRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return handleExistingTransaction(existing.get());
        }

        // 2. Persist PENDING record (DB unique constraint guards against concurrent duplicates)
        Transaction transaction;
        try {
            transaction = transactionRepository.saveAndFlush(Transaction.builder()
                    .idempotencyKey(idempotencyKey)
                    .sourceWalletId(request.sourceWalletId())
                    .destinationWalletId(request.destinationWalletId())
                    .amount(request.amount())
                    .currency(request.currency().toUpperCase())
                    .status(TransactionStatus.PENDING)
                    .build());
        } catch (DataIntegrityViolationException ex) {
            Transaction raced = transactionRepository.findByIdempotencyKey(idempotencyKey)
                    .orElseThrow(() -> ex);
            return handleExistingTransaction(raced);
        }

        WalletOperationRequest opRequest = new WalletOperationRequest(request.amount());

        // 3. Debit source wallet
        try {
            walletServiceClient.debit(request.sourceWalletId(), opRequest);
        } catch (RestClientException ex) {
            log.warn("Debit failed for transaction {}: {}", transaction.getId(), ex.getMessage());
            Transaction failed = markFailed(transaction, "Debit failed: " + ex.getMessage());
            return TransactionResponse.from(failed);
        }

        // 4. Credit destination wallet (with compensating credit rollback on failure)
        try {
            walletServiceClient.credit(request.destinationWalletId(), opRequest);
        } catch (RestClientException creditEx) {
            log.error("Credit failed for transaction {}. Initiating compensating refund.",
                    transaction.getId(), creditEx);
            String reason = "Credit failed: " + creditEx.getMessage();

            try {
                walletServiceClient.credit(request.sourceWalletId(), opRequest);
                reason += " | Compensating refund to source wallet succeeded";
            } catch (RestClientException refundEx) {
                log.error("CRITICAL: Compensating refund FAILED for transaction {}! Manual reconciliation required.",
                        transaction.getId(), refundEx);
                reason += " | CRITICAL: Compensating refund failed: " + refundEx.getMessage();
            }

            Transaction failed = markFailed(transaction, reason);
            return TransactionResponse.from(failed);
        }

        // 5. Atomically mark COMPLETED, write double-entry ledger rows, and save outbox event
        Transaction completed = transactionTemplate.execute(status -> {
            transaction.setStatus(TransactionStatus.COMPLETED);
            Transaction saved = transactionRepository.save(transaction);

            LedgerEntry debitEntry = LedgerEntry.builder()
                    .transactionId(saved.getId())
                    .walletId(saved.getSourceWalletId())
                    .entryType(LedgerEntryType.DEBIT)
                    .amount(saved.getAmount())
                    .currency(saved.getCurrency())
                    .build();

            LedgerEntry creditEntry = LedgerEntry.builder()
                    .transactionId(saved.getId())
                    .walletId(saved.getDestinationWalletId())
                    .entryType(LedgerEntryType.CREDIT)
                    .amount(saved.getAmount())
                    .currency(saved.getCurrency())
                    .build();

            ledgerEntryRepository.saveAll(List.of(debitEntry, creditEntry));
            saveOutboxEvent(saved, "TRANSFER_COMPLETED");
            return saved;
        });

        return TransactionResponse.from(completed);
    }

    public List<TransactionResponse> getWalletTransactions(UUID walletId) {
        return transactionRepository
                .findBySourceWalletIdOrDestinationWalletIdOrderByCreatedAtDesc(walletId, walletId)
                .stream()
                .map(TransactionResponse::from)
                .toList();
    }

    public List<TransactionResponse> getAllTransactions() {
    return transactionRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"))
            .stream()
            .map(TransactionResponse::from)
            .toList();
}

    private TransactionResponse handleExistingTransaction(Transaction existing) {
        if (existing.getStatus() == TransactionStatus.PENDING) {
            throw new IdempotencyConflictException(
                    "Transaction with idempotency key '" + existing.getIdempotencyKey() + "' is currently in progress"
            );
        }
        return TransactionResponse.from(existing);
    }

    private Transaction markFailed(Transaction transaction, String reason) {
        return transactionTemplate.execute(status -> {
            transaction.setStatus(TransactionStatus.FAILED);
            transaction.setFailureReason(reason);
            Transaction saved = transactionRepository.save(transaction);
            saveOutboxEvent(saved, "TRANSFER_FAILED");
            return saved;
        });
    }

    private void saveOutboxEvent(Transaction tx, String eventType) {
        UUID eventId = UUID.randomUUID();
        TransferEventPayload payload = new TransferEventPayload(
                eventId,
                eventType,
                tx.getId(),
                tx.getSourceWalletId(),
                tx.getDestinationWalletId(),
                tx.getAmount(),
                tx.getCurrency(),
                tx.getStatus().name(),
                tx.getFailureReason(),
                Instant.now()
        );
        try {
            String json = objectMapper.writeValueAsString(payload);
            OutboxEvent event = OutboxEvent.create(
                    eventId,
                    "TRANSACTION",
                    tx.getId(),
                    eventType,
                    json
            );
            outboxEventRepository.save(event);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Failed to serialize outbox event for transaction " + tx.getId(), ex);
        }
    }
}