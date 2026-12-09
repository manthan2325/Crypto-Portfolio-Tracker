# Crypto Portfolio Tracker

A Java 17, Spring Boot, and MongoDB backend for tracking crypto holdings, calculating gains and losses, and checking price alerts. The bundled dataset has 225 synthetic daily USD prices across BTC, ETH, SOL, ADA, and DOT, from 2026-10-17 through 2026-11-30. On startup the app imports them when the price history collection is empty.

## Run with Docker Compose

From this directory, run:

```sh
docker compose up --build -d
curl --retry 20 --retry-connrefused --retry-delay 2 --fail http://localhost:8080/actuator/health
```

The API runs at `http://localhost:8080`. The app and database ports are published on loopback for local development. The named volume keeps data across container stops and rebuilds. To stop the stack, run `docker compose down`. Set `APP_PORT` or `MONGO_PORT` when you need different host ports.

## Run with Java 17

Start a local database and launch the packaged JAR:

```sh
docker compose up -d --wait mongo
java -jar dist/crypto-portfolio-tracker-1.0.0.jar
```

To build and run from source, use `./mvnw spring-boot:run` on Linux and macOS, or `mvnw.cmd spring-boot:run` on Windows. The first wrapper invocation downloads Maven and dependencies. Java 17 and an accessible MongoDB server are sufficient for development with this route. Override `MONGODB_URI` to use a different MongoDB deployment, with the database name included in the URI.

## Try the API

Register, then copy the returned `id` into `USER_ID`. Subsequent requests use HTTP Basic with the registered email and password. Use HTTPS if you deploy the API beyond a local development machine.

```sh
BASE=http://localhost:8080
curl -fsS -X POST "$BASE/users/register" \
  -H 'Content-Type: application/json' \
  -d '{"name":"Ravi","email":"ravi@example.com","password":"local-demo-password"}'

USER_ID='paste-the-returned-id'
AUTH='ravi@example.com:local-demo-password'

curl -fsS -u "$AUTH" -X POST "$BASE/users/login"
curl -fsS -u "$AUTH" -X POST "$BASE/users/$USER_ID/holdings" \
  -H 'Content-Type: application/json' \
  -d '{"coinId":"BTC","quantity":0.5,"buyPrice":45000,"buyDate":"2026-02-01"}'
curl -fsS -u "$AUTH" "$BASE/users/$USER_ID/portfolio/summary"
curl -fsS -u "$AUTH" "$BASE/prices/BTC?from=2026-11-28&to=2026-11-30"

curl -fsS -u "$AUTH" -X POST "$BASE/alerts" \
  -H 'Content-Type: application/json' \
  -d '{"coinId":"BTC","targetPrice":60000,"condition":"ABOVE"}'
curl -fsS -u "$AUTH" -X POST "$BASE/alerts/check"
curl -fsS -u "$AUTH" "$BASE/alerts"
```

With an otherwise empty portfolio, the example shows $22,500 invested, a current dataset value of $31,000, and a gain of $8,500. The example alert moves from `ACTIVE` to `TRIGGERED`.

## Endpoint reference

| Method | Path | Details |
| --- | --- | --- |
| GET | `/actuator/health` | Public health check |
| POST | `/users/register` | Public. Accepts `name`, `email`, `password` |
| POST | `/users/login` | Checks Basic credentials and returns the profile |
| GET, PUT, DELETE | `/users/{id}` | Own account. PUT accepts `name` and/or `email` |
| GET, POST | `/coins` | List or add a coin. POST accepts `symbol`, `name`, `category` |
| GET, PUT, DELETE | `/coins/{id}` | PUT accepts `name` and `category` |
| GET, POST | `/users/{userId}/holdings` | Own holdings. POST accepts `coinId`, `quantity`, `buyPrice`, `buyDate` |
| GET, PUT, DELETE | `/holdings/{id}` | Own holding. PUT accepts `quantity` and/or `buyPrice` |
| GET | `/prices/{coinId}/latest` | Latest dataset price |
| GET | `/prices/{coinId}?from=YYYY-MM-DD&to=YYYY-MM-DD` | Inclusive date range, newest first |
| GET | `/users/{userId}/portfolio/summary` | Own portfolio totals in USD |
| GET, POST | `/alerts` | Own alerts. POST accepts `coinId`, `targetPrice`, `condition` |
| GET, PUT, DELETE | `/alerts/{id}` | Own alert. PUT uses the creation body and reactivates the alert |
| POST | `/alerts/check` | Checks all active alerts against the latest stored prices |

List endpoints accept a zero-based `page` and a `size` from 1 to 100. Holdings also accept `minQuantity`, an exclusive lower bound. Coin symbols are case-insensitive and stored in uppercase. The shared coin catalog and the global alert check are available to authenticated users.

## Calculations and storage

- Holding gain or loss equals current value minus invested cost. Percentage gain or loss equals gain or loss divided by invested cost, multiplied by 100.
- MongoDB aggregates portfolio totals. `totalInvested` covers all holdings. `pricedInvested`, `currentValue`, and `gainLoss` use holdings with a known price. Unpriced holdings report null valuation fields, and the portfolio percentage is null if there is no priced investment.
- Prices and quantities accept up to nine integer and eight fractional digits and use BSON Decimal128 storage. Percentages are rounded to four decimal places.
- Alerts use strict `ABOVE` and `BELOW` comparisons. Once triggered, an alert retains its timestamp until edited. Concurrent checks can only transition a given active alert once.
- Passwords are BCrypt hashes. Accounts own their profiles, holdings, and alerts. Deleting an account deletes its holdings and alerts. A referenced coin cannot be deleted until its holdings and alerts have been removed.
- The Java code is organized into controllers, services, MongoDB repositories, models, DTOs, configuration, and error handling.

## Run the integration tests

With Java 17 and a running MongoDB instance that permits creating and dropping a temporary database:

```sh
docker compose up -d --wait mongo
MONGO_TEST_URI='mongodb://localhost:27017/?serverSelectionTimeoutMS=5000' ./mvnw clean verify
```

On Windows, set `MONGO_TEST_URI` in your terminal and use `mvnw.cmd clean verify`. The tests start the real HTTP server, use an isolated MongoDB database, and drop it at the end. Set `MONGO_TEST_URI` to enable the integration suite. A successful build writes the executable JAR to `target/`.
