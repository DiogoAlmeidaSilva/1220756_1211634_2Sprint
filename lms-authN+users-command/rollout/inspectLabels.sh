#!/usr/bin/env bash
source "$(dirname "$0")/common.sh"
SERVICE=$(service_of "${1:-}")
require_service "$SERVICE"

echo "Labels of $SERVICE:"
docker service inspect "$SERVICE" --format '{{range $k, $v := .Spec.Labels}}{{$k}}={{$v}}{{println}}{{end}}'
