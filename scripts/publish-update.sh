#!/usr/bin/env bash
# Stellt eine fertige Version für den Update-Knopf bereit (Release "app"): scripts/publish-update.sh HealthBuddy.apk
# Reihenfolge ist wichtig: erst die Dateien, dann version.json. So zeigt version.json nie ins Leere.
set -euo pipefail
apk=$1
code=$((100 + GITHUB_RUN_NUMBER))
name=$(sed -nE 's/.*versionName = "([^"]+)".*/\1/p' app/build.gradle.kts)
base="https://github.com/$GITHUB_REPOSITORY/releases/download/app"
gh release view app >/dev/null 2>&1 || gh release create app --title "HealthBuddy" --target "$GITHUB_SHA" \
  --notes "Die aktuelle fertige Version. Für ein neues Handy HealthBuddy.apk laden und öffnen, danach aktualisiert sich die App selbst."
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
if gh release download app -p version.json -D "$tmp/old" 2>/dev/null && [ "$(jq .code "$tmp/old/version.json")" -gt "$code" ]; then
  echo "Es liegt schon eine neuere Version bereit, nichts zu tun."
  exit 0
fi
cp "$apk" "$tmp/HealthBuddy.apk"
zip="HealthBuddy-$code.zip"
(cd "$tmp" && zip -9 -q "$zip" HealthBuddy.apk)
# NEUIGKEITEN.txt: erste Zeile kurz für die Startseite, danach je Zeile ein Punkt
grep -v '^#' NEUIGKEITEN.txt | sed '/^[[:space:]]*$/d' > "$tmp/news"
jq -n --argjson code "$code" --arg name "$name" --arg url "$base/$zip" \
  --arg sha "$(sha256sum "$tmp/$zip" | cut -d' ' -f1)" --argjson size "$(stat -c %s "$tmp/$zip")" \
  --argjson built "$(date +%s)000" --rawfile news "$tmp/news" \
  '($news | split("\n") | map(select(length > 0))) as $n |
   {code: $code, name: $name, url: $url, sha256: $sha, size: $size, builtAt: $built, title: ($n[0] // ""), notes: $n[1:]}' > "$tmp/version.json"
cat "$tmp/version.json"
gh release upload app "$tmp/$zip" "$tmp/HealthBuddy.apk" --clobber
gh release upload app "$tmp/version.json" --clobber
# die letzten zwei Versionen behalten, falls gerade jemand lädt
gh release view app --json assets -q '.assets[].name' | grep -E '^HealthBuddy-[0-9]+\.zip$' | sort -V | head -n -2 | while read -r old; do
  gh release delete-asset app "$old" --yes
done
