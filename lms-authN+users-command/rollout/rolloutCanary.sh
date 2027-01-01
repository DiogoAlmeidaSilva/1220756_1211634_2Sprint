#!/usr/bin/env bash
# Splits the requests between both versions, with the weights of dynamic/usersCanaryConfig.yml (see setWeights.sh)
source "$(dirname "$0")/common.sh"
[[ $# -eq 0 ]] || usage "(no arguments: it changes both services)"
BLUE=$(service_of blue)
GREEN=$(service_of green)
require_service "$BLUE"
require_service "$GREEN"

# first, both versions become known to Traefik
for SERVICE in "$BLUE" "$GREEN"; do
  docker service update -d \
    --label-add traefik.enable=true \
    --label-add "traefik.http.services.$SERVICE.loadbalancer.server.port=8080" \
    "$SERVICE"
done
sleep "${SWITCH_DELAY:-5}"

# then the blue/green router, which has priority, is removed and the one with the weights is used
for SERVICE in "$BLUE" "$GREEN"; do
  docker service update -d \
    --label-rm "traefik.http.routers.$AB.entrypoints" \
    --label-rm "traefik.http.routers.$AB.rule" \
    --label-rm "traefik.http.routers.$AB.priority" \
    --label-rm "traefik.http.routers.$AB.service" \
    --label-rm "traefik.http.services.$AB.loadbalancer.server.port" \
    "$SERVICE"
done
echo "Canary enabled. Use setWeights.sh to change the weights"
