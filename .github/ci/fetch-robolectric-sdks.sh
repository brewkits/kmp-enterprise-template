#!/usr/bin/env bash
# Downloads the Android SDK jars Robolectric runs the host tests on into ~/.m2, where Robolectric
# looks before it downloads anything itself. Its own downloader makes one attempt inside the test
# run, so a single refused request fails the test job.
#
# The builds are fixed by the Robolectric version. When it changes, update both lists from
# DefaultSdkProvider in the Robolectric sources; a build missing here is still downloaded by
# Robolectric itself during the tests.
set -euo pipefail

ROBOLECTRIC=4.17
# One per SDK level used by the tests: the default (ROBOLECTRIC_SDK) and every @Config(sdk = ...).
BUILDS=(
    8.0.0_r4-robolectric-r1-i7     # 26
    11-robolectric-6757853-i7      # 30
    13-robolectric-9030017-i7      # 33
    14-robolectric-10818077-i7     # 34
    15-robolectric-13954326-i7     # 35
)

if ! grep -q "^robolectric = \"$ROBOLECTRIC\"" gradle/libs.versions.toml; then
    echo "::warning file=.github/ci/fetch-robolectric-sdks.sh::Robolectric is no longer $ROBOLECTRIC; update the list of SDK builds."
fi

base=https://repo1.maven.org/maven2/org/robolectric/android-all-instrumented
dest="$HOME/.m2/repository/org/robolectric/android-all-instrumented"

sha512_of() { if command -v sha512sum >/dev/null; then sha512sum "$1"; else shasum -a 512 "$1"; fi | cut -d' ' -f1; }

fetch() {
    local build=$1 name="android-all-instrumented-$1" file
    mkdir -p "$dest/$build"
    cd "$dest/$build"
    for file in "$name.pom" "$name.jar"; do
        if [ -f "$file" ] && [ -f "$file.sha512" ] && [ "$(sha512_of "$file")" = "$(cut -d' ' -f1 "$file.sha512")" ]; then
            continue
        fi
        curl -fsSL --retry 6 --retry-all-errors --connect-timeout 20 -o "$file.sha512.part" "$base/$build/$file.sha512"
        curl -fsSL --retry 6 --retry-all-errors --connect-timeout 20 -o "$file.part" "$base/$build/$file"
        if [ "$(sha512_of "$file.part")" != "$(cut -d' ' -f1 "$file.sha512.part")" ]; then
            echo "Checksum mismatch: $file" >&2
            return 1
        fi
        mv "$file.sha512.part" "$file.sha512"
        mv "$file.part" "$file"
    done
    echo "ready: $build"
}

pids=()
for build in "${BUILDS[@]}"; do
    (fetch "$build") &
    pids+=($!)
done
status=0
for pid in "${pids[@]}"; do wait "$pid" || status=1; done
exit $status
