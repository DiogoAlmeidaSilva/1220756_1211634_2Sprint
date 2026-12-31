#!/usr/bin/env bash
# Usage: ./runGreenDarkDeployment.sh <instances> <version>
exec "$(dirname "$0")/runDarkDeployment.sh" green "$@"
