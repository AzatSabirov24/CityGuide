#!/bin/sh
# Один раз готовит новый сервер Ubuntu 24.04: Docker, файрвол, swap, папка /opt/cityguide.
# Запуск с компьютера: ssh root@IP 'sh -s' < deploy/setup-server.sh
set -eu
export DEBIAN_FRONTEND=noninteractive

apt-get update
apt-get install -y docker.io docker-compose-v2 rsync ufw
systemctl enable --now docker

# Снаружи нужны только SSH и HTTP(S): база и маршруты доступны лишь внутри Docker
ufw allow OpenSSH
ufw allow 80/tcp
ufw allow 443
ufw --force enable

# Запас памяти на случай пиков (импорт городов, сборка образа)
if [ ! -f /swapfile ]; then
  fallocate -l 2G /swapfile
  chmod 600 /swapfile
  mkswap /swapfile
  swapon /swapfile
  echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi

mkdir -p /opt/cityguide/routing
docker compose version
echo "Сервер готов. Дальше создайте /opt/cityguide/.env по образцу deploy/env.example"
