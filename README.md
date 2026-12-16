# Marketplace Empik

[EmpikPlace](https://www.empik.com/empikplace) marketplace integration for the CommerceLink platform. This library implements the [marketplace-api](https://github.com/commerce-link/marketplace-api) provider interface, enabling order import, offer export, and order lifecycle updates through the EmpikPlace marketplace API.

## Mirakl Platform

EmpikPlace is built on the [Mirakl](https://www.mirakl.com/) marketplace platform. This integration uses Mirakl's standard Seller API conventions (workflow codes like `OR11`, `OR21`, `OF01`, endpoints like `/api/orders`, `/api/offers`, `/api/orders/ship`, `/api/orders/tracking`). Authentication uses a simple API key passed in the `Authorization` header.

Because the API surface is Mirakl-standard, this module can serve as a baseline for integrating other Mirakl-powered marketplaces — for example Carrefour, Decathlon, FNAC, Leroy Merlin, and similar partners. A new integration typically only needs to change:

- Provider name, display name and `ServiceLoader` registration
- The base API URL in descriptor metadata
- Any marketplace-specific carrier codes, category mappings, or payment type names
- Optional fields/attributes the specific marketplace requires or exposes

If multiple Mirakl-based integrations are introduced, consider extracting a shared `marketplace-mirakl` module with the common request/response DTOs and API client logic, keeping partner-specific modules as thin configuration layers.

## Provider Discovery

This library registers `EmpikMarketplaceProviderDescriptor` via `ServiceLoader` for automatic discovery by the main application. See the [provider-api README](https://github.com/commerce-link/provider-api) for registration details.

## Delivery Data of an Imported Order

Where the delivery of an imported order comes from in Empik's `GET /api/orders` response:

| Order data | Empik field |
|------------|-------------|
| Pickup point code | `shipping_pudo_id`, else the additional field `delivery-point-name`, else the additional field `pni` |
| Carrier text | `shipping_type_code` (what the buyer chose); none for `COURIER*`, which names no carrier |
| Recipient of a pickup point delivery | `customer.firstname` + `customer.lastname`, else the billing address name |
| Delivery address | `customer.shipping_address` (for a pickup point: the point's own address) |

Empik leaves `shipping_pudo_id` empty. For an InPost locker (`PACKSTATION`) the point's code is in `delivery-point-name` and is repeated as `shipping_address.lastname`, which is why the recipient is taken from the buyer. `pni` for Poczta Polska (`POST_OFFICE`) is assumed from the field's description: no such order has been seen yet. An order whose shipping type is a pickup (`EmpikShippingType.isPickup`) but which names no point is imported as an address delivery and logged at ERROR.

`shipping_carrier_code` is not read on import: it is the carrier the seller reports when shipping, empty until then.

The app translates the carrier text through its Empik import dictionary, which therefore has to hold the shipping type codes (`PACKSTATION`, `POST_OFFICE`, `POST`, `ZABKA`, `ORLEN`...).

## Product Content

`productContent()` reads the catalogue's own product data through P11 (`GET /api/products/offers?product_ids=`), at most 100 ids per call. Products are keyed by Empik's `product_sku`, which the offer listing (OF21) carries as `productId`.

| Content | Empik field |
|---------|-------------|
| Title, description, brand | `product_title`, `product_description` (as delivered, may hold whitespace and HTML), `product_brand` |
| Images | `product_media.media_url`: a single image, when present |
| EANs | `product_references` of type `EAN`, every form unchanged (`0730143315593` and `730143315593` both appear) |
| Category | `category_code`, `category_label` |

Not available from P11: a manufacturer code and product features. The `offers` array in the answer belongs to other shops and is never read. HTTP 429 becomes `MarketplaceRateLimitedException` with a 60 s delay, as in the offer listing.
