#!/usr/bin/env bash
# Usage: ./runBlueDarkDeployment.sh <instances> <version>
exec "$(dirname "$0")/runDarkDeployment.sh" blue "$@"
