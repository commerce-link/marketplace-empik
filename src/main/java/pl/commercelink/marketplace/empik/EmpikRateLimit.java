package pl.commercelink.marketplace.empik;

import pl.commercelink.marketplace.api.MarketplaceRateLimitedException;
import pl.commercelink.rest.client.HttpClientException;

import java.time.Duration;
import java.util.function.Supplier;

final class EmpikRateLimit {

    // Why a constant: rest-client 0.1.0 does not expose response headers, so Retry-After cannot be read;
    // Empik was measured answering 55-60 s
    private static final Duration RETRY_AFTER = Duration.ofSeconds(60);

    private EmpikRateLimit() {
    }

    static <T> T translating(Supplier<T> call) {
        try {
            return call.get();
        } catch (HttpClientException e) {
            if (e.getStatusCode() == 429) {
                throw new MarketplaceRateLimitedException(RETRY_AFTER);
            }
            throw e;
        }
    }
}
