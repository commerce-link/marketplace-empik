package pl.commercelink.marketplace.empik;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.commercelink.marketplace.api.MarketplaceRateLimitedException;
import pl.commercelink.marketplace.api.ProductContent;
import pl.commercelink.rest.client.HttpClientException;
import pl.commercelink.rest.client.RestApi;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmpikProductContentTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    // Shaped like a recorded P11 answer; the "offers" array (other shops) is deliberately absent
    private static final String CPU = """
            {
              "product_sku": "1559558077",
              "product_title": "Processor AMD 100-100001404WOF AM5",
              "product_description": "\\n  A short description  \\n",
              "product_media": {"media_url": "https://media.example/MEDIA/caf0", "type": "LARGE"},
              "product_brand": "AMD",
              "product_references": [
                {"reference": "0730143315593", "reference_type": "EAN"},
                {"reference": "730143315593", "reference_type": "EAN"},
                {"reference": "100-100001404WOF", "reference_type": "MPN"}
              ],
              "category_code": "21-16-9-6",
              "category_label": "Processors",
              "total_count": 32
            }""";

    private static final String BARE = """
            {
              "product_sku": "1000000001",
              "product_title": "Bare product",
              "product_description": null,
              "product_references": [],
              "category_code": "21-16-9-2",
              "category_label": "SSD drives"
            }""";

    @Mock
    private RestApi restApi;

    @Test
    void mapsProductLevelContent() throws Exception {
        // given
        ArgumentCaptor<Map<String, String>> params = ArgumentCaptor.forClass(Map.class);
        when(restApi.fetch(eq("/api/products/offers"), params.capture(), eq(EmpikProductsResponse.class)))
                .thenReturn(products(CPU));

        // when
        List<ProductContent> content = new EmpikProductContent(restApi).read(List.of("1559558077"));

        // then
        assertEquals("1559558077", params.getValue().get("product_ids"));
        ProductContent product = content.get(0);
        assertEquals("1559558077", product.productId());
        assertEquals("Processor AMD 100-100001404WOF AM5", product.title());
        assertEquals("\n  A short description  \n", product.description());
        assertEquals(List.of("https://media.example/MEDIA/caf0"), product.imageUrls());
        assertEquals("AMD", product.brand());
        assertEquals("21-16-9-6", product.categoryId());
        assertEquals("Processors", product.categoryName());
    }

    @Test
    void keepsEveryEanForm() throws Exception {
        // given
        when(restApi.fetch(eq("/api/products/offers"), anyMap(), eq(EmpikProductsResponse.class)))
                .thenReturn(products(CPU));

        // when
        ProductContent product = new EmpikProductContent(restApi).read(List.of("1559558077")).get(0);

        // then
        assertEquals(List.of("0730143315593", "730143315593"), product.eans());
    }

    @Test
    void productWithoutMediaReferencesOrDescriptionParses() throws Exception {
        // given
        when(restApi.fetch(eq("/api/products/offers"), anyMap(), eq(EmpikProductsResponse.class)))
                .thenReturn(products(BARE));

        // when
        ProductContent product = new EmpikProductContent(restApi).read(List.of("1000000001")).get(0);

        // then
        assertTrue(product.imageUrls().isEmpty());
        assertTrue(product.eans().isEmpty());
        assertNull(product.description());
        assertNull(product.brand());
    }

    @Test
    void requestsAtMostHundredIdsPerCall() throws Exception {
        // given
        ArgumentCaptor<Map<String, String>> params = ArgumentCaptor.forClass(Map.class);
        when(restApi.fetch(eq("/api/products/offers"), params.capture(), eq(EmpikProductsResponse.class)))
                .thenReturn(products());
        List<String> ids = IntStream.range(0, 250).mapToObj(i -> "id" + i).toList();

        // when
        new EmpikProductContent(restApi).read(ids);

        // then
        verify(restApi, times(3)).fetch(eq("/api/products/offers"), anyMap(), eq(EmpikProductsResponse.class));
        List<Integer> sizes = new ArrayList<>();
        params.getAllValues().forEach(p -> sizes.add(p.get("product_ids").split(",").length));
        assertEquals(List.of(100, 100, 50), sizes);
    }

    @Test
    void emptyRequestMakesNoCall() {
        // given / when
        List<ProductContent> content = new EmpikProductContent(restApi).read(List.of());

        // then
        assertTrue(content.isEmpty());
        verifyNoInteractions(restApi);
    }

    @Test
    void unknownIdsAreAbsent() throws Exception {
        // given
        when(restApi.fetch(eq("/api/products/offers"), anyMap(), eq(EmpikProductsResponse.class)))
                .thenReturn(products());

        // when
        List<ProductContent> content = new EmpikProductContent(restApi).read(List.of("unknown"));

        // then
        assertTrue(content.isEmpty());
    }

    @Test
    void throttledRequestRaisesRateLimit() {
        // given
        when(restApi.fetch(eq("/api/products/offers"), anyMap(), eq(EmpikProductsResponse.class)))
                .thenThrow(new HttpClientException(429, "Too Many Requests"));

        // when
        MarketplaceRateLimitedException exception = assertThrows(MarketplaceRateLimitedException.class,
                () -> new EmpikProductContent(restApi).read(List.of("1559558077")));

        // then
        assertEquals(Duration.ofSeconds(60), exception.retryAfter());
    }

    private EmpikProductsResponse products(String... products) throws Exception {
        return MAPPER.readValue("{\"products\":[" + String.join(",", products) + "]}", EmpikProductsResponse.class);
    }
}
