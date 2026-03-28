#!/bin/bash
# SessionStart hook - loads context from previous sessions into Claude

CONTEXT_DIR="D:/programing/android/projects/SecureNotes/claude_files"

# Check if directory exists and has .md files
if [ ! -d "$CONTEXT_DIR" ]; then
  exit 0
fi

shopt -s nullglob
files=("$CONTEXT_DIR"/*.md)

if [ ${#files[@]} -eq 0 ]; then
  exit 0
fi

echo "=== SecureNotes: Context from previous sessions ==="
echo ""

for f in "${files[@]}"; do
  echo "--- $(basename "$f") ---"
  cat "$f"
  echo ""
done

echo "=== End of session context ==="
