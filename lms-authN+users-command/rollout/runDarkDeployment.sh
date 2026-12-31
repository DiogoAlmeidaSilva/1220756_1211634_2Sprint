#!/usr/bin/env bash
# Runs a version without sending it any request. Used by runBlueDarkDeployment.sh and runGreenDarkDeployment.sh
source "$(dirname "$0")/common.sh"

[[ $# -eq 3 && "$2" =~ ^[0-9]+$ ]] || usage "<blue|green> <instances> <version>"
SERVICE=$(service_of "$1")
INSTANCES=$2
VERSION=$3

if (( INSTANCES < 1 )); then
  exec ./shutdown.sh "$1"
fi

if [ "$(docker info --format '{{.Swarm.LocalNodeState}}')" != "active" ]; then
  echo "Node is not in a swarm. Initializing swarm..."
  docker swarm init
fi

docker network inspect "$NETWORK" >/dev/null 2>&1 \
  || docker network create --driver=overlay --attachable "$NETWORK"

# RabbitMQ is started by docker-compose-rabbitmq.yml, in another network
docker container inspect "$RABBITMQ" >/dev/null 2>&1 \
  || { echo "Error: start RabbitMQ first (docker-compose-rabbitmq.yml)" >&2; exit 1; }
if ! docker container inspect "$RABBITMQ" --format '{{json .NetworkSettings.Networks}}' | grep -q "\"$NETWORK\""; then
  docker network connect "$NETWORK" "$RABBITMQ"
fi

echo "Running $INSTANCES instances of $SERVICE ($IMAGE:$VERSION), each with its own H2 database"
if service_exists "$SERVICE"; then
  docker service update --no-resolve-image --image "$IMAGE:$VERSION" --replicas "$INSTANCES" "$SERVICE"
else
  # stop-first (the default order of the updates) is required: H2 does not let two instances open the same database
  docker service create \
    --name "$SERVICE" \
    --no-resolve-image \
    --replicas "$INSTANCES" \
    --network "$NETWORK" \
    --env SPRING_PROFILES_ACTIVE=bootstrap \
    --mount "type=volume,source=${SERVICE}_data_{{.Task.Slot}},target=/app/data" \
    --health-cmd "curl -fs http://localhost:8080/actuator/health/readiness || exit 1" \
    --health-interval 5s \
    --health-retries 5 \
    --health-start-period 120s \
    --update-order stop-first \
    --update-failure-action rollback \
    --label traefik.enable=false \
    "$IMAGE:$VERSION"
fi
