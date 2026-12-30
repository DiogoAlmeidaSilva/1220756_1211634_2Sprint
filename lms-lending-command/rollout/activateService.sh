#!/usr/bin/env bash
# Sends traffic to a color
source "$(dirname "$0")/common.sh"
SERVICE="$(service_of "${1:-}")"

docker service update "$SERVICE" \
  --label-add traefik.enable=true \
  --label-add "traefik.http.routers.$ROUTER.entrypoints=lending" \
  --label-add "traefik.http.routers.$ROUTER.rule=PathPrefix(\`/\`)" \
  --label-add "traefik.http.routers.$ROUTER.service=$LB_SERVICE" \
  --label-add "traefik.http.services.$LB_SERVICE.loadbalancer.server.port=8080"

echo "Traefik enabled for $SERVICE (all replicas active)"
