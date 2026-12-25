#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
env=${1:?usage: $0 local|test|qa|prod}
case $env in local|test|qa|prod) ;; *) echo "Unknown environment: $env" >&2; exit 1 ;; esac
file=env/$env.env
[ -f "$file" ] || { echo "Create $file from $file.example" >&2; exit 1; }
compose=(docker compose --env-file "$file" -f compose.yaml -f "compose.$env.yaml")
# Stops the environment. Data is kept.
"${compose[@]}" down
