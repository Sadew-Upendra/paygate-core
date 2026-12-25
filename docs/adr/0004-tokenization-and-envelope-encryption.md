# ADR 0004: Tokenization and envelope encryption
Status: Accepted

Decision:
- Only allowlisted TEST card numbers are accepted. Real-looking numbers are rejected before storage. CVC is never stored.
- Each card gets a fresh random 256-bit data key (DEK). The DEK is wrapped by a master key (KEK, from the environment). Everything uses AES-256-GCM with `merchantId:tokenId` as associated data.
- A per-card HMAC fingerprint lets merchants spot the same card twice without ever seeing the number.
- The acquirer-simulator calls the vault's internal detokenize endpoint, so payment-service never handles a PAN. In production this role is played by an outbound vault proxy.
- Records carry `key_version`, which prepares for master key rotation (re-wrap DEKs only).

Consequences:
- Losing the master key makes every token unusable. Back it up like any root secret.
- Production would use a KMS or HSM for the KEK instead of an env var.
- Detokenize calls are audit-logged (token and merchant, never the PAN).