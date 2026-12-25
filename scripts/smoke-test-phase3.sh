#!/usr/bin/env bash
set -euo pipefail
BASE="${BASE:-http://localhost:8080}"
field() { sed -n "s/.*\"$1\":\"\([^\"]*\)\".*/\1/p"; }
J='Content-Type: application/json'

onboard() {
  curl -s -X POST "$BASE/v1/merchants" -H "$J" \
    -d "{\"businessName\":\"P3 Ltd\",\"email\":\"p3-$RANDOM-$(date +%s)@example.test\",\"country\":\"LK\"}" | field secret
}
tokenize() {  # $1=key $2=card number -> prints token id
  curl -s -X POST "$BASE/v1/tokens" -H "Authorization: Bearer $1" -H "$J" \
    -d "{\"number\":\"$2\",\"expMonth\":12,\"expYear\":2099,\"cvc\":\"123\"}" | field id
}
pay() {  # $1=key $2=token $3=capture method
  curl -s -X POST "$BASE/v1/payments" -H "Authorization: Bearer $1" -H "$J" \
    -H "Idempotency-Key: p3-$RANDOM-$RANDOM-$(date +%s)" \
    -d "{\"amount\":2500,\"currency\":\"USD\",\"paymentMethod\":\"$2\",\"captureMethod\":\"$3\"}"
}

KEY=$(onboard); KEY2=$(onboard)

echo "1) Tokenize 4242 -> tok_..."
TOK=$(tokenize "$KEY" 4242424242424242); echo "$TOK"

echo "2) Real-looking card is rejected (expect test_cards_only)"
curl -s -X POST "$BASE/v1/tokens" -H "Authorization: Bearer $KEY" -H "$J" \
  -d '{"number":"4111111111111111","expMonth":12,"expYear":2099}'; echo

echo "3) Pay (manual) -> AUTHORIZED, then capture -> CAPTURED"
RES=$(pay "$KEY" "$TOK" MANUAL); echo "$RES"
PID=$(echo "$RES" | field id)
curl -s -X POST "$BASE/v1/payments/$PID/capture" -H "Authorization: Bearer $KEY"; echo

echo "4) Timeline (expect created, authorized, capture started, captured)"
curl -s "$BASE/v1/payments/$PID/events" -H "Authorization: Bearer $KEY"; echo

echo "5) Declined card -> DECLINED card_declined"
pay "$KEY" "$(tokenize "$KEY" 4000000000000002)" AUTOMATIC; echo

echo "6) Timeout card -> FAILED acquirer_unavailable (takes about 3s)"
pay "$KEY" "$(tokenize "$KEY" 4000000000000341)" AUTOMATIC; echo

echo "7) Another merchant using my token -> DECLINED invalid_payment_method"
pay "$KEY2" "$TOK" AUTOMATIC; echo
echo "Done."