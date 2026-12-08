#!/usr/bin/env bash
set -euo pipefail
BASE="${BASE:-http://localhost:8080}"
EMAIL="smoke-$(date +%s)@example.test"

echo "1) Onboard merchant"
RES=$(curl -s -X POST "$BASE/v1/merchants" -H "Content-Type: application/json" \
  -d "{\"businessName\":\"Smoke Ltd\",\"email\":\"$EMAIL\",\"country\":\"LK\"}")
echo "$RES"
KEY=$(echo "$RES" | sed -n 's/.*"secret":"\([^"]*\)".*/\1/p')
[ -n "$KEY" ] || { echo "FAILED: no key"; exit 1; }

echo; echo "2) GET /me with key (expect 200)"
curl -s -o /dev/null -w "%{http_code}\n" "$BASE/v1/merchants/me" -H "Authorization: Bearer $KEY"

echo "3) GET /me without key (expect 401)"
curl -s -o /dev/null -w "%{http_code}\n" "$BASE/v1/merchants/me"

echo "4) Spoofed X-Merchant-Id without key (expect 401)"
curl -s -o /dev/null -w "%{http_code}\n" "$BASE/v1/merchants/me" \
  -H "X-Merchant-Id: 00000000-0000-0000-0000-000000000000"

echo "5) /internal is not exposed (expect 404)"
curl -s -o /dev/null -w "%{http_code}\n" -X POST "$BASE/internal/api-keys/verify"
echo "Done."