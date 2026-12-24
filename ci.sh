#!/usr/bin/env bash
# Usage: bash ci.sh "commit message"  - commits, pushes main and waits for the GitHub Actions build.
git add -A
git commit -m "${1:-fix}" || echo "Nothing new to commit."
git push origin main || { echo "PUSH FAILED ❌"; exit 1; }

ID=""
for _ in $(seq 1 20); do
  sleep 3
  ID=$(gh run list --commit "$(git rev-parse HEAD)" --limit 1 --json databaseId -q '.[0].databaseId')
  [ -n "$ID" ] && break
done
[ -n "$ID" ] || { echo "No build found. Check the Actions tab."; exit 1; }

echo "Run $ID started (takes a few minutes)..."
if gh run watch "$ID" --exit-status >/dev/null 2>&1; then
  echo "BUILD SUCCEEDED ✅"
else
  echo "BUILD FAILED ❌"
  gh run view "$ID" --log-failed | grep -E "e: |error:|FAIL|What went wrong|##\[error\]" -B1 -A3 | head -n 70
  exit 1
fi
