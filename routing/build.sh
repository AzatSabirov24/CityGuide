#!/bin/sh
# Готовит карту пеших маршрутов: скачивает дороги города из OpenStreetMap и обрабатывает их для OSRM.
# Запуск: routing/build.sh   Только пересчитать после правки профиля: routing/build.sh --no-download
# Другой город: AREA=юг,запад,север,восток routing/build.sh
#
# ponytail: одна карта на один город; вне её сервер сам переходит на публичный OSRM.
set -eu
cd "$(dirname "$0")"
AREA=${AREA:-43.038,76.773,43.394,77.152} # Алматы, как в таблице cities
IMAGE=ghcr.io/project-osrm/osrm-backend:v6.0.0
mkdir -p data

if [ "${1:-}" != "--no-download" ] || [ ! -s data/city.osm ]; then
  echo "Скачиваем дороги..."
  # Публичный Overpass часто перегружен, поэтому несколько попыток. Старую карту меняем только на готовую
  curl -fsS --retry 5 --retry-delay 15 --retry-all-errors -A 'CityGuide-pet-project/0.1' -o data/city.osm.new \
    https://overpass-api.de/api/interpreter --data-urlencode \
    "data=[out:xml][timeout:120];way[highway]($AREA)->.w;node(w.w);out body;.w out body;"
  # При нехватке времени Overpass отвечает 200 и пишет ошибку внутри файла
  if grep -q '<remark>' data/city.osm.new || ! tail -c 20 data/city.osm.new | grep -q '</osm>'; then
    echo "Overpass вернул неполные данные, попробуйте позже" >&2
    exit 1
  fi
  mv data/city.osm.new data/city.osm
fi

osrm() { docker run --rm -v "$PWD/data:/data" -v "$PWD/foot-crossings.lua:/opt/foot-crossings.lua:ro" "$IMAGE" "$@"; }
osrm osrm-extract -p /opt/foot-crossings.lua /data/city.osm
osrm osrm-partition /data/city.osrm
osrm osrm-customize /data/city.osrm
echo "Готово. Запустить или обновить: docker compose up -d --force-recreate routing"
