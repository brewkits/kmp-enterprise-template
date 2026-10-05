#!/usr/bin/env bash
# Puts composeApp/google-services.json in place for CI builds (it is gitignored).
# Uses the real file from the GOOGLE_SERVICES_BASE64 secret when it exists; otherwise a
# placeholder with fake ids, so CI can compile, lint and test without Firebase credentials.
# The placeholder must never reach a store build: deploy.yml does not use this script.
set -euo pipefail
target="composeApp/google-services.json"
if [ -n "${GOOGLE_SERVICES_BASE64:-}" ]; then
  printf '%s' "$GOOGLE_SERVICES_BASE64" | base64 --decode > "$target"
  echo "google-services.json: from secret"
else
  cp .github/ci/google-services.placeholder.json "$target"
  echo "google-services.json: CI placeholder (no GOOGLE_SERVICES_BASE64 secret)"
fi
