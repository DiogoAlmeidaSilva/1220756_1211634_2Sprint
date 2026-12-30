#!/usr/bin/env bash
# Shows the labels of a color
source "$(dirname "$0")/common.sh"
SERVICE="$(service_of "${1:-}")"

docker service inspect "$SERVICE" --format '{{range $k, $v := .Spec.Labels}}{{println $k "=" $v}}{{end}}'
