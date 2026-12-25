#!/bin/sh
# Выкладывает бэкенд и сайт на сервер: собирает их, копирует файлы и перезапускает контейнеры.
#   deploy/deploy.sh            — после правок в server/, core/ или app/
#   deploy/deploy.sh --routing  — ещё и карту маршрутов (после routing/build.sh)
# Сервер берётся из DEPLOY_HOST=root@IP или из такой же строки в local.properties.
set -eu
cd "$(dirname "$0")/.."

# На сервер попадает только проверенный код: main, без локальных правок, как на GitHub
[ "$(git branch --show-current)" = main ] || { echo "Выкладываем только из main: git switch main" >&2; exit 1; }
[ -z "$(git status --porcelain)" ] || { echo "Есть незакоммиченные изменения:" >&2; git status --short >&2; exit 1; }
git fetch -q origin main
[ "$(git rev-parse HEAD)" = "$(git rev-parse FETCH_HEAD)" ] || {
  echo "Локальный main отличается от GitHub: сделайте git pull, а свои коммиты проведите через PR" >&2
  exit 1
}

HOST=${DEPLOY_HOST:-$(sed -n 's/^DEPLOY_HOST=//p' local.properties 2>/dev/null | tr -d '[:space:]')}
[ -n "$HOST" ] || { echo "Укажите сервер: DEPLOY_HOST=root@IP в local.properties или в окружении" >&2; exit 1; }
DIR=/opt/cityguide

ssh "$HOST" "test -f $DIR/.env" || {
  echo "На сервере нет $DIR/.env: создайте его по образцу deploy/env.example" >&2
  exit 1
}

DOMAIN=$(ssh "$HOST" "sed -n 's/^DOMAIN=//p' $DIR/.env" | tr -d '[:space:]')
[ -n "$DOMAIN" ] || { echo "В $DIR/.env на сервере не задан DOMAIN" >&2; exit 1; }

echo "Собираем сервер и сайт..."
# Сайт ходит в API на своём же адресе. Сборка с запасным JS-вариантом для браузеров без нового Wasm
SERVER_URL="https://$DOMAIN" ./gradlew -q :server:buildFatJar :app:webApp:composeCompatibilityBrowserDistribution
rsync -az deploy/Dockerfile deploy/docker-compose.yml deploy/Caddyfile "$HOST:$DIR/"
rsync -az server/build/libs/server-all.jar "$HOST:$DIR/server.jar"
rsync -az --delete-after --exclude '*.map' app/webApp/build/dist/composeWebCompatibility/productionExecutable/ "$HOST:$DIR/site/"

ROUTING=${1:-}
if [ "$ROUTING" != "--routing" ] && ! ssh "$HOST" "test -f $DIR/routing/city.osrm.properties"; then
  ROUTING=--routing # первая выкладка: карты на сервере ещё нет
fi
if [ "$ROUTING" = "--routing" ]; then
  [ -f routing/data/city.osrm.properties ] || { echo "Нет карты маршрутов: сначала routing/build.sh" >&2; exit 1; }
  echo "Копируем карту маршрутов..."
  # Исходные дороги (city.osm) серверу не нужны
  rsync -az --delete --exclude 'city.osm*' routing/data/ "$HOST:$DIR/routing/"
fi

echo "Перезапускаем контейнеры..."
ssh "$HOST" "cd $DIR && docker compose up -d --build --remove-orphans"
[ "$ROUTING" = "--routing" ] && ssh "$HOST" "cd $DIR && docker compose restart routing"

# Сервер отвечает изнутри Docker-сети, значит запустился; HTTPS проверяем отдельно
ssh "$HOST" "cd $DIR && for i in \$(seq 1 60); do
  docker compose exec -T caddy wget -qO- http://server:8080/ >/dev/null 2>&1 && exit 0; sleep 2
done; docker compose logs --tail 40 server; exit 1"
echo "Готово: https://$DOMAIN"
curl -fsS -m 30 "https://$DOMAIN/cities" && echo && curl -fsS -m 30 -o /dev/null "https://$DOMAIN/webApp.js" || echo "HTTPS пока не отвечает: проверьте DNS домена и docker compose logs caddy" >&2
