#!/usr/bin/env bash
# Creates what lms-books and lms-lending share: the swarm, the network and RabbitMQ
source "$(dirname "$0")/common.sh"

if [ "$(docker info --format '{{.Swarm.LocalNodeState}}')" != "active" ]; then
  echo "Node is not in a swarm. Initializing swarm..."
  docker swarm init
fi

if ! docker network inspect "$NETWORK" >/dev/null 2>&1; then
  docker network create --driver=overlay --attachable "$NETWORK"
fi

# lms-books connects to the same name
if ! docker container inspect rabbitmq >/dev/null 2>&1; then
  docker run -d --name rabbitmq --restart unless-stopped --network "$NETWORK" rabbitmq:3-management
fi
