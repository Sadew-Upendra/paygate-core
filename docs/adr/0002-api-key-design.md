# ADR 0002: API key design
Status: Accepted

Decision: Keys look like `sk_test_<8 id chars>_<32 secret chars>`. The id part is stored as an indexed prefix for lookup. The full key is hashed with HMAC-SHA256 using a server-side pepper; the plaintext is returned once.
Why HMAC and not bcrypt: keys are 190+ bits of randomness, so slow hashing adds latency to every request without adding real security. The pepper protects against database-only leaks.
Consequences: Rotating the pepper invalidates all keys. Verification is constant-time. Gateway caching (Redis) arrives in a later phase.