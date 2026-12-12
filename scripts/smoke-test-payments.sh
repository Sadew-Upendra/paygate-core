#!/usr/bin/env bash
set -euo pipefail
BASE="${BASE:-http://localhost:8080}"
EMAIL="pay-$(date +%s)@example.test"

KEY=$(curl -s -X POST "$BASE/v1/merchants" -H "Content-Type: application/json" \
  -d "{\"businessName\":\"Pay Ltd\",\"email\":\"$EMAIL\",\"country\":\"LK\"}" \
  | sed -n 's/.*"secret":"\([^"]*\)".*/\1/p')
[ -n "$KEY" ] || { echo "FAILED: no key"; exit 1; }
AUTH="Authorization: Bearer $KEY"
IDEM="smoke-$(date +%s)-$RANDOM"

echo "1) Create (manual capture) -> AUTHORIZED"
RES=$(curl -s -X POST "$BASE/v1/payments" -H "$AUTH" -H "Idempotency-Key: $IDEM" \
  -H "Content-Type: application/json" \
  -d '{"amount":2500,"currency":"USD","paymentMethod":"tok_visa","captureMethod":"MANUAL"}')
echo "$RES"
ID=$(echo "$RES" | sed -n 's/.*"id":"\([^"]*\)".*/\1/p')

echo; echo "2) Same Idempotency-Key again -> same payment + Idempotent-Replayed header"
curl -s -i -X POST "$BASE/v1/payments" -H "$AUTH" -H "Idempotency-Key: $IDEM" \
  -H "Content-Type: application/json" \
  -d '{"amount":2500,"currency":"USD","paymentMethod":"tok_visa","captureMethod":"MANUAL"}' \
  | grep -iE "HTTP/|idempotent-replayed|\"id\""

echo; echo "3) Capture -> CAPTURED"
curl -s -X POST "$BASE/v1/payments/$ID/capture" -H "$AUTH"

echo; echo "4) Void after capture -> 409"
curl -s -o /dev/null -w "%{http_code}\n" -X POST "$BASE/v1/payments/$ID/void" -H "$AUTH"

echo "5) Declined card -> DECLINED"
curl -s -X POST "$BASE/v1/payments" -H "$AUTH" -H "Idempotency-Key: decl-$IDEM" \
  -H "Content-Type: application/json" \
  -d '{"amount":1000,"currency":"USD","paymentMethod":"tok_declined"}'

echo; echo "6) Timeline"
curl -s "$BASE/v1/payments/$ID/events" -H "$AUTH"
echo; echo "Done."