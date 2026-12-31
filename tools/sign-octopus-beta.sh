#!/usr/bin/env bash
# Sign only the isolated Beta on a trusted machine. Never supply signing secrets to CI.
set -euo pipefail
umask 077
if [[ $# != 4 ]]; then
  echo "Usage: bash $0 unsigned.apk keystore.p12 password-file output.apk" >&2
  exit 2
fi
expected=3dd3f947e8a92830a4a7d788752eb0f91235cef496fe17e002d98e3c22865dd5
[[ ! -e "$4" ]] || { echo 'Output already exists' >&2; exit 1; }
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
aapt dump badging "$1" > "$tmp/info"
head -1 "$tmp/info" | grep -F "package: name='helium314.keyboard.octopusbeta' "
grep -F "application-label:'Octopus Beta'" "$tmp/info"
if apksigner verify "$1" >/dev/null 2>&1; then echo 'Expected unsigned input'; exit 1; fi
keytool -exportcert -keystore "$2" -storepass:file "$3" -alias octopusbeta > "$tmp/cert"
actual=$(openssl dgst -sha256 -r "$tmp/cert" | awk '{print $1}')
[[ "$actual" == "$expected" ]] || { echo 'Incorrect signing certificate'; exit 1; }
zipalign -f -p 4 "$1" "$tmp/aligned.apk"
apksigner sign --ks "$2" --ks-key-alias octopusbeta --ks-pass "file:$3" --key-pass "file:$3" --out "$tmp/signed.apk" "$tmp/aligned.apk"
apksigner verify --verbose --print-certs "$tmp/signed.apk" > "$tmp/result"
cat "$tmp/result"
[[ $(awk '/^Signer #[0-9]+ certificate SHA-256 digest:/ {print $NF}' "$tmp/result") == "$expected" ]]
zipalign -c -p 4 "$tmp/signed.apk"
cp "$tmp/signed.apk" "$4"
