package pl.commercelink.marketplace.empik;

import pl.commercelink.marketplace.api.MarketplaceProvider;
import pl.commercelink.marketplace.api.MarketplaceProviderDescriptor;
import pl.commercelink.provider.api.ProviderField;
import pl.commercelink.rest.client.RestApi;

import java.util.List;
import java.util.Map;

public class EmpikMarketplaceProviderDescriptor implements MarketplaceProviderDescriptor {

    private static final String DEFAULT_API_URL = "https://marketplace.empik.com";

    @Override
    public String name() {
        return "Empik";
    }

    @Override
    public String displayName() {
        return "Empik";
    }

    @Override
    public List<ProviderField> configurationFields() {
        return List.of(
                new ProviderField("apiKey", "API Key", ProviderField.FieldType.PASSWORD, true, "******")
        );
    }

    @Override
    public MarketplaceProvider create(Map<String, String> configuration) {
        throw new UnsupportedOperationException("Use create(configuration, context) instead");
    }

    @Override
    public MarketplaceProvider create(Map<String, String> configuration, Map<String, Object> context) {
        String apiKey = configuration.get("apiKey");
        RestApi restApi = RestApi.builder(apiUrl(configuration))
                .defaultHeader("Authorization", apiKey)
                .build();
        return new EmpikMarketplaceProvider(restApi);
    }

    // Overridable so transfer's E2E tests can point at a local mock; Empik offers no sandbox
    static String apiUrl(Map<String, String> configuration) {
        String configuredUrl = configuration.get("apiUrl");
        return configuredUrl == null || configuredUrl.isBlank() ? DEFAULT_API_URL : configuredUrl;
    }

    @Override
    public boolean supportsOfferListing() {
        return true;
    }

    @Override
    public boolean supportsProductContent() {
        return true;
    }

    @Override
    public Map<String, String> metadata() {
        return Map.of(
                "apiUrl", DEFAULT_API_URL
        );
    }
}
