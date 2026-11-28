#!/bin/sh
set -eu

: "${1:?Supply the local Mirabelle runtime image}"
: "${2:?Supply the local video worker image}"
export MIRABELLE_DOCKER_IMAGE="$1" MIRABELLE_VIDEO_WORKER_IMAGE="$2"
export MIRABELLE_AUTH_MODE=disabled MIRABELLE_AUTH_ALLOW_DISABLED=true
export MIRABELLE_PUBLIC_BASE_URL=http://localhost MIRABELLE_CORS_ALLOWED_ORIGINS=http://localhost
export MIRABELLE_HTTP_PORT=127.0.0.1:0
export MIRABELLE_VIDEO_IMPORT_ENABLED=false MIRABELLE_VIDEO_WORKER_TOKEN='' MIRABELLE_VIDEO_OPENAI_API_KEY=''
export MIRABELLE_VIDEO_WORKER_URL=http://video-worker:8080 MIRABELLE_AI_API_KEY=''
export MIRABELLE_AI_ENDPOINT=http://127.0.0.1:1/v1/chat/completions
export COMPOSE_PROFILES=''

project="mirabelle-video-smoke-$(date +%s)-$$"
cd "$(dirname "$0")/.."
compose() {
    docker compose --env-file /dev/null -f docker-compose.yml -p "$project" "$@"
}
cleanup() {
    compose --profile video down --volumes --timeout 5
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
compose --profile video config --format json | jq -e '
    .services["video-worker"] | (.ports | length) == 0 and (.volumes | length) == 0' >/dev/null
compose up -d --no-build --pull never
wait_for_health http://127.0.0.1:8080/health
test "$(compose ps --services --status running)" = mirabelle
compose exec -T mirabelle wget -qO- http://127.0.0.1:8080/api/recipe-video-imports/capabilities |
    jq -se 'length == 1 and (.[0].enabled // false) == false and .[0].reason == "not_configured"' >/dev/null

export MIRABELLE_VIDEO_IMPORT_ENABLED=true MIRABELLE_AI_API_KEY=offline-server-key
export MIRABELLE_VIDEO_OPENAI_API_KEY=offline-worker-key
export MIRABELLE_VIDEO_WORKER_TOKEN=local-compose-smoke-token-32-characters
compose --profile video up -d --no-build --pull never
wait_for_health http://127.0.0.1:8080/health
wait_for_health http://video-worker:8080/health
compose exec -T mirabelle wget -qO- http://127.0.0.1:8080/api/recipe-video-imports/capabilities |
    jq -se 'length == 1 and .[0].enabled == true' >/dev/null
compose exec -T mirabelle sh -ec 'test -z "${OPENAI_API_KEY:-}" && test -z "${MIRABELLE_VIDEO_OPENAI_API_KEY:-}"'
compose exec -T video-worker sh -ec 'test "$(id -u)" != 0 && test -z "${MIRABELLE_AI_API_KEY:-}"'
echo "The default service and the private video worker passed the smoke test."
