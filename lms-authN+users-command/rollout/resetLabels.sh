#!/usr/bin/env bash
# Removes every label of Traefik, which stops sending requests to the service
source "$(dirname "$0")/common.sh"
SERVICE=$(service_of "${1:-}")
require_service "$SERVICE"

REMOVE_ARGS=()
while read -r LABEL; do
  [[ "$LABEL" == traefik.* ]] && REMOVE_ARGS+=(--label-rm "$LABEL")
done < <(docker service inspect "$SERVICE" --format '{{range $k, $v := .Spec.Labels}}{{println $k}}{{end}}')

if (( ${#REMOVE_ARGS[@]} == 0 )); then
  echo "No Traefik labels found on $SERVICE"
  exit 0
fi
docker service update -d "${REMOVE_ARGS[@]}" "$SERVICE"
echo "Traefik labels removed from $SERVICE"
