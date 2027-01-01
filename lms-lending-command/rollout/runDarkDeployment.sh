#!/usr/bin/env bash
# Runs N replicas of a color without traffic from Traefik. Each replica has its own MySQL. N=0 stops everything.
source "$(dirname "$0")/common.sh"

if [[ $# -lt 2 || ! "$2" =~ ^[0-9]+$ ]]; then
  echo "Usage: $0 <blue|green> <replicas> [image tag]"
  exit 1
fi

SERVICE="$(service_of "$1")"
REPLICAS="$2"
TAG="${3:-2.0.2}"
DB="${SERVICE}_db_"

if (( REPLICAS == 0 )); then
  bash "$ROLLOUT_DIR/shutdown.sh" "$1"
  exit
fi

bash "$ROLLOUT_DIR/prepareSwarm.sh"

for ((i = 1; i <= REPLICAS; i++)); do
  if ! docker container inspect "$DB$i" >/dev/null 2>&1; then
    docker run -d --name "$DB$i" --network "$NETWORK" \
      -e MYSQL_ROOT_PASSWORD=password -e MYSQL_DATABASE=lendings mysql:8.0
    echo "Started $DB$i"
  fi
done

echo "Running $REPLICAS instances of $SERVICE, each connecting to its own MySQL"

if service_exists "$SERVICE"; then
  if [[ $# -ge 3 ]]; then
    docker service update --image "lmslendingcommand:$TAG" "$SERVICE"
  fi
  docker service scale "$SERVICE=$REPLICAS"
else
  docker service create -d \
    --name "$SERVICE" \
    --label lms.app=lending \
    --replicas "$REPLICAS" \
    --network "$NETWORK" \
    --env SPRING_PROFILES_ACTIVE=bootstrap \
    --env "spring.datasource.url=jdbc:mysql://$DB{{.Task.Slot}}:3306/lendings" \
    --env spring.datasource.username=root \
    --env spring.datasource.password=password \
    --env spring.rabbitmq.host=rabbitmq \
    --env management.endpoints.web.exposure.include=info,health \
    --env management.info.env.enabled=true \
    --env management.endpoint.info.cache.time-to-live=0 \
    "lmslendingcommand:$TAG"
fi

# Remove the databases of replicas that no longer exist
for ((i = REPLICAS + 1; ; i++)); do
  docker container inspect "$DB$i" >/dev/null 2>&1 || break
  docker rm -f -v "$DB$i"
  echo "Removed $DB$i"
done
