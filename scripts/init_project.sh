#!/usr/bin/env bash
# Renames this template: package, source directories, Gradle project name and Android app name.
# Works on macOS and Linux. Run once, on a clean checkout:
#   ./scripts/init_project.sh "My App" com.example.myapp
set -euo pipefail

OLD_PKG="com.kmp.base"
OLD_PATH="com/kmp/base"

usage() {
    echo "Usage: $0 \"<App Name>\" <new.package.name>" >&2
    exit 1
}

[ $# -eq 2 ] || usage
NEW_NAME=$1
NEW_PKG=$2
[[ $NEW_NAME =~ ^[A-Za-z][A-Za-z0-9\ _-]*$ ]] || { echo "App name: letters, digits, spaces, _ and - only." >&2; usage; }
[[ $NEW_PKG =~ ^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$ ]] || { echo "Package: lower-case, dot-separated, e.g. com.example.app" >&2; usage; }
[[ $NEW_PKG != "$OLD_PKG"* ]] || { echo "Choose a package that does not start with $OLD_PKG." >&2; exit 1; }

cd "$(dirname "$0")/.."
if git rev-parse --is-inside-work-tree >/dev/null 2>&1 && [ -n "$(git status --porcelain)" ]; then
    echo "The working tree has uncommitted changes. Commit or stash them first." >&2
    exit 1
fi

NEW_PATH=${NEW_PKG//./\/}
PROJECT_NAME=$(printf '%s' "$NEW_NAME" | tr '[:upper:] -' '[:lower:]__')
PRUNE=(-name .git -o -name build -o -name .gradle -o -name .kotlin)

# Text files that mention the old package, in either dotted or path form.
matching_files() {
    grep -rIlF -e "$OLD_PKG" -e "$OLD_PATH" . \
        --exclude-dir=.git --exclude-dir=build --exclude-dir=.gradle --exclude-dir=.kotlin \
        --exclude=init_project.sh --exclude=local.properties || true
}

echo "Renaming to '$NEW_NAME' ($NEW_PKG)"

matching_files | while IFS= read -r file; do
    OLD_PKG="$OLD_PKG" NEW_PKG="$NEW_PKG" OLD_PATH="$OLD_PATH" NEW_PATH="$NEW_PATH" \
        perl -pi -e 's/\Q$ENV{OLD_PKG}\E/$ENV{NEW_PKG}/g; s/\Q$ENV{OLD_PATH}\E/$ENV{NEW_PATH}/g' "$file"
done

# Source directories, wherever they are (app, core, features, mini-apps, tools, benchmark).
find . \( "${PRUNE[@]}" \) -prune -o -type d -path "*/$OLD_PATH" -print | while IFS= read -r dir; do
    root=${dir%/"$OLD_PATH"}
    mkdir -p "$root/$NEW_PATH"
    find "$dir" -mindepth 1 -maxdepth 1 -exec mv {} "$root/$NEW_PATH/" \;
    rmdir "$dir"
    # Drop com/kmp and com only if the new package did not reuse them.
    rmdir "$root/com/kmp" "$root/com" 2>/dev/null || true
done

# Files and directories named after a class, such as Room's exported schemas.
find . -depth \( "${PRUNE[@]}" \) -prune -o -name "*$OLD_PKG*" -print | while IFS= read -r path; do
    name=$(basename "$path")
    mv "$path" "$(dirname "$path")/${name//"$OLD_PKG"/$NEW_PKG}"
done

PROJECT_NAME="$PROJECT_NAME" perl -pi -e 's/^rootProject\.name = ".*"/rootProject.name = "$ENV{PROJECT_NAME}"/' settings.gradle.kts
find androidApp/src -path '*/res/values*/strings.xml' -print | while IFS= read -r file; do
    NEW_NAME="$NEW_NAME" perl -pi -e 's|(<string name="app_name">)[^<]*(</string>)|$1$ENV{NEW_NAME}$2|' "$file"
done
# The iOS home-screen name, and the in-app name (login screen, logo) of the default brand.
for plist in iosApp/iosApp/Info.plist iosApp/QuickActionsWidget/Info.plist; do
    NEW_NAME="$NEW_NAME" perl -0pi -e 's|(<key>CFBundleDisplayName</key>\s*<string>)[^<]*(</string>)|$1$ENV{NEW_NAME}$2|' "$plist"
done
find . \( "${PRUNE[@]}" \) -prune -o -name Brand.kt -path '*/ui/theme/*' -print | while IFS= read -r file; do
    NEW_NAME="$NEW_NAME" perl -0pi -e 's|(val Tessly = Brand\(\s*id = "tessly",\s*name = )"[^"]*"|$1"$ENV{NEW_NAME}"|' "$file"
done

# A google-services.json for the old package would fail the build. A copy of the placeholder is
# recreated by Gradle; a real one has to be downloaded again for the new package.
config=androidApp/google-services.json
if [ -f "$config" ] && ! grep -qF "\"$NEW_PKG\"" "$config"; then
    mv "$config" "$config.old"
    echo "Moved $config to $config.old: it belongs to another package."
fi

left=$(matching_files)
if [ -n "$left" ] || [ -n "$(find . \( "${PRUNE[@]}" \) -prune -o -type d -path "*/$OLD_PATH" -print)" ]; then
    echo "Rename incomplete. Still referring to $OLD_PKG:" >&2
    echo "$left" >&2
    exit 1
fi

cat <<DONE
Renamed. Next:
  ./gradlew spotlessApply apiDump  # import order and .api entry order change with the package
  ./gradlew testAndroidHostTest
Still yours to change by hand:
  - backend URLs in core/network/.../Environment.kt (brewkits.dev), and the pinned hosts
    in composeApp/.../di/AppModule.kt (pinnedFor)
  - APP_STORE_ID in iosApp/Configuration/Config.xcconfig (the release lane reads the
    APPLE_APP_ID secret): production iOS builds refuse to start without it
  - the deep-link scheme "kmpbase" and the universal-link hosts kmpbase.com
    (DeepLinkRouter, AndroidManifest, iosApp/iosApp/Info.plist)
  - iOS product name and bundle id in iosApp/Configuration/Config.xcconfig
  - launcher icons, LICENSE/NOTICE, README
DONE
