#!/usr/bin/env bash
# Installs the debug (demo backend) APK on the running emulator and runs every Maestro flow in e2e/.
#   ./gradlew :composeApp:assembleDebug && ./scripts/e2e.sh
set -euo pipefail

cd "$(dirname "$0")/.."
export MAESTRO_CLI_NO_ANALYTICS=1 MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED=true

adb install -r "$(ls composeApp/build/outputs/apk/debug/*.apk | head -1)"
"${MAESTRO:-maestro}" test --debug-output build/maestro e2e
