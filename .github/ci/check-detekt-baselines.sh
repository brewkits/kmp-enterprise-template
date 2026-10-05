#!/usr/bin/env bash
# Ratchet: a change may remove entries from detekt-baseline.xml files but never add any.
#
# New violations already fail `./gradlew detekt`; the escape hatch is re-running
# `detektBaseline`, which silently files them under "accepted". This makes that visible:
# it fails when the change adds <ID> entries relative to the base ref.
#
#   .github/ci/check-detekt-baselines.sh <base-ref>     (CI passes the PR's base branch)
set -euo pipefail
base="${1:?usage: $0 <base ref>}"

added=$(git diff "$base" -- ':(glob)**/detekt-baseline.xml' | grep -E '^\+\s*<ID>' || true)
removed=$(git diff "$base" -- ':(glob)**/detekt-baseline.xml' | grep -cE '^-\s*<ID>' || true)

if [ -n "$added" ]; then
  echo "❌ Detekt baseline grew. New violations must be fixed, not baselined:"
  echo "$added"
  echo "If this is a deliberate, reviewed exception, explain it in the PR and get it approved."
  exit 1
fi
echo "✅ Detekt baselines did not grow (${removed} entr$( [ "$removed" = 1 ] && echo y || echo ies) removed)."
