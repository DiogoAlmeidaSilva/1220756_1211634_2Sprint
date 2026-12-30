#!/usr/bin/env bash
# Stops sending traffic to a color. The replicas keep running.
source "$(dirname "$0")/common.sh"
SERVICE="$(service_of "${1:-}")"

bash "$ROLLOUT_DIR/resetLabels.sh" "$1"
echo "Traefik disabled for $SERVICE"
