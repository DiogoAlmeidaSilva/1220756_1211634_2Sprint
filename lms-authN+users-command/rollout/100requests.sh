#!/usr/bin/env bash
# Counts how many of 100 requests are answered by each version
URL="${1:-http://localhost/actuator/info}"
for _ in {1..100}; do
  curl -s "$URL" | grep -o '"version":"[^"]*"' || echo "no answer"
done | sort | uniq -c
