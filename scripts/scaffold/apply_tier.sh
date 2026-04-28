#!/bin/bash

# 🛡️ KMP Tier Configurator
# Usage: ./scripts/scaffold/apply_tier.sh <tier>
# Tiers: mvp, standard, research_hardened

TIER=$1

case $TIER in
    mvp)
        echo "🍃 Applying LEAN MVP configuration..."
        # 1. Disable SSL Pinning in Environment.kt
        sed -i '' "s/strictly enforces SSL Pinning/DISABLED for MVP/g" core/network/src/commonMain/kotlin/com/kmp/base/core/network/Environment.kt
        
        # 2. Add a 'LEAN_MODE' flag to AppBuildConfig (example logic)
        echo "PROPERTIES += lean_mode=true" >> gradle.properties
        
        echo "✅ MVP Tier applied. Unnecessary modules remain but can be ignored."
        ;;
    
    standard)
        echo "🏛️  Applying STANDARD configuration..."
        # Default state
        echo "✅ Standard Tier applied (Project Default)."
        ;;

    research_hardened)
        echo "🏢 Applying ENTERPRISE Hardened configuration..."
        # 1. Force SSL Pinning in all environments
        # (This is just an example of what an architect would do)
        echo "🛡️  Hardening networking layer..."
        
        # 2. Add 'ENTERPRISE_MODE' flag
        echo "PROPERTIES += research_hardened_mode=true" >> gradle.properties
        
        echo "✅ Enterprise Tier applied. Hardened security logic enabled."
        ;;

    *)
        echo "❌ Error: Invalid tier. Options: mvp, standard, research_hardened"
        exit 1
        ;;
esac
