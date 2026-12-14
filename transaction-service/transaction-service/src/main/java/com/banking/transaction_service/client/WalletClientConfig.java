package com.banking.transaction_service.client;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/**
 * Configures the declarative HTTP client for wallet-service.
 */
@Configuration
public class WalletClientConfig {

    /**
     * Creates a {@link WalletServiceClient} backed by a {@link RestClient}
     * with explicit connect and read timeouts.
     *
     * @param builder the auto-configured RestClient builder
     * @param baseUrl the base URL of wallet-service
     * @return proxy implementation of {@link WalletServiceClient}
     */
    @Bean
    public WalletServiceClient walletServiceClient(
            RestClient.Builder builder,
            @Value("${spring.wallet.service.base-url:http://localhost:8081}")
            String baseUrl) {
        SimpleClientHttpRequestFactory requestFactory =
                new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(2));
        requestFactory.setReadTimeout(Duration.ofSeconds(3));

        RestClient restClient = builder
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();

        HttpServiceProxyFactory factory = HttpServiceProxyFactory
                .builderFor(RestClientAdapter.create(restClient))
                .build();

        return factory.createClient(WalletServiceClient.class);
    }
}