#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
IMAGE_TAG="${IMAGE_TAG:-1.0.0}"
KIND_CLUSTER="${KIND_CLUSTER:-pruthviraj-kind-cluster}"
for cmd in docker kind; do command -v "$cmd" >/dev/null || { echo "Missing dependency: $cmd" >&2; exit 1; }; done
docker info >/dev/null
kind get clusters | grep -Fxq "$KIND_CLUSTER" || { echo "KIND cluster not found: $KIND_CLUSTER" >&2; exit 1; }
echo "Building Nexora image nexora-app:$IMAGE_TAG"
docker build --progress=plain -t "nexora-app:$IMAGE_TAG" .
docker image inspect "nexora-app:$IMAGE_TAG" --format 'Image ID: {{.Id}} | User: {{.Config.User}}'
docker run --rm --entrypoint id "nexora-app:$IMAGE_TAG"
kind load docker-image "nexora-app:$IMAGE_TAG" --name "$KIND_CLUSTER"
echo "Image built and loaded successfully."
