# ADR 0001: Microservices with database per service
Status: Accepted

Context: Goal is to learn and demonstrate production patterns (gateway, service boundaries, eventual consistency).
Decision: Separate deployable services behind an API gateway; each owns its database; shared code limited to a tiny `common` contract module.
Consequences: More operational overhead (Compose, health checks, distributed tracing later), but clear boundaries and independent scaling of payment and webhook workloads.