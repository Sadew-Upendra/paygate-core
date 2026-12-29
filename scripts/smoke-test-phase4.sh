#!/usr/bin/env bash
set -euo pipefail
BASE="${BASE:-http://localhost:8080}"
J='Content-Type: application/json'
field() { sed -n "s/.*\"$1\":\"\([^\"]*\)\".*/\1/p"; }

KEY=$(curl -s -X POST "$BASE/v1/merchants" -H "$J" \
  -d "{\"businessName\":\"P4 Ltd\",\"email\":\"p4-$RANDOM-$(date +%s)@example.test\",\"country\":\"LK\"}" | field secret)
AUTH="Authorization: Bearer $KEY"
TOK=$(curl -s -X POST "$BASE/v1/tokens" -H "$AUTH" -H "$J" \
  -d '{"number":"4242424242424242","expMonth":12,"expYear":2099}' | field id)

echo "1) Pay 10000 (automatic capture) -> CAPTURED"
RES=$(curl -s -X POST "$BASE/v1/payments" -H "$AUTH" -H "$J" -H "Idempotency-Key: p4-$RANDOM-$(date +%s)" \
  -d "{\"amount\":10000,\"currency\":\"USD\",\"paymentMethod\":\"$TOK\"}")
echo "$RES"; PID=$(echo "$RES" | field id)

sleep 3   # let the outbox deliver to the ledger
echo; echo "2) Balance (expect merchantPayable 9680 = 10000 - 320 fee)"
curl -s "$BASE/v1/ledger/balance?currency=USD" -H "$AUTH"

echo; echo "3) Partial refund of 2000 -> PARTIALLY_REFUNDED"
curl -s -X POST "$BASE/v1/payments/$PID/refunds" -H "$AUTH" -H "$J" -H "Idempotency-Key: r-$RANDOM-$(date +%s)" \
  -d '{"amount":2000,"reason":"customer request"}'
sleep 3
echo; echo "4) Balance (expect 7680)"
curl -s "$BASE/v1/ledger/balance?currency=USD" -H "$AUTH"

echo; echo "5) Refund more than remains -> 400 refund_exceeds_remaining"
curl -s -X POST "$BASE/v1/payments/$PID/refunds" -H "$AUTH" -H "$J" -H "Idempotency-Key: r-$RANDOM-$(date +%s)" \
  -d '{"amount":9000}'

echo; echo "6) Settlement report"
curl -s "$BASE/v1/settlements?currency=USD" -H "$AUTH"

echo; echo "7) Settlement CSV"
curl -s "$BASE/v1/settlements/report.csv?currency=USD" -H "$AUTH"

echo "8) Ledger entries"
curl -s "$BASE/v1/ledger/entries" -H "$AUTH"; echo
echo "Done."