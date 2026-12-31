#!/usr/bin/env bash
# Traefik reads the new weights without being restarted
source "$(dirname "$0")/common.sh"
[[ $# -eq 2 && "$1" =~ ^[0-9]+$ && "$2" =~ ^[0-9]+$ ]] && (( $1 + $2 > 0 )) || usage "<blue weight> <green weight>"

cat > dynamic/usersCanaryConfig.yml <<EOF
# written by setWeights.sh
http:
  services:
    lmsusers_command_split:
      weighted:
        services:
          - name: lmsusers_command_blue@swarm
            weight: $1
          - name: lmsusers_command_green@swarm
            weight: $2
  routers:
    lmsusers_command_canary:
      entryPoints: ["web"]
      rule: "$RULE"
      priority: 500
      service: lmsusers_command_split
EOF
echo "Updated weights: blue=$1, green=$2"
