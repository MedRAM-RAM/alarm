#!/bin/bash
# Signs an APK with the key of Aurel Player and Aurel Server, so that the three apps carry one signature.
# Phones that already have this app, signed with its old OTA key, still take it as an update: the APK carries the old
# key's word that the new one replaces it (a signing lineage). Android 12 and older go on going by the old key, as
# Android advises: https://source.android.com/docs/security/features/apksigning/v3-1
set -euo pipefail

apk=$1
: "${AURELSERVER_KEYSTORE_PATH:?}" "${AURELSERVER_KEY_ALIAS:?}" "${AURELSERVER_KEYSTORE_PASSWORD:?}" "${AURELSERVER_KEY_PASSWORD:?}"
# What Aurel Server pins as the certificate of its player (gateway/PlayerLinkActivity.kt); it is public.
cert=${AUREL_CERT_SHA256:-345506c510e3e7c88c16c550b813d9f6265d1b300c556d5b4714ea14c20c5d69}
apksigner="$ANDROID_HOME/build-tools/36.0.0/apksigner"
old=(--ks "${OLD_KEYSTORE:-debug.keystore}" --ks-key-alias androiddebugkey --ks-pass pass:android)
new=(--ks "$AURELSERVER_KEYSTORE_PATH" --ks-key-alias "$AURELSERVER_KEY_ALIAS"
     --ks-pass env:AURELSERVER_KEYSTORE_PASSWORD --key-pass env:AURELSERVER_KEY_PASSWORD)

lineage=$(mktemp)
trap 'rm -f "$lineage"' EXIT
"$apksigner" rotate --out "$lineage" --old-signer "${old[@]}" --new-signer "${new[@]}"
"$apksigner" sign --lineage "$lineage" "${old[@]}" --next-signer "${new[@]}" "$apk"

seen=$("$apksigner" verify --print-certs "$apk")
echo "$seen" | grep -E "^Signer.*SHA-256"
if ! grep -qi "$cert" <<< "$seen"; then
  echo "::error::The APK does not carry the certificate of Aurel Server: check the AURELSERVER_* secrets."
  exit 1
fi
