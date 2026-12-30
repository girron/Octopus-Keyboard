#!/bin/bash
# Run with bash on the Mac. No network access unless --configure is given.
set -euo pipefail
umask 077
expected=36193424bf46d33241f3352cc52f464cdb8f1315070d32d896fe9c7be3f30760
repo=girron/Octopus-Keyboard
configure=no
if [[ ${1:-} == --configure ]]; then configure=yes; shift; fi
keytool -help >/dev/null 2>&1 || { echo "A JDK with keytool is required."; exit 2; }
fingerprint() {
  keytool -exportcert -keystore "$1" -alias androiddebugkey -storepass:env STOREPASS 2>/dev/null | shasum -a 256 | awk '{print $1}'
}
export STOREPASS=android
if [[ $# == 0 ]]; then
  set -- "$HOME/.android" "$HOME/Documents" "$HOME/Downloads" "$HOME/Desktop" "$HOME/AndroidStudioProjects"
fi
found=
while IFS= read -r -d '' file; do
  actual=$(fingerprint "$file") || continue
  if [[ "$actual" == "$expected" ]]; then
    found=$file
    break
  fi
done < <(for path in "$@"; do
  if [[ -f "$path" ]]; then printf '%s\0' "$path"
  elif [[ -d "$path" ]]; then
    find "$path" -type f \( -iname '*.keystore' -o -iname '*.jks' -o -iname '*.p12' -o -iname '*.pfx' -o -iname 'debug.keystore.*' \) -print0
  fi
done)
if [[ -z "$found" ]]; then
  echo "No Octopus26 match in the accessible paths using the original Android debug credentials. No files changed."
  exit 1
fi
printf 'Matched October certificate in %s\n' "$found"
dir=$(mktemp -d "$HOME/Octopus26-backup.XXXXXXXX")
export BACKUP_PASS=$(openssl rand -hex 24)
printf '%s\n' "$BACKUP_PASS" > "$dir/password.txt"
keytool -importkeystore -noprompt -srckeystore "$found" -srcstorepass:env STOREPASS \
  -srckeypass:env STOREPASS -srcalias androiddebugkey -destkeystore "$dir/octopus26.p12" \
  -deststoretype PKCS12 -deststorepass:env BACKUP_PASS -destkeypass:env BACKUP_PASS
export STOREPASS="$BACKUP_PASS"
[[ $(fingerprint "$dir/octopus26.p12") == "$expected" ]]
keytool -certreq -alias androiddebugkey -keystore "$dir/octopus26.p12" -storepass:env STOREPASS -file "$dir/check.csr"
openssl req -in "$dir/check.csr" -verify -noout
rm "$dir/check.csr"
unset BACKUP_PASS STOREPASS
echo "Verified backup in $dir. Move password.txt to your password manager and save octopus26.p12 separately."
if [[ "$configure" == yes ]]; then
  # Transfer only the matching entry. Never upload unrelated keys in the source file.
  work=$(mktemp -d)
  trap 'rm -f "$work/octopus.jks"; rmdir "$work"' EXIT
  keytool -importkeystore -noprompt -srckeystore "$found" -srcstorepass android \
    -srckeypass android -srcalias androiddebugkey -destkeystore "$work/octopus.jks" \
    -deststoretype JKS -deststorepass android -destkeypass android
  export STOREPASS=android
  [[ $(fingerprint "$work/octopus.jks") == "$expected" ]]
  base64 < "$work/octopus.jks" | tr -d '\n' | gh secret set OCTOPUS26_KEYSTORE_B64 --repo "$repo"
  echo "Configured the Octopus26 Actions secret for $repo."
fi
