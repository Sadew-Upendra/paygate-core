# Changelog

## [0.4.0] - Unreleased
### Added
- ledger-service: double-entry append-only ledger, balance and entries API, settlement reports (JSON and CSV)
- Refunds (full and partial) with reservation against the refundable amount
- Transactional outbox in payment-service delivering capture and refund events to the ledger
- PARTIALLY_REFUNDED and REFUNDED payment statuses

## [0.3.0] - 2026-12-25
### Added
- token-vault: card tokenization, AES-256-GCM envelope encryption, test-card allowlist
- acquirer-simulator: deterministic approve/decline/timeout behavior by test card
- payment-service: HTTP acquirer client with timeouts and retries, CAPTURING/VOIDING states
- Gateway route for /v1/tokens, vault and simulator in Docker Compose
### Changed
- paymentMethod is now a vault token (stub tokens only with paygate.acquirer.mode=stub)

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
