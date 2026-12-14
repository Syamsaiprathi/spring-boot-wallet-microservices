package com.banking.transaction_service.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.banking.transaction_service.client.ResilientWalletClient;
import com.banking.transaction_service.client.WalletOperationRequest;
import com.banking.transaction_service.client.WalletServiceClient;
import com.banking.transaction_service.dto.TransactionResponse;
import com.banking.transaction_service.dto.TransferRequest;
import com.banking.transaction_service.entity.LedgerEntry;
import com.banking.transaction_service.entity.OutboxEvent;
import com.banking.transaction_service.entity.Transaction;
import com.banking.transaction_service.entity.TransactionStatus;
import com.banking.transaction_service.exception.IdempotencyConflictException;
import com.banking.transaction_service.exception.InvalidTransferException;
import com.banking.transaction_service.repository.LedgerEntryRepository;
import com.banking.transaction_service.repository.OutboxEventRepository;
import com.banking.transaction_service.repository.TransactionRepository;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private ResilientWalletClient walletServiceClient;

    @Mock
    private TransactionTemplate transactionTemplate;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    private ObjectMapper objectMapper;
    private TransactionService transactionService;

    @BeforeEach
    void setUp() {
        objectMapper = JsonMapper.builder().build();
        transactionService = new TransactionService(
                transactionRepository,
                ledgerEntryRepository,
                transactionTemplate,
                outboxEventRepository,
                walletServiceClient,
                objectMapper,
                Tracer.NOOP,
                Propagator.NOOP
        );

        lenient().when(transactionTemplate.execute(any())).thenAnswer(invocation -> {
            TransactionCallback<?> callback = invocation.getArgument(0);
            return callback.doInTransaction(null);
        });
    }

    @Test
    @SuppressWarnings("unchecked")
    void transfer_shouldCompleteAndWriteLedgerEntries() {
        UUID sourceId = UUID.randomUUID();
        UUID destId = UUID.randomUUID();
        TransferRequest request = new TransferRequest(sourceId, destId, new BigDecimal("100.00"), "usd");

        when(transactionRepository.findByIdempotencyKey("tx-001")).thenReturn(Optional.empty());
        when(transactionRepository.saveAndFlush(any(Transaction.class))).thenAnswer(inv -> {
            Transaction tx = inv.getArgument(0);
            ReflectionTestUtils.setField(tx, "id", UUID.randomUUID());
            return tx;
        });
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        TransactionResponse response = transactionService.transfer("tx-001", request);

        assertThat(response.status()).hasToString("COMPLETED");
        verify(walletServiceClient).debit(eq(sourceId), any(WalletOperationRequest.class));
        verify(walletServiceClient).credit(eq(destId), any(WalletOperationRequest.class));

        ArgumentCaptor<List<LedgerEntry>> ledgerCaptor = ArgumentCaptor.forClass(List.class);
        verify(ledgerEntryRepository).saveAll(ledgerCaptor.capture());
        assertThat(ledgerCaptor.getValue()).hasSize(2);

        ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(outboxCaptor.capture());
        assertThat(outboxCaptor.getValue().getEventType()).isEqualTo("TRANSFER_COMPLETED");
    }

    @Test
    void transfer_shouldCompensateSourceWalletWhenDestinationCreditFails() {
        UUID sourceId = UUID.randomUUID();
        UUID destId = UUID.randomUUID();
        TransferRequest request = new TransferRequest(sourceId, destId, new BigDecimal("50.00"), "USD");

        when(transactionRepository.findByIdempotencyKey("tx-fail-001")).thenReturn(Optional.empty());
        when(transactionRepository.saveAndFlush(any(Transaction.class))).thenAnswer(inv -> {
            Transaction tx = inv.getArgument(0);
            ReflectionTestUtils.setField(tx, "id", UUID.randomUUID());
            return tx;
        });
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new RestClientException("Destination unavailable"))
                .when(walletServiceClient).credit(eq(destId), any(WalletOperationRequest.class));

        TransactionResponse response = transactionService.transfer("tx-fail-001", request);

        assertThat(response.status()).hasToString("FAILED");
        assertThat(response.failureReason()).contains("Compensating refund to source wallet succeeded");
        verify(walletServiceClient).debit(eq(sourceId), any(WalletOperationRequest.class));
        verify(walletServiceClient).credit(eq(sourceId), any(WalletOperationRequest.class));
        verify(ledgerEntryRepository, never()).saveAll(any());

        ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(outboxCaptor.capture());
        assertThat(outboxCaptor.getValue().getEventType()).isEqualTo("TRANSFER_FAILED");
    }

    @Test
    void transfer_shouldReturnCachedResultForCompletedIdempotencyKey() {
        UUID sourceId = UUID.randomUUID();
        UUID destId = UUID.randomUUID();
        Transaction existing = Transaction.builder()
                .idempotencyKey("tx-replay-001")
                .sourceWalletId(sourceId)
                .destinationWalletId(destId)
                .amount(new BigDecimal("25.00"))
                .currency("USD")
                .status(TransactionStatus.COMPLETED)
                .build();
        ReflectionTestUtils.setField(existing, "id", UUID.randomUUID());

        when(transactionRepository.findByIdempotencyKey("tx-replay-001")).thenReturn(Optional.of(existing));

        TransactionResponse response = transactionService.transfer(
                "tx-replay-001",
                new TransferRequest(sourceId, destId, new BigDecimal("25.00"), "USD")
        );

        assertThat(response.status()).hasToString("COMPLETED");
        verify(walletServiceClient, never()).debit(any(), any());
        verify(walletServiceClient, never()).credit(any(), any());
        verify(outboxEventRepository, never()).save(any());
    }

    @Test
    void transfer_shouldThrowConflictForPendingIdempotencyKey() {
        UUID sourceId = UUID.randomUUID();
        UUID destId = UUID.randomUUID();
        Transaction pending = Transaction.builder()
                .idempotencyKey("tx-pending-001")
                .sourceWalletId(sourceId)
                .destinationWalletId(destId)
                .amount(new BigDecimal("25.00"))
                .currency("USD")
                .status(TransactionStatus.PENDING)
                .build();

        when(transactionRepository.findByIdempotencyKey("tx-pending-001")).thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> transactionService.transfer(
                "tx-pending-001",
                new TransferRequest(sourceId, destId, new BigDecimal("25.00"), "USD")
        )).isInstanceOf(IdempotencyConflictException.class);
    }

    @Test
    void transfer_shouldThrowWhenSourceAndDestinationWalletsMatch() {
        UUID sameWalletId = UUID.randomUUID();

        assertThatThrownBy(() -> transactionService.transfer(
                "tx-same-001",
                new TransferRequest(sameWalletId, sameWalletId, new BigDecimal("10.00"), "USD")
        )).isInstanceOf(InvalidTransferException.class);
    }
}