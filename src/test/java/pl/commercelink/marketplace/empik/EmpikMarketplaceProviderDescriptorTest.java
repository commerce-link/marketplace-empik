package pl.commercelink.marketplace.empik;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmpikMarketplaceProviderDescriptorTest {

    @Test
    void advertisesProductContent() {
        // given / when / then
        assertTrue(new EmpikMarketplaceProviderDescriptor().supportsProductContent());
    }

    @Test
    void providerExposesProductContent() {
        // given
        EmpikMarketplaceProviderDescriptor descriptor = new EmpikMarketplaceProviderDescriptor();

        // when
        var provider = descriptor.create(Map.of("apiKey", "key"), Map.of());

        // then
        assertTrue(provider.productContent().isPresent());
    }

    @Test
    void usesApiUrlFromConfiguration() throws Exception {
        // given
        AtomicReference<String> authorization = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/api/offers", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] body = "{\"offers\":[],\"total_count\":0}".getBytes();
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            var provider = new EmpikMarketplaceProviderDescriptor().create(
                    Map.of("apiKey", "k", "apiUrl", "http://localhost:" + server.getAddress().getPort()), Map.of());

            // when
            provider.offers().get().page(null);

            // then
            assertEquals("k", authorization.get());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void defaultsToEmpikWhenApiUrlMissing() {
        // given
        EmpikMarketplaceProviderDescriptor descriptor = new EmpikMarketplaceProviderDescriptor();

        // when
        var provider = descriptor.create(Map.of("apiKey", "k"), Map.of());

        // then
        assertEquals("https://marketplace.empik.com", EmpikMarketplaceProviderDescriptor.apiUrl(Map.of("apiKey", "k")));
        assertTrue(provider.offers().isPresent());
    }

    @Test
    void defaultsToEmpikWhenApiUrlBlank() {
        // given
        EmpikMarketplaceProviderDescriptor descriptor = new EmpikMarketplaceProviderDescriptor();

        // when
        var provider = descriptor.create(Map.of("apiKey", "k", "apiUrl", " "), Map.of());

        // then
        assertEquals("https://marketplace.empik.com", EmpikMarketplaceProviderDescriptor.apiUrl(Map.of("apiUrl", " ")));
        assertTrue(provider.offers().isPresent());
    }

    @Test
    void configuredApiUrlWinsOverDefault() {
        // given / when / then
        assertEquals("http://localhost:1", EmpikMarketplaceProviderDescriptor.apiUrl(Map.of("apiUrl", "http://localhost:1")));
    }
}
