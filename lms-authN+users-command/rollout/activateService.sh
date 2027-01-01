#!/usr/bin/env bash
source "$(dirname "$0")/common.sh"
SERVICE=$(service_of "${1:-}")
require_service "$SERVICE"

activate "$SERVICE"
echo "Traefik enabled for $SERVICE"
