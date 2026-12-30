#!/usr/bin/env bash
# Removes the service of a color and its databases
source "$(dirname "$0")/common.sh"
SERVICE="$(service_of "${1:-}")"

if service_exists "$SERVICE"; then
  docker service rm "$SERVICE"
  echo "Stopped $SERVICE"
fi

for ((i = 1; ; i++)); do
  docker container inspect "${SERVICE}_db_$i" >/dev/null 2>&1 || break
  docker rm -f -v "${SERVICE}_db_$i"
  echo "Removed ${SERVICE}_db_$i"
done
