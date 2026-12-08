# API Reference (Phase 1)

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