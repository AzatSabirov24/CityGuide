# Бэкенд и сайт на Hetzner

На одном сервере работают те же программы, что и локально, плюс Caddy для HTTPS:

| Что | Зачем |
|---|---|
| `db` | база PostgreSQL + PostGIS |
| `routing` | пешие маршруты (Valhalla) |
| `server` | Ktor-сервер |
| `caddy` | принимает HTTPS на 443, раздаёт сайт из `site/` и передаёт остальные запросы серверу; сам получает сертификат |

Снаружи открыты только порты 22, 80 и 443. Файлы на сервере лежат в `/opt/cityguide`.

Все команды выполняйте на своём компьютере из корня проекта, если не сказано иначе.

## Первый запуск

### 1. SSH-ключ

Если ключа ещё нет:

```bash
ssh-keygen -t ed25519
```

Публичный ключ понадобится на следующем шаге:

```bash
cat ~/.ssh/id_ed25519.pub
```

### 2. Сервер в Hetzner Cloud

В [console.hetzner.com](https://console.hetzner.com) → проект → **Add Server**:

- **Location:** любой (Хельсинки и Фалькенштейн — ближе к Казахстану, чем США).
- **Image:** Ubuntu 24.04.
- **Type:** Shared vCPU, 4 ГБ RAM: CAX11 (Arm) или CX23 (x86). Подойдут оба, все образы есть под обе архитектуры.
  Дешёвых тарифов может не быть в наличии в одной локации — попробуйте другую.
- **Networking:** оставьте публичный IPv4. Без него сервер не будет доступен из сетей без IPv6.
- **SSH keys:** добавьте ключ из шага 1.
- Остальное по умолчанию.

После создания запишите IP сервера, дальше он обозначен как `IP`.

### 3. Подготовить сервер

Ставит Docker, включает файрвол и swap:

```bash
ssh root@IP 'sh -s' < deploy/setup-server.sh
```

### 4. Адрес API

Нужно доменное имя: по голому IP сертификат не выдают.

- **Без домена:** используйте бесплатный `sslip.io`. Для IP `203.0.113.5` адрес будет `203-0-113-5.sslip.io`,
  ничего настраивать не нужно.
- **Свой домен:** у регистратора добавьте запись `A` для, например, `api.example.com` со значением `IP`.

### 5. Файл настроек на сервере

```bash
scp deploy/env.example root@IP:/opt/cityguide/.env
```

```bash
ssh root@IP nano /opt/cityguide/.env
```

Заполните `DOMAIN`, `DB_PASSWORD` (длинный случайный, например вывод `openssl rand -hex 24`) и при желании
`GOOGLE_PLACES_KEY`, `GOOGLE_TRANSLATE_KEY` и `HF_TOKEN` (токен Hugging Face для мест Foursquare,
нужно ещё согласиться с условиями на странице набора `foursquare/fsq-os-places`).
Сохранить в nano: Ctrl+O, Enter, выйти: Ctrl+X.

### 6. Адрес сервера для скриптов

Добавьте строку в `local.properties` в корне проекта (файла нет в git):

```properties
DEPLOY_HOST=root@IP
```

### 7. Выложить бэкенд

Карта маршрутов должна быть готова локально (`routing/build.sh`, см. [server/README.md](../server/README.md)).

```bash
deploy/deploy.sh
```

Скрипт собирает сервер и сайт, копирует их и карту маршрутов, запускает контейнеры и в конце печатает
список городов по HTTPS (на пустой базе — `[]`). Сайт открывается по адресу `https://DOMAIN`. Первый раз сертификат выдаётся до минуты.

### 8. Данные

База на сервере пустая. Проще всего перенести локальную, со всеми городами и местами:

```bash
deploy/push-db.sh
```

Скрипт спросит подтверждение: база на сервере **заменяется** локальной.

Или импортировать города прямо на сервере (несколько минут на город):

```bash
ssh root@IP 'cd /opt/cityguide && docker compose run --rm -e IMPORT_CITY=almaty server java -cp /app/server.jar com.ascoding.cityguide.osm.ImportOsmKt'
```

### 9. Приложение

Добавьте в `local.properties` адрес из `.env`:

```properties
SERVER_URL=https://203-0-113-5.sslip.io
```

и пересоберите приложения. Этот адрес используют только release-сборки, debug всегда ходит на локальный сервер:

| | Локальный сервер | Сервер из `SERVER_URL` |
|---|---|---|
| Android, Wear OS | debug | release |
| iOS | Debug | Release |
| Десктоп | запуск через Gradle | упакованное приложение (`runDistributable`, dmg, msi, deb) |
| Веб | открыт на `localhost` | открыт на любом другом адресе |

## Обновления

Сначала проверьте правки локально в своей ветке, затем слейте её в `main` через PR и выкладывайте:

```bash
git switch main && git pull && deploy/deploy.sh
```

`deploy.sh` откажется работать из другой ветки, с незакоммиченными изменениями или если `main` отличается от GitHub.

| Что изменилось | Что сделать |
|---|---|
| код в `server/`, `core/` или сайт (`app/`) | `deploy/deploy.sh` |
| карта маршрутов (`routing/build.sh`) | `deploy/deploy.sh --routing` |
| файлы в `deploy/` | `deploy/deploy.sh` |
| `.env` на сервере | `ssh root@IP 'cd /opt/cityguide && docker compose up -d'` |

## На сервере

Подключиться: `ssh root@IP`, затем `cd /opt/cityguide`.

- Что запущено: `docker compose ps`
- Логи сервера: `docker compose logs -f server` (выйти: Ctrl+C)
- Перезапустить всё: `docker compose restart`

**Не выполняйте `docker compose down -v`**: это удалит базу.

Резервная копия базы на свой компьютер:

```bash
ssh root@IP 'cd /opt/cityguide && docker compose exec -T db pg_dump -U cityguide -Fc cityguide' > cityguide.dump
```

## Если не работает

- **`deploy.sh` пишет, что HTTPS не отвечает** — проверьте, что домен указывает на IP (`ping DOMAIN`),
  и посмотрите `docker compose logs caddy`. Let's Encrypt проверяет домен через порт 80, он должен быть открыт.
- **Сервер перезапускается по кругу** — `docker compose logs server`; чаще всего неверный `DB_PASSWORD`
  после того, как база уже создана с другим паролем.
- **Пешие маршруты строит публичный Valhalla, а не свой** — `docker compose logs routing`; выложите карту: `deploy/deploy.sh --routing`.
