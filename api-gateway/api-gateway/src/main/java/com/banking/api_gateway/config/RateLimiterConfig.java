package com.banking.api_gateway.config;

import java.net.InetSocketAddress;
import java.security.Principal;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Mono;

/**
 * Configures key resolution for Redis-backed gateway rate limiting.
 */
@Configuration
public class RateLimiterConfig {

    /**
     * Resolves the rate-limit key using the authenticated Auth0 user ID,
     * falling back to the remote IP address for unauthenticated requests.
     *
     * @return the {@link KeyResolver} bean used by RequestRateLimiter
     */
    @Bean
    public KeyResolver userKeyResolver() {
        return exchange -> exchange.getPrincipal()
                .map(Principal::getName)
                .switchIfEmpty(Mono.fromSupplier(() -> {
                    InetSocketAddress address =
                            exchange.getRequest().getRemoteAddress();
                    if (address != null && address.getAddress() != null) {
                        return address.getAddress().getHostAddress();
                    }
                    return "anonymous";
                }));
    }
}
