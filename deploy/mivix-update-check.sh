#!/usr/bin/env bash
# Проверяет последний публичный GitHub Release и безопасно обновляет APK на VPS.
set -Eeuo pipefail

REPO="michmail/ant-calculator"
UPDATE_DIR="${MIVIX_UPDATE_DIR:-/var/www/proba/updates/mivix}"
API_URL="https://api.github.com/repos/${REPO}/releases/latest"
LOCK_FILE="/run/lock/mivix-update-check.lock"

exec 9>"$LOCK_FILE"
flock -n 9 || exit 0

command -v curl >/dev/null
command -v jq >/dev/null
command -v sha256sum >/dev/null
mkdir -p "$UPDATE_DIR"

WORK_DIR="$(mktemp -d "$UPDATE_DIR/.update.XXXXXX")"
cleanup() { rm -rf "$WORK_DIR"; }
trap cleanup EXIT

echo "[VI-MIX] Проверка GitHub Release..."
curl --fail --silent --show-error --location \
  --retry 3 --retry-delay 3 \
  -H "Accept: application/vnd.github+json" \
  -H "X-GitHub-Api-Version: 2022-11-28" \
  "$API_URL" -o "$WORK_DIR/release.json"

TAG="$(jq -er '.tag_name' "$WORK_DIR/release.json")"
[[ "$TAG" =~ ^mivix-v[0-9]+$ ]] || { echo "[VI-MIX] Неожиданный тег: $TAG" >&2; exit 1; }

JSON_URL="$(jq -er '.assets[] | select(.name == "latest.json") | .browser_download_url' "$WORK_DIR/release.json")"
curl --fail --silent --show-error --location --retry 3 "$JSON_URL" -o "$WORK_DIR/latest.json"

NEW_CODE="$(jq -er '.versionCode | numbers' "$WORK_DIR/latest.json")"
VERSION_NAME="$(jq -er '.versionName | strings' "$WORK_DIR/latest.json")"
APK_NAME="$(jq -er '.apk | strings' "$WORK_DIR/latest.json")"
EXPECTED_SHA="$(jq -er '.sha256 | strings' "$WORK_DIR/latest.json")"

[[ "$NEW_CODE" =~ ^[0-9]+$ ]] || { echo "[VI-MIX] Некорректный versionCode" >&2; exit 1; }
[[ "$VERSION_NAME" =~ ^1\.0\.([0-9]+)$ ]] || { echo "[VI-MIX] Некорректная версия приложения" >&2; exit 1; }
RELEASE_NUMBER="${BASH_REMATCH[1]}"
[[ "$TAG" == "mivix-v$RELEASE_NUMBER" ]] || { echo "[VI-MIX] Тег и версия приложения не совпадают" >&2; exit 1; }
[[ "$APK_NAME" =~ ^mivix-[A-Za-z0-9._-]+\.apk$ ]] || { echo "[VI-MIX] Некорректное имя APK" >&2; exit 1; }
[[ "$EXPECTED_SHA" =~ ^[a-fA-F0-9]{64}$ ]] || { echo "[VI-MIX] Некорректная SHA-256" >&2; exit 1; }

CURRENT_CODE=0
if [[ -f "$UPDATE_DIR/latest.json" ]]; then
  CURRENT_CODE="$(jq -er '.versionCode | numbers' "$UPDATE_DIR/latest.json")" || {
    echo "[VI-MIX] Текущий latest.json повреждён; ничего не меняю." >&2
    exit 1
  }
fi

if (( NEW_CODE <= CURRENT_CODE )); then
  echo "[VI-MIX] На сервере уже версия $CURRENT_CODE; GitHub: $NEW_CODE. Без изменений."
  exit 0
fi

APK_URL="$(jq -er --arg name "$APK_NAME" '.assets[] | select(.name == $name) | .browser_download_url' "$WORK_DIR/release.json")"
curl --fail --silent --show-error --location --retry 3 "$APK_URL" -o "$WORK_DIR/$APK_NAME"

ACTUAL_SHA="$(sha256sum "$WORK_DIR/$APK_NAME" | awk '{print $1}')"
[[ "${ACTUAL_SHA,,}" == "${EXPECTED_SHA,,}" ]] || {
  echo "[VI-MIX] SHA-256 не совпадает; действующая версия сохранена." >&2
  exit 1
}

if command -v apksigner >/dev/null 2>&1; then
  apksigner verify "$WORK_DIR/$APK_NAME"
fi

# Сначала полностью проверенный APK, затем атомарное переключение ссылки и метаданных.
install -m 0644 "$WORK_DIR/$APK_NAME" "$UPDATE_DIR/$APK_NAME"
ln -sfn "$APK_NAME" "$UPDATE_DIR/latest.apk.new"
mv -Tf "$UPDATE_DIR/latest.apk.new" "$UPDATE_DIR/latest.apk"
install -m 0644 "$WORK_DIR/latest.json" "$UPDATE_DIR/latest.json.new"
mv -f "$UPDATE_DIR/latest.json.new" "$UPDATE_DIR/latest.json"

find "$UPDATE_DIR" -maxdepth 1 -type f -name 'mivix-*.apk' ! -name "$APK_NAME" -delete
echo "[VI-MIX] Установлена версия $VERSION_NAME (versionCode $NEW_CODE)."
