#!/bin/bash

# 🚀 KMP Project Renamer & Bootstrapper
# Acted by Principal Software Architect (20 years exp)
# Usage: ./scripts/scaffold/rename_project.sh <new_package> <new_project_name>
# Example: ./scripts/scaffold/rename_project.sh com.startup.coolapp "Cool Startup App"

NEW_PACKAGE=$1
NEW_NAME=$2
OLD_PACKAGE="com.kmp.base"
OLD_NAME="KMP Alpha Research Base"

if [ -z "$NEW_PACKAGE" ] || [ -z "$NEW_NAME" ]; then
    echo "❌ Error: Missing arguments."
    echo "Usage: $0 <new_package> <new_project_name>"
    exit 1
fi

echo "🏗️  Starting Project Transformation: $OLD_NAME -> $NEW_NAME"
echo "📦 Package Change: $OLD_PACKAGE -> $NEW_PACKAGE"

# 1. CONTENT REPLACEMENT
# ------------------------------------------------------------------------------
echo "🔍 Replacing package strings in files..."
# Use LC_ALL=C to avoid 'illegal byte sequence' on macOS
find . -type f \( -name "*.kt" -o -name "*.kts" -o -name "*.xml" -o -name "*.md" -o -name "strings.xml" -o -name "*.pbxproj" -o -name "*.plist" \) \
    -not -path "*/build/*" \
    -not -path "*/.gradle/*" \
    -not -path "*/.git/*" \
    -exec sed -i '' "s/$OLD_PACKAGE/$NEW_PACKAGE/g" {} +

echo "🔍 Replacing project name strings..."
find . -type f \( -name "settings.gradle.kts" -o -name "README.md" -o -name "*.xml" \) \
    -not -path "*/build/*" \
    -exec sed -i '' "s/$OLD_NAME/$NEW_NAME/g" {} +

# 2. DIRECTORY RESTRUCTURING
# ------------------------------------------------------------------------------
echo "📂 Reorganizing directory structure..."

OLD_PATH=$(echo $OLD_PACKAGE | tr '.' '/')
NEW_PATH=$(echo $NEW_PACKAGE | tr '.' '/')

# Find all directories matching the old path and move them
# We do this from deepest to shallowest to avoid parent-moved errors
find . -type d -path "*src/*/kotlin/$OLD_PATH" | while read -r dir; do
    BASE_DIR=$(echo "$dir" | sed "s|kotlin/$OLD_PATH||")
    echo "   Moving $dir -> ${BASE_DIR}kotlin/$NEW_PATH"
    mkdir -p "${BASE_DIR}kotlin/$NEW_PATH"
    mv "$dir"/* "${BASE_DIR}kotlin/$NEW_PATH/"
    # Cleanup old empty parent directories
    # (Simplified: just remove the leaf; find -empty -delete can handle the rest later)
    rm -rf "$dir"
done

# 3. CLEANUP & FINALIZATION
# ------------------------------------------------------------------------------
echo "🧹 Cleaning up..."
# Remove empty folders left behind by the move
find . -type d -empty -not -path "*/.git/*" -delete

echo "✅ Transformation complete!"
echo "⚠️  IMPORTANT NEXT STEPS:"
echo "1. Sync Gradle manually in Android Studio / IntelliJ."
echo "2. Check 'composeApp/build.gradle.kts' for applicationId and namespace alignment."
echo "3. Update iOS 'Bundle Identifier' in Xcode if necessary (or search/replace in .pbxproj)."
echo "4. Run './gradlew clean' to clear stale generated code."
