#!/usr/bin/env bash
# Rejects "-assumenosideeffects ... { *; }" in any ProGuard/R8 rule file.
#
# Such a rule once made every minified build crash at launch (FirebaseInitProvider:
# "Dependency cycle detected: []"): the member wildcard also matches methods inherited from
# java.lang.Object such as equals/hashCode. CI only assembles the release APK and never launches
# it, so nothing else would catch a regression. List the exact methods to strip instead.
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"

hits=$(git ls-files '*.pro' | xargs grep -nE -- '^[[:space:]]*-assumenosideeffects[^{]*\{[[:space:]]*\*[[:space:]]*;' || true)
if [ -n "$hits" ]; then
  echo "❌ Wildcard -assumenosideeffects rule(s) found:"
  echo "$hits"
  exit 1
fi
echo "✅ No wildcard -assumenosideeffects rules."
