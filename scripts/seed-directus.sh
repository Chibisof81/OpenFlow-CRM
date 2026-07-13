#!/usr/bin/env bash
# ===========================================
# OpenFlow CRM — Directus Schema Seeder
# ===========================================
# Usage:
#   ./scripts/seed-directus.sh
#   ./scripts/seed-directus.sh http://localhost:8055 admin-token
# ===========================================

set -euo pipefail

BASE_URL="${1:-http://localhost:8055}"
TOKEN="${2:-}"

# Colors
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
RED='\033[0;31m'
NC='\033[0m'

log()  { echo -e "${GREEN}[✓]${NC} $1"; }
warn() { echo -e "${YELLOW}[!]${NC} $1"; }
fail() { echo -e "${RED}[✗]${NC} $1"; exit 1; }

# ──────────────────────────────────────────────
# 1. Аутентификация
# ──────────────────────────────────────────────
if [ -z "$TOKEN" ]; then
  warn "No token provided, logging in as admin..."
  ADMIN_EMAIL="${ADMIN_EMAIL:-admin@crm.local}"
  ADMIN_PASSWORD="${ADMIN_PASSWORD:-admin}"
  RESP=$(curl -sf -X POST "$BASE_URL/auth/login" \
    -H "Content-Type: application/json" \
    -d "{\"email\":\"$ADMIN_EMAIL\",\"password\":\"$ADMIN_PASSWORD\"}" 2>/dev/null || true)
  TOKEN=$(echo "$RESP" | python3 -c "import sys,json; print(json.load(sys.stdin)['data']['access_token'])" 2>/dev/null || true)
  if [ -z "$TOKEN" ]; then
    fail "Auth failed. Check Directus is running and credentials in .env"
  fi
  log "Authenticated as $ADMIN_EMAIL"
fi

AUTH="Authorization: Bearer $TOKEN"

# ──────────────────────────────────────────────
# 2. Helper: create collection if not exists
# ──────────────────────────────────────────────
collection_exists() {
  local name="$1"
  curl -sf -H "$AUTH" "$BASE_URL/collections/$name" > /dev/null 2>&1
}

create_collection() {
  local name="$1"
  local note="$2"
  local singleton="${3:-false}"
  if collection_exists "$name"; then
    warn "Collection '$name' already exists — skipping"
    return
  fi
  curl -s -X POST "$BASE_URL/collections" \
    -H "$AUTH" -H "Content-Type: application/json" \
    -d "{
      \"collection\": \"$name\",
      \"meta\": { \"singleton\": $singleton, \"note\": \"$note\" },
      \"schema\": {}
    }" > /dev/null
  log "Collection '$name' created"
}

create_field() {
  local collection="$1"
  local field="$2"
  local type="$3"
  local required="${4:-false}"
  local label="${5:-$field}"
  local options="${6:-null}"

  # Check if field exists
  if curl -sf -H "$AUTH" "$BASE_URL/fields/$collection/$field" > /dev/null 2>&1; then
    warn "Field '$collection.$field' already exists — skipping"
    return
  fi

  local meta="{\"required\":$required,\"label\":\"$label\"}"
  local schema="{\"is_nullable\":true}"
  if [ "$required" = "true" ]; then
    schema="{\"is_nullable\":false}"
  fi

  local data="{\"field\":\"$field\",\"type\":\"$type\",\"meta\":$meta,\"schema\":$schema}"
  if [ "$options" != "null" ]; then
    data=$(echo "$data" | python3 -c "
import sys, json
d = json.load(sys.stdin)
d['meta']['options'] = json.loads('$options')
print(json.dumps(d))
")
  fi

  curl -s -X POST "$BASE_URL/fields/$collection" \
    -H "$AUTH" -H "Content-Type: application/json" \
    -d "$data" > /dev/null
  log "Field '$collection.$field' ($type) created"
}

create_role() {
  local name="$1"
  local description="$2"
  local admin_access="${3:-false}"
  local app_access="${4:-true}"

  # Check if role exists
  local existing=$(curl -sf -H "$AUTH" "$BASE_URL/roles" \
    | python3 -c "import sys,json; roles=json.load(sys.stdin)['data']; print([r['id'] for r in roles if r['name']=='$name'][0] if any(r['name']=='$name' for r in roles) else '')" 2>/dev/null || true)
  if [ -n "$existing" ]; then
    warn "Role '$name' already exists — skipping"
    echo "$existing"
    return
  fi

  local resp=$(curl -sf -X POST "$BASE_URL/roles" \
    -H "$AUTH" -H "Content-Type: application/json" \
    -d "{\"name\":\"$name\",\"description\":\"$description\",\"admin_access\":$admin_access,\"app_access\":$app_access}")
  local id=$(echo "$resp" | python3 -c "import sys,json; print(json.load(sys.stdin)['data']['id'])" 2>/dev/null || true)
  log "Role '$name' created"
  echo "$id"
}

create_permission() {
  local role_id="$1"
  local collection="$2"
  local action="$3"  # create, read, update, delete
  local fields="${4:-*}"
  local permissions="${5:-null}"

  curl -s -X POST "$BASE_URL/permissions" \
    -H "$AUTH" -H "Content-Type: application/json" \
    -d "{\"role\":\"$role_id\",\"collection\":\"$collection\",\"action\":\"$action\",\"fields\":[\"$fields\"],\"permissions\":$permissions}" > /dev/null
}

create_flow() {
  local name="$1"
  local collection="$2"
  local events="$3"  # items.create, items.update
  local webhook_url="$4"
  local method="${5:-POST}"

  local resp=$(curl -sf -X POST "$BASE_URL/flows" \
    -H "$AUTH" -H "Content-Type: application/json" \
    -d "{
      \"name\": \"$name\",
      \"status\": \"active\",
      \"trigger\": \"event\",
      \"options\": {
        \"type\": \"action\",
        \"collections\": [\"$collection\"],
        \"events\": $events
      }
    }" 2>/dev/null || true)

  local flow_id=$(echo "$resp" | python3 -c "import sys,json; d=json.load(sys.stdin); print(d['data']['id'] if 'data' in d else '')" 2>/dev/null || true)
  if [ -z "$flow_id" ]; then
    warn "Flow '$name' may already exist — skipping"
    return
  fi

  # Create operation (webhook)
  curl -s -X POST "$BASE_URL/operations" \
    -H "$AUTH" -H "Content-Type: application/json" \
    -d "{
      \"name\": \"Call Backend\",
      \"flow\": \"$flow_id\",
      \"key\": \"webhook\",
      \"type\": \"webhook\",
      \"position_x\": 200,
      \"position_y\": 100,
      \"options\": {
        \"url\": \"$webhook_url\",
        \"method\": \"$method\",
        \"headers\": [{\"header\":\"Content-Type\",\"value\":\"application/json\"}],
        \"body\": \"{\\\"id\\\":{{\\\$trigger.body.keys[0]}},\\\"collection\\\":\\\"$collection\\\"}\"
      }
    }" > /dev/null
  log "Flow '$name' created (triggers on $collection $events → $webhook_url)"
}

create_item() {
  local collection="$1"
  local data="$2"
  curl -s -X POST "$BASE_URL/items/$collection" \
    -H "$AUTH" -H "Content-Type: application/json" \
    -d "$data" > /dev/null
}

# ──────────────────────────────────────────────
# 3. Создание коллекций
# ──────────────────────────────────────────────
echo ""
echo "============================================"
echo " Creating Collections"
echo "============================================"

create_collection "clients"         "Клиенты / Контрагенты"
create_collection "deals"           "Сделки / Заказы"
create_collection "products"        "Товары и услуги"
create_collection "documents"       "Документы (счета, договоры, акты)"
create_collection "workflow_tasks"  "Задачи бизнес-процессов (Temporal)"

# ──────────────────────────────────────────────
# 4. Поля: Клиенты
# ──────────────────────────────────────────────
echo ""
echo "============================================"
echo " Creating Fields: Clients"
echo "============================================"

create_field "clients" "status"     "string"  true  "Статус"          "{\"choices\":[{\"text\":\"Черновик\",\"value\":\"draft\"},{\"text\":\"Активен\",\"value\":\"active\"},{\"text\":\"Архив\",\"value\":\"archived\"}]}"
create_field "clients" "name"       "string"  true  "Название"
create_field "clients" "inn"        "string"  false "ИНН"
create_field "clients" "kpp"        "string"  false "КПП"
create_field "clients" "ogrn"       "string"  false "ОГРН"
create_field "clients" "address"    "text"    false "Адрес"
create_field "clients" "phone"      "string"  false "Телефон"
create_field "clients" "email"      "string"  false "Email"
create_field "clients" "website"    "string"  false "Сайт"
create_field "clients" "manager"    "uuid"    false "Ответственный"

# ──────────────────────────────────────────────
# 5. Поля: Сделки
# ──────────────────────────────────────────────
echo ""
echo "============================================"
echo " Creating Fields: Deals"
echo "============================================"

create_field "deals" "status"       "string"  true  "Статус"   "{\"choices\":[{\"text\":\"Черновик\",\"value\":\"draft\"},{\"text\":\"На согласовании\",\"value\":\"needs_approval\"},{\"text\":\"Утверждена\",\"value\":\"approved\"},{\"text\":\"Отклонена\",\"value\":\"rejected\"},{\"text\":\"Выполнена\",\"value\":\"completed\"},{\"text\":\"Отменена\",\"value\":\"cancelled\"}]}"
create_field "deals" "name"         "string"  true  "Название"
create_field "deals" "client"       "uuid"    true  "Клиент"
create_field "deals" "amount"       "decimal" false "Сумма"
create_field "deals" "description"  "text"    false "Описание"
create_field "deals" "manager"      "uuid"    false "Ответственный"

# ──────────────────────────────────────────────
# 6. Поля: Товары
# ──────────────────────────────────────────────
echo ""
echo "============================================"
echo " Creating Fields: Products"
echo "============================================"

create_field "products" "status"    "string"  true  "Статус"   "{\"choices\":[{\"text\":\"Черновик\",\"value\":\"draft\"},{\"text\":\"Активен\",\"value\":\"active\"},{\"text\":\"Архив\",\"value\":\"archived\"}]}"
create_field "products" "name"      "string"  true  "Название"
create_field "products" "sku"       "string"  false "Артикул"
create_field "products" "price"     "decimal" true  "Цена"
create_field "products" "unit"      "string"  false "Ед. изм."
create_field "products" "description" "text"  false "Описание"

# ──────────────────────────────────────────────
# 7. Поля: Документы
# ──────────────────────────────────────────────
echo ""
echo "============================================"
echo " Creating Fields: Documents"
echo "============================================"

create_field "documents" "status"   "string"  true  "Статус"   "{\"choices\":[{\"text\":\"Черновик\",\"value\":\"draft\"},{\"text\":\"Активен\",\"value\":\"active\"},{\"text\":\"Архив\",\"value\":\"archived\"}]}"
create_field "documents" "name"     "string"  true  "Название"
create_field "documents" "type"     "string"  true  "Тип"      "{\"choices\":[{\"text\":\"Счёт\",\"value\":\"invoice\"},{\"text\":\"Договор\",\"value\":\"contract\"},{\"text\":\"Акт\",\"value\":\"act\"},{\"text\":\"Другое\",\"value\":\"other\"}]}"
create_field "documents" "deal"     "uuid"    false "Сделка"
create_field "documents" "client"   "uuid"    false "Клиент"
create_field "documents" "file"     "uuid"    false "Файл"

# ──────────────────────────────────────────────
# 8. Поля: Workflow Tasks (для Temporal human_task)
# ──────────────────────────────────────────────
echo ""
echo "============================================"
echo " Creating Fields: Workflow Tasks"
echo "============================================"

create_field "workflow_tasks" "workflow_id" "string"  true  "ID workflow"
create_field "workflow_tasks" "task_name"   "string"  true  "Название задачи"
create_field "workflow_tasks" "assignee"    "string"  true  "Исполнитель"
create_field "workflow_tasks" "form"        "string"  false "Форма"
create_field "workflow_tasks" "context"     "json"    false "Контекст"
create_field "workflow_tasks" "status"      "string"  true  "Статус"  "{\"choices\":[{\"text\":\"Ожидает\",\"value\":\"pending\"},{\"text\":\"Утверждено\",\"value\":\"approved\"},{\"text\":\"Отклонено\",\"value\":\"rejected\"},{\"text\":\"Таймаут\",\"value\":\"timeout\"}]}"
create_field "workflow_tasks" "comment"     "text"    false "Комментарий"

# ──────────────────────────────────────────────
# 9. Роли и права доступа
# ──────────────────────────────────────────────
echo ""
echo "============================================"
echo " Creating Roles & Permissions"
echo "============================================"

ADMIN_ROLE=$(create_role "admin"    "Полный доступ к системе"     true  true)
MANAGER_ROLE=$(create_role "manager"  "Менеджер: создание и редактирование сделок, клиентов, товаров"  false true)
DIRECTOR_ROLE=$(create_role "director" "Директор: просмотр всего, утверждение сделок"  false true)

if [ -n "$MANAGER_ROLE" ]; then
  log "Setting permissions for 'manager' role..."
  for action in create read update; do
    create_permission "$MANAGER_ROLE" "clients"  "$action"
    create_permission "$MANAGER_ROLE" "deals"    "$action"
    create_permission "$MANAGER_ROLE" "products" "$action"
    create_permission "$MANAGER_ROLE" "documents" "$action"
  done
fi

if [ -n "$DIRECTOR_ROLE" ]; then
  log "Setting permissions for 'director' role..."
  for action in read create update delete; do
    create_permission "$DIRECTOR_ROLE" "clients"  "$action"
    create_permission "$DIRECTOR_ROLE" "deals"    "$action"
    create_permission "$DIRECTOR_ROLE" "products" "$action"
    create_permission "$DIRECTOR_ROLE" "documents" "$action"
  done
fi

# ──────────────────────────────────────────────
# 10. Flows: автоматический запуск Temporal
# ──────────────────────────────────────────────
echo ""
echo "============================================"
echo " Creating Directus Flows"
echo "============================================"

BACKEND_URL="${BACKEND_URL:-http://backend:8080}"
create_flow "Deal → Temporal" "deals" "[\"items.create\",\"items.update\"]" "$BACKEND_URL/api/workflow/trigger/deals"

# ──────────────────────────────────────────────
# 11. Тестовые данные
# ──────────────────────────────────────────────
echo ""
echo "============================================"
echo " Seeding Sample Data"
echo "============================================"

# Create a test product
create_item "products" '{"status":"active","name":"Консультация","sku":"CONS-001","price":5000,"unit":"час"}'
create_item "products" '{"status":"active","name":"Разработка сайта","sku":"DEV-001","price":150000,"unit":"шт"}'
create_item "products" '{"status":"active","name":"Техподдержка","sku":"SUP-001","price":30000,"unit":"мес"}'
log "Sample products created"

# Create a test client
create_item "clients" '{"status":"active","name":"ООО Ромашка","inn":"7701234567","phone":"+7 (495) 123-45-67","email":"info@romashka.ru"}'
create_item "clients" '{"status":"active","name":"ИП Иванов","inn":"7708987654","phone":"+7 (916) 765-43-21","email":"ivanov@mail.ru"}'
log "Sample clients created"

echo ""
echo "============================================"
echo -e " ${GREEN}Directus seeding complete!${NC}"
echo "============================================"
echo ""
echo "  Collections: clients, deals, products, documents, workflow_tasks"
echo "  Roles:       admin, manager, director"
echo "  Flows:       Deal → Temporal"
echo ""
