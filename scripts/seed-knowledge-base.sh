#!/usr/bin/env bash
# ===========================================
# OpenFlow CRM — Seed Knowledge Base for RAG
# ===========================================
# Creates sample documents in knowledge_base/
# These can be ingested into ChromaDB via the
# "RAG Ingest" pipeline in Langflow.
# ===========================================

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
KB_DIR="$SCRIPT_DIR/../knowledge_base"

GREEN='\033[0;32m'
CYAN='\033[0;36m'
NC='\033[0m'

log()  { echo -e "${GREEN}[✓]${NC} $1"; }
info() { echo -e "${CYAN}[i]${NC} $1"; }

mkdir -p "$KB_DIR"

# ──────────────────────────────────────────────
# Knowledge base documents
# ──────────────────────────────────────────────

cat > "$KB_DIR/01-crm-overview.txt" << 'EOF'
OpenFlow CRM — свободная AI-native бизнес-платформа для малого и среднего бизнеса.
Разворачивается одной командой Docker, работает on-premise, использует нейросети как ядро автоматизации.

Ключевые возможности:
- Управление клиентами (создание, редактирование, история)
- Сделки и заказы (воронка продаж, статусы, согласования)
- Документы (счета, договоры, акты)
- Бизнес-процессы (согласование сделок, заявки на отпуск)
- AI-конфигуратор (создание процессов и форм через чат)
- Дашборды и аналитика (Metabase)
EOF

cat > "$KB_DIR/02-workflows.txt" << 'EOF'
Бизнес-процессы в OpenFlow CRM работают на Temporal Workflow Engine.
Процессы описываются в JSON DSL и исполняются DynamicWorkflow.

Типы шагов в JSON DSL:
- human_task — задача человеку (через Directus)
  Параметры: assignee, form, timeout, on_timeout, on_approve, on_reject
- condition — ветвление
  Параметры: expression, then, else
  Пример: "amount > 100000"
- timer — ожидание
  Параметры: duration (7d, 24h, 30m), on_fire
- action — вызов API
  Параметры: api (directus/telegram/email), endpoint, method, body
- parallel — параллельное выполнение
  Параметры: branches (массив массивов шагов)

Готовые процессы: Согласование сделки, Новый клиент.
Создать новый процесс можно через чат в Langflow.
EOF

cat > "$KB_DIR/03-directus-guide.txt" << 'EOF'
Directus — головной интерфейс OpenFlow CRM. Доступен через веб-браузер.

Коллекции в системе:
- clients — клиенты (поля: status, name, inn, kpp, ogrn, address, phone, email, website, manager)
- deals — сделки (поля: status, name, client, amount, description, manager)
  Статусы сделок: draft → needs_approval → approved → completed / rejected / cancelled
- products — товары и услуги (поля: status, name, sku, price, unit, description)
- documents — документы (поля: status, name, type, deal, client, file)
- workflow_tasks — задачи бизнес-процессов (поля: workflow_id, task_name, assignee, form, context, status, comment)

Роли пользователей: admin (полный доступ), manager (создание и редактирование), director (просмотр и утверждение).
EOF

cat > "$KB_DIR/04-rest-api.txt" << 'EOF'
API endpoints OpenFlow CRM:

Workflow:
- POST /api/workflow/register — зарегистрировать новый workflow
  Body: WorkflowDefinition (JSON DSL)
- POST /api/workflow/start/{name} — запустить workflow
- POST /api/workflow/trigger/{collection} — триггер от Directus
- GET /api/workflow/list — список зарегистрированных workflow
- GET /api/workflow/{name} — получить определение workflow
- GET /api/workflow/admin/instances?status=RUNNING — список экземпляров

Business:
- GET/POST /api/clients — список/создание клиентов
- GET/PATCH/DELETE /api/clients/{id} — CRUD клиента
- GET/POST /api/deals — список/создание сделок
- GET/PATCH/DELETE /api/deals/{id} — CRUD сделки
- GET /api/approvals — список задач на согласование
- POST /api/approvals/{id}/approve — утвердить
- POST /api/approvals/{id}/reject — отклонить

AI:
- POST /api/ai/webhook — вебхук от Langflow (создание workflow через AI)
- POST /api/ai/validate — валидация JSON DSL

Поддержка Idempotency-Key header для POST запросов.
EOF

cat > "$KB_DIR/05-troubleshooting.txt" << 'EOF'
Решение частых проблем OpenFlow CRM:

1. Контейнер не стартует
   Проверь: docker compose logs <service>
   Убедись, что .env файл содержит все обязательные переменные.

2. Directus не видит коллекции
   Запусти: make seed
   Это создаст коллекции clients, deals, products, documents, workflow_tasks.

3. Temporal не запускает workflow
   Проверь Temporal Web UI: http://localhost/workflow
   Убедись, что backend запущен и подключён к Temporal.

4. Langflow не отвечает
   Langflow доступен через nginx: http://localhost/ai
   Basic auth: ai-user / (пароль из LANGFLOW_SUPERUSER_PASSWORD)

5. Metabase пустой
   Запусти: make setup-metabase
   Это создаст datasource, вопросы и дашборды.

6. Ollama медленный
   Для продакшена нужен GPU. В开发е можно использовать меньшую модель.
   Сменить модель: qwen2.5:0.5b вместо qwen2.5:7b

7. Резервное копирование
   Автоматическое: каждый день в 3:00 (контейнер backup)
   Ручное: make backup
   Восстановление: make restore FILE=./backups/backup_20240101_120000.sql
EOF

log "Knowledge base created in '$KB_DIR':"
for f in "$KB_DIR"/*.txt; do
  lines=$(wc -l < "$f")
  info "  $(basename $f) ($lines lines)"
done

echo ""
echo "  Далее: загрузите документы в ChromaDB через Langflow:"
echo "  1. Откройте Langflow: http://localhost/ai"
echo "  2. Импортируйте pipeline: pipelines/rag-ingest.json"
echo "  3. Запустите — документы загрузятся в ChromaDB"
echo "  4. После этого RAG Chatbot будет отвечать по базе знаний"
echo ""
