package pl.commercelink.marketplace.empik;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

// The per-product "offers" array (other shops' offers) is deliberately not mapped
@JsonIgnoreProperties(ignoreUnknown = true)
record EmpikProductsResponse(@JsonProperty("products") List<Product> products) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Product(
            @JsonProperty("product_sku") String productSku,
            @JsonProperty("product_title") String productTitle,
            @JsonProperty("product_description") String productDescription,
            @JsonProperty("product_media") Media productMedia,
            @JsonProperty("product_brand") String productBrand,
            @JsonProperty("product_references") List<EmpikOffersResponse.ProductReference> productReferences,
            @JsonProperty("category_code") String categoryCode,
            @JsonProperty("category_label") String categoryLabel) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Media(@JsonProperty("media_url") String mediaUrl) {
    }
}
