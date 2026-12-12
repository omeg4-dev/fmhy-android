#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -ne 2 ]; then
  echo "usage: publish.sh OUT_DIR PAGES_DIR" >&2
  exit 2
fi

OUT="$1"
PAGES="$2"

if [ ! -f "$OUT/index.html" ]; then
  echo "error: $OUT/index.html not found" >&2
  exit 1
fi

if ! git -C "$PAGES" rev-parse --is-inside-work-tree >/dev/null 2>&1; then
  echo "error: $PAGES is not a git work tree" >&2
  exit 1
fi

rsync -a --delete --exclude '/history/' --exclude '/.nojekyll' --exclude '/.git' "$OUT/" "$PAGES/"
git -C "$PAGES" add -A

if git -C "$PAGES" diff --cached --name-only | grep -qE '^(history/|\.nojekyll$)'; then
  echo "error: staged changes touch history/ or .nojekyll; aborting" >&2
  exit 1
fi
