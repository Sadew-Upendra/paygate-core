# API Reference

Base URL: `http://localhost:8080`. Auth: `Authorization: Bearer <secret key>`.
Errors use RFC 7807 (`application/problem+json`) with `code` and `requestId`.

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | /v1/merchants | none | Onboard merchant, returns first TEST key (shown once) |
| GET | /v1/merchants/me | key | Current merchant |
| POST | /v1/merchants/me/api-keys | key | Create another TEST key |
| GET | /v1/merchants/me/api-keys | key | List keys (prefix only) |
| DELETE | /v1/merchants/me/api-keys/{id} | key | Revoke key (idempotent) |

## Error codes
`validation_error` 400, `missing_api_key` 401, `invalid_api_key` 401, `conflict` 409, `not_found` 404, `auth_unavailable` 503, `internal_error` 500.

## Example
```bash
curl -X POST http://localhost:8080/v1/merchants -H "Content-Type: application/json" \
  -d '{"businessName":"Acme Ltd","email":"owner@acme.test","country":"LK"}'
```

## Payments

All payment endpoints need `Authorization: Bearer <secret key>`. Amounts are integers in minor units (1500 = 15.00).

| Method | Path | Notes |
|---|---|---|
| POST | /v1/payments | Requires `Idempotency-Key`. Authorizes, and captures too when `captureMethod` is `AUTOMATIC` (default). Returns 201 |
| POST | /v1/payments/{id}/capture | Optional `Idempotency-Key`. AUTHORIZED -> CAPTURED |
| POST | /v1/payments/{id}/void | Optional `Idempotency-Key`. AUTHORIZED -> VOIDED |
| GET | /v1/payments/{id} | Fetch one |
| GET | /v1/payments/{id}/events | Status timeline |
| GET | /v1/payments?page=0&size=20 | Newest first, max size 100 |

Request body for create:
```json
{ "amount": 2500, "currency": "USD", "paymentMethod": "tok_visa",
  "captureMethod": "MANUAL", "description": "Order 1042" }
```

A declined card still returns **201** with `"status": "DECLINED"` and a `failureCode`. Inspect `status`, not just the HTTP code.

### Test tokens
| Token | Result |
|---|---|
| tok_visa, tok_mastercard, tok_amex | Approved |
| tok_declined | DECLINED `card_declined` |
| tok_insufficient_funds | DECLINED `insufficient_funds` |
| tok_expired | DECLINED `expired_card` |
| tok_timeout | FAILED `acquirer_unavailable` |

### Idempotency
Same key + same body replays the first response with header `Idempotent-Replayed: true` (kept 24h). Same key + different body returns 422 `idempotency_key_reuse`. Same key while the first request is still running returns 409 `request_in_progress`.

### Extra error codes
`invalid_idempotency_key` 400, `unsupported_currency` 400, `invalid_state` 409, `concurrent_update` 409, `acquirer_unavailable` 503.

## Tokens

Tokenize a **test card** first, then pay with the returned token. Card numbers are never stored in plain text and never returned.

| Method | Path | Notes |
|---|---|---|
| POST | /v1/tokens | Body: `number`, `expMonth`, `expYear`, optional `cvc` (validated, not stored). Returns `id` (`tok_...`), `brand`, `last4`, `fingerprint` |
| GET | /v1/tokens/{id} | Metadata only |
| DELETE | /v1/tokens/{id} | Removes the stored card |

Tokens belong to the merchant that created them. Using someone else's token fails with `invalid_payment_method`.
Errors: `invalid_card_number` 400, `test_cards_only` 400, `invalid_expiry` 400.
Tokenization currently uses the secret key, so call it from your server. Publishable keys for browser use are a later phase.

### Test cards
| Number | Outcome |
|---|---|
| 4242 4242 4242 4242 / 5555 5555 5555 4444 / 3782 822463 10005 | Approved |
| 4000 0000 0000 0002 | DECLINED `card_declined` |
| 4000 0000 0000 9995 | DECLINED `insufficient_funds` |
| 4000 0000 0000 0069 | DECLINED `expired_card` |
| 4000 0000 0000 0341 | FAILED `acquirer_unavailable` (acquirer timeout) |

### New payment statuses
`CAPTURING` and `VOIDING` are transient. A second capture while one is running returns 409 `operation_in_progress`.

## Refunds

| Method | Path | Notes |
|---|---|---|
| POST | /v1/payments/{id}/refunds | Requires `Idempotency-Key`. Body `{ "amount": 1500, "reason": "..." }`; an empty body refunds the full remaining amount. Returns 201 |
| GET | /v1/payments/{id}/refunds | List refunds of a payment |

Only `CAPTURED` or `PARTIALLY_REFUNDED` payments can be refunded. A payment becomes `PARTIALLY_REFUNDED`, then `REFUNDED` when everything is returned.
Errors: `refund_exceeds_remaining` 400, `nothing_to_refund` 400, `invalid_state` 409, `acquirer_unavailable` 503.
Processing fees are not refunded.

## Ledger and settlements

Amounts are in minor units. The ledger is fed asynchronously (usually within 1-2 seconds of a capture or refund).

| Method | Path | Notes |
|---|---|---|
| GET | /v1/ledger/balance?currency=USD | `merchantPayable`: captured net of fees, minus refunds |
| GET | /v1/ledger/entries?page=0&size=20 | Journal entries with their debit/credit lines |
| GET | /v1/settlements?from=YYYY-MM-DD&to=YYYY-MM-DD&currency=USD | Per-day report (UTC). Defaults to the last 30 days |
| GET | /v1/settlements/report.csv | Same data as CSV |

Report columns: `captures, gross, refunds, refunded, fees, net` where `net = gross - fees - refunded`.
Fee: 2.90% (rounded half-up) + 30 minor units, never more than the payment amount.
