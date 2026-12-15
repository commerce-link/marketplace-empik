package pl.commercelink.marketplace.empik;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class EmpikMarketplaceProviderDescriptorTest {

    @Test
    void advertisesProductContent() {
        // given / when / then
        assertTrue(new EmpikMarketplaceProviderDescriptor().supportsProductContent());
    }
}
