package pl.commercelink.marketplace.empik;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmpikShippingTypeTest {

    @ParameterizedTest
    @ValueSource(strings = {"PACKSTATION", "PACKSTATION_POD", "POST_OFFICE", "POST_OFFICE_POD", "ZABKA", "ORLEN",
            "ORLEN_STATION", "ORLEN_STATION_POD", "DPD_PICKUP", "GLS_PICKUP", "STORE", "packstation"})
    void deliveryToAPointIsAPickup(String code) {
        // when / then
        assertTrue(EmpikShippingType.isPickup(code));
        assertEquals(code.toUpperCase(), EmpikShippingType.carrierText(code));
    }

    @ParameterizedTest
    @ValueSource(strings = {"POST", "POST_POD"})
    void pocztexNamesItsCarrierButIsNoPickup(String code) {
        // when / then
        assertFalse(EmpikShippingType.isPickup(code));
        assertEquals(code, EmpikShippingType.carrierText(code));
    }

    @ParameterizedTest
    @ValueSource(strings = {"COURIER", "COURIER_POD", "COURIER_HOME_DELIVERY", "COURIER_WITH_INSTALLATION_POD",
            "COURIER_PALLET_DELIVERY"})
    void courierNamesNoCarrier(String code) {
        // when / then
        assertFalse(EmpikShippingType.isPickup(code));
        assertNull(EmpikShippingType.carrierText(code));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void missingCodeIsNeitherAPickupNorACarrier(String code) {
        // when / then
        assertFalse(EmpikShippingType.isPickup(code));
        assertNull(EmpikShippingType.carrierText(code));
    }
}
