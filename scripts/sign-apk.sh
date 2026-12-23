#!/usr/bin/env bash
# Signiert eine APK mit dem HealthBuddy-Schlüssel: scripts/sign-apk.sh ein.apk aus.apk
# SIGNING_KEY hat die Form "passwort:base64(PKCS12)" und kommt aus dem gleichnamigen GitHub-Secret.
# signing-lineage.bin beweist Android den Wechsel vom alten Schlüssel (bis 12/2026), damit sich die
# neue Version über die alte installieren lässt und alle Daten bleiben. Die Datei ist nicht geheim.
set -euo pipefail
in=$1 out=$2
lineage=${SIGNING_LINEAGE:-$(dirname "$0")/../app/signing-lineage.bin}
if [ -z "${SIGNING_KEY:-}" ]; then
  echo "::error::Secret SIGNING_KEY fehlt (Settings > Secrets and variables > Actions)"
  exit 1
fi
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
export KEY_PASS=${SIGNING_KEY%%:*}
echo "::add-mask::$KEY_PASS"
printf '%s' "${SIGNING_KEY#*:}" | tr -d '[:space:]' | base64 -d > "$tmp/key.p12"
signer=${APKSIGNER:-$(ls -d "$ANDROID_HOME"/build-tools/*/apksigner | sort -V | tail -1)}
# minSdk ist 28: nur Signatur-Schema v3, das den Schlüsselwechsel kennt
"$signer" sign --ks "$tmp/key.p12" --ks-pass env:KEY_PASS --ks-key-alias healthbuddy \
  --lineage "$lineage" --min-sdk-version 28 --rotation-min-sdk-version 28 \
  --v1-signing-enabled false --v2-signing-enabled false --v3-signing-enabled true --v4-signing-enabled false \
  --out "$out" "$in"
"$signer" verify --min-sdk-version 28 --print-certs "$out"
