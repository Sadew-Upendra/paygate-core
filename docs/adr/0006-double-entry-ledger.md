# ADR 0006: Double-entry, append-only ledger
Status: Accepted

Decision:
- All money movement is recorded as balanced journal entries. Balances are derived from entries, never stored.
- Balance and immutability are enforced by the database (deferred constraint trigger, append-only triggers), not only by application code.
- The ledger owns the accounting rules (including fees). Other services only report business events, identified by an idempotent `reference`.
- Corrections are reversing entries. Fees are not refunded.

Consequences:
- A refund after a fee-bearing capture can leave a small negative merchant balance. This is intended, and a payout phase would net it.
- Currencies are separate accounts; no FX in this project.