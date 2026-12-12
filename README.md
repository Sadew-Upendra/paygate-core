# paygate-core

Production-grade payment gateway on Java 21 / Spring Boot 3 microservices (sandbox, test cards only).

## Status
Phase 2 complete: payments (create, capture, void), idempotency.

## Quick start (Docker)
```
copy .env.example .env
docker compose up --build
```
Then run `bash scripts/smoke-test.sh` (Git Bash).

## Quick start (local PostgreSQL + Maven)
See the run guide. Services: `api-gateway` (8080), `merchant-service` (8081).

## Docs
- [Architecture](docs/architecture.md)
- [API reference](docs/api.md)
- [ADRs](docs/adr)

## Roadmap

- ✅ **Phase 1:** Core skeleton, merchant setup, and API keys
- ✅ **Phase 2:** Payment processing, state transitions, and Redis caching
- ⏳ **Phase 3:** Token vault and bank simulator
- ⏳ **Phase 4:** Ledger tracking and refunds
- ⏳ **Phase 5:** Webhooks, Kafka events, and outbox pattern
- ⏳ **Phase 6:** Fraud detection, monitoring tools, and load testing

## License
MIT