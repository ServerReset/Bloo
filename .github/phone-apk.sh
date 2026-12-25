#!/usr/bin/env bash
# The phone's own download: Bloo.apk without the x86_64 native libraries (only Chromebooks and emulators run those), signed with the
# same key and gzipped. Native libraries sit uncompressed in an APK so Android can map them straight from it, which makes the file
# large to fetch; gzip takes that back for the transfer, and the updater unpacks it before installing (UpdateApi.downloadApk).
# Bloo.apk itself stays complete: older versions, Chromebooks and people downloading by hand use it.
#   .github/phone-apk.sh Bloo.apk out/Bloo-arm64-v8a.apk.gz
# Signs with BLOO_UPLOAD_* from the environment, as the build does.
set -euo pipefail
in=$1; out=$2
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:?}}
tools=$(ls -d "$sdk"/build-tools/* | sort -V | tail -1)
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
cp "$in" "$tmp/a.apk"
zip -q -d "$tmp/a.apk" 'lib/x86_64/*' 'META-INF/*.SF' 'META-INF/*.RSA' 'META-INF/*.EC' 'META-INF/MANIFEST.MF' || [ $? = 12 ]
"$tools/zipalign" -P 16 -f 4 "$tmp/a.apk" "$tmp/b.apk"
"$tools/apksigner" sign --ks "$BLOO_UPLOAD_STORE_FILE" --ks-pass env:BLOO_UPLOAD_STORE_PASSWORD \
  --ks-key-alias "$BLOO_UPLOAD_KEY_ALIAS" --key-pass env:BLOO_UPLOAD_KEY_PASSWORD "$tmp/b.apk"
# Never publish a file phones cannot install over what they have: same signer, right ABI, still aligned.
# The fingerprint alone: the words around it change with the signature scheme and the tool's version.
signer() { "$tools/apksigner" verify --print-certs "$1" | grep -i 'certificate SHA-256 digest' | grep -oE '[0-9a-f]{64}' | sort -u; }
want=$(signer "$in"); got=$(signer "$tmp/b.apk")
[ -n "$want" ] && [ "$want" = "$got" ] || { echo "signer differs from $in: want ${want:-none}, got ${got:-none}"; exit 1; }
"$tools/zipalign" -c -P 16 4 "$tmp/b.apk"
unzip -l "$tmp/b.apk" | grep -q 'lib/arm64-v8a/' && ! unzip -l "$tmp/b.apk" | grep -q 'lib/x86_64/'
mkdir -p "$(dirname "$out")"
gzip -9 -c "$tmp/b.apk" > "$out"
ls -l "$in" "$out"
