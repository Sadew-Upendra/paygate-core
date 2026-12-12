# ADR 0003: Idempotency and payment state machine
Status: Accepted

Decision:
- Idempotency-Key is required to create a payment. Redis holds an in-flight lock plus the finished response for 24h (fingerprint = SHA-256 of operation + request body). A DB unique constraint on (merchant_id, idempotency_key) backs it up if Redis loses data.
- Payment status changes only through explicit domain methods checked against a transition table. Terminal states have no exits.
- Capture and void lock the row (SELECT ... FOR UPDATE); `@Version` also guards against lost updates.
- Each transition appends a payment_events row (audit trail, future webhook source).

Consequences:
- If Redis is down, create fails closed (no duplicate charges), at the cost of availability. Revisit in Phase 6.
- The stub acquirer is called inside the DB transaction. This is acceptable for an in-process stub. In Phase 3 the acquirer becomes a network call, so we add a CAPTURING intermediate state and move the call outside the transaction.