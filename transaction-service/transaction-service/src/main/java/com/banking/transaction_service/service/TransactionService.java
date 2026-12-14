package com.banking.transaction_service.service;

import com.banking.transaction_service.client.ResilientWalletClient;
import com.banking.transaction_service.client.WalletOperationRequest;
import com.banking.transaction_service.dto.TransactionResponse;
import com.banking.transaction_service.dto.TransferEventPayload;
import com.banking.transaction_service.dto.TransferRequest;
import com.banking.transaction_service.entity.LedgerEntry;
import com.banking.transaction_service.entity.LedgerEntryType;
import com.banking.transaction_service.entity.OutboxEvent;
import com.banking.transaction_service.entity.Transaction;
import com.banking.transaction_service.entity.TransactionStatus;
import com.banking.transaction_service.exception.IdempotencyConflictException;
import com.banking.transaction_service.exception.InvalidTransferException;
import com.banking.transaction_service.repository.LedgerEntryRepository;
import com.banking.transaction_service.repository.OutboxEventRepository;
import com.banking.transaction_service.repository.TransactionRepository;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final TransactionTemplate transactionTemplate;
    private final OutboxEventRepository outboxEventRepository;
    private final ResilientWalletClient resilientWalletClient;
    private final ObjectMapper objectMapper;
    private final Tracer tracer;
    private final Propagator propagator;

    private String currentTraceparent() {
        Span currentSpan = tracer.currentSpan();
        if (currentSpan == null) {
            return null;
        }
        Map<String, String> carrier = new HashMap<>();
        propagator.inject(currentSpan.context(), carrier, Map::put);
        return carrier.get("traceparent");
    }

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
            resilientWalletClient.debit(request.sourceWalletId(), opRequest);
        } catch (RestClientException ex) {
            log.warn("Debit failed for transaction {}: {}", transaction.getId(), ex.getMessage());
            Transaction failed = markFailed(transaction, "Debit failed: " + ex.getMessage());
            return TransactionResponse.from(failed);
        }

        // 4. Credit destination wallet (with compensating credit rollback on failure)
        try {
            resilientWalletClient.credit(request.destinationWalletId(), opRequest);
        } catch (RestClientException creditEx) {
            log.error("Credit failed for transaction {}. Initiating compensating refund.",
                    transaction.getId(), creditEx);
            String reason = "Credit failed: " + creditEx.getMessage();

            try {
                resilientWalletClient.credit(request.sourceWalletId(), opRequest);
                reason += " | Compensating refund to source wallet succeeded";
            } catch (RestClientException refundEx) {
                log.error(
                        "CRITICAL: Compensating refund FAILED for transaction {}! Manual reconciliation required.",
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

    /**
     * Retrieves a paginated, filtered list of transactions ordered newest first.
     */
    public Page<TransactionResponse> getTransactions(
            UUID walletId,
            String status,
            Instant fromDate,
            Instant toDate,
            String search,
            int page,
            int size) {

        Specification<Transaction> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (walletId != null) {
                predicates.add(
                        cb.or(
                                cb.equal(root.get("sourceWalletId"), walletId),
                                cb.equal(root.get("destinationWalletId"), walletId)));
            }

            if (status != null && !status.isBlank()) {
                predicates.add(cb.equal(root.get("status"), status.toUpperCase()));
            }

            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), fromDate));
            }

            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), toDate));
            }

            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.like(cb.lower(root.get("idempotencyKey")), pattern));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return transactionRepository.findAll(spec, pageable).map(TransactionResponse::from);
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
                    "Transaction with idempotency key '" + existing.getIdempotencyKey()
                            + "' is currently in progress"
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
            event.setTraceparent(currentTraceparent());
            outboxEventRepository.save(event);
        } catch (JacksonException ex) {
            throw new IllegalStateException(
                    "Failed to serialize outbox event for transaction " + tx.getId(), ex);
        }
    }

    /**
     * Reverses a completed transaction by creating a new immutable reversing ledger entry.
     */
    public TransactionResponse reverseTransaction(UUID transactionId) {
        Transaction original = transactionRepository
                .findById(transactionId)
                .orElseThrow(
                        () -> new IllegalArgumentException("Transaction not found: " + transactionId));

        if (!"COMPLETED".equalsIgnoreCase(String.valueOf(original.getStatus()))) {
            throw new IllegalStateException("Only COMPLETED transactions can be reversed.");
        }

        String reversalKey = "rev-" + original.getId();
        if (transactionRepository.findByIdempotencyKey(reversalKey).isPresent()) {
            throw new IllegalStateException("This transaction has already been reversed.");
        }

        // Create new reversing entry with source and destination swapped
        Transaction reversal = Transaction.builder()
                .idempotencyKey(reversalKey)
                .sourceWalletId(original.getDestinationWalletId())
                .destinationWalletId(original.getSourceWalletId())
                .amount(original.getAmount())
                .currency(original.getCurrency())
                .status(TransactionStatus.PENDING)
                .build();

        reversal = transactionRepository.save(reversal);

        WalletOperationRequest amountRequest = new WalletOperationRequest(original.getAmount());

        try {
            // 1. Debit the original recipient
            resilientWalletClient.debit(original.getDestinationWalletId(), amountRequest);

            try {
                // 2. Credit the original sender
                resilientWalletClient.credit(original.getSourceWalletId(), amountRequest);
            } catch (Exception creditEx) {
                // Saga compensation: refund the original recipient if credit fails
                resilientWalletClient.credit(original.getDestinationWalletId(), amountRequest);
                throw creditEx;
            }
        } catch (Exception ex) {
            reversal.setStatus(TransactionStatus.FAILED);
            transactionRepository.save(reversal);
            throw new IllegalStateException("Reversal failed: " + ex.getMessage(), ex);
        }

        reversal.setStatus(TransactionStatus.REVERSED);
        return TransactionResponse.from(transactionRepository.save(reversal));
    }
}