# paygate-core

Production-grade payment gateway on Java 21 / Spring Boot 3 microservices (sandbox, test cards only).

## Status
Phase 1 complete: gateway, merchant onboarding, API keys.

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
1. Skeleton, merchants, API keys (done)
2. Payment service, state machine, idempotency (Redis)
3. Token vault and acquirer simulator
4. Ledger and refunds
5. Webhooks, Kafka, outbox pattern
6. Fraud rules, observability (Prometheus, Grafana, tracing), k6 load tests

## License
MIT