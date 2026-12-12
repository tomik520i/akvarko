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

echo "== databáze zemí podle IP (výchozí jazyk webu) – DB-IP Country Lite, CC BY 4.0"
# kopie z databáze shitmarketu na stejném serveru (ten ji pravidelně aktualizuje); když není, stáhne se přímo z db-ip.com
ssh "$HOST" 'set -e
  DST=/var/www/akvarko-private/geoip/country.mmdb
  SRC=/var/lib/shitmarket/geoip/dbip-country-lite.mmdb
  mkdir -p "$(dirname "$DST")"; chmod 755 "$(dirname "$DST")"
  if [ -r "$SRC" ] && [ "$SRC" -nt "$DST" ]; then
    cp "$SRC" "$DST.tmp" && chmod 644 "$DST.tmp" && mv "$DST.tmp" "$DST" && echo "   zkopírováno ze shitmarketu"
  elif [ ! -f "$DST" ] || [ -n "$(find "$DST" -mtime +40 2>/dev/null)" ]; then
    M=$(date +%Y-%m)
    if curl -fsSL -m 120 -o "$DST.gz" "https://download.db-ip.com/free/dbip-country-lite-$M.mmdb.gz"; then
      gunzip -f "$DST.gz" && chmod 644 "$DST" && echo "   staženo z db-ip.com ($M)"
    else
      rm -f "$DST.gz"; echo "   !! databázi zemí se nepodařilo získat – jazyk se pozná podle prohlížeče"
    fi
  else
    echo "   aktuální"
  fi' || echo "!! databáze zemí: chyba"

echo "== migrace databáze"
cat "$DIR/sql/schema.sql" "$DIR/sql/species.sql" "$DIR/sql/tanks.sql" | ssh "$HOST" "php '$REMOTE_DIR/_lib/cli/migrate.php' -" || echo "!! migrace selhala (existuje databáze?)"

echo "== hotovo: https://opicebot.cz/akvarko/"
