#!/usr/bin/env bash
# Counts which version answers 100 requests sent through Traefik
URL="${1:-http://localhost:81/actuator/info}"

for i in {1..100}; do
  curl -s -m 5 "$URL" | grep -oE '"version":"[^"]*"' || echo "no answer"
done | sort | uniq -c
