#!/usr/bin/env bash
# The databases are kept in the volumes lmsusers_command_<blue|green>_data_<instance>
source "$(dirname "$0")/common.sh"
SERVICE=$(service_of "${1:-}")
require_service "$SERVICE"

docker service rm "$SERVICE"
echo "Stopped $SERVICE"
