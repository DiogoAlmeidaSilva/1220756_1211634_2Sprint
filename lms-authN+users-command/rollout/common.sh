# Shared by the other scripts, which include it. It is not meant to be run.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

# Git Bash (Windows) would change arguments such as /app/data into Windows paths
export MSYS_NO_PATHCONV=1

IMAGE="lmsuserscommand"
NETWORK="lms_overlay_attachable_network"
RABBITMQ="rabbitmq_in_lms_network"
AB="lmsusers_command_ab"

# only what this service answers: the queries of /api/admin/users belong to lms-authN+users-query
RULE='PathPrefix(`/api/public`) || PathPrefix(`/actuator`) || (PathPrefix(`/api/admin/users`) && !Method(`GET`) && !Path(`/api/admin/users/search`))'

usage() {
  echo "Usage: $0 $1" >&2
  exit 1
}

# blue|green -> name of the docker service
service_of() {
  case "${1:-}" in
    blue|green) echo "lmsusers_command_$1" ;;
    *) usage "<blue|green>" ;;
  esac
}

service_exists() {
  docker service inspect "$1" >/dev/null 2>&1
}

require_service() {
  service_exists "$1" || { echo "Error: service '$1' not found" >&2; exit 1; }
}

# sends requests to the service. If both are active, the requests are split evenly
activate() {
  docker service update -d \
    --label-rm "traefik.http.services.$1.loadbalancer.server.port" \
    --label-add traefik.enable=true \
    --label-add "traefik.http.routers.$AB.entrypoints=web" \
    --label-add "traefik.http.routers.$AB.rule=$RULE" \
    --label-add "traefik.http.routers.$AB.priority=1000" \
    --label-add "traefik.http.routers.$AB.service=$AB" \
    --label-add "traefik.http.services.$AB.loadbalancer.server.port=8080" \
    "$1"
}

deactivate() {
  docker service update -d --label-add traefik.enable=false "$1"
}
