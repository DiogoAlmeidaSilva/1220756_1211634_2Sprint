#!/usr/bin/env bash
# Sends all the requests to one version
source "$(dirname "$0")/common.sh"
ACTIVE=$(service_of "${1:-}")
if [ "$1" == "blue" ]; then OTHER=$(service_of green); else OTHER=$(service_of blue); fi
require_service "$ACTIVE"

# only the healthy instances are counted
RUNNING=$(docker service ls --format '{{.Name}} {{.Replicas}}' | awk -v s="$ACTIVE" '$1 == s { split($2, r, "/"); print r[1] }')
if (( ${RUNNING:-0} < 1 )); then
  echo "Error: $ACTIVE has no instance ready, nothing was changed" >&2
  exit 1
fi

# the new version is enabled first, so that there is always one to answer
activate "$ACTIVE"
sleep "${SWITCH_DELAY:-5}" # time for Traefik to see the new version
if service_exists "$OTHER"; then
  deactivate "$OTHER"
fi
echo "Switched traffic to: $1"
