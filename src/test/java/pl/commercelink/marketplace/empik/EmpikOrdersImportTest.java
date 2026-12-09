package pl.commercelink.marketplace.empik;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import pl.commercelink.marketplace.api.MarketplaceCustomer;
import pl.commercelink.marketplace.api.MarketplaceOrder;
import pl.commercelink.marketplace.api.MarketplaceProduct;
import pl.commercelink.marketplace.api.PickupPoint;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.commercelink.rest.client.RestApi;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmpikOrdersImportTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    // the shape of a real Empik response for an InPost locker order, with made-up personal data
    private static final String LOCKER_ORDER = """
            {
              "order_id": "40100000000001-A",
              "order_state": "SHIPPING",
              "customer": {
                "billing_address": {
                  "city": "Warszawa", "company": null, "country": "Polska", "firstname": "Anna",
                  "lastname": "Nowak", "phone": "500600700", "street_1": "Domowa 5 / 8", "zip_code": "00-002"
                },
                "customer_id": "e100000001",
                "firstname": "Anna",
                "lastname": "Nowak",
                "shipping_address": {
                  "additional_info": "Obok kawiarni", "city": "Warszawa", "company": null, "country": "Poland",
                  "lastname": "WAW01APP", "phone": "500600700", "street_1": "Testowa 97", "zip_code": "00-001"
                }
              },
              "order_additional_fields": [
                {"code": "customer-email", "type": "STRING", "value": "anna.nowak@example.com"},
                {"code": "delivery-point-name", "type": "STRING", "value": "WAW01APP"},
                {"code": "order-type", "type": "LIST", "value": "Standard"}
              ],
              "order_lines": [],
              "shipping_carrier_code": null,
              "shipping_price": 16.50,
              "shipping_pudo_id": null,
              "shipping_type_code": "PACKSTATION",
              "shipping_type_label": "Paczkomaty InPost"
            }
            """;

    @Mock
    private RestApi restApi;

    @InjectMocks
    private EmpikOrdersImport ordersImport;

    @Test
    void fetchOrdersRequestsOnlyShippingOrders() throws Exception {
        // given
        EmpikOrdersResponse empty = MAPPER.readValue("{\"orders\":[]}", EmpikOrdersResponse.class);
        ArgumentCaptor<Map<String, String>> params = ArgumentCaptor.forClass(Map.class);
        when(restApi.fetch(eq("/api/orders"), params.capture(), eq(EmpikOrdersResponse.class))).thenReturn(empty);

        // when
        ordersImport.fetchOrders();

        // then
        assertEquals("SHIPPING", params.getValue().get("order_state_codes"));
    }

    @Test
    void lockerOrderTakesThePointFromTheAdditionalFieldAndTheRecipientFromTheBuyer() throws Exception {
        // given
        orders(LOCKER_ORDER);

        // when
        MarketplaceOrder order = ordersImport.fetchOrders().get(0);

        // then
        assertEquals("WAW01APP", order.shipping().pickupPoint().code());
        assertEquals("PACKSTATION", order.shipping().carrier());
        MarketplaceCustomer.Address shippingAddress = order.customer().shippingAddress();
        assertEquals("Anna Nowak", shippingAddress.name());
        assertEquals("Testowa 97", shippingAddress.street());
        assertEquals("00-001", shippingAddress.postalCode());
        assertEquals("Warszawa", shippingAddress.city());
        assertEquals("500600700", shippingAddress.phone());
    }

    @Test
    void lockerOrderWithoutBuyerNameTakesTheRecipientFromTheBillingAddress() throws Exception {
        // given
        orders("""
                {
                  "order_id": "ORD-1",
                  "shipping_type_code": "PACKSTATION",
                  "customer": {
                    "billing_address": {"firstname": "Anna", "lastname": "Nowak"},
                    "shipping_address": {"lastname": "WAW01APP", "street_1": "Testowa 97"}
                  },
                  "order_additional_fields": [{"code": "delivery-point-name", "type": "STRING", "value": "WAW01APP"}],
                  "order_lines": []
                }
                """);

        // when
        MarketplaceOrder order = ordersImport.fetchOrders().get(0);

        // then
        assertEquals("Anna Nowak", order.customer().shippingAddress().name());
    }

    @Test
    void pudoIdWinsOverTheAdditionalFields() throws Exception {
        // given
        EmpikOrder order = MAPPER.readValue("""
                {
                  "shipping_pudo_id": "KRA01M",
                  "order_additional_fields": [
                    {"code": "delivery-point-name", "type": "STRING", "value": "WAW01APP"},
                    {"code": "pni", "type": "STRING", "value": "260123"}
                  ]
                }
                """, EmpikOrder.class);

        // when
        PickupPoint point = order.toPickupPoint();

        // then
        assertEquals("KRA01M", point.code());
    }

    @Test
    void postOfficeOrderTakesThePointFromThePniField() throws Exception {
        // given
        orders("""
                {
                  "order_id": "ORD-1",
                  "shipping_type_code": "POST_OFFICE",
                  "customer": {"firstname": "Anna", "lastname": "Nowak"},
                  "order_additional_fields": [
                    {"code": "delivery-point-name", "type": "STRING", "value": " "},
                    {"code": "pni", "type": "STRING", "value": "260123"}
                  ],
                  "order_lines": []
                }
                """);

        // when
        MarketplaceOrder order = ordersImport.fetchOrders().get(0);

        // then
        assertEquals("260123", order.shipping().pickupPoint().code());
        assertEquals("POST_OFFICE", order.shipping().carrier());
    }

    @Test
    void courierOrderHasNoPickupPointNoCarrierAndKeepsTheRecipientOfTheShippingAddress() throws Exception {
        // given
        orders("""
                {
                  "order_id": "ORD-1",
                  "shipping_type_code": "COURIER_POD",
                  "shipping_carrier_code": "inpostpaczkakurierska",
                  "customer": {
                    "firstname": "Anna",
                    "lastname": "Nowak",
                    "shipping_address": {"firstname": "Jan", "lastname": "Kowalski", "street_1": "Domowa 1"}
                  },
                  "order_lines": []
                }
                """);

        // when
        MarketplaceOrder order = ordersImport.fetchOrders().get(0);

        // then
        assertNull(order.shipping().pickupPoint());
        assertNull(order.shipping().carrier());
        assertEquals("Jan Kowalski", order.customer().shippingAddress().name());
    }

    @Test
    void pickupShippingTypeWithoutAPointIsImportedAsAnAddressDelivery() throws Exception {
        // given
        orders("""
                {
                  "order_id": "ORD-1",
                  "shipping_type_code": "POST_OFFICE",
                  "customer": {
                    "firstname": "Anna",
                    "lastname": "Nowak",
                    "shipping_address": {"firstname": "Jan", "lastname": "Kowalski"}
                  },
                  "order_lines": []
                }
                """);

        // when
        MarketplaceOrder order = ordersImport.fetchOrders().get(0);

        // then
        assertNull(order.shipping().pickupPoint());
        assertEquals("POST_OFFICE", order.shipping().carrier());
        assertEquals("Jan Kowalski", order.customer().shippingAddress().name());
    }

    @Test
    void mapsOfferSkuToSellerOfferKeyAndKeepsProductSkuAsManufacturerCode() throws Exception {
        // given
        EmpikOrdersResponse response = MAPPER.readValue("""
                {"orders":[{
                  "order_id": "ORD-1",
                  "customer": {"firstname": "Jan", "lastname": "Kowalski"},
                  "order_lines": [{
                    "offer_sku": "PS-1001",
                    "product_sku": "1000000017",
                    "product_title": "Mouse",
                    "price_unit": 10.0,
                    "quantity": 2,
                    "total_commission": 1.0
                  }]
                }]}
                """, EmpikOrdersResponse.class);
        when(restApi.fetch(eq("/api/orders"), any(), eq(EmpikOrdersResponse.class))).thenReturn(response);

        // when
        List<MarketplaceOrder> orders = ordersImport.fetchOrders();

        // then
        MarketplaceProduct product = orders.get(0).products().get(0);
        assertEquals("PS-1001", product.sellerOfferKey());
        assertEquals("1000000017", product.manufacturerCode());
    }

    @Test
    void usesTheCustomerEmailAdditionalFieldInsteadOfTheRelayAddress() throws Exception {
        // given
        EmpikOrdersResponse response = MAPPER.readValue("""
                {"orders":[{
                  "order_id": "ORD-1",
                  "customer_notification_email": "r7pfghaa671f.dlec3nkc3@notification.mirakl.net",
                  "customer": {"firstname": "Jan", "lastname": "Kowalski"},
                  "order_additional_fields": [
                    {"code": "customer-email", "type": "STRING", "value": "jan.kowalski@example.com"},
                    {"code": "nip", "type": "STRING", "value": "8981401291"}
                  ],
                  "order_lines": []
                }]}
                """, EmpikOrdersResponse.class);
        when(restApi.fetch(eq("/api/orders"), any(), eq(EmpikOrdersResponse.class))).thenReturn(response);

        // when
        List<MarketplaceOrder> orders = ordersImport.fetchOrders();

        // then
        assertEquals("jan.kowalski@example.com", orders.get(0).customer().email());
    }

    @Test
    void fallsBackToTheRelayAddressWhenTheCustomerEmailFieldIsMissingOrBlank() throws Exception {
        // given
        EmpikOrdersResponse response = MAPPER.readValue("""
                {"orders":[{
                  "order_id": "ORD-1",
                  "customer_notification_email": "relay-1@notification.mirakl.net",
                  "customer": {"firstname": "Jan", "lastname": "Kowalski"},
                  "order_lines": []
                },{
                  "order_id": "ORD-2",
                  "customer_notification_email": "relay-2@notification.mirakl.net",
                  "customer": {"firstname": "Anna", "lastname": "Nowak"},
                  "order_additional_fields": [{"code": "customer-email", "type": "STRING", "value": "  "}],
                  "order_lines": []
                }]}
                """, EmpikOrdersResponse.class);
        when(restApi.fetch(eq("/api/orders"), any(), eq(EmpikOrdersResponse.class))).thenReturn(response);

        // when
        List<MarketplaceOrder> orders = ordersImport.fetchOrders();

        // then
        assertEquals("relay-1@notification.mirakl.net", orders.get(0).customer().email());
        assertEquals("relay-2@notification.mirakl.net", orders.get(1).customer().email());
    }

    @Test
    void firstPageAsksForAHundredOrdersFromTheStart() throws Exception {
        // given
        ArgumentCaptor<Map<String, String>> params = ArgumentCaptor.forClass(Map.class);
        when(restApi.fetch(eq("/api/orders"), params.capture(), eq(EmpikOrdersResponse.class)))
                .thenReturn(page(1, "ORD-1"));

        // when
        ordersImport.fetchOrders();

        // then
        assertEquals("100", params.getValue().get("max"));
        assertEquals("0", params.getValue().get("offset"));
        assertFalse(params.getValue().containsKey("limit"));
    }

    @Test
    void fetchOrdersReadsEveryPageUntilTheTotalCount() throws Exception {
        // given
        ArgumentCaptor<Map<String, String>> params = ArgumentCaptor.forClass(Map.class);
        when(restApi.fetch(eq("/api/orders"), params.capture(), eq(EmpikOrdersResponse.class)))
                .thenReturn(page(230, ids("A", 100)), page(230, ids("B", 100)), page(230, ids("C", 30)));

        // when
        List<MarketplaceOrder> orders = ordersImport.fetchOrders();

        // then
        assertEquals(230, orders.size());
        assertEquals(List.of("0", "100", "200"), params.getAllValues().stream().map(p -> p.get("offset")).toList());
    }

    @Test
    void anEmptyPageEndsTheWalkEvenIfTheTotalCountPromisesMore() throws Exception {
        // given
        when(restApi.fetch(eq("/api/orders"), any(), eq(EmpikOrdersResponse.class)))
                .thenReturn(page(150, ids("A", 100)), page(150));

        // when
        List<MarketplaceOrder> orders = ordersImport.fetchOrders();

        // then
        assertEquals(100, orders.size());
        verify(restApi, times(2)).fetch(eq("/api/orders"), any(), eq(EmpikOrdersResponse.class));
    }

    @Test
    void anOrderThatShiftedOntoTheNextPageIsImportedOnce() throws Exception {
        // given
        String[] first = ids("A", 100);
        String[] second = ids("B", 5);
        second[0] = first[99];
        when(restApi.fetch(eq("/api/orders"), any(), eq(EmpikOrdersResponse.class)))
                .thenReturn(page(105, first), page(105, second));

        // when
        List<MarketplaceOrder> orders = ordersImport.fetchOrders();

        // then
        assertEquals(104, orders.size());
    }

    @Test
    void courierOrderKeepsTheCompanyLineTypedForTheDeliveryAddress() throws Exception {
        // given
        orders("""
                {
                  "order_id": "ORD-1",
                  "shipping_type_code": "COURIER",
                  "customer": {
                    "firstname": "Anna",
                    "lastname": "Nowak",
                    "billing_address": {"firstname": "Anna", "lastname": "Nowak", "company": null},
                    "shipping_address": {"firstname": "Anna", "lastname": "Nowak", "company": " Hala sportowa ",
                                         "street_1": "Domowa 1"}
                  },
                  "order_lines": []
                }
                """);

        // when
        MarketplaceOrder order = ordersImport.fetchOrders().get(0);

        // then
        assertEquals("Hala sportowa", order.customer().shippingAddress().company());
        assertNull(order.customer().billingAddress().company());
        assertNull(order.customer().company());
    }

    @Test
    void invoiceCompanyStaysOnTheBillingAddressAndTheCustomer() throws Exception {
        // given
        orders("""
                {
                  "order_id": "ORD-1",
                  "shipping_type_code": "COURIER",
                  "customer": {
                    "firstname": "Anna",
                    "lastname": "Nowak",
                    "billing_address": {"firstname": "Anna", "lastname": "Nowak", "company": "Nowak Studio"},
                    "shipping_address": {"firstname": "Anna", "lastname": "Nowak", "company": "  "}
                  },
                  "order_lines": []
                }
                """);

        // when
        MarketplaceOrder order = ordersImport.fetchOrders().get(0);

        // then
        assertEquals("Nowak Studio", order.customer().billingAddress().company());
        assertEquals("Nowak Studio", order.customer().company());
        assertNull(order.customer().shippingAddress().company());
    }

    @Test
    void pickupPointOrderDropsTheCompanyLineOfThePointAddress() throws Exception {
        // given
        orders("""
                {
                  "order_id": "ORD-1",
                  "shipping_type_code": "PACKSTATION",
                  "customer": {
                    "firstname": "Anna",
                    "lastname": "Nowak",
                    "shipping_address": {"lastname": "WAW01APP", "company": "Paczkomat przy sklepie", "street_1": "Testowa 97"}
                  },
                  "order_additional_fields": [{"code": "delivery-point-name", "type": "STRING", "value": "WAW01APP"}],
                  "order_lines": []
                }
                """);

        // when
        MarketplaceOrder order = ordersImport.fetchOrders().get(0);

        // then
        assertEquals("WAW01APP", order.shipping().pickupPoint().code());
        assertNull(order.customer().shippingAddress().company());
    }

    private static String[] ids(String prefix, int count) {
        return java.util.stream.IntStream.range(0, count).mapToObj(i -> prefix + "-" + i).toArray(String[]::new);
    }

    private static EmpikOrdersResponse page(int totalCount, String... orderIds) throws Exception {
        String orders = java.util.Arrays.stream(orderIds)
                .map(id -> "{\"order_id\": \"" + id + "\", \"customer\": {}, \"order_lines\": []}")
                .collect(java.util.stream.Collectors.joining(","));
        return MAPPER.readValue("{\"total_count\": " + totalCount + ", \"orders\": [" + orders + "]}",
                EmpikOrdersResponse.class);
    }

    private void orders(String... orders) throws Exception {
        EmpikOrdersResponse response = MAPPER.readValue(
                "{\"orders\":[" + String.join(",", orders) + "]}", EmpikOrdersResponse.class);
        when(restApi.fetch(eq("/api/orders"), any(), eq(EmpikOrdersResponse.class))).thenReturn(response);
    }
}
