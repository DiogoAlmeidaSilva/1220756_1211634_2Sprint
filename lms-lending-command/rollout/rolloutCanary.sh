#!/usr/bin/env bash
# Puts a color in canary mode. Run it for both colors: the weights in dynamic/canaryConfig.yml split the traffic.
source "$(dirname "$0")/common.sh"
SERVICE="$(service_of "${1:-}")"

docker service update "$SERVICE" \
  --label-rm "traefik.http.routers.$ROUTER.entrypoints" \
  --label-rm "traefik.http.routers.$ROUTER.rule" \
  --label-rm "traefik.http.routers.$ROUTER.service" \
  --label-rm "traefik.http.services.$LB_SERVICE.loadbalancer.server.port" \
  --label-add traefik.enable=true \
  --label-add "traefik.http.routers.$SERVICE.entrypoints=lending" \
  --label-add "traefik.http.routers.$SERVICE.rule=Host(\`$SERVICE.localhost\`)" \
  --label-add "traefik.http.routers.$SERVICE.service=$SERVICE" \
  --label-add "traefik.http.services.$SERVICE.loadbalancer.server.port=8080"

echo "$SERVICE is in canary mode"
