#!/usr/bin/env bash
# Sends all traffic to a color and stops sending it to the other
source "$(dirname "$0")/common.sh"
SERVICE="$(service_of "${1:-}")"
if [ "$1" == "blue" ]; then OTHER="green"; else OTHER="blue"; fi

# The new color is enabled first, so there is always one receiving traffic
bash "$ROLLOUT_DIR/activateService.sh" "$1"
if service_exists "$(service_of "$OTHER")"; then
  bash "$ROLLOUT_DIR/deactivateService.sh" "$OTHER"
fi

echo "Switched traffic to: $SERVICE"
