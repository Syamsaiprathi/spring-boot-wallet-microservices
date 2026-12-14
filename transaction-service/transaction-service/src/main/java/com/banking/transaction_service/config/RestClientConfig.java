package com.banking.transaction_service.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Configures the RestClient used to communicate with wallet-service.
 */
@Configuration
public class RestClientConfig {

    /**
     * Builds a RestClient with strict connect and read timeouts.
     *
     * @param walletServiceUrl base URL for wallet-service
     * @return configured {@link RestClient} instance
     */
    @Bean
    public RestClient walletRestClient(
            @Value("${wallet.service.url:http://localhost:8081}")
            String walletServiceUrl) {
        SimpleClientHttpRequestFactory factory =
                new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(3));

        return RestClient.builder()
                .baseUrl(walletServiceUrl)
                .requestFactory(factory)
                .build();
    }
}
