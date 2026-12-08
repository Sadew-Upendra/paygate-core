# Architecture

## Services (Phase 1)

| Service | Port | Responsibility |
|---|---|---|
| api-gateway | 8080 | Single public entry point, API key authentication, request ID, routing |
| merchant-service | 8081 (internal) | Merchants, API keys, key verification |
| PostgreSQL | 5432 / 5433 | One database per service (`paygate_merchant`) |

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