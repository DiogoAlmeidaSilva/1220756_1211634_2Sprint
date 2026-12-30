# Used by the other scripts
set -euo pipefail

ROLLOUT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
NETWORK="lms_overlay_attachable_network"
ROUTER="lmslending_router_ab"
LB_SERVICE="lmslending_service_ab"

# Prints the service name of a color
service_of() {
  case "${1:-}" in
    blue|green) echo "lmslending_$1" ;;
    *) echo "Usage: $0 <blue|green>" >&2; exit 1 ;;
  esac
}

service_exists() {
  docker service inspect "$1" >/dev/null 2>&1
}
