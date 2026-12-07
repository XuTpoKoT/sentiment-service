#!/usr/bin/env bash
# Simple load generator used to trigger the HorizontalPodAutoscaler.
# Usage: ./scripts/loadtest.sh <base-url> [requests]
# Example: ./scripts/loadtest.sh "http://$(minikube ip)" 3000
set -euo pipefail

BASE_URL="${1:-}"
TOTAL="${2:-2000}"

if [[ -z "${BASE_URL}" ]]; then
  echo "Usage: $0 <base-url> [requests]" >&2
  exit 1
fi

payload='{"text":"I absolutely love this fast and reliable AI platform"}'

for i in $(seq 1 "${TOTAL}"); do
  curl -s -o /dev/null \
    -H "Host: sentiment.local" \
    -H "Content-Type: application/json" \
    -d "${payload}" \
    "${BASE_URL}/api/sentiment"
  if (( i % 250 == 0 )); then
    echo "sent ${i} requests"
  fi
done

echo "done: ${TOTAL} requests"
