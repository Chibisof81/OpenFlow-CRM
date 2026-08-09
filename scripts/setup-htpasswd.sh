#!/usr/bin/env bash
# ===========================================
# OpenFlow CRM — Setup Basic Auth for /ai
# ===========================================
# Usage: ./scripts/setup-htpasswd.sh [username] [password]
# ===========================================

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
HTPASSWD_FILE="$SCRIPT_DIR/../nginx/.htpasswd"

ENV_FILE="$SCRIPT_DIR/../.env"
if [ -f "$ENV_FILE" ]; then
  set -a
  source "$ENV_FILE"
  set +a
fi

USERNAME="${1:-ai-user}"
PASSWORD="${2:-${LANGFLOW_SUPERUSER_PASSWORD:-changeme}}"

mkdir -p "$(dirname "$HTPASSWD_FILE")"

if command -v htpasswd &>/dev/null; then
  htpasswd -bc "$HTPASSWD_FILE" "$USERNAME" "$PASSWORD"
elif command -v docker &>/dev/null; then
  docker run --rm -v "$(dirname "$HTPASSWD_FILE"):/etc/nginx" nginx:alpine \
    htpasswd -bc "/etc/nginx/.htpasswd" "$USERNAME" "$PASSWORD"
else
  echo "Error: htpasswd not found. Install apache2-utils or use docker."
  exit 1
fi

echo "[✓] Basic auth created: $USERNAME / $PASSWORD"
echo "    File: nginx/.htpasswd"
