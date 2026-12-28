#!/usr/bin/env bash
# Installs the git hooks defined in lefthook.yml (spotless, detekt, apiCheck on pre-commit;
# Conventional Commits on commit-msg).
#
#   ./scripts/setup-hooks.sh
#
# Older clones may carry a hand-written .git/hooks/pre-commit that delegates to a
# scripts/hooks/pre-commit that no longer exists; it silently fell back to running lint only,
# so formatting and detekt were never checked before a commit. `lefthook install` replaces it.
set -euo pipefail

cd "$(git rev-parse --show-toplevel)"

if ! command -v lefthook >/dev/null 2>&1; then
  echo "lefthook is not installed."
  echo "  macOS:  brew install lefthook"
  echo "  other:  https://github.com/evilmartians/lefthook#install"
  exit 1
fi

hook=.git/hooks/pre-commit
if [ -f "$hook" ] && grep -q "scripts/hooks/pre-commit" "$hook"; then
  echo "Replacing the stale pre-commit hook (it pointed at the missing scripts/hooks/pre-commit)."
  rm -f "$hook"
fi

lefthook install
echo "Hooks installed: pre-commit (spotless, detekt, apiCheck) and commit-msg (Conventional Commits)."
