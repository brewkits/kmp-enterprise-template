#!/usr/bin/env bash
# Installs the debug (demo backend) APK on the running emulator and runs every Maestro flow in e2e/.
#   ./gradlew :composeApp:assembleDebug && ./scripts/e2e.sh
set -euo pipefail

cd "$(dirname "$0")/.."
export MAESTRO_CLI_NO_ANALYTICS=1 MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED=true

# A slow emulator raises "System UI isn't responding" dialogs that cover the app under test.
adb shell settings put global hide_error_dialogs 1
adb install -r "$(ls composeApp/build/outputs/apk/debug/*.apk | head -1)"
adb logcat -c
status=0
"${MAESTRO:-maestro}" test --debug-output build/maestro e2e || status=$?

# Hidden dialogs must not hide the app's own failures.
if adb logcat -d | grep -E "ANR in com\.kmp\.base|Process: com\.kmp\.base"; then
    echo "The app crashed or stopped responding during the flows." >&2
    status=1
fi
exit "$status"
