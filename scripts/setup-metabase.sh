#!/usr/bin/env bash
# ===========================================
# OpenFlow CRM — Metabase Auto-Setup
# ===========================================
# Usage:
#   ./scripts/setup-metabase.sh
#   ./scripts/setup-metabase.sh http://localhost:3000 admin@crm.local admin
# ===========================================

set -euo pipefail

# Load .env if available
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
ENV_FILE="$SCRIPT_DIR/../.env"
if [ -f "$ENV_FILE" ]; then
  set -a
  source "$ENV_FILE"
  set +a
fi

MB_URL="${1:-http://localhost:3000}"
MB_EMAIL="${2:-${MB_EMAIL:-admin@crm.local}}"
MB_PASSWORD="${3:-${MB_PASSWORD:-admin}}"

GREEN='\033[0;32m'
YELLOW='\033[1;33m'
RED='\033[0;31m'
CYAN='\033[0;36m'
NC='\033[0m'
BOLD='\033[1m'

log()  { echo -e "${GREEN}[✓]${NC} $1"; }
warn() { echo -e "${YELLOW}[!]${NC} $1"; }
fail() { echo -e "${RED}[✗]${NC} $1"; exit 1; }
info() { echo -e "${CYAN}[i]${NC} $1"; }

# ──────────────────────────────────────────────
# 1. Wait for Metabase
# ──────────────────────────────────────────────
echo -e "\n${BOLD}Metabase Auto-Setup${NC}"
echo "================================"

info "Waiting for Metabase at $MB_URL..."
for i in $(seq 1 60); do
  if curl -sf "$MB_URL/api/health" > /dev/null 2>&1; then
    log "Metabase is ready"
    break
  fi
  if [ "$i" -eq 60 ]; then
    fail "Metabase did not become ready in 60 seconds"
  fi
  sleep 2
done

# ──────────────────────────────────────────────
# 2. Check if already set up
# ──────────────────────────────────────────────
SETUP_TOKEN=$(curl -sf "$MB_URL/api/session/properties" \
  | python3 -c "import sys,json; val=json.load(sys.stdin).get('setup-token'); print(val if val else '')" 2>/dev/null || true)

SESSION_ID=""

if [ -z "$SETUP_TOKEN" ] || [ "$SETUP_TOKEN" = "None" ]; then
  # Try to login (already set up)
  SESSION_ID=$(curl -sf -X POST "$MB_URL/api/session" \
    -H "Content-Type: application/json" \
    -d "{\"username\":\"$MB_EMAIL\",\"password\":\"$MB_PASSWORD\"}" \
    | python3 -c "import sys,json; print(json.load(sys.stdin).get('id',''))" 2>/dev/null || true)

  if [ -n "$SESSION_ID" ]; then
    log "Metabase already set up — logged in as $MB_EMAIL"
  else
    warn "Metabase is responding but setup-token not found and login failed"
    info "Open $MB_URL in browser to complete setup manually"
    exit 0
  fi
else
  info "Setup token obtained: ${SETUP_TOKEN:0:8}..."

  # Create admin user + database in one setup call
  info "Creating admin user and database connection..."
  SETUP_RESP=$(curl -sf -X POST "$MB_URL/api/setup" \
    -H "Content-Type: application/json" \
    -d "{
      \"token\": \"$SETUP_TOKEN\",
      \"user\": {
        \"first_name\": \"Admin\",
        \"last_name\": \"CRM\",
        \"email\": \"$MB_EMAIL\",
        \"password\": \"$MB_PASSWORD\",
        \"site_name\": \"OpenFlow CRM\"
      },
      \"database\": {
        \"engine\": \"postgres\",
        \"name\": \"OpenFlow CRM\",
        \"details\": {
          \"host\": \"postgres\",
          \"port\": 5432,
          \"dbname\": \"crm_db\",
          \"user\": \"crm\",
          \"password\": \"${DB_PASSWORD:-secret_password}\",
          \"ssl\": false,
          \"tunnel-enabled\": false
        },
        \"is_full_sync\": true
      },
      \"prefs\": {
        \"site_locale\": \"ru\",
        \"allow_tracking\": false
      }
    }" 2>/dev/null || true)

  SESSION_ID=$(echo "$SETUP_RESP" | python3 -c "import sys,json; print(json.load(sys.stdin).get('id',''))" 2>/dev/null || true)

  if [ -n "$SESSION_ID" ]; then
    log "Metabase setup complete — logged in"
  else
    fail "Setup failed. Open $MB_URL in browser to configure manually"
  fi
fi

AUTH="Authorization: Bearer $SESSION_ID"

# ──────────────────────────────────────────────
# 3. Create SQL questions (cards)
# ──────────────────────────────────────────────
echo ""
info "Creating dashboard questions..."

create_card() {
  local name="$1"
  local sql="$2"
  local display="${3:-table}"
  local db_id="$4"

  local resp=$(curl -sf -X POST "$MB_URL/api/card" \
    -H "$AUTH" -H "Content-Type: application/json" \
    -d "{
      \"name\": \"$name\",
      \"display\": \"$display\",
      \"dataset_query\": {
        \"database\": $db_id,
        \"type\": \"native\",
        \"native\": {
          \"query\": $(echo "$sql" | python3 -c "import sys,json; print(json.dumps(sys.stdin.read()))"),
          \"template-tags\": {}
        }
      },
      \"visualization_settings\": {}
    }" 2>/dev/null || true)

  echo "$resp" | python3 -c "
import sys,json
try:
    d = json.load(sys.stdin)
    print(d.get('id', ''))
except:
    print('')
" 2>/dev/null || echo ""
}

# Find the database ID (should be 1 after setup, but let's find it)
DB_ID=$(curl -sf "$MB_URL/api/database" -H "$AUTH" \
  | python3 -c "import sys,json; dbs=json.load(sys.stdin).get('data',[]); print(dbs[0]['id'] if dbs else '')" 2>/dev/null || echo "1")

if [ -z "$DB_ID" ]; then DB_ID=1; fi
log "Using database ID: $DB_ID"

CARDS_NAMES=("Воронка продаж" "KPI менеджеров" "Динамика по месяцам" "Топ-20 клиентов" "Активные задачи")
CARDS_FILES=("01-deal-funnel.sql" "02-manager-kpi.sql" "03-monthly-trend.sql" "04-top-clients.sql" "05-pending-tasks.sql")
CARDS_DISPLAY=("bar" "table" "line" "bar" "table")
CARD_NAMES=()
CARD_IDS=()

for i in "${!CARDS_NAMES[@]}"; do
  name="${CARDS_NAMES[$i]}"
  file="${CARDS_FILES[$i]}"
  display="${CARDS_DISPLAY[$i]}"
  sql_file="$SCRIPT_DIR/metabase/$file"
  if [ ! -f "$sql_file" ]; then
    warn "SQL file not found: $sql_file"
    continue
  fi
  SQL=$(cat "$sql_file")
  id=$(create_card "$name" "$SQL" "$display" "$DB_ID")
  if [ -n "$id" ]; then
    CARD_NAMES+=("$name")
    CARD_IDS+=("$id")
    log "Question '$name' created (id=$id)"
  else
    warn "Failed to create question '$name'"
  fi
done

# ──────────────────────────────────────────────
# 4. Create Dashboards
# ──────────────────────────────────────────────
echo ""
info "Creating dashboards..."

create_dashboard() {
  local name="$1"
  local resp=$(curl -sf -X POST "$MB_URL/api/dashboard" \
    -H "$AUTH" -H "Content-Type: application/json" \
    -d "{\"name\": \"$name\", \"parameters\": []}" 2>/dev/null || true)
  echo "$resp" | python3 -c "
import sys,json
try:
    d = json.load(sys.stdin)
    print(d.get('id', ''))
except:
    print('')
" 2>/dev/null || echo ""
}

add_card_to_dashboard() {
  local dash_id="$1"
  local card_id="$2"
  local row="$3"
  local col="$4"
  local size_x="$5"
  local size_y="$6"

  curl -sf -X POST "$MB_URL/api/dashboard/$dash_id/cards" \
    -H "$AUTH" -H "Content-Type: application/json" \
    -d "{
      \"cardId\": $card_id,
      \"row\": $row,
      \"col\": $col,
      \"size_x\": $size_x,
      \"size_y\": $size_y,
      \"parameter_mappings\": []
    }" > /dev/null 2>&1
}

# Dashboard 1: Director's Dashboard
DASH1_ID=$(create_dashboard "Дашборд директора")
if [ -n "$DASH1_ID" ]; then
  log "Dashboard 'Дашборд директора' created (id=$DASH1_ID)"

  # Helper: get card id by name
  get_card_id() { local n="$1"; for idx in "${!CARD_NAMES[@]}"; do [ "${CARD_NAMES[$idx]}" = "$n" ] && echo "${CARD_IDS[$idx]}" && return; done; echo "0"; }

  # Add cards in a grid layout
  # Row 0: Воронка (6x4) + Топ клиентов (6x4)
  add_card_to_dashboard "$DASH1_ID" "$(get_card_id "Воронка продаж")" 0 0 6 4
  add_card_to_dashboard "$DASH1_ID" "$(get_card_id "Топ-20 клиентов")" 0 6 6 4
  # Row 1: Динамика (12x4)
  add_card_to_dashboard "$DASH1_ID" "$(get_card_id "Динамика по месяцам")" 4 0 12 4
  # Row 2: KPI (12x4)
  add_card_to_dashboard "$DASH1_ID" "$(get_card_id "KPI менеджеров")" 8 0 12 4
  # Row 3: Active tasks (12x3)
  add_card_to_dashboard "$DASH1_ID" "$(get_card_id "Активные задачи")" 12 0 12 3

  log "Cards added to 'Дашборд директора'"
else
  warn "Failed to create 'Дашборд директора'"
fi

# Dashboard 2: Manager Report
DASH2_ID=$(create_dashboard "Отчёт менеджера")
if [ -n "$DASH2_ID" ]; then
  log "Dashboard 'Отчёт менеджера' created (id=$DASH2_ID)"

  add_card_to_dashboard "$DASH2_ID" "$(get_card_id "KPI менеджеров")" 0 0 12 6
  add_card_to_dashboard "$DASH2_ID" "$(get_card_id "Воронка продаж")" 6 0 6 4
  add_card_to_dashboard "$DASH2_ID" "$(get_card_id "Активные задачи")" 6 6 6 4

  log "Cards added to 'Отчёт менеджера'"
else
  warn "Failed to create 'Отчёт менеджера'"
fi

# ──────────────────────────────────────────────
# 5. Summary
# ──────────────────────────────────────────────
echo ""
echo "============================================"
echo -e " ${GREEN}Metabase setup complete!${NC}"
echo "============================================"
echo ""
echo "  URL:        $MB_URL"
echo "  Login:      $MB_EMAIL / $MB_PASSWORD"
echo "  Database:   OpenFlow CRM (PostgreSQL → crm_db)"
echo "  Dashboards:"
echo "    • Дашборд директора (воронка, KPI, динамика)"
echo "    • Отчёт менеджера (конверсия, задачи)"
echo "  Questions:"
for name in "${!CARD_IDS[@]}"; do
  echo "    • $name (id=${CARD_IDS[$name]})"
done
echo ""
