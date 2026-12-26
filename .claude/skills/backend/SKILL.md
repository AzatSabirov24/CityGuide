---
name: backend
description: Поднять локальный бэкенд CityGuide — запустить Docker Desktop, базу PostgreSQL/PostGIS через docker compose и Ktor-сервер на :8080. Также умеет остановить всё, показать статус и импортировать данные OSM. Используй, когда пользователь просит запустить/остановить сервер, базу, докер или бэкенд.
argument-hint: "[up | down | status | import [город] | restart]"
---

# Локальный бэкенд CityGuide

Аргумент: `$ARGUMENTS` (пусто = `up`). Все команды выполняй из корня репозитория.

## up (по умолчанию)

Выполняй шаги по порядку, каждый — только если он ещё не сделан.

1. **Docker Desktop.** Проверь `docker info >/dev/null 2>&1`.
   Если не отвечает — `open -a Docker`, затем жди до ~90 с:
   `for i in $(seq 1 45); do docker info >/dev/null 2>&1 && break; sleep 2; done`.
   Не поднялся — сообщи пользователю и остановись.
2. **База и маршруты.** Если нет `routing/data/valhalla_tiles.tar`, сначала `routing/build.sh` (около минуты).
   Затем `docker compose up -d --wait` (ждёт healthcheck контейнера `cityguide-db`; `cityguide-routing` — пешие маршруты Valhalla).
3. **Данные.** Проверь, есть ли города в БД:
   `docker exec cityguide-db psql -U cityguide -d cityguide -tAc "select count(*) from cities"`.
   Если таблицы нет или 0 строк — это свежая база: сначала нужен запуск сервера/миграций.
   Импорт OSM долгий — **не запускай его сам**, только предложи `/backend import`.
4. **Сервер.** Проверь, не занят ли порт: `lsof -nP -iTCP:8080 -sTCP:LISTEN`.
   - Уже слушает — сервер запущен, ничего не делай.
   - Иначе запусти `./gradlew :server:run` **через Bash с `run_in_background: true`**
     (это долгоживущий процесс, не жди его завершения).
   - Дождись готовности до ~3 мин:
     `for i in $(seq 1 90); do curl -s -o /dev/null http://localhost:8080/ && break; sleep 2; done`.
   - Если не поднялся — прочитай вывод фоновой задачи и покажи ошибку.
5. Итог одной-двумя строками: Docker ✓, БД ✓ (сколько городов), сервер на http://localhost:8080 ✓.

## down

1. Останови сервер: если он запущен как фоновая задача этой сессии — останови её (TaskStop);
   иначе найди PID через `lsof -nP -iTCP:8080 -sTCP:LISTEN -t` и сделай `kill <PID>`.
2. `docker compose down` (том `db-data` с данными **не удаляй**, никаких `-v`).
3. Docker Desktop не закрывай, если пользователь явно не попросил.

## restart

`down` (только сервер, база остаётся), затем шаг 4 из `up`.

## status

Без изменений, только проверки: `docker info`, `docker compose ps`, порт 8080, число городов и мест в БД.
Выведи коротко.

## import [город]

Убедись, что база поднята (шаги 1–2 из `up`), затем:
- без города: `./gradlew :server:importOsm`
- с городом: `IMPORT_CITY=<город> ./gradlew :server:importOsm`

Импорт может идти несколько минут — запускай с `run_in_background: true` и сообщи результат, когда завершится.

## Заметки

- Настройки БД — переменные `DB_URL`, `DB_USER`, `DB_PASSWORD`; дефолты совпадают с `docker-compose.yml`.
- Серверные тесты (`./gradlew :server:test`) используют Testcontainers — им нужен только запущенный Docker.
