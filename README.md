# Payment Gateway Simulator

A from-scratch payment gateway backend: orders, payments, card tokenization, a
double-entry ledger, and two acquirer connectors — one REST, one ISO 8583/jPOS
— behind a single `AcquirerConnector` interface. See [`ARCHITECTURE.md`](ARCHITECTURE.md)
for the design, the trade-offs, and what's deliberately not built yet.

## Status

**Built and tested** (64 tests, 7 modules, all against real in-process or
real-socket integration points — no Mockito stubs for the connectors):

- Domain model + double-entry ledger + claim-based idempotency (`gateway-core`)
- Card tokenization: Luhn check, BIN lookup, AES-256-GCM at rest (`tokenization`)
- REST acquirer connector + its own bundled mock bank (`connector-card-mock`)
- ISO 8583/jPOS acquirer connector: channel pooling, heartbeat, reversal-on-timeout,
  against its own bundled mock switch (`connector-iso8583`, `mock-switch`)

**Not wired yet** — `gateway-api` is still an empty Spring Boot shell (no REST
endpoints), and nothing in the repo talks to a real database (every repository
is in-memory). Connecting `gateway-api` to `gateway-core`'s `PaymentService`,
adding real Postgres-backed repositories, and exposing the Orders/Payments REST
API are the next milestone — see "Known gaps" in `ARCHITECTURE.md`.

## Modules

| Module | Purpose |
|---|---|
| `gateway-api` | REST controllers — orders, payments. Boots the app. Currently an empty shell. |
| `gateway-core` | Domain: orders, payments, double-entry ledger, idempotency. |
| `connector-spi` | `AcquirerConnector` interface — transport-agnostic contract. |
| `connector-card-mock` | REST connector + bundled mock bank. |
| `connector-iso8583` | ISO 8583/jPOS connector — channel pooling + heartbeat. |
| `tokenization` | Single-use CDE card token, BIN lookup, AES-256-GCM at rest. |
| `mock-switch` | Standalone TCP mock switch, this repo's own ISO 8583 layout. |

## Running the build and tests

```bash
./gradlew build
```

## Running the bundled mocks standalone

The REST mock bank and the ISO 8583 mock switch are genuinely runnable on
their own — this is how their own integration tests exercise them, and how
you can poke at them manually.

```bash
docker compose up --build
```

- Mock bank: `POST http://localhost:18081/mock-bank/authorize`
  ```bash
  curl -X POST http://localhost:18081/mock-bank/authorize \
    -H "Content-Type: application/json" \
    -d '{"paymentId":"11111111-1111-1111-1111-111111111111","amount":"500.00","currency":"INR","cardToken":"tok_abc123"}'
  ```
- Mock switch: raw ISO 8583 over TCP on `localhost:18583` (own field layout —
  see `ARCHITECTURE.md`). No REST wrapper; a plain TCP client is enough to
  confirm it's listening (`nc -z localhost 18583`).

Card token prefixes `tok_decline*` and `tok_fail*` force a decline / failure on
both mocks — same convention real test-mode gateways (Stripe, Razorpay) use.
