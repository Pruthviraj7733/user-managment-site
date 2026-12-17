#!/usr/bin/env bash
set -euo pipefail
URL="${1:-http://127.0.0.1:8080}"
for path in /health/live /health/ready /health/startup; do
  echo "GET $URL$path"
  curl -fsS --max-time 10 "$URL$path"
  echo
done
echo "Checking login page is available..."
curl -fsS --max-time 10 "$URL/login" | grep -q "Welcome back"
echo "Health endpoints and login page responded successfully."
