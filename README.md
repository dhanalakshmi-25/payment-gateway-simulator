# Payment Gateway Simulator

A from-scratch payment gateway backend: orders, payments, card tokenization, a
double-entry ledger, and two acquirer connectors — one REST, one ISO 8583/jPOS
— behind a single `AcquirerConnector` interface.

**Status:** scaffolding stage. Module skeleton compiles and the API module
boots under Spring Boot; domain logic, connectors, and tests land in
following commits. See `ARCHITECTURE.md` (coming soon) for the design and the
trade-offs behind it.

## Modules

| Module | Purpose |
|---|---|
| `gateway-api` | REST controllers — orders, payments. Boots the app. |
| `gateway-core` | Domain: orders, payments, double-entry ledger, idempotency. |
| `connector-spi` | `AcquirerConnector` interface — transport-agnostic contract. |
| `connector-card-mock` | REST connector + bundled mock bank. |
| `connector-iso8583` | ISO 8583/jPOS connector — channel pooling + heartbeat. |
| `tokenization` | Single-use CDE card token, BIN lookup, AES-256-GCM at rest. |
| `mock-switch` | Standalone TCP mock switch, this repo's own ISO 8583 layout. |

## Running

```bash
./gradlew build
```

Docker Compose quickstart (Postgres + bundled mocks) lands with the first
runnable milestone.
