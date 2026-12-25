# ADR 0005: Acquirer calls outside database transactions
Status: Accepted

Decision:
- Network calls to the acquirer never run inside a DB transaction. Flow: short transaction -> call -> short transaction.
- Capture and void use intermediate states (CAPTURING, VOIDING) taken under a row lock, so concurrent requests fail fast with 409.
- Authorize is never retried automatically (risk of double authorization). Capture and void retry 3 times because they are idempotent at the acquirer.

Consequences:
- A crash between phases can leave a payment in CREATED, CAPTURING or VOIDING. A reconciliation sweeper is planned for Phase 6.
- Clients see CAPTURING/VOIDING briefly and must treat them as "in progress".