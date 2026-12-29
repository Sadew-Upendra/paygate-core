# Architecture

## Services

| Service | Port | Responsibility |
|---|---|---|
| api-gateway | 8080 | Single public entry point, API key authentication, request ID, routing |
| merchant-service | 8081 (internal) | Merchants, API keys, key verification |
| PostgreSQL | 5432 / 5433 | One database per service (`paygate_merchant`) |
| token-vault | 8083 (internal) | Tokenization, AES-256-GCM envelope encryption |
| acquirer-simulator | 8084 (internal) | Fake bank: authorize/capture/void by test card |

## Request flow

```mermaid
sequenceDiagram
    participant C as Client
    participant G as api-gateway
    participant M as merchant-service
    C->>G: GET /v1/merchants/me (Bearer sk_test_...)
    G->>M: POST /internal/api-keys/verify
    M-->>G: valid, merchantId, keyId, mode
    G->>M: GET /v1/merchants/me + X-Merchant-Id, X-Internal-Token
    M-->>G: 200 merchant
    G-->>C: 200 merchant + X-Request-Id
```

## Trust model
- Clients only reach the gateway. `/internal/**` has no gateway route.
- The gateway strips client-supplied `X-Merchant-Id`, `X-Api-Key-Id`, `X-Api-Mode`.
- Services reject `/v1/**` and `/internal/**` calls without the shared `X-Internal-Token`.
- Phase 2+ upgrade path: mTLS or signed service tokens between services.

## Data ownership
Each service owns its schema and migrations. No service reads another service's tables.

## Planned services
payment-service, token-vault, ledger-service, webhook-service, fraud-service, acquirer-simulator, with Kafka for events and Redis for caching and idempotency.

## Payment state machine

```mermaid
stateDiagram-v2
    [*] --> CREATED
    CREATED --> AUTHORIZED: acquirer approves
    CREATED --> DECLINED: acquirer declines
    CREATED --> FAILED: acquirer unreachable
    AUTHORIZED --> CAPTURED: capture (or automatic)
    AUTHORIZED --> VOIDED: void
    CAPTURED --> [*]
    VOIDED --> [*]
    DECLINED --> [*]
    FAILED --> [*]
```

Every transition writes a `payment_events` row. Phase 5 turns these into webhook deliveries via the outbox pattern.

## payment-service (port 8082, internal)
PostgreSQL `paygate_payment` for payments and events, Redis for idempotency keys. Calls an `AcquirerClient` (stub now, acquirer-simulator service in Phase 3).

## Payment flow 

```mermaid
sequenceDiagram
    participant C as Client
    participant G as api-gateway
    participant P as payment-service
    participant A as acquirer-simulator
    participant V as token-vault
    C->>G: POST /v1/tokens (card)
    G->>V: tokenize (PAN encrypted at rest)
    V-->>C: tok_...
    C->>G: POST /v1/payments (token)
    G->>P: create (X-Merchant-Id)
    P->>A: authorize(token, merchantId)
    A->>V: detokenize (internal)
    V-->>A: card
    A-->>P: approved / declined
    P-->>C: payment (AUTHORIZED / CAPTURED / DECLINED)
```

The card number only ever travels between the vault and the simulator. payment-service never sees it.

## Updated state machine
```mermaid
stateDiagram-v2
    [*] --> CREATED
    CREATED --> AUTHORIZED
    CREATED --> DECLINED
    CREATED --> FAILED
    AUTHORIZED --> CAPTURING
    CAPTURING --> CAPTURED
    CAPTURING --> AUTHORIZED: acquirer failed
    AUTHORIZED --> VOIDING
    VOIDING --> VOIDED
    VOIDING --> AUTHORIZED: acquirer failed
```

## ledger-service (port 8085, internal)
PostgreSQL `paygate_ledger`. Double-entry, append-only.

| Event | Debit | Credit |
|---|---|---|
| Capture A, fee F | ACQUIRER_RECEIVABLE A | MERCHANT_PAYABLE A-F, PLATFORM_FEE_REVENUE F |
| Refund R | MERCHANT_PAYABLE R | ACQUIRER_RECEIVABLE R |

The database rejects unbalanced entries (deferred constraint trigger) and any UPDATE/DELETE on journal tables.

## Transactional outbox

```mermaid
sequenceDiagram
    participant P as payment-service
    participant DB as payments DB
    participant O as OutboxPublisher
    participant L as ledger-service
    P->>DB: tx: payment -> CAPTURED + outbox row
    O->>DB: claim batch (SKIP LOCKED, lease)
    O->>L: POST /internal/ledger/post (reference = capture:<id>)
    L-->>O: 200 (idempotent)
    O->>DB: mark SENT
```

If the ledger is down, events wait and retry with backoff (max 20 attempts, then DEAD). Phase 5 adds webhook delivery on the same table.

## Payment states (Phase 4)
`CAPTURED -> PARTIALLY_REFUNDED -> REFUNDED` (partial refunds can repeat).
