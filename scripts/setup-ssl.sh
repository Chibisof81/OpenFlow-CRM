#!/usr/bin/env bash
# ===========================================
# OpenFlow CRM — SSL Setup
# ===========================================
# Generates self-signed cert for development.
# For production, replace with Let's Encrypt:
#   certbot --nginx -d yourdomain.com
# ===========================================

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
SSL_DIR="$SCRIPT_DIR/../nginx/ssl"

GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'
BOLD='\033[1m'

log()  { echo -e "${GREEN}[✓]${NC} $1"; }
warn() { echo -e "${YELLOW}[!]${NC} $1"; }

mkdir -p "$SSL_DIR"

CERT_FILE="$SSL_DIR/cert.pem"
KEY_FILE="$SSL_DIR/key.pem"

if [ -f "$CERT_FILE" ] && [ -f "$KEY_FILE" ]; then
    warn "SSL certificates already exist — skipping"
    log "  $CERT_FILE"
    log "  $KEY_FILE"
    echo ""
    echo "  To regenerate, delete them and re-run this script."
    exit 0
fi

DOMAIN="${1:-openflow.local}"

log "Generating self-signed certificate for '$DOMAIN'..."
openssl req -x509 -nodes -days 365 -newkey rsa:2048 \
    -keyout "$KEY_FILE" \
    -out "$CERT_FILE" \
    -subj "/C=RU/ST=Local/L=Dev/O=OpenFlow CRM/CN=$DOMAIN" \
    -addext "subjectAltName=DNS:$DOMAIN,DNS:localhost,IP:127.0.0.1" 2>/dev/null

chmod 600 "$KEY_FILE"
log "SSL certificates generated: $CERT_FILE"

# Enable SSL in nginx
SSL_CONF_SRC="$SCRIPT_DIR/../nginx/conf.d-available/openflow-ssl.conf"
SSL_CONF_DST="$SCRIPT_DIR/../nginx/conf.d/openflow-ssl.conf"
if [ ! -f "$SSL_CONF_DST" ]; then
  cp "$SSL_CONF_SRC" "$SSL_CONF_DST"
  log "SSL config enabled: nginx/conf.d/openflow-ssl.conf"
fi

echo ""
echo "  Certificate: $CERT_FILE"
echo "  Private key: $KEY_FILE"
echo "  Domain:      $DOMAIN"
echo ""
echo "  Next: docker compose restart nginx"
echo "  For production, replace with Let's Encrypt:"
echo "    certbot --nginx -d yourdomain.com"
echo ""
