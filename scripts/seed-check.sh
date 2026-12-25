#!/usr/bin/env bash
# Checks the test data: every seed user can log in and has the expected number of dogs.
set -euo pipefail
[ "${APP_ENV:-local}" != prod ] || { echo "Do not run this against prod" >&2; exit 1; }
: "${SEED_PASSWORD:?set SEED_PASSWORD}"
expected=(3 0 5 1 2 4 1 0 2 3)

for i in $(seq 1 10); do
  email=$(printf 'user%02d@example.com' "$i")
  token=""
  for try in $(seq 1 90); do
    token=$(curl -sf -H 'Content-Type: application/json' -d "{\"email\":\"$email\",\"password\":\"$SEED_PASSWORD\"}" \
      "${AUTH_URL:-http://localhost:8081}"/api/auth/login | jq -r .token) && break
    sleep 2
  done
  [ -n "$token" ] || { echo "Cannot log in as $email"; exit 1; }
  count=""
  for try in $(seq 1 90); do
    count=$(curl -sf -H "Authorization: Bearer $token" "${DOGS_URL:-http://localhost:8082}"/api/dogs/mine | jq length) && break
    sleep 2
  done
  [ "$count" = "${expected[$((i-1))]}" ] || { echo "$email: expected ${expected[$((i-1))]} dogs, got $count"; exit 1; }
done
echo "SEED CHECK PASSED"
