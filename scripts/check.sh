#!/bin/bash

# Industrial quality check for KMP v1.0.0-GOLD
#
# -e  : abort on the first failing command. Without it this script ran every step
#       regardless of outcome and still printed "All checks passed" at the end, which
#       made the whole local gate decorative.
# -u  : treat unset variables as an error.
# -o pipefail : a failure anywhere in a pipeline fails the pipeline, so `gradlew ... | tee`
#       cannot mask a failed build.
set -euo pipefail

echo "🚀 Starting Quality Gate Check (v1.0.0-GOLD)..."

# 1. Formatting & Code Style (Fastest)
echo "🔍 Checking Code Style..."
./gradlew :androidApp:lintDebug -PquietPeriod=true

# 1b. Static Analysis — custom MVI rules (detects blocking calls in execute { })
echo "🔬 Running Detekt..."
./gradlew detekt

# 2. Security Scan (Fast)
# Note: Requires OSV-Scanner installed locally: https://github.com/google/osv-scanner
if command -v osv-scanner &> /dev/null
then
    echo "🛡️  Scanning for Vulnerabilities..."
    if ! osv-scanner --recursive ./; then
        echo "❌ Vulnerabilities found! Review output above before pushing."
        exit 1
    fi
else
    echo "⚠️  OSV-Scanner not found. Skipping security scan. (Install via: brew install osv-scanner)"
fi

# 3. Unit Tests (Parallel)
echo "🧪 Running Tests..."
./gradlew testAndroidHostTest --parallel

# 4. Coverage (Optional)
if [[ "${1:-}" == "--full" ]]; then
    echo "📊 [Android/KMP] Generating coverage report & enforcing thresholds..."
    ./gradlew koverXmlReport koverHtmlReport koverVerify
    echo "📂 HTML: build/reports/kover/html/index.html"

    # iOS Swift layer coverage (requires iosAppTests target — see CODE_COVERAGE_GUIDE.md)
    if [[ "$(uname)" == "Darwin" ]]; then
        echo "📊 [iOS Swift] Running iOS coverage check..."
        ./scripts/ios_coverage_check.sh --report-only || true
    else
        echo "⚠️  iOS coverage skipped (requires macOS)"
    fi
fi

# 5. Technical Debt Scan (Safe)
# TECHNICAL_DEBT.md is tracked, so the generated listing goes to build/ instead.
echo "📝 Collecting TODOs..."
mkdir -p build
# Use grep with --exclude-dir to avoid infinite loops and scanning binary/build folders
# `|| true`: grep exits 1 when it finds no matches, which under `set -e` would abort the
# script precisely when the codebase is clean. Zero TODOs is a success, not a failure.
grep -r "TODO" . \
    --exclude-dir={.git,.gradle,.kotlin,build,bin,iosApp/build} \
    --exclude="TECHNICAL_DEBT.md" \
    --exclude="*.hprof" \
    > build/todo-report.txt 2>/dev/null || true
echo "✅ Done. See build/todo-report.txt for details."

echo "✅ All checks passed! You are ready to push."
