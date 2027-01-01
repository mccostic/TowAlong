#!/usr/bin/env bash
# Builds the Android feature release and hands it to testers through Firebase App Distribution.
# Needs the Firebase CLI, signed in: npm install -g firebase-tools && firebase login
# and your release key, named in keystore.properties: see docs/firebase-setup.md.
#
#   scripts/distribute-android.sh                     to the "testers" group, noting the latest commits
#   scripts/distribute-android.sh "What to try"       with your own note
#   GROUPS_TO=friends scripts/distribute-android.sh   to another group
set -euo pipefail
cd "$(dirname "$0")/.."

# Not GROUPS, which bash keeps for the person's user groups.
group="${GROUPS_TO:-testers}"
notes="${1:-$(git log -5 --no-merges --pretty='- %s')}"
config=androidApp/google-services.json

command -v firebase >/dev/null || { echo "Install the Firebase CLI first: npm install -g firebase-tools" >&2; exit 1; }
[ -f "$config" ] || { echo "$config is missing, so the app would only run in demo mode." >&2; exit 1; }
provider=$(sed -n 's/^towalong.mapProvider=//p' gradle.properties)
if [ "$provider" = google ]; then key=GOOGLE_MAPS_API_KEY; else key=MAPBOX_ACCESS_TOKEN; fi
[ -n "${!key:-}" ] || grep -q "^$key *=." local.properties 2>/dev/null || { echo "$key is not set, so there would be no map: run scripts/setup-keys.sh." >&2; exit 1; }
[ -f keystore.properties ] || { echo "keystore.properties is missing: see 'Sending test builds' in docs/firebase-setup.md." >&2; exit 1; }

# The app's Firebase ID, read from its own settings.
app_id=$(sed -n 's/.*"mobilesdk_app_id": *"\([^"]*\)".*/\1/p' "$config" | head -1)
project=$(sed -n 's/.*"project_id": *"\([^"]*\)".*/\1/p' "$config" | head -1)

./gradlew :androidApp:assembleFeatureRelease

# The name and number the build gave itself (see version.properties).
out=androidApp/build/outputs/apk/feature/release
version=$(sed -n 's/.*"versionName": *"\([^"]*\)".*/\1/p' "$out/output-metadata.json")
code=$(sed -n 's/.*"versionCode": *\([0-9]*\).*/\1/p' "$out/output-metadata.json")
label="Build: $version($code)"
echo "$label"

firebase appdistribution:distribute "$out/androidApp-feature-release.apk" \
  --project "$project" --app "$app_id" --groups "$group" --release-notes "$label"$'\n'"$notes"
