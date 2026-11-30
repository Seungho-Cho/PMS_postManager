#!/usr/bin/env bash
# 환경별 docker compose 실행 래퍼.
#   ./scripts/compose.sh local up -d --build     로컬 기동
#   ./scripts/compose.sh local down -v           로컬 전체 삭제(DB 볼륨 포함) → 다음 up은 백지 상태
#   ./scripts/compose.sh local logs -f web
#   ./scripts/compose.sh prod up -d --build      운영 기동
set -euo pipefail

ENV_NAME="${1:-}"
case "$ENV_NAME" in
  local|prod) shift ;;
  *) echo "usage: $0 <local|prod> <docker compose args...>" >&2; exit 1 ;;
esac

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ENV_FILE="$ROOT/.env.$ENV_NAME"
if [ ! -f "$ENV_FILE" ]; then
  echo "$ENV_FILE 이 없습니다. .env.$ENV_NAME.example 을 복사해서 값을 채우세요." >&2
  exit 1
fi

exec docker compose \
  --project-directory "$ROOT" \
  --env-file "$ENV_FILE" \
  -f "$ROOT/docker-compose.yml" \
  -f "$ROOT/docker-compose.$ENV_NAME.yml" \
  "$@"
