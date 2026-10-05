#!/bin/bash
# =============================================================================
# iOS Code Coverage Gate
#
# Runs the iosAppTests target with Xcode's native code coverage instrumentation,
# extracts the coverage percentage via xcrun xccov, and fails if it falls below
# the configured threshold.
#
# Prerequisites:
#   - macOS with Xcode 15+ installed
#   - iosAppTests target added to the Xcode project (one-time Xcode setup)
#   - The shared scheme at xcshareddata/xcschemes/iosApp.xcscheme
#
# Usage:
#   ./scripts/ios_coverage_check.sh                  # default threshold = 70%
#   ./scripts/ios_coverage_check.sh --threshold 80   # custom threshold
#   ./scripts/ios_coverage_check.sh --report-only    # generate report, don't enforce
# =============================================================================

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
IOS_PROJECT="$PROJECT_ROOT/iosApp/iosApp.xcodeproj"
SCHEME="iosApp"
RESULTS_DIR="$PROJECT_ROOT/build/ios-coverage"
RESULT_BUNDLE="$RESULTS_DIR/TestResults.xcresult"
COVERAGE_JSON="$RESULTS_DIR/coverage.json"
COVERAGE_REPORT="$RESULTS_DIR/coverage_report.txt"

THRESHOLD=70
REPORT_ONLY=false

# ── Parse arguments ────────────────────────────────────────────────────────────
while [[ $# -gt 0 ]]; do
    case $1 in
        --threshold) THRESHOLD="$2"; shift 2 ;;
        --report-only) REPORT_ONLY=true; shift ;;
        *) echo "Unknown argument: $1"; exit 1 ;;
    esac
done

# ── Verify prerequisites ───────────────────────────────────────────────────────
if ! command -v xcodebuild &>/dev/null; then
    echo "❌ xcodebuild not found. This script requires macOS with Xcode installed."
    exit 1
fi

if ! command -v xcrun &>/dev/null; then
    echo "❌ xcrun not found. Install Xcode command line tools: xcode-select --install"
    exit 1
fi

mkdir -p "$RESULTS_DIR"

# ── Run tests with coverage ────────────────────────────────────────────────────
echo "🧪 Running iOS tests with code coverage..."
echo "   Project: $IOS_PROJECT"
echo "   Scheme:  $SCHEME"
echo "   Results: $RESULT_BUNDLE"
echo ""

# Clean old result bundle if exists (xcodebuild fails if path already exists)
rm -rf "$RESULT_BUNDLE"

xcodebuild test \
    -project "$IOS_PROJECT" \
    -scheme "$SCHEME" \
    -destination "id=$(xcrun simctl list devices available --json \
        | python3 -c "import json,sys; d=json.load(sys.stdin)['devices']; \
print(next(dev['udid'] for rt,devs in d.items() if 'iOS' in rt for dev in devs if dev['name'].startswith('iPhone')))")" \
    -enableCodeCoverage YES \
    -resultBundlePath "$RESULT_BUNDLE" \
    CODE_SIGNING_ALLOWED=NO \
    | xcpretty --color 2>/dev/null || true  # xcpretty is optional; raw output if missing

EXIT_CODE=${PIPESTATUS[0]}
if [[ $EXIT_CODE -ne 0 ]]; then
    echo "⚠️  xcodebuild exited with code $EXIT_CODE"
    echo "   Common causes:"
    echo "   1. No test target in project — add via Xcode: File → New → Target → Unit Testing Bundle"
    echo "   2. Simulator not available — run: xcrun simctl list devices"
    echo "   See doc/guides/CODE_COVERAGE_GUIDE.md for setup instructions."
    # Don't exit 1 here — allow report extraction to run even on partial failure
fi

# ── Extract coverage data ──────────────────────────────────────────────────────
# These two paths used to `exit 0`, which meant that when no tests ran — the normal state of
# this repo for a long time, because the project had no iosAppTests target at all — the script
# reported success. A coverage gate that cannot fail is worse than no gate, because it is
# quoted as evidence. Both now fail.
if [[ ! -d "$RESULT_BUNDLE" ]]; then
    echo "❌ No xcresult bundle found at $RESULT_BUNDLE"
    echo "   Tests did not run. Check that the iosAppTests target is in the scheme's Testables."
    exit 1
fi

echo "📊 Extracting coverage data from xcresult..."
xcrun xccov view --report --json "$RESULT_BUNDLE" > "$COVERAGE_JSON" 2>/dev/null || {
    echo "❌ Failed to extract coverage JSON. The xcresult contains no coverage data."
    echo "   Ensure the scheme has codeCoverageEnabled = YES."
    exit 1
}

# ── Parse and report ──────────────────────────────────────────────────────────
echo ""
echo "════════════════════════════════════════════════"
echo "  iOS Code Coverage Report"
echo "════════════════════════════════════════════════"

# Extract overall line coverage percentage using Python (pre-installed on macOS)
OVERALL_COVERAGE=$(python3 - <<EOF
import json, sys
try:
    with open("$COVERAGE_JSON") as f:
        data = json.load(f)
    # xccov JSON structure: data[0].lineCoverage (0.0–1.0)
    coverage = data.get("lineCoverage", 0.0)
    print(f"{coverage * 100:.1f}")
except Exception as e:
    print("0.0")
    print(f"Parse error: {e}", file=sys.stderr)
EOF
)

# Per-file breakdown
python3 - <<EOF | tee "$COVERAGE_REPORT"
import json, sys

with open("$COVERAGE_JSON") as f:
    data = json.load(f)

print(f"{'File':<55} {'Lines':>8} {'Covered':>8} {'%':>7}")
print("-" * 82)

targets = data.get("targets", [])
for target in targets:
    for file_data in target.get("files", []):
        name = file_data.get("name", "?")
        lines = file_data.get("executableLines", 0)
        covered = file_data.get("coveredLines", 0)
        pct = (covered / lines * 100) if lines > 0 else 0.0
        flag = "⚠️ " if pct < $THRESHOLD else "✅"
        print(f"{flag} {name:<53} {lines:>8} {covered:>8} {pct:>6.1f}%")

print("-" * 82)
overall = data.get("lineCoverage", 0.0) * 100
print(f"{'TOTAL':<55} {overall:>6.1f}%")
EOF

echo ""
echo "Overall iOS line coverage: ${OVERALL_COVERAGE}%"
echo "Threshold:                 ${THRESHOLD}%"
echo ""

# ── Enforce threshold ──────────────────────────────────────────────────────────
if [[ "$REPORT_ONLY" == "true" ]]; then
    echo "ℹ️  Report-only mode — threshold not enforced."
    echo "📂 Coverage report: $COVERAGE_REPORT"
    exit 0
fi

PASS=$(python3 -c "print('yes' if float('${OVERALL_COVERAGE}') >= $THRESHOLD else 'no')")
if [[ "$PASS" == "yes" ]]; then
    echo "✅ iOS coverage gate PASSED (${OVERALL_COVERAGE}% >= ${THRESHOLD}%)"
    echo "📂 HTML report: open $RESULT_BUNDLE in Xcode for interactive view"
    exit 0
else
    echo "❌ iOS coverage gate FAILED (${OVERALL_COVERAGE}% < ${THRESHOLD}%)"
    echo ""
    echo "   Steps to fix:"
    echo "   1. Open the coverage report:  open $RESULT_BUNDLE"
    echo "   2. Find the red/yellow files above and add XCTest cases for them"
    echo "   3. See doc/guides/CODE_COVERAGE_GUIDE.md — 'Adding iOS Tests' section"
    exit 1
fi
