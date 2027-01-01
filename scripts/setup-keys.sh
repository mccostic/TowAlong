#!/usr/bin/env bash
# Asks for the map keys once and puts them where builds on this computer read them: local.properties for Android
# and iosApp/Configuration/Secrets.xcconfig for iOS. Neither is committed. Enter on its own keeps what is there.
#
#   scripts/setup-keys.sh            this computer only
#   scripts/setup-keys.sh --github   also saves them as GitHub secrets for CI (needs: gh auth login)
set -euo pipefail
cd "$(dirname "$0")/.."

local_file=local.properties
ios_file=iosApp/Configuration/Secrets.xcconfig
old=androidApp/src/main/res/values

# The value of name $1 in file $2, if any.
saved() { [ -f "$2" ] && sed -n "s/^$1 *= *//p" "$2" | tail -1 || true; }
# The value of string $1 in an Android XML file $2, as earlier setups kept keys.
from_xml() { [ -f "$2" ] && sed -n "s/.*name=\"$1\"[^>]*>\([^<]*\)<.*/\1/p" "$2" | head -1 || true; }
# Sets name $1 to $2 in file $3, leaving its other lines alone.
put() {
  touch "$3"
  { grep -v "^$1 *=" "$3" || true; printf '%s=%s\n' "$1" "$2"; } > "$3.tmp"
  mv "$3.tmp" "$3"
}

for name in MAPBOX_ACCESS_TOKEN GOOGLE_MAPS_API_KEY GOOGLE_MAPS_SERVICES_KEY; do
  case "$name" in
    MAPBOX_ACCESS_TOKEN) xml=$(from_xml mapbox_access_token "$old/mapbox.xml") ;;
    GOOGLE_MAPS_API_KEY) xml=$(from_xml google_maps_api_key "$old/google_maps.xml") ;;
    *) xml=$(from_xml google_maps_services_key "$old/google_maps.xml") ;;
  esac
  current=$(saved "$name" "$local_file")
  current=${current:-$xml}
  hint="none yet"
  [ -n "$current" ] && hint="keep the one ending ${current: -4}"
  read -r -s -p "$name [$hint]: " value
  echo
  value=${value:-$current}
  [ -n "$value" ] || continue
  put "$name" "$value" "$local_file"
  put "$name" "$value" "$ios_file"
  if [ "${1:-}" = --github ]; then
    # CI has known the Mapbox token by this name from the start.
    secret=$name
    [ "$name" = MAPBOX_ACCESS_TOKEN ] && secret=MAPBOX_PUBLIC_TOKEN
    printf '%s' "$value" | gh secret set "$secret"
  fi
done

# Left beside local.properties, these would define the same strings twice and stop the build.
rm -f "$old/mapbox.xml" "$old/google_maps.xml"
echo "Done. Build as usual."
