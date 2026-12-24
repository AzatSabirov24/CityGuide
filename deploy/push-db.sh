#!/bin/sh
# Переносит локальную базу (города, места, ID Google) на сервер и ЗАМЕНЯЕТ ею базу сервера.
# Нужен один раз после первой выкладки, чтобы не импортировать города заново.
#   deploy/push-db.sh
set -eu
cd "$(dirname "$0")/.."

HOST=${DEPLOY_HOST:-$(sed -n 's/^DEPLOY_HOST=//p' local.properties 2>/dev/null | tr -d '[:space:]')}
[ -n "$HOST" ] || { echo "Укажите сервер: DEPLOY_HOST=root@IP в local.properties или в окружении" >&2; exit 1; }
DIR=/opt/cityguide
DUMP=$(mktemp)
trap 'rm -f "$DUMP"' EXIT

printf "База на %s будет заменена локальной. Продолжить? [y/N] " "$HOST"
read -r answer
[ "$answer" = y ] || exit 1

docker exec cityguide-db pg_dump -U cityguide -d cityguide -Fc > "$DUMP"
echo "Копируем дамп ($(du -h "$DUMP" | cut -f1))..."
rsync -az "$DUMP" "$HOST:$DIR/db.dump"

# Пересоздаём базу целиком: так восстановление не спотыкается о PostGIS, созданный образом
ssh "$HOST" "cd $DIR && set -e
  docker compose stop server
  docker compose exec -T db dropdb -U cityguide --if-exists --force cityguide
  docker compose exec -T db createdb -U cityguide cityguide
  docker compose exec -T db pg_restore -U cityguide -d cityguide --no-owner < db.dump
  rm db.dump
  docker compose start server"
echo "Готово"
