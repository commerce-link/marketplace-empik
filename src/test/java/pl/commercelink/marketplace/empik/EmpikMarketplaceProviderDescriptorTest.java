package pl.commercelink.marketplace.empik;

import org.junit.jupiter.api.Test;

import java.util.Map;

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
}
