# Architecture

This is the design-and-trade-offs doc for the Payment Gateway Simulator —
what's built, why it's built that way, and what's deliberately not built yet.
Status claims here are checked against the actual code, not aspirational.

## 1. Module layout

```mermaid
graph TD
    api[gateway-api] --> core[gateway-core]
    api --> spi[connector-spi]
    core --> spi
    cardmock[connector-card-mock] --> spi
    iso8583[connector-iso8583] --> spi
    iso8583 -. test scope only .-> switch[mock-switch]
    tok[tokenization]
```

`tokenization` has no edges into anything else yet — it's a complete,
independently-tested module (Luhn check, BIN lookup, AES-256-GCM at rest,
single-use claim) that nothing currently calls. Wiring a connector to call
`detokenize()` before building its wire message is the natural next step,
not yet done (see §8, Known gaps).

`connector-spi` is the one interface both connectors implement:

```java
public interface AcquirerConnector {
    String id();
    AuthorizationResult authorize(AuthorizationRequest request);
}
```

Deliberately minimal — one request/response shape, three outcomes
(`APPROVED`/`DECLINED`/`FAILED`), no `capture()`/`refund()` (see §8, item 5).
`gateway-core` and both connector modules depend on this and only this; the
dependency never points the other way, so swapping or adding a connector
never touches domain logic.

## 2. Domain model

```mermaid
stateDiagram-v2
    [*] --> CREATED
    CREATED --> ATTEMPTED
    CREATED --> PAID
    ATTEMPTED --> PAID
    CREATED --> EXPIRED
    ATTEMPTED --> EXPIRED
    CREATED --> CANCELLED
```
*Order*

```mermaid
stateDiagram-v2
    [*] --> CREATED
    CREATED --> CAPTURED
    CREATED --> DECLINED
    CREATED --> FAILED
```
*Payment — only three terminal states, because the connector SPI only
returns three outcomes. No separate "authorized, awaiting capture" state:
a connector's `APPROVED` already means auto-captured, matching how both
bundled mocks behave today.*

Both `Order` and `Payment` enforce their transitions in the domain object
itself (`requireStatus(...)` throws `IllegalStateException` on an invalid
move) — not in a service layer that could be bypassed by a different caller.

## 3. Payment initiation flow

```mermaid
sequenceDiagram
    actor Caller as Caller (future REST layer)
    participant PS as PaymentService
    participant IG as IdempotencyGuard
    participant OR as OrderRepository
    participant AC as AcquirerConnector
    participant LS as LedgerService

    Caller->>PS: initiate(orderId, cardToken, idempotencyKey, requestHash)
    PS->>IG: claim(key, requestHash, candidatePaymentId)
    alt key already claimed
        IG-->>PS: REPLAY(existingPaymentId)
        PS-->>Caller: the original Payment — connector never called again
    else first use of this key
        IG-->>PS: PROCEED
        PS->>OR: findById(orderId)
        PS->>AC: authorize(paymentId, amount, currency, cardToken)
        alt APPROVED
            AC-->>PS: APPROVED(acquirerReference)
            PS->>LS: postCapture(merchantId, paymentId, amount)
            PS->>OR: order.markPaid()
        else DECLINED or FAILED
            AC-->>PS: DECLINED/FAILED(reason)
            Note over PS,LS: ledger never touched
        end
        PS-->>Caller: the Payment
    end
```

## 4. Double-entry ledger

Every captured payment posts exactly two balanced lines: debit the platform
suspense account, credit the merchant account, same amount, same currency.
`LedgerService.post()` sums debits and credits of the group it's about to
write and rejects anything that doesn't balance — **before** it reaches the
repository, not as a database constraint discovered later.

`LedgerReconciliationService` is a second, independent check: it re-derives
total debits and total credits from every entry ever written and asserts
they're equal. It doesn't trust the fact that each group was balanced on the
way in — if something bypassed `LedgerService` and wrote an unbalanced entry
directly, reconciliation catches it. (`LedgerReconciliationServiceTest`
proves this: a test writes straight to the repository, skipping the service,
and reconciliation correctly fails.)

The flagship test here is `LedgerServiceConcurrencyTest`: 200 concurrent
captures against the same merchant account, run through a 32-thread pool
with no artificial synchronization barrier. After they finish, the merchant's
balance equals exactly `200 × amount`, every one of the 400 entries exists,
and reconciliation still passes. Storage is a `ConcurrentLinkedQueue` — a
deliberate choice over `synchronized`/locks, since ledger entries are
append-only and never mutated, so a lock-free structure is the right tool
rather than the safe-by-default one.

*A real bug caught here during development*: the first version of this test
used a two-latch barrier (`ready` + `start`) meant to force all 200 threads
to begin at the same instant. With a 32-thread pool and 200 tasks, the
queued 168 tasks could never reach the `ready.countDown()` inside the
barrier — the 32 running threads were all blocked *waiting* on the barrier
they were supposed to be helping open. Deadlock, not a slow test: it hung
for 11 minutes before being killed. Fixed by dropping the "everyone starts
together" requirement entirely — real concurrent load doesn't start in
lockstep either, and the test is just as meaningful without it.

## 5. Idempotency

`IdempotencyGuard.claim(key, requestHash, candidatePaymentId)` is one atomic
operation (`ConcurrentHashMap.putIfAbsent` under the hood) — not a
"look up, then insert if missing" pair. The latter has a TOCTOU window: two
concurrent requests with the same key can both see "not found" and both
proceed. `claim()` closes it the same way a database unique constraint would:
whichever caller's insert actually lands first wins, and every other caller
— including ones that "looked first" — gets back the winner's record instead.

`IdempotencyGuardTest.concurrentFirstUseOfTheSameKeyNeverProceedsTwice` fires
100 concurrent claims on the same key and asserts exactly one gets
`PROCEED`. A reused key with a *different* request body throws
`IdempotencyKeyConflictException` rather than silently replaying — a client
error, not a cache hit.

## 6. Tokenization

Two independent concerns kept in one module: validation (Luhn, length, BIN
lookup, per-network CVV length, expiry) happens before anything is
encrypted, and the token itself is single-use — `detokenize()` claims it via
the same atomic-compare-and-flip idea as the idempotency guard
(`ConcurrentHashMap.computeIfPresent`, flips `used` only if it was false and
unexpired). `CardTokenizationServiceConcurrencyTest` fires 100 concurrent
`detokenize()` calls at one token: exactly 1 succeeds, 99 get
`CardTokenInvalidException`.

`PayloadCipher` is AES-256-GCM with a fresh random 12-byte IV per call
(never reused) and a 128-bit auth tag — tested for round-tripping, for
rejecting a tampered ciphertext, and for rejecting decryption with the wrong
key. BIN table is the public, standard test-card prefixes (`411111` → Visa,
`555555` → Mastercard, etc. — the same ones Stripe/Razorpay docs use), not
a real BIN database.

## 7. REST connector + bundled mock bank

`RestCardConnector` talks `java.net.http.HttpClient` directly to
`MockBankServer` (`com.sun.net.httpserver.HttpServer`, part of the JDK) —
no Spring, no third-party JSON library. The wire format is four flat fields
each way, so a hand-rolled `SimpleJson` (regex-based flat-object
encode/decode, explicitly not a general parser) was the right scope — pulling
in Jackson for a four-field protocol both ends of which this repo owns would
be the wrong trade in the other direction.

Decision convention on both mocks: card token prefix `tok_decline*` always
declines, `tok_fail*` always simulates a gateway failure, anything else
approves. Same idea Stripe/Razorpay test modes use; it's just a test
convention, not something that needs defending as "real."

A connector pointed at an unreachable host returns `FAILED` rather than
throwing — verified by a test that points `RestCardConnector` at
`localhost:1` (a privileged port nothing listens on) and asserts a clean
result, not an exception bubbling into the caller.

## 8. ISO 8583/jPOS connector — the flagship module

### 8.1 Field layout

`mock-switch-packager.xml` is this repo's own layout, duplicated identically
into both `mock-switch` (the server) and `connector-iso8583` (the client) —
on purpose, not as a DRY violation. In a real deployment these are two
separately-owned, separately-deployed systems that merely agree on a wire
contract; sharing one file would misrepresent that.

| Field | Meaning | Why |
|---|---|---|
| 0 | MTI | Standard |
| 1 | Bitmap | Standard |
| 3 | Processing code | Standard (`000000` = purchase) |
| 4 | Amount, minor units | Standard |
| 11 | STAN | Standard, but see §8.2 for *this repo's* generation scheme |
| 37 | Retrieval reference number | Standard, fixed 12 chars |
| 39 | Response code | Standard |
| **48** | **Card token** | **Not field 2.** Field 2 is the standard PAN field, but it's numeric (`IFA_LLNUM`) — this repo's tokens are UUID strings, which don't fit there. Field 48 (private-use, alphanumeric) is where it actually belongs given the data shape, not an arbitrary choice for novelty's sake. |
| 49 | Currency code (ISO 4217 numeric) | Standard; only `356` (INR) is wired up today |

### 8.2 STAN generation

`StanGenerator.forPaymentId(paymentId)` is `Math.floorMod(paymentId.hashCode(), 1_000_000)`
— deterministic (same payment always gets the same STAN, so retries are
idempotent at the wire level too), built on the JDK's own `UUID.hashCode()`
bit-mixing rather than hand-rolling one, and `floorMod` specifically because
plain `%` can return a negative result in Java when the hash is negative —
a real, easy-to-miss bug class this avoids by construction.

### 8.3 Pooling

```mermaid
graph LR
    subgraph pool[Iso8583ChannelPool]
        Q["BlockingQueue&lt;Channel&gt;"]
        C1[Channel 1]
        C2[Channel 2]
        CN[Channel N]
        HB[Scheduled heartbeat sweep]
    end
    Connector[Iso8583CardConnector] -- borrow --> Q
    Q --> C1 & C2 & CN
    Connector -- release --> Q
    HB -. 0800 on reserved STAN range .-> C1 & C2 & CN
    C1 & C2 & CN -- 0100 / 0110 --> Switch[(Mock Switch)]
```

A plain borrow/release pool (`BlockingQueue`, JDBC-connection-pool shape) —
**not** routing calls by `stan % poolSize`. The alternative (route by STAN,
same STAN always lands on the same session) needs a correlation map if a
response can arrive on a different session than the one that sent the
request; borrow/release avoids that entirely because a channel is held
exclusively for the full duration of one call. Simpler, and the backpressure
(`borrow()` blocks when every channel is checked out) comes for free from
`BlockingQueue` semantics rather than needing to be built.

`Iso8583ChannelPool.startHeartbeat()` sweeps every channel on a configurable
interval using a reserved STAN sub-range (`900000`–`999999`, so a heartbeat
can never collide with a real payment's STAN). A failed heartbeat or send
just closes that one channel — recovery is lazy, driven by the *next* real
use calling `send()` again, not by a background retry loop. Verified for
real: `Iso8583ReconnectAfterSwitchRestartTest` makes one payment succeed,
kills the switch mid-session (closing every accepted socket, not just the
listener — see below), restarts a fresh switch on the same port, and proves
the *next* payment reconnects and succeeds with no code change in between.

### 8.4 Reversal on timeout

If `send()` throws (switch unreachable or timed out), the connector fires a
best-effort `0400` reversal on the same STAN before returning `FAILED` —
reusing the channel it already holds rather than borrowing a second one.
Borrowing a second channel from inside the failure path of the first would
deadlock a pool of size 1 (nothing releases the first channel until the
method returns, and the second `borrow()` would block forever waiting for
it). Reusing the held channel sidesteps the problem rather than working
around it with a bigger minimum pool size.

### 8.5 Three wrong guesses about the jPOS API, caught before they shipped

Written up because this is the real story of building this module, not a
clean first draft:

1. Assumed `GenericPackager` and `NACChannel` lived in `org.jpos.iso` — they're
   actually in `org.jpos.iso.packager` and `org.jpos.iso.channel`.
2. Assumed `NACChannel` had a `(Socket, ISOPackager)` constructor for wrapping
   an already-accepted server-side socket — it doesn't. The real server-side
   API is `channel.accept(serverSocket)` on a channel built from
   `(ISOPackager, byte[] header)`; client-side it's
   `(host, port, packager, header)` + an explicit `connect()` call.
3. Assumed `GenericPackager(String filename)` would fall back to the
   classpath if the file wasn't found on disk — it doesn't; it's a plain
   `FileInputStream` with no fallback. Fixed by loading the XML via
   `getClass().getClassLoader().getResourceAsStream(...)` and the
   `GenericPackager(InputStream)` constructor instead.

All three were confirmed by running `javap` against the actual `jpos-2.1.10.jar`
pulled from the Gradle cache, rather than guessing a second or third time.

## 9. Testing philosophy

Every connector gets an integration test against its *real* bundled mock —
a real HTTP server, a real TCP socket — never a Mockito stub standing in for
the actual wire protocol. Mockito shows up only where it belongs: isolating
`PaymentService` from a connector's business decision in
`PaymentServiceTest`, where the concern under test is orchestration logic,
not wire correctness.

Every concurrency claim in this doc has a test backing it, not just an
assertion in prose: 200 concurrent ledger postings, 100 concurrent
idempotency claims, 100 concurrent token detokenizations, 50 concurrent
ISO 8583 authorizations through a 4-channel pool, and a real switch
restart-and-reconnect.

## 10. Known gaps — deliberate, and why

| # | Gap | Why it's not built | Revisit when |
|---|---|---|---|
| 1 | `gateway-api` has no REST endpoints | Domain/ledger/idempotency (milestone 2) and both connectors (milestones 4–5) needed to exist and be trustworthy first | Next milestone: wire `PaymentService` behind real controllers |
| 2 | No Postgres/JPA — every repository is in-memory | Correctness (balance invariants, concurrency, idempotency) is the hard part and is proven against in-memory adapters first; a real DB adapter is a mechanical follow-on, not a design risk | Same milestone as #1 |
| 3 | `Iso8583CardConnector`/`RestCardConnector` never call `tokenization`'s `detokenize()` | `cardToken` is passed through opaque; tokenization is complete and tested standalone but not yet wired into the payment flow | When #1/#2 land and there's a real caller to wire end-to-end |
| 4 | No network tokenization (Visa VTS / Mastercard MDES / RuPay NTS) | Separate integration surface, out of scope for a V1 simulator | V2, if saved-card flows are added |
| 5 | `AcquirerConnector` has no `capture()`/`refund()` | Both bundled mocks auto-capture on approval; adding capture/refund means deciding an auth-hold model first | When a connector actually needs two-phase capture |
| 6 | `Iso8583CardConnector` only accepts `"INR"` | Matches `gateway-core`'s `Money` usage today (no multi-currency domain work yet) | When multi-currency orders are built |
