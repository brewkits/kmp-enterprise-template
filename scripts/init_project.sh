#!/bin/bash

# KMP Project Initializer
# Usage: ./scripts/init_project.sh <new_project_name> <new_package_name>
# Example: ./scripts/init_project.sh MyAwesomeApp com.example.awesome

NEW_NAME=$1
NEW_PKG=$2

if [ -z "$NEW_NAME" ] || [ -z "$NEW_PKG" ]; then
    echo "Usage: ./scripts/init_project.sh <new_project_name> <new_package_name>"
    exit 1
fi

OLD_PKG="com.kmp.base"
OLD_NAME="KMP Base"

echo "🔄 Renaming project to $NEW_NAME with package $NEW_PKG"

# 1. Update project name in settings.gradle.kts
sed -i '' "s/rootProject.name = \"kmp_base\"/rootProject.name = \"$(echo $NEW_NAME | tr '[:upper:]' '[:lower:]')\"/g" settings.gradle.kts

# 2. Update package name in all files
# We use a simple find and replace for the package string
grep -rl "$OLD_PKG" . | xargs sed -i '' "s/$OLD_PKG/$NEW_PKG/g"

# 3. Rename directory structure for package names
# This is a bit more complex, we need to move directories
function rename_dirs() {
    local base_dir=$1
    local old_path=$(echo $OLD_PKG | tr '.' '/')
    local new_path=$(echo $NEW_PKG | tr '.' '/')
    
    find "$base_dir" -path "*/$old_path" -type d | while read dir; do
        local parent=$(dirname "$dir")
        local new_full_path="$parent/$new_path"
        mkdir -p "$new_full_path"
        mv "$dir"/* "$new_full_path/"
        rm -rf "$dir"
    done
}

echo "📂 Moving directories to match new package structure..."
rename_dirs "composeApp/src"
rename_dirs "core"
rename_dirs "feature"

echo "✅ Project initialized successfully!"
echo "Note: You may need to manually update some strings in build.gradle.kts or AppBuildConfig.kt if they don't match the standard package pattern."
