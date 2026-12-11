#!/usr/bin/env bash
# Nasazení webu + API Akvárka na server .175
#   bash server/deploy.sh            -> nahraje web/akvarko do /var/www/html/akvarko a spustí migraci DB
set -euo pipefail

# cíl nasazení (uživatel@server) – v souboru server/.deploy.env (není v gitu), např. AKV_HOST=uzivatel@192.168.1.10
[ -f "$(dirname "$0")/.deploy.env" ] && . "$(dirname "$0")/.deploy.env"
HOST="${AKV_HOST:?Nastav AKV_HOST v server/.deploy.env (např. AKV_HOST=uzivatel@server)}"
REMOTE_DIR="/var/www/html/akvarko"
DIR="$(cd "$(dirname "$0")" && pwd)"

echo "== databáze druhů a fotky z appky -> web"
ASSETS="$DIR/../android/app/src/main/assets"
mkdir -p "$DIR/web/akvarko/media/species"
cp "$ASSETS/species.json" "$DIR/web/akvarko/media/species.json"
cp "$ASSETS"/species_img/* "$DIR/web/akvarko/media/species/"

echo "== kontrola syntaxe PHP na serveru a nahrání"
tar -C "$DIR/web" -czf - akvarko | ssh "$HOST" "set -e
  rm -rf /tmp/akv-deploy && mkdir -p /tmp/akv-deploy
  tar -C /tmp/akv-deploy -xzf -
  find /tmp/akv-deploy -name '*.php' -print0 | xargs -0 -n1 php -l | grep -v '^No syntax errors' || true
  mkdir -p '$REMOTE_DIR'
  cp -a /tmp/akv-deploy/akvarko/. '$REMOTE_DIR/'
  rm -rf /tmp/akv-deploy
  find '$REMOTE_DIR' -type d -exec chmod 755 {} +
  find '$REMOTE_DIR' -type f -exec chmod 644 {} +
"

echo "== migrace databáze"
ssh "$HOST" "php '$REMOTE_DIR/_lib/cli/migrate.php' -" < "$DIR/sql/schema.sql" || echo "!! migrace selhala (existuje databáze?)"

echo "== hotovo: https://opicebot.cz/akvarko/"
