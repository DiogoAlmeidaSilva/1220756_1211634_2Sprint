#!/usr/bin/env bash
# Usage: bash runBlueDarkDeployment.sh <replicas> [image tag]
exec bash "$(dirname "$0")/runDarkDeployment.sh" blue "$@"
