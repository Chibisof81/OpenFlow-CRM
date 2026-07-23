# ROADMAP — OpenFlow CRM

**Ресурсы:** Solo dev + AI (vibecoding)
**Подход:** Directus для UI, Metabase для BI, Temporal для workflow, приоритет — backend и процессы

---

## Этап 0 — Инфраструктура (1 неделя)  ✅

- [x] GitHub репозиторий
- [x] `docker-compose.yml` (9 сервисов: postgres, directus, temporal, metabase, backend, langflow, ollama, chroma)
- [x] `.env.example`
- [x] Health-check скрипты
- [x] `Makefile` (up, down, logs, backup)

**Результат:** `docker compose up -d` → весь стек работает.

---

## Этап 1 — Data Layer (2 недели)  ✅

- [x] Directus: схема БД (клиенты, сделки, товары, документы) — `scripts/seed-directus.sh`
- [x] PostgreSQL: коллекции создаются через Directus API
- [x] Roles/Permissions (менеджер, директор, админ) — seed script
- [x] CRUD через Directus API + UI — коллекции готовы, `make seed`
- [x] Workflow Tasks коллекция для Temporal human_task

**Результат:** Данные вводятся и управляются через Directus.

---

## Этап 2 — Workflow Engine ★ ПРИОРИТЕТ (3 недели)

### 2а — JSON DSL + DynamicWorkflow ✅
- [x] Спецификация JSON DSL: типы шагов (human_task, condition, timer, action, parallel) — `dsl/WorkflowDefinition.kt`
- [x] DynamicWorkflowImpl — generic Temporal Workflow, читающий JSON из БД — `workflow/DynamicWorkflowImpl.kt`
- [x] Пул Activities: SendTask, CallAPI, SendNotification, ComputeCondition — `activity/WorkflowActivitiesImpl.kt`
- [x] Хранение определений в PostgreSQL (`business.workflow_definitions`)

### 2б — Ready-made workflows ✅
- [x] Workflow «Согласование сделки» (JSON DSL) — `workflows/deal-approval.json`
- [x] Workflow «Новый клиент» (NewClientOnboarding) — `workflows/new-client-onboarding.json`
- [x] Webhook: Directus → Backend → Temporal Client — `POST /api/workflow/trigger/{collection}`
- [x] Temporal Web UI: мониторинг и отладка — `:8233` в docker-compose

### 2в — Directus интеграция 🔶
- [x] Directus Flow: создаётся seed-скриптом — `scripts/seed-directus.sh`
- [x] Activity UpdateDirectus: PATCH /items/{collection}/{id} — `WorkflowActivitiesImpl.callDirectusApi()`
- [x] Human Task коллекция: `workflow_tasks` создаётся seed-скриптом
- [x] Activity createDirectusTask: создаёт задачу в `workflow_tasks`
- [x] Панель администратора: просмотр активных workflow — `GET /api/workflow/admin/instances` + `admin/index.html`

**Результат:** Бизнес-процессы работают через Temporal + DynamicWorkflow.

---

## Этап 3 — Kotlin Backend (2 недели)  🔶 (backend core готов)

- [x] Temporal Workers & Activities (DynamicWorkflow runtime) — `activity/`, `workflow/`
- [x] Интеграция с Directus API (CRUD) — `WebClientConfig.kt` + `WorkflowActivitiesImpl`
- [x] Webhook handler: Langflow → Backend (+ валидация JSON DSL) — `LangflowWebhookController`
- [x] Directus Schema Generator: создание коллекций через Directus API — `DirectusSchemaService`
- [ ] REST API: `/api/deals`, `/api/clients`, `/api/approvals`
- [ ] Логирование, ошибки, retry, idempotency

**Результат:** Бэкенд связывает Langflow (AI) ↔ Temporal (workflow) ↔ Directus (UI).

---

## Этап 4 — Dashboards (Metabase)

- [ ] Metabase → PostgreSQL (подключение datasource)
- [ ] Дашборд директора (воронка продаж, суммы по статусам)
- [ ] Отчёт по менеджерам (KPI, конверсия)
- [ ] Ad-hoc запросы для аналитики
- [ ] Расписание email-отчётов

---

## Этап 5 — Security & Production (1 неделя)

- [ ] Nginx reverse proxy + SSL
- [ ] Смена паролей
- [ ] Закрытие Langflow/Ollama
- [ ] Бэкапы PostgreSQL

**Результат:** Готово к реальному использованию.

---

## Этап 6 — AI Layer + Configurator (2 недели)

### 6а — Langflow pipeline
- [ ] Ollama: загрузка Qwen2.5:7b + DeepSeek-Coder
- [x] Langflow pipeline "Chat-to-Workflow" — `pipelines/chat-to-workflow.json`
- [x] Langflow pipeline "Text-to-Form" — `pipelines/text-to-form.json`
- [ ] Langflow pipeline "RAG Chatbot"
- [ ] Prompt engineering: финальная настройка промпта

### 6б — Чат-конфигуратор ✅ (backend integration готов)
- [x] Интеграция Langflow Webhook → Kotlin Backend — `POST /api/ai/webhook`
- [x] Валидация JSON DSL (схема, обязательные поля) — `LangflowWebhookController.validate()`
- [x] Создание схем Directus по JSON — `DirectusSchemaService.createCollection()`
- [x] Регистрация workflow в Temporal из JSON DSL — `WorkflowRegistrationService.registerFromDsl()`
- [ ] Уведомление админа: "Процесс 'Отпуска' создан. Форма доступна в Directus."

**Результат:** Админ пишет текст в чат → AI генерирует процесс, форму, отчёт.

---

## Этап 7 — Testing & Docs (параллельно)

- [ ] Unit-тесты Backend
- [ ] E2E-тесты сценариев
- [x] API-документация — `backend/README.md`
- [x] README — `backend/README.md`

---

## Таймлайн

| Этап | Длительность | Кумулятивно |
|------|-------------|-------------|
| 0 — Инфраструктура | 1 неделя | 1 неделя |
| 1 — Data Layer | 2 недели | 3 недели |
| 2 — Workflow Engine ★ (2а/2б/2в) | 3 недели | 6 недель |
| 3 — Backend Core | 2 недели | 8 недель |
| 4 — Dashboards (Metabase) | 1 неделя | 9 недель |
| 5 — Security | 1 неделя | 10 недель |
| 6 — AI Layer + Configurator (6а/6б) | 2 недели | 12 недель |
| 7 — Testing & Docs | параллельно | — |

**MVP готов через ~12 недель.**

---

## Зависимости

```
0 → 1 → 2 → 3 → 4 → 5 → 6
```

Все этапы последовательные.
