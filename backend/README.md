# OpenFlow CRM — Backend

Kotlin Spring Boot 3 бэкенд, связывающий Langflow (AI-конфигуратор), Temporal (workflow engine) и Directus (CRUD UI).

## Архитектура

```
Langflow (чат админа)
     ↓ POST /api/ai/webhook
Backend (Spring Boot 3 + Temporal SDK)
     ↓ Temporal gRPC :7233
Temporal Server
     ↓ Workers
Backend (Activities — Directus API, Telegram, eval)
     ↓
Directus / Telegram / Metabase
```

### Ключевые решения

**1. Динамический Workflow вместо codegen'а**
Вместо генерации и компиляции Kotlin-кода на лету — один `DynamicWorkflowImpl`, который интерпретирует JSON DSL. Безопасно, детерминированно, не требует рантайм-компиляции.

**2. JSON DSL — 5 типов шагов**
- `human_task` — задача человеку через Directus (с assignee, таймаутом, эскалацией)
- `condition` — ветвление с expression + then/else
- `timer` — ожидание с duration + onFire
- `action` — вызов API (Directus PATCH/POST, Telegram, Email)
- `parallel` — параллельные ветви

**3. Langflow — единственный интерфейс админа**
Админ не пишет код и не собирает схемы визуально. Только чат: описал словами → AI сгенерировал JSON DSL → бэкенд создал форму в Directus + workflow в Temporal.

**4. Directus как runtime UI**
Формы для пользователей живут в Directus. При создании записи Directus Flow автоматически делает POST в бэкенд, тот запускает соответствующий workflow.

## Компоненты

```
src/main/kotlin/com/openflow/crm/
├── OpenFlowCrmApplication.kt        # Точка входа
├── config/
│   ├── TemporalConfig.kt            # Temporal Client, Worker, Stubs
│   ├── WebClientConfig.kt           # Directus + Telegram HTTP клиенты
│   └── WorkerLifecycle.kt           # Жизненный цикл Worker
├── dsl/
│   └── WorkflowDefinition.kt        # JSON DSL data model
├── workflow/
│   ├── DynamicWorkflow.kt           # @WorkflowInterface + Signal
│   └── DynamicWorkflowImpl.kt       # Интерпретатор JSON DSL
├── activity/
│   ├── WorkflowActivities.kt        # @ActivityInterface
│   └── WorkflowActivitiesImpl.kt    # Реализации (Directus API, eval, Telegram)
├── service/
│   ├── WorkflowDefinitionStore.kt   # Хранилище определений (in-memory)
│   ├── DirectusSchemaService.kt     # Создание коллекций + Flows в Directus
│   └── WorkflowRegistrationService.kt
└── controller/
    ├── LangflowWebhookController.kt # POST /api/ai/webhook
    └── WorkflowController.kt        # CRUD /api/workflow/*
```

## JSON DSL спецификация

### Структура определения

```json
{
  "name": "DealApproval",
  "description": "Согласование сделки",
  "version": 1,
  "directus_schema": {
    "collection": "deal_approvals",
    "fields": [
      { "field": "amount", "type": "number", "label": "Сумма", "required": true },
      { "field": "comment", "type": "text", "label": "Комментарий" }
    ]
  },
  "steps": [
    { "type": "human_task", "name": "manager_approval", "assignee": "manager",
      "form": "deal_approvals", "timeout": "72h", "on_timeout": "escalate",
      "on_approve": [
        { "type": "action", "name": "approve", "api": "directus",
          "endpoint": "/items/deals/{{deal_id}}", "method": "PATCH",
          "body": { "status": "approved" } }
      ],
      "on_reject": [
        { "type": "action", "name": "reject", "api": "directus",
          "endpoint": "/items/deals/{{deal_id}}", "method": "PATCH",
          "body": { "status": "rejected" } }
      ]
    }
  ]
}
```

### Типы шагов

| Тип | Обязательные поля | Описание |
|-----|-------------------|----------|
| `human_task` | `name`, `assignee`, `form` | Задача человеку. Ждёт `submitTaskResult` signal |
| `condition` | `name`, `expression`, `then` | Ветвление. Expression: `field > value`, `field == value` |
| `timer` | `name`, `duration`, `on_fire` | Ожидание. Duration: `7d`, `24h`, `30m` |
| `action` | `name`, `api` | Вызов API. `api`: `directus`, `telegram`, `log` |
| `parallel` | `name`, `branches` | Параллельное выполнение веток |

## API Endpoints

### Langflow Webhook
- `POST /api/ai/webhook` — принять JSON DSL от Langflow, создать Directus схему, зарегистрировать workflow
- `POST /api/ai/validate` — проверить JSON DSL без регистрации

### Workflow Management
- `POST /api/workflow/register` — зарегистрировать workflow из JSON DSL
- `POST /api/workflow/start/{name}` — запустить workflow по имени
- `POST /api/workflow/trigger/{collection}` — запустить workflow по коллекции Directus
- `GET /api/workflow/list` — список зарегистрированных workflow
- `GET /api/workflow/{name}` — получить определение workflow

## Запуск

```bash
# Собрать образ
docker compose build backend

# Запустить весь стек
docker compose up -d

# Или только бэкенд + зависимости
docker compose up -d postgres temporal langflow backend
```

## Переменные окружения

| Переменная | По умолчанию | Описание |
|-----------|-------------|----------|
| `TEMPORAL_SERVER` | `host.docker.internal:7233` | Адрес Temporal Server |
| `TEMPORAL_NAMESPACE` | `default` | Temporal Namespace |
| `TEMPORAL_TASK_QUEUE` | `openflow-tasks` | Task Queue для workers |
| `DIRECTUS_URL` | `http://directus:8055` | Адрес Directus |
| `DIRECTUS_ADMIN_TOKEN` | — | Admin токен Directus |
| `TELEGRAM_API_URL` | — | URL Telegram Bot API |
