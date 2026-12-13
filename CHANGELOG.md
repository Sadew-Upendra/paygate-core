# Changelog

## [0.2.0] - 2026-12-13
### Added
- payment-service: create/authorize, capture, void, list, event timeline
- Payment state machine with audit events
- Redis idempotency (replay, conflict and key-reuse detection)
- Gateway route for /v1/payments, Redis in Docker Compose
### Fixed
- CI: upgrade Testcontainers to work with newer Docker Engine API

## [0.1.0] - 2026-12-10
### Added
- Maven multi-module microservice skeleton (common, merchant-service, api-gateway)
- Merchant onboarding and API key lifecycle (create, list, revoke)
- API gateway with API key authentication and request ID propagation
- Docker Compose stack, Flyway migrations, CI pipeline
