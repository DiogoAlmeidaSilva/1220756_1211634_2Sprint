#!/usr/bin/env bash
# Sets the traffic split of canary mode. Traefik reloads the file by itself.
source "$(dirname "$0")/common.sh"

if [[ $# -ne 2 || ! "$1$2" =~ ^[0-9]+$ ]]; then
  echo "Usage: $0 <blue weight> <green weight>"
  exit 1
fi

cat > "$ROLLOUT_DIR/dynamic/canaryConfig.yml" <<EOF
http:
  services:
    lmslending_split:
      weighted:
        services:
          - name: lmslending_blue@swarm
            weight: $1
          - name: lmslending_green@swarm
            weight: $2

  routers:
    lmslending_router:
      entryPoints: ["lending"]
      rule: "PathPrefix(\`/\`)"
      service: lmslending_split
EOF

echo "Updated weights: blue=$1, green=$2"
