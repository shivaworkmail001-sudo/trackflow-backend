# TrackFlow API

Base URL: `http://localhost:8080`. Requests and responses are JSON. Times are UTC (ISO 8601).

Every endpoint except login needs the header `Authorization: Bearer <token>`.

## Errors

All errors have this shape. `fieldErrors` is filled only for `VALIDATION_FAILED`.

```json
{
  "timestamp": "2026-12-17T10:15:30Z",
  "status": 400,
  "code": "VALIDATION_FAILED",
  "message": "Request validation failed",
  "path": "/api/orders",
  "fieldErrors": [{ "field": "customerName", "message": "must not be blank" }]
}
```

| Status | Code | When |
|---|---|---|
| 400 | `VALIDATION_FAILED` | a field in the body is missing or invalid |
| 400 | `BAD_REQUEST` | unreadable JSON, unknown status value, bad query parameter |
| 401 | `UNAUTHORIZED` | token missing, wrong or expired |
| 401 | `INVALID_CREDENTIALS` | wrong username or password |
| 403 | `FORBIDDEN` | your role may not use this endpoint |
| 404 | `NOT_FOUND` | no such order or path, or the order belongs to another driver |
| 405 | `METHOD_NOT_ALLOWED` | wrong HTTP method |
| 409 | `INVALID_STATUS_CHANGE` | the status cannot move that way |
| 409 | `CONCURRENT_UPDATE` | two changes to one order at the same time |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | body is not sent as `application/json` |
| 500 | `INTERNAL_ERROR` | unexpected server error |

## Objects

**Order**

```json
{
  "id": 3,
  "orderNumber": "TF-9F2A61C04B",
  "customerName": "Priya Nair",
  "customerPhone": "+91 90000 00000",
  "pickupAddress": "TrackFlow Warehouse, Hyderabad",
  "deliveryAddress": "12 Lake Road",
  "itemDescription": "Groceries",
  "status": "ASSIGNED",
  "driver": { "id": 2, "username": "driver1", "fullName": "Asha Reddy" },
  "createdAt": "2026-12-17T10:00:00.123456Z",
  "updatedAt": "2026-12-17T10:05:00.654321Z"
}
```

`driver` is `null` until a driver is assigned. `status` is `CREATED`, `ASSIGNED`, `PICKED_UP` or `DELIVERED`.

**Order details**

```json
{
  "order": { "...": "an Order" },
  "history": [
    { "fromStatus": null, "toStatus": "CREATED", "changedBy": "admin", "changedAt": "2026-12-17T10:00:00Z" },
    { "fromStatus": "CREATED", "toStatus": "ASSIGNED", "changedBy": "admin", "changedAt": "2026-12-17T10:05:00Z" }
  ]
}
```

**Page**

```json
{ "content": [ { "...": "Order objects" } ], "page": 0, "size": 20, "totalElements": 6, "totalPages": 1 }
```

---

## Login

### POST /api/auth/login

Public.

```json
{ "username": "admin", "password": "your-password" }
```

`username`: required, up to 50 characters. `password`: required, up to 72 characters.

Response `200`:

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "expiresAt": "2026-12-17T11:00:00Z",
  "username": "admin",
  "fullName": "Demo Admin",
  "role": "ADMIN"
}
```

Errors: 400, 401 `INVALID_CREDENTIALS`.

---

## ADMIN endpoints

All of these also return 401 without a valid token and 403 for a driver.

### POST /api/orders

Create an order. All fields are required.

```json
{
  "customerName": "Priya Nair",
  "customerPhone": "+91 90000 00000",
  "pickupAddress": "TrackFlow Warehouse, Hyderabad",
  "deliveryAddress": "12 Lake Road",
  "itemDescription": "Groceries"
}
```

`customerName` up to 100 characters. `customerPhone` 7 to 20 characters: digits, spaces, `-`, optional
leading `+`. Addresses and description up to 255 characters.

Response `201`: an Order with status `CREATED`. Errors: 400.

### GET /api/orders

Search orders. All parameters are optional and can be combined.

| Parameter | Default | Meaning |
|---|---|---|
| `q` | | part of order number, customer name, phone or delivery address; ignores case |
| `status` | | one status |
| `driverId` | | orders of one driver |
| `createdFrom`, `createdTo` | | date `YYYY-MM-DD` (UTC), both included |
| `page` | `0` | page number, starting at 0 |
| `size` | `20` | 1 to 100 |
| `sort` | `createdAt,desc` | `createdAt`, `updatedAt`, `orderNumber`, `customerName` or `status`, then `,asc` or `,desc` |

Example: `GET /api/orders?q=priya&status=ASSIGNED&page=0&size=10`

Response `200`: a Page of Orders. Errors: 400.

### GET /api/orders/counts

Response `200`:

```json
{ "CREATED": 2, "ASSIGNED": 2, "PICKED_UP": 1, "DELIVERED": 1 }
```

### GET /api/orders/{id}

Response `200`: Order details. Errors: 404.

### PATCH /api/orders/{id}/assignment

Assign a driver. Moves the order from `CREATED` to `ASSIGNED`. The driver cannot be changed afterwards.

```json
{ "driverId": 2 }
```

Response `200`: the Order. Errors: 400 (not a driver), 404, 409.

### GET /api/drivers

Response `200`:

```json
[ { "id": 2, "username": "driver1", "fullName": "Asha Reddy" } ]
```

---

## DRIVER endpoints

All of these also return 401 without a valid token and 403 for an admin.

### GET /api/driver/orders

Your own orders, newest first. Parameters: `page` (default 0), `size` (default 20, 1 to 100).

Response `200`: a Page of Orders.

### GET /api/driver/orders/{id}

Response `200`: Order details. Errors: 404.

### PATCH /api/driver/orders/{id}/status

Move your order to the next status: `ASSIGNED -> PICKED_UP -> DELIVERED`.

```json
{ "status": "PICKED_UP" }
```

Response `200`: the Order. Errors: 400, 404, 409.

---

## Products and rate sheets (ADMIN only)

A product has a SKU (unique, saved in capitals), a name, a unit and an active flag. Its **rate sheets** are price rows with `validFrom` and `validTo` (both days included, expiry is required). The rates of one product never overlap; a rate that starts the day after another ends is fine. "Today" is the day in the `APP_TIMEZONE` zone (default UTC). Drivers get 403 on every `/api/products` call.

Rate status is `ACTIVE` (valid today), `UPCOMING` (starts later) or `EXPIRED`.

| Method and path | What it does |
|---|---|
| `GET /api/products?q=&active=&page=&size=&sort=` | Search by SKU or name. `sort`: `name`, `sku` or `createdAt` plus `,asc` or `,desc`. Each item has `currentRate` and `nextRate` (or null). |
| `POST /api/products` | Create. Body: `sku`, `name`, optional `description`, `unit` (default `unit`), and optionally `rate`, `validFrom`, `validTo` (all three or none) for a first rate. Returns 201 with `{product, rateSheets}`. |
| `GET /api/products/{id}` | `{product, rateSheets}`, newest rate first. |
| `PATCH /api/products/{id}` | Change `name`, `description` (`""` clears it), `unit`, `active`. Missing fields stay as they are. |
| `POST /api/products/{id}/rates` | Add a rate: `rate`, `validFrom`, `validTo`. 201 with the rate sheet. |
| `PATCH /api/products/{id}/rates/{rateId}` | Change a rate that is not expired. The start date of an active rate cannot change. |
| `POST /api/products/import` | Bulk import, see below. |

There is no delete. To stop using a rate, shorten its `validTo`; to stop selling a product, set `active` to false.

Errors: `DUPLICATE_SKU` (409), `RATE_OVERLAP` (409), `RATE_EXPIRED` (409), `RATE_STARTED` (409), `VALIDATION_FAILED` (400, with `fieldErrors`, for example `validTo` in the past).

### Bulk import

```json
POST /api/products/import
{ "dryRun": true,
  "rows": [ { "sku": "RICE-5KG", "name": "Rice 5 kg", "description": "", "unit": "bag",
              "rate": "120.00", "validFrom": "2027-01-01", "validTo": "2027-03-31" } ] }
```

Up to 1000 rows. All values are text. `rate`, `validFrom` and `validTo` may all be empty (a product without a rate), otherwise all three are needed. It is all or nothing: if any row has a problem, nothing is saved. A SKU that already exists is updated (name, unit, and description if given) and the rate is added; its active flag is not changed. Rows with the same SKU must have the same name. Rates are checked against saved rates and against earlier rows.

With `dryRun: true` nothing is saved, so you can show a preview first. The answer:

```json
{ "dryRun": true, "valid": false, "rows": 3, "productsCreated": 0, "productsUpdated": 0, "ratesAdded": 0,
  "errorCount": 1, "errors": [ { "row": 2, "field": "rate", "message": "is not a number" } ] }
```

`row` counts data rows from 1. `errors` holds the first 100; `errorCount` is the full number. The counts are zero when `valid` is false.

### Orders and products

`POST /api/orders` takes two new optional fields, `productId` and `quantity` (1 to 100000). With a product, the order saves the product, the quantity, the rate that applies today (`unitRate`) and `totalAmount`. Later rate changes do not change old orders. `itemDescription` becomes optional notes (default `"{quantity} x {product name}"`). Without a product, `itemDescription` is required and `quantity` must not be sent.

Extra errors: `PRODUCT_INACTIVE` (409), `NO_ACTIVE_RATE` (409: no rate is valid today), and 400 with `fieldErrors` for an unknown product or a missing quantity.

Order responses now also carry `product {id, sku, name, unit}`, `quantity`, `unitRate` and `totalAmount`. These are null for older orders. Driver endpoints return `product` and `quantity` but never the prices.

---

## Payments (ADMIN only)

An admin can collect payment for an order that has a product total of at least 1.00. The amount always comes from the saved order. Paths are under `/api/orders/{id}/payments`, so drivers get 403.

`PAYMENT_MODE` chooses the gateway: `demo` (default, a pretend gateway, no account, no money) or `razorpay` (needs `RAZORPAY_KEY_ID` and `RAZORPAY_KEY_SECRET`; use `rzp_test_` keys while developing).

| Method and path | What it does |
|---|---|
| `POST /api/orders/{id}/payments` | Step 1. Returns 201 with `paymentId`, `provider` (`DEMO` or `RAZORPAY`), `keyId`, `providerOrderId`, `amountMinor` (paise), `currency`, and order details for the checkout. |
| `POST /api/orders/{id}/payments/verify` | Step 2. Body: `providerOrderId`, `providerPaymentId`, `signature` (the three values Razorpay Checkout returns). The server checks the HMAC SHA256 signature and marks the order `paid`. Sending the same proof again is safe. |
| `GET /api/orders/{id}/payments` | The payment tries for the order, newest first. |

Errors: `NO_PAYABLE_AMOUNT` (409), `ALREADY_PAID` (409), `PAYMENT_VERIFICATION_FAILED` (400, the order stays unpaid), `PAYMENT_GATEWAY_ERROR` (502, Razorpay unreachable or refused).

Order responses now carry `paid` and `paidAt`.

Demo mode accepts a payment id starting with `pay_demo_` and signature `demo_signature`. It is for trying the screens only. Razorpay webhooks are not implemented, so a customer who pays but closes the browser before the verify call is not marked paid automatically.
