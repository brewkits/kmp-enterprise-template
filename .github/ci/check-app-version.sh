#!/usr/bin/env bash
# The marketing version is written once, in gradle.properties. Xcode reads its own copy when the
# app is built without fastlane, so the copies must match.
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"

version=$(sed -n 's/^app\.version=//p' gradle.properties)
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo "app.version must be x.y.z, found '$version'"; exit 1; }

ios=$(sed -n 's/^MARKETING_VERSION=//p' iosApp/Configuration/Config.xcconfig)
[[ "$ios" == "$version" ]] || { echo "Config.xcconfig has MARKETING_VERSION=$ios, gradle.properties has $version"; exit 1; }

echo "App version $version on both platforms."
