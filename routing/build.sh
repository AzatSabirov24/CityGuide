#!/bin/sh
# Готовит карту пеших маршрутов: скачивает дороги города из OpenStreetMap и строит по ним тайлы Valhalla.
# Запуск: routing/build.sh   Только пересобрать из уже скачанных дорог: routing/build.sh --no-download
# Другой город: AREA=юг,запад,север,восток routing/build.sh
#
# ponytail: одна карта на один город; вне её сервер сам переходит на публичный Valhalla.
set -eu
cd "$(dirname "$0")"
AREA=${AREA:-43.038,76.773,43.394,77.152} # Алматы, как в таблице cities
# Та же версия — в docker-compose.yml и deploy/docker-compose.yml: тайлы читает только своя версия
IMAGE=ghcr.io/valhalla/valhalla:3.9.3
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

echo "Строим тайлы Valhalla..."
# Карта прежнего маршрутизатора (OSRM) больше не нужна
rm -f data/city.osrm*
# Valhalla читает только PBF, а Overpass отдаёт XML: переводим osmium, которого нет в образе
docker run --rm --user root -v "$PWD/data:/data" "$IMAGE" sh -euc '
  apt-get update -qq >/dev/null && apt-get install -y -qq osmium-tool >/dev/null
  osmium cat --overwrite /data/city.osm -o /data/city.osm.pbf
  rm -rf /data/valhalla_tiles /data/valhalla_tiles.tar
  # Без границ стран и часовых поясов: пешеходу они не нужны, а данных на них в несколько раз больше
  valhalla_build_config --mjolnir-tile-dir /data/valhalla_tiles --mjolnir-tile-extract /data/valhalla_tiles.tar \
    --mjolnir-admin "" --mjolnir-timezone "" --mjolnir-traffic-extract "" > /data/valhalla.json
  valhalla_build_tiles -c /data/valhalla.json /data/city.osm.pbf
  # Один архив вместо тысяч файлов: сервис открывает его быстрее
  valhalla_build_extract -c /data/valhalla.json -v
  rm -rf /data/valhalla_tiles /data/city.osm.pbf
  chmod -R a+rX /data
'
echo "Готово. Запустить или обновить: docker compose up -d --force-recreate routing"
