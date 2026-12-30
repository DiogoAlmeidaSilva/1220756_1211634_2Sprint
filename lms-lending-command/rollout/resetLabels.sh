#!/usr/bin/env bash
# Removes all Traefik labels of a color, which goes back to dark mode
source "$(dirname "$0")/common.sh"
SERVICE="$(service_of "${1:-}")"

LABELS=$(docker service inspect "$SERVICE" --format '{{range $k, $v := .Spec.Labels}}{{println $k}}{{end}}' | grep '^traefik\.' || true)

if [ -z "$LABELS" ]; then
  echo "No Traefik labels found on service $SERVICE."
  exit 0
fi

REMOVE_ARGS=()
for LABEL in $LABELS; do
  REMOVE_ARGS+=(--label-rm "$LABEL")
done

docker service update "${REMOVE_ARGS[@]}" "$SERVICE"
echo "Traefik labels removed from $SERVICE"
