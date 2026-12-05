package com.banking.transaction_service.service;

import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClientException;

import com.banking.transaction_service.client.WalletOperationRequest;
import com.banking.transaction_service.client.WalletResponse;
import com.banking.transaction_service.client.WalletServiceClient;
import com.banking.transaction_service.dto.TransactionResponse;
import com.banking.transaction_service.dto.TransferRequest;
import com.banking.transaction_service.entity.Transaction;
import com.banking.transaction_service.entity.TransactionStatus;
import com.banking.transaction_service.exception.IdempotencyConflictException;
import com.banking.transaction_service.exception.InvalidTransferException;
import com.banking.transaction_service.repository.LedgerEntryRepository;
import com.banking.transaction_service.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private WalletServiceClient walletServiceClient;

    @Mock
private TransactionTemplate transactionTemplate;

    @InjectMocks
    private TransactionService transactionService;

    private UUID sourceWalletId;
    private UUID destinationWalletId;
    private TransferRequest transferRequest;


    @BeforeEach
void setUp() {
    sourceWalletId = UUID.randomUUID();
    destinationWalletId = UUID.randomUUID();
    transferRequest = new TransferRequest(
            sourceWalletId,
            destinationWalletId,
            new BigDecimal("250.00"),
            "INR"
    );

    lenient().when(transactionTemplate.execute(any())).thenAnswer(invocation -> {
        TransactionCallback<?> callback = invocation.getArgument(0);
        return callback.doInTransaction(mock(org.springframework.transaction.TransactionStatus.class));
    });

    lenient().when(transactionRepository.saveAndFlush(any(Transaction.class))).thenAnswer(inv -> {
    Transaction tx = inv.getArgument(0);
    if (tx.getId() == null) {
        tx.setId(UUID.randomUUID());
    }
    return tx;
});

lenient().when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> {
    Transaction tx = inv.getArgument(0);
    if (tx.getId() == null) {
        tx.setId(UUID.randomUUID());
    }
    return tx;
});
}

    @Test
    void transfer_shouldCompleteAndWriteLedgerEntries() {
        when(transactionRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> {
            Transaction tx = inv.getArgument(0);
            if (tx.getId() == null) {
                tx.setId(UUID.randomUUID());
            }
            return tx;
        });
        when(walletServiceClient.debit(eq(sourceWalletId), any(WalletOperationRequest.class)))
                .thenReturn(new WalletResponse(1L, sourceWalletId, new BigDecimal("750.00"), "INR", Instant.now()));
        when(walletServiceClient.credit(eq(destinationWalletId), any(WalletOperationRequest.class)))
                .thenReturn(new WalletResponse(2L, destinationWalletId, new BigDecimal("250.00"), "INR", Instant.now()));

        TransactionResponse response = transactionService.transfer("key-1", transferRequest);

        assertEquals(TransactionStatus.COMPLETED, response.status());
        verify(walletServiceClient).debit(eq(sourceWalletId), any(WalletOperationRequest.class));
        verify(walletServiceClient).credit(eq(destinationWalletId), any(WalletOperationRequest.class));
        verify(ledgerEntryRepository, atLeastOnce()).saveAll(anyList());
    }

    @Test
    void transfer_shouldReturnCachedResultOnCompletedIdempotencyReplay() {
        Transaction existing = Transaction.builder()
                .id(UUID.randomUUID())
                .idempotencyKey("key-replay")
                .sourceWalletId(sourceWalletId)
                .destinationWalletId(destinationWalletId)
                .amount(new BigDecimal("250.00"))
                .currency("INR")
                .status(TransactionStatus.COMPLETED)
                .build();

        when(transactionRepository.findByIdempotencyKey("key-replay")).thenReturn(Optional.of(existing));

        TransactionResponse response = transactionService.transfer("key-replay", transferRequest);

        assertEquals(existing.getId(), response.id());
        assertEquals(TransactionStatus.COMPLETED, response.status());
        verifyNoInteractions(walletServiceClient);
        verifyNoInteractions(ledgerEntryRepository);
    }

    @Test
    void transfer_shouldThrowConflictWhenTransactionIsPending() {
        Transaction pending = Transaction.builder()
                .id(UUID.randomUUID())
                .idempotencyKey("key-pending")
                .sourceWalletId(sourceWalletId)
                .destinationWalletId(destinationWalletId)
                .amount(new BigDecimal("250.00"))
                .currency("INR")
                .status(TransactionStatus.PENDING)
                .build();

        when(transactionRepository.findByIdempotencyKey("key-pending")).thenReturn(Optional.of(pending));

        assertThrows(IdempotencyConflictException.class,
                () -> transactionService.transfer("key-pending", transferRequest));

        verifyNoInteractions(walletServiceClient);
    }

    @Test
    void transfer_shouldCompensateSourceWalletWhenDestinationCreditFails() {
        when(transactionRepository.findByIdempotencyKey("key-rollback")).thenReturn(Optional.empty());
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> {
            Transaction tx = inv.getArgument(0);
            if (tx.getId() == null) {
                tx.setId(UUID.randomUUID());
            }
            return tx;
        });
        when(walletServiceClient.debit(eq(sourceWalletId), any(WalletOperationRequest.class)))
                .thenReturn(new WalletResponse(1L, sourceWalletId, new BigDecimal("750.00"), "INR", Instant.now()));
       when(walletServiceClient.credit(eq(destinationWalletId), any(WalletOperationRequest.class)))
        .thenThrow(new RestClientException("404 Destination wallet not found"));
        when(walletServiceClient.credit(eq(sourceWalletId), any(WalletOperationRequest.class)))
                .thenReturn(new WalletResponse(1L, sourceWalletId, new BigDecimal("1000.00"), "INR", Instant.now()));

        TransactionResponse response = transactionService.transfer("key-rollback", transferRequest);

        assertEquals(TransactionStatus.FAILED, response.status());
        verify(walletServiceClient).debit(eq(sourceWalletId), any(WalletOperationRequest.class));
        verify(walletServiceClient).credit(eq(sourceWalletId), any(WalletOperationRequest.class));
        verifyNoInteractions(ledgerEntryRepository);
    }

    @Test
    void transfer_shouldRejectSameSourceAndDestinationWallet() {
        TransferRequest sameWallet = new TransferRequest(
                sourceWalletId,
                sourceWalletId,
                new BigDecimal("100.00"),
                "INR"
        );

        assertThrows(InvalidTransferException.class,
                () -> transactionService.transfer("key-same", sameWallet));

        verifyNoInteractions(transactionRepository, walletServiceClient, ledgerEntryRepository);
    }
}