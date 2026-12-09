package pl.commercelink.marketplace.empik;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import pl.commercelink.marketplace.api.MarketplaceCustomer;

@JsonIgnoreProperties(ignoreUnknown = true)
class EmpikCustomer {

    @JsonProperty("customer_id")
    private String customerId;

    @JsonProperty("firstname")
    private String firstname;

    @JsonProperty("lastname")
    private String lastname;

    @JsonProperty("billing_address")
    private EmpikAddress billingAddress;

    @JsonProperty("shipping_address")
    private EmpikAddress shippingAddress;

    public EmpikCustomer() {
    }

    public MarketplaceCustomer toMarketplaceCustomer(String email, String taxId, boolean pickupPointDelivery) {
        String fullName = joinName(firstname, lastname);

        String company = billingAddress != null ? billingAddress.getCompany() : null;
        MarketplaceCustomer.CustomerType customerType = (company != null && !company.isBlank())
                ? MarketplaceCustomer.CustomerType.COMPANY
                : MarketplaceCustomer.CustomerType.INDIVIDUAL;

        return new MarketplaceCustomer(
                customerType,
                fullName,
                company,
                email,
                billingAddress != null ? billingAddress.getPhone() : null,
                taxId,
                toBillingAddress(),
                toShippingAddress(pickupPointDelivery)
        );
    }

    private MarketplaceCustomer.Address toBillingAddress() {
        if (billingAddress == null) return null;
        return new MarketplaceCustomer.Address(
                billingAddress.getFullName(),
                companyLine(billingAddress),
                billingAddress.getPhone(),
                billingAddress.getStreet1(),
                billingAddress.getZipCode(),
                billingAddress.getCity(),
                billingAddress.getCountry()
        );
    }

    private MarketplaceCustomer.Address toShippingAddress(boolean pickupPointDelivery) {
        if (shippingAddress == null) return null;
        return new MarketplaceCustomer.Address(
                pickupPointDelivery ? recipientOfPickupPointDelivery() : shippingAddress.getFullName(),
                // a pickup point's address is the point's, so its company line is not the buyer's
                pickupPointDelivery ? null : companyLine(shippingAddress),
                shippingAddress.getPhone(),
                shippingAddress.getStreet1(),
                shippingAddress.getZipCode(),
                shippingAddress.getCity(),
                shippingAddress.getCountry()
        );
    }

    // for a pickup point Empik sends the point's address with the point's code as the lastname, so the
    // recipient has to come from the buyer
    private String recipientOfPickupPointDelivery() {
        String buyerName = joinName(firstname, lastname);
        if (!buyerName.isEmpty()) {
            return buyerName;
        }
        String billingName = billingAddress != null ? billingAddress.getFullName() : null;
        return billingName != null && !billingName.isBlank() ? billingName : shippingAddress.getFullName();
    }

    // the company field as the buyer typed it: a company, or a hint for the courier such as a building's name
    private static String companyLine(EmpikAddress address) {
        String company = address.getCompany();
        return company == null || company.isBlank() ? null : company.trim();
    }

    private static String joinName(String firstname, String lastname) {
        return ((firstname != null ? firstname : "") + " " + (lastname != null ? lastname : "")).trim();
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getFirstname() {
        return firstname;
    }

    public String getLastname() {
        return lastname;
    }

    public EmpikAddress getBillingAddress() {
        return billingAddress;
    }

    public EmpikAddress getShippingAddress() {
        return shippingAddress;
    }
}
