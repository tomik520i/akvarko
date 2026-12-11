#!/usr/bin/env bash
# Vydání nové verze appky ke stažení na webu.
#   1) zvyš versionCode/versionName v android/app/build.gradle.kts
#   2) napiš změny do server/release-notes.txt (co řádek, to bod) a anglicky do server/release-notes.en.txt
#   3) bash server/release.sh   (sestaví podepsané APK a nahraje ho na server)
set -euo pipefail

# cíl nasazení (uživatel@server) – v souboru server/.deploy.env (není v gitu), např. AKV_HOST=uzivatel@192.168.1.10
[ -f "$(dirname "$0")/.deploy.env" ] && . "$(dirname "$0")/.deploy.env"
HOST="${AKV_HOST:?Nastav AKV_HOST v server/.deploy.env (např. AKV_HOST=uzivatel@server)}"
REMOTE_DIR="/var/www/html/akvarko/download"
DIR="$(cd "$(dirname "$0")" && pwd)"
ANDROID="$DIR/../android"

CODE=$(grep -oE 'versionCode = [0-9]+' "$ANDROID/app/build.gradle.kts" | grep -oE '[0-9]+')
NAME=$(grep -oE 'versionName = "[^"]+"' "$ANDROID/app/build.gradle.kts" | cut -d'"' -f2)
[ -f "$ANDROID/keystore.properties" ] || { echo "!! chybí android/keystore.properties (podpisový klíč)"; exit 1; }

if [ "${SKIP_BUILD:-0}" != "1" ]; then
  echo "== sestavuji release $NAME ($CODE)"
  (cd "$ANDROID" && GRADLE_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT" ./gradlew assembleRelease --console=plain -q)
fi

APK="$ANDROID/app/build/outputs/apk/release/app-release.apk"
FILE="akvarko-$NAME.apk"
SHA=$(sha256sum "$APK" | cut -d' ' -f1)
SIZE=$(python -c "import os,sys;print(round(os.path.getsize(sys.argv[1])/1048576,1))" "$APK")
DATE=$(date +%-d.\ %-m.\ %Y)
JSON=$(python - "$CODE" "$NAME" "$FILE" "$DATE" "$SIZE" "$SHA" "$DIR/release-notes.txt" "$DIR/release-notes.en.txt" <<'PY'
import json, os, sys
code, name, file, date, size, sha, notes, notes_en = sys.argv[1:9]
read = lambda p: [l.strip() for l in open(p, encoding="utf-8") if l.strip()] if os.path.exists(p) else []
print(json.dumps({
    "versionCode": int(code), "versionName": name,
    "apk": "https://opicebot.cz/akvarko/download/" + file,
    "date": date, "sizeMb": float(size), "sha256": sha,
    "changelog": read(notes), "changelogEn": read(notes_en),
}, ensure_ascii=True, indent=1))
PY
)

echo "== nahrávám $FILE ($SIZE MB)"
ssh "$HOST" "mkdir -p '$REMOTE_DIR'"
scp -q "$APK" "$HOST:$REMOTE_DIR/$FILE"
printf '%s\n' "$JSON" | ssh "$HOST" "cat > '$REMOTE_DIR/version.json.tmp' && mv '$REMOTE_DIR/version.json.tmp' '$REMOTE_DIR/version.json' && chmod 644 '$REMOTE_DIR'/* && chmod 755 '$REMOTE_DIR'"
echo "== hotovo: https://opicebot.cz/akvarko/stazeni"
