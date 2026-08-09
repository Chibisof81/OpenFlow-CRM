#!/bin/sh
# ===========================================
# OpenFlow CRM — Automated Backup Cron
# ===========================================
# Runs pg_dump daily at 3:00 AM, keeps 30 days.
# ===========================================

set -e

BACKUP_DIR="${BACKUP_DIR:-/backups}"
PG_HOST="${PG_HOST:-postgres}"
PG_USER="${PG_USER:-crm}"
PG_DB="${PG_DB:-crm_db}"
RETENTION_DAYS="${RETENTION_DAYS:-30}"

mkdir -p "$BACKUP_DIR"

echo "[$(date)] Starting backup cron. Retention: $RETENTION_DAYS days"

while true; do
    NOW=$(date +%Y%m%d_%H%M%S)
    FILE="$BACKUP_DIR/crm_$NOW.sql"

    echo "[$(date)] Running pg_dump..."
    pg_dump -h "$PG_HOST" -U "$PG_USER" -d "$PG_DB" > "$FILE"
    gzip "$FILE"
    echo "[$(date)] Backup saved: ${FILE}.gz"

    # Clean old backups
    find "$BACKUP_DIR" -name "crm_*.sql.gz" -mtime +"$RETENTION_DAYS" -delete 2>/dev/null || true
    echo "[$(date)] Cleaned backups older than $RETENTION_DAYS days"

    # Wait 24 hours
    sleep 86400
done
