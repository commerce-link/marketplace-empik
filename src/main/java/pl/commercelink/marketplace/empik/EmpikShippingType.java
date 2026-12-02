package pl.commercelink.marketplace.empik;

import java.util.List;
import java.util.Locale;

/**
 * What the buyer chose, {@code shipping_type_code}. The codes come from Empik's {@code /api/shipping/types};
 * {@code shipping_carrier_code} is not the buyer's choice but the carrier the seller reports when shipping.
 */
final class EmpikShippingType {

    private static final List<String> PICKUP_PREFIXES = List.of(
            "PACKSTATION", "POST_OFFICE", "ZABKA", "ORLEN", "DPD_PICKUP", "GLS_PICKUP", "STORE");

    // COURIER, COURIER_POD, COURIER_HOME_DELIVERY...: a delivery to an address by a carrier the seller picks
    private static final String COURIER_PREFIX = "COURIER";

    private EmpikShippingType() {
    }

    static boolean isPickup(String code) {
        String normalized = normalize(code);
        return normalized != null && PICKUP_PREFIXES.stream().anyMatch(normalized::startsWith);
    }

    static String carrierText(String code) {
        String normalized = normalize(code);
        return normalized == null || normalized.startsWith(COURIER_PREFIX) ? null : normalized;
    }

    private static String normalize(String code) {
        return code == null || code.isBlank() ? null : code.trim().toUpperCase(Locale.ROOT);
    }
}
