#!/usr/bin/env bash
# Usage: bash runGreenDarkDeployment.sh <replicas> [image tag]
exec bash "$(dirname "$0")/runDarkDeployment.sh" green "$@"
