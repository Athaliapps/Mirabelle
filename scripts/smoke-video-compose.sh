#!/bin/sh
set -eu

: "${1:?Supply the local Mirabelle runtime image}"
export MIRABELLE_DOCKER_IMAGE="$1"
export MIRABELLE_AUTH_MODE=disabled MIRABELLE_AUTH_ALLOW_DISABLED=true
export MIRABELLE_PUBLIC_BASE_URL=http://localhost MIRABELLE_CORS_ALLOWED_ORIGINS=http://localhost
export MIRABELLE_HTTP_PORT=127.0.0.1:0
export MIRABELLE_VIDEO_IMPORT_ENABLED=false MIRABELLE_AI_API_KEY=''
export MIRABELLE_AI_ENDPOINT=http://127.0.0.1:1/v1/chat/completions
export COMPOSE_PROFILES=''

project="mirabelle-video-smoke-$(date +%s)-$$"
cd "$(dirname "$0")/.."
compose() {
    docker compose --env-file /dev/null -f docker-compose.yml -p "$project" "$@"
}
cleanup() {
    compose down --volumes --timeout 5
}
trap cleanup EXIT

wait_for_health() {
    for attempt in $(seq 1 30); do
        if compose exec -T mirabelle wget -qO- -T 3 "$1" 2>/dev/null | jq -se 'length == 1 and .[0].status == "ok"' >/dev/null; then
            return 0
        fi
        sleep 1
    done
    echo "Health check failed for $1." >&2
    return 1
}

test "$(compose config --services)" = mirabelle
compose up -d --no-build --pull never
wait_for_health http://127.0.0.1:8080/health
test "$(compose ps --services --status running)" = mirabelle
compose exec -T mirabelle wget -qO- http://127.0.0.1:8080/api/recipe-video-imports/capabilities |
    jq -se 'length == 1 and (.[0].enabled // false) == false and .[0].reason == "not_configured"' >/dev/null

export MIRABELLE_VIDEO_IMPORT_ENABLED=true MIRABELLE_AI_API_KEY=offline-server-key
compose up -d --no-build --pull never
wait_for_health http://127.0.0.1:8080/health
compose exec -T mirabelle wget -qO- http://127.0.0.1:8080/api/recipe-video-imports/capabilities |
    jq -se 'length == 1 and .[0].enabled == true and .[0].acceptsDeviceEvidence == true' >/dev/null
echo "Video import capability checks passed."
