#!/usr/bin/env bash
# End-to-end scenario against the running services. Needs curl and jq.
# Set ADMIN_EMAIL and ADMIN_PASSWORD (same values as for auth-service) to check admin endpoints too.
set -euo pipefail
[ "${APP_ENV:-local}" != prod ] || { echo "Do not run this against prod" >&2; exit 1; }

# Override the URLs to check another host, for example QA.
AUTH=${AUTH_URL:-http://localhost:8081} DOGS=${DOGS_URL:-http://localhost:8082}
MATCH=${MATCH_URL:-http://localhost:8083} CHAT=${CHAT_URL:-http://localhost:8084}
BODY=$(mktemp)

for url in "$AUTH/.well-known/jwks.json" "$DOGS/error" "$MATCH/error" "$CHAT/error"; do
  for i in $(seq 1 90); do
    code=$(curl -s -o /dev/null -w '%{http_code}' "$url" || true)
    [ "$code" != "000" ] && break
    [ "$i" = 90 ] && { echo "Not started: $url"; exit 1; }
    sleep 2
  done
done

# call EXPECTED METHOD URL TOKEN [JSON]
call() {
  local expected=$1 method=$2 url=$3 token=$4 data=${5:-}
  local args=(-s -o "$BODY" -w '%{http_code}' -X "$method" "$url")
  [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
  [ -n "$data" ] && args+=(-H 'Content-Type: application/json' -d "$data")
  local code
  code=$(curl "${args[@]}")
  if [ "$code" != "$expected" ]; then
    echo "FAIL $method $url: expected $expected, got $code: $(cat "$BODY")" >&2
    exit 1
  fi
  echo "ok $code $method $url" >&2
  cat "$BODY"
}

login() {
  call 200 POST $AUTH/api/auth/login "" "{\"email\":\"$1\",\"password\":\"$2\"}" | jq -r .token
}

user() {
  call 201 POST $AUTH/api/auth/register "" "{\"email\":\"$1\",\"password\":\"smoke-test-password\",\"displayName\":\"$2\"}" >/dev/null
  login "$1" smoke-test-password
}

dog() {
  call 201 POST $DOGS/api/dogs "$1" "{\"name\":\"$2\",\"breed\":\"corgi\",\"birthDate\":\"2022-05-01\",\"sex\":\"MALE\",\"photoUrl\":\"https://example.com/dog.jpg\",\"latitude\":$3,\"longitude\":21.0122,\"walkFrom\":\"08:00\",\"walkTo\":\"09:00\"}" | jq -r .id
}

run=$(date +%s)
A=$(user "a$run@example.com" Alice)
B=$(user "b$run@example.com" Bob)
C=$(user "c$run@example.com" Carol)
REX=$(dog "$A" Rex 52.2297)
MAX=$(dog "$B" Max 52.2360)

call 200 GET "$DOGS/api/dogs/nearby?dogId=$REX&radiusKm=5" "$A" | jq -e "any(.[]; .id == \"$MAX\" and .latitude == null and .distanceKm >= 1)" >/dev/null
call 404 DELETE "$DOGS/api/dogs/$MAX" "$A" >/dev/null

call 200 POST $MATCH/api/likes "$A" "{\"fromDogId\":\"$REX\",\"toDogId\":\"$MAX\"}" | jq -e '.matched == false' >/dev/null
call 403 POST $MATCH/api/likes "$C" "{\"fromDogId\":\"$REX\",\"toDogId\":\"$MAX\"}" >/dev/null
M=$(call 200 POST $MATCH/api/likes "$B" "{\"fromDogId\":\"$MAX\",\"toDogId\":\"$REX\"}" | jq -er .matchId)

N=$(call 200 GET "$MATCH/api/notifications?unreadOnly=true" "$A" | jq -er '.[0].id')
call 204 POST "$MATCH/api/notifications/$N/read" "$A" >/dev/null

call 201 POST "$CHAT/api/chats/$M/messages" "$A" '{"text":"Walk at 8?"}' >/dev/null
call 200 GET "$CHAT/api/chats/$M/messages" "$B" | jq -e '.[0].text == "Walk at 8?"' >/dev/null
call 404 GET "$CHAT/api/chats/$M/messages" "$C" >/dev/null

call 404 DELETE "$MATCH/api/matches/$M" "$C" >/dev/null
call 204 DELETE "$MATCH/api/matches/$M" "$B" >/dev/null
call 404 POST "$CHAT/api/chats/$M/messages" "$A" '{"text":"Still there?"}' >/dev/null

if [ -n "${ADMIN_EMAIL:-}" ]; then
  ADMIN=$(login "$ADMIN_EMAIL" "$ADMIN_PASSWORD")
  ID=$(call 200 GET $AUTH/api/users/me "$C" | jq -r .id)
  call 200 GET $AUTH/api/admin/users "$ADMIN" >/dev/null
  call 204 POST "$AUTH/api/admin/users/$ID/block" "$ADMIN" >/dev/null
  call 401 POST $AUTH/api/auth/login "" "{\"email\":\"c$run@example.com\",\"password\":\"smoke-test-password\"}" >/dev/null
fi
echo "SMOKE TEST PASSED"
