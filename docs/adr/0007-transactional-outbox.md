# ADR 0007: Transactional outbox for cross-service effects
Status: Accepted

Decision:
- State changes that other services must learn about write an outbox row in the same DB transaction. A poller delivers rows at-least-once with backoff.
- Consumers must be idempotent. The ledger deduplicates on `reference`.
- Delivery uses lease + SKIP LOCKED, and the HTTP call runs outside any transaction (ADR 0005).

Consequences:
- Downstream views (ledger balances) are eventually consistent.
- DEAD events need operator attention: alerting arrives in Phase 6.
- Phase 5 reuses this table to fan out to Kafka and webhooks.