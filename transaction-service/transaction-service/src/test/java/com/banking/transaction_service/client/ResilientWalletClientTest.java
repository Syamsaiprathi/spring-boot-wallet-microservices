package com.banking.transaction_service.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;

/**
 * Integration tests verifying Resilience4j circuit breaker and retry behavior
 * on {@link ResilientWalletClient}.
 */
@SpringBootTest(classes = ResilientWalletClient.class)
@EnableAutoConfiguration
@TestPropertySource(properties = {
    "spring.autoconfigure.exclude="
        + "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
        + "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration,"
        + "org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration,"
        + "org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration",
    "resilience4j.circuitbreaker.instances.walletService.slidingWindowType=COUNT_BASED",
    "resilience4j.circuitbreaker.instances.walletService.slidingWindowSize=5",
    "resilience4j.circuitbreaker.instances.walletService.minimumNumberOfCalls=5",
    "resilience4j.circuitbreaker.instances.walletService.failureRateThreshold=50",
    "resilience4j.circuitbreaker.instances.walletService.waitDurationInOpenState=15s",
    "resilience4j.circuitbreaker.instances.walletService.ignoreExceptions[0]="
        + "org.springframework.web.client.HttpClientErrorException",
    "resilience4j.retry.instances.walletServiceRead.maxAttempts=3",
    "resilience4j.retry.instances.walletServiceRead.waitDuration=10ms",
    "resilience4j.retry.instances.walletServiceRead.retryExceptions[0]="
        + "org.springframework.web.client.ResourceAccessException"
})
class ResilientWalletClientTest {

    @Autowired
    private ResilientWalletClient resilientWalletClient;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @MockitoBean
    private WalletServiceClient walletServiceClient;

    /**
     * Resets the circuit breaker state before each test case.
     */
    @BeforeEach
    void resetCircuitBreaker() {
        circuitBreakerRegistry.circuitBreaker("walletService").reset();
    }

    /**
     * Verifies the circuit breaker opens after 5 failures and blocks call 6.
     */
    @Test
    void debitOpensCircuitBreakerAfterThresholdFailures() {
        UUID userId = UUID.randomUUID();
        WalletOperationRequest request = mock(WalletOperationRequest.class);

        when(walletServiceClient.debit(userId, request))
                .thenThrow(new ResourceAccessException("Connection refused"));

        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> resilientWalletClient.debit(userId, request))
                    .isInstanceOf(ResourceAccessException.class);
        }

        CircuitBreaker breaker = circuitBreakerRegistry.circuitBreaker("walletService");
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        assertThatThrownBy(() -> resilientWalletClient.debit(userId, request))
                .isInstanceOf(CallNotPermittedException.class);

        verify(walletServiceClient, times(5)).debit(any(), any());
    }

    /**
     * Verifies 4xx business errors are ignored and do not trip the breaker.
     */
    @Test
    void debitIgnoresClientErrorsAndStaysClosed() {
        UUID userId = UUID.randomUUID();
        WalletOperationRequest request = mock(WalletOperationRequest.class);

        when(walletServiceClient.debit(userId, request))
                .thenThrow(new HttpClientErrorException(HttpStatus.BAD_REQUEST));

        for (int i = 0; i < 6; i++) {
            assertThatThrownBy(() -> resilientWalletClient.debit(userId, request))
                    .isInstanceOf(HttpClientErrorException.class);
        }

        CircuitBreaker breaker = circuitBreakerRegistry.circuitBreaker("walletService");
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    /**
     * Verifies read-only getWallet retries on transient errors and succeeds.
     */
    @Test
    void getWalletRetriesAndSucceedsOnThirdAttempt() {
        UUID userId = UUID.randomUUID();
        WalletResponse expected = mock(WalletResponse.class);

        when(walletServiceClient.getWallet(userId))
                .thenThrow(new ResourceAccessException("Timeout 1"))
                .thenThrow(new ResourceAccessException("Timeout 2"))
                .thenReturn(expected);

        WalletResponse result = resilientWalletClient.getWallet(userId);

        assertThat(result).isSameAs(expected);
        verify(walletServiceClient, times(3)).getWallet(userId);
    }
}