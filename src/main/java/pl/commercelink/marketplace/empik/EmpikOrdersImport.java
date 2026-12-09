package pl.commercelink.marketplace.empik;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import pl.commercelink.marketplace.api.MarketplaceOrder;
import pl.commercelink.marketplace.api.MarketplaceProduct;
import pl.commercelink.marketplace.api.PickupPoint;
import pl.commercelink.rest.client.RestApi;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

class EmpikOrdersImport {

    private static final Logger log = LoggerFactory.getLogger(EmpikOrdersImport.class);

    // the most OR11 returns in one page
    private static final int PAGE_SIZE = 100;

    private final RestApi restApi;

    EmpikOrdersImport(RestApi restApi) {
        this.restApi = restApi;
    }

    /**
     * Every order waiting for shipment. OR11 pages by {@code max} and {@code offset}: it ignores {@code limit} and
     * answers with the default page of 10 orders and no page token, so the import used to see only the 10 oldest
     * SHIPPING orders and missed any shipped from another system before it moved up. An order that changes state
     * while the pages are read can shift past a page boundary and be read twice (kept once) or skipped (read by the
     * next import).
     */
    List<MarketplaceOrder> fetchOrders() {
        Map<String, MarketplaceOrder> allOrders = new LinkedHashMap<>();
        int offset = 0;

        while (true) {
            Map<String, String> params = new HashMap<>();
            params.put("order_state_codes", "SHIPPING");
            params.put("max", String.valueOf(PAGE_SIZE));
            params.put("offset", String.valueOf(offset));

            EmpikOrdersResponse response = restApi.fetch("/api/orders", params, EmpikOrdersResponse.class);
            List<EmpikOrder> page = response.getOrders() == null ? List.of() : response.getOrders();
            page.forEach(order -> allOrders.putIfAbsent(order.getOrderId(), toMarketplaceOrder(order)));

            offset += page.size();
            // an empty page ends the walk even if total_count promises more, so a shrinking list cannot loop forever
            if (page.isEmpty() || offset >= response.getTotalCount()) {
                return new ArrayList<>(allOrders.values());
            }
        }
    }

    private MarketplaceOrder toMarketplaceOrder(EmpikOrder empikOrder) {
        PickupPoint pickupPoint = empikOrder.toPickupPoint();
        String shippingTypeCode = empikOrder.getShippingTypeCode();
        if (pickupPoint == null && EmpikShippingType.isPickup(shippingTypeCode)) {
            log.error("Empik order {} has pickup shipping type {} but names no pickup point: imported as an"
                    + " address delivery", empikOrder.getOrderId(), shippingTypeCode);
        }

        var marketplaceCustomer = empikOrder.getCustomer().toMarketplaceCustomer(
                empikOrder.resolveCustomerEmail(),
                empikOrder.findAdditionalField("nip"),
                pickupPoint != null
        );

        List<MarketplaceProduct> products = empikOrder.getOrderLines().stream()
                .map(line -> new MarketplaceProduct(
                        line.getProductTitle(),
                        line.getProductSku(),
                        BigDecimal.valueOf(line.getPriceUnit()),
                        line.getQuantity(),
                        BigDecimal.valueOf(line.getTotalCommission()),
                        line.getOfferSku()
                ))
                .collect(Collectors.toList());

        return new MarketplaceOrder(
                empikOrder.getOrderId(),
                marketplaceCustomer,
                products,
                new MarketplaceOrder.Shipping(
                        BigDecimal.valueOf(empikOrder.getShippingPrice()),
                        EmpikShippingType.carrierText(shippingTypeCode),
                        pickupPoint,
                        empikOrder.toEstimatedShippingAt()),
                resolvePaymentType(empikOrder.getPaymentType()),
                empikOrder.getTransactionNumber()
        );
    }

    private String resolvePaymentType(String paymentType) {
        if (paymentType == null) return "DirectDebit";
        if (paymentType.toLowerCase().contains("pobranie")) return "CashOnDelivery";
        return "DirectDebit";
    }
}
