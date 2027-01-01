#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${1:?usage: $0 <base-url> <command|query>}"
KIND="${2:?usage: $0 <base-url> <command|query>}"
ATTEMPTS="${SMOKE_ATTEMPTS:-12}"

# Protected endpoints: 401 shows that Traefik reached the service and that it requires a token
if [ "$KIND" = command ]; then
  REQUEST=(-X DELETE "${BASE_URL%/}/api/readers/photo")
else
  REQUEST=("${BASE_URL%/}/api/readers")
fi

STATUS=000
for ((i = 1; i <= ATTEMPTS; i++)); do
  STATUS="$(curl -s --connect-timeout 2 --max-time 5 -o /dev/null -w '%{http_code}' "${REQUEST[@]}" || true)"
  if [ "$STATUS" = 401 ]; then
    echo "Smoke test OK: $KIND at $BASE_URL"
    exit 0
  fi
  sleep 2
done
echo "Smoke test FAILED: $KIND returned $STATUS without a token, expected 401" >&2
exit 1
