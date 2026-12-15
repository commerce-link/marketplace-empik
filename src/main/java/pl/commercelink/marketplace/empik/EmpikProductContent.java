package pl.commercelink.marketplace.empik;

import pl.commercelink.marketplace.api.MarketplaceProductContent;
import pl.commercelink.marketplace.api.ProductContent;
import pl.commercelink.rest.client.RestApi;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

class EmpikProductContent implements MarketplaceProductContent {

    private static final int MAX_IDS_PER_CALL = 100;

    private final RestApi restApi;

    EmpikProductContent(RestApi restApi) {
        this.restApi = restApi;
    }

    @Override
    public List<ProductContent> read(List<String> productIds) {
        List<ProductContent> content = new ArrayList<>();
        for (int from = 0; from < productIds.size(); from += MAX_IDS_PER_CALL) {
            List<String> batch = productIds.subList(from, Math.min(from + MAX_IDS_PER_CALL, productIds.size()));
            content.addAll(readBatch(batch));
        }
        return content;
    }

    private List<ProductContent> readBatch(List<String> productIds) {
        Map<String, String> params = Map.of("product_ids", String.join(",", productIds));
        EmpikProductsResponse response = EmpikRateLimit.translating(
                () -> restApi.fetch("/api/products/offers", params, EmpikProductsResponse.class));
        if (response.products() == null) {
            return List.of();
        }
        return response.products().stream().map(this::toContent).toList();
    }

    private ProductContent toContent(EmpikProductsResponse.Product product) {
        List<String> imageUrls = product.productMedia() == null || product.productMedia().mediaUrl() == null
                ? List.of() : List.of(product.productMedia().mediaUrl());
        List<String> eans = product.productReferences() == null ? List.of() :
                product.productReferences().stream()
                        .filter(r -> "EAN".equals(r.getReferenceType()) && r.getReference() != null)
                        .map(EmpikOffersResponse.ProductReference::getReference)
                        .toList();
        return new ProductContent(product.productSku(), product.productTitle(), product.productDescription(),
                imageUrls, product.productBrand(), eans, product.categoryCode(), product.categoryLabel());
    }
}
