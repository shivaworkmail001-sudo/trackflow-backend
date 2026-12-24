# TrackFlow backend

Order tracking API with two roles, ADMIN and DRIVER. An order moves through
`CREATED -> ASSIGNED -> PICKED_UP -> DELIVERED`, and every change is recorded.

Java 21, Spring Boot 4.2.1, Spring Security (JWT), Spring Data JPA, MySQL, Flyway, Maven, JUnit 5.

The endpoints are described in [API.md](API.md).

## Configuration

Copy `.env.example` to `.env` and fill it in. The app reads `.env` from the folder you start it in;
real environment variables take priority. In `.env`, write a backslash as `\\`.

| Variable | Needed for | Meaning |
|---|---|---|
| `DB_URL` | optional | defaults to `jdbc:mysql://localhost:3306/trackflow` |
| `TEST_DB_URL` | optional | defaults to `jdbc:mysql://localhost:3306/trackflow_test` |
| `DB_USERNAME`, `DB_PASSWORD` | always | database login |
| `JWT_SECRET` | running the app | at least 32 characters |
| `DEMO_PASSWORD` | `local` profile | password of the demo users, 8 to 72 characters |
| `MYSQL_ROOT_PASSWORD` | Docker Compose | root password of the MySQL container |

## Run locally

Needs Java 21, Maven and MySQL 8.

```sql
CREATE DATABASE trackflow;
CREATE DATABASE trackflow_test;
```

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

In PowerShell, put the `-D` argument in quotes: `mvn spring-boot:run "-Dspring-boot.run.profiles=local"`.

The API is at `http://localhost:8080`. Flyway creates the tables on start.

## Run with Docker

```bash
docker compose up --build
```

This starts MySQL 8.4 and the backend with the `local` profile. In this setup the backend connects
as the database user `trackflow` with `DB_PASSWORD`; `DB_URL` and `DB_USERNAME` from `.env` are not used.
MySQL stores the passwords on first start. To change them later, run `docker compose down -v`
(this deletes the container's data).

## Demo users (`local` profile only)

| Username | Role |
|---|---|
| `admin` | ADMIN |
| `driver1` | DRIVER |
| `driver2` | DRIVER |

All use the password in `DEMO_PASSWORD`. Six sample orders are added. This happens only when the
users table is empty.

There is no registration or user management API, so without the `local` profile an empty database
has no users. Add them directly in the database with a BCrypt password hash.

## Tests

```bash
mvn test
```

The tests need a running MySQL and use `TEST_DB_URL`. **They delete all rows in that database**,
and refuse to run unless its name ends with `_test`.

## Structure

```
controller/  HTTP only
service/     business rules
repository/  database access
entity/      database tables (never returned by the API)
dto/         request and response objects
config/      security, CORS, demo data
exception/   error handling
```

## CORS and security notes

- Only `http://localhost:5173` may call the API from a browser.
- Tokens last 1 hour. There is no refresh token and no logout; a token stays valid until it expires.
- There is no limit on login attempts. Add one before exposing the API to the internet.

## Products and rate sheets

Admins can keep a product catalogue with a price list per product. Each rate row has a start date and a required expiry date (both days included), and the rates of one product never overlap. Orders can pick a product and a quantity: the price is taken from the rate valid today and saved on the order, so later rate changes never touch old orders. Products can be imported in bulk from CSV (the frontend parses the file; `POST /api/products/import` checks and saves it, all or nothing).

- "Today" follows `APP_TIMEZONE` (for example `Asia/Kolkata`; default `UTC`). Set it in `.env`.
- Database change: Flyway migration `V2__products_and_rate_sheets.sql`. Existing orders keep working and simply have no product.
- Drivers never see prices.
- Endpoints and examples are in [API.md](API.md).

## Payments

Admins can take payment for an order that has a product total. Set `PAYMENT_MODE` in `.env`:

- `demo` (default): a pretend checkout, no account and no money. Good for showing the screens.
- `razorpay`: the real Razorpay checkout. Create a free Razorpay account, switch the dashboard to **Test mode**, create API keys, and put `RAZORPAY_KEY_ID` (`rzp_test_...`) and `RAZORPAY_KEY_SECRET` in `.env`. No real money moves with test keys. Test card: `4111 1111 1111 1111`, any future expiry, any CVV; test UPI: `success@razorpay`.

The server creates the Razorpay order, and marks the order paid only after it checks Razorpay's signature. The secret key stays on the server. Migration `V3__payments.sql` adds the `payments` table. Not built: webhooks and refunds.
