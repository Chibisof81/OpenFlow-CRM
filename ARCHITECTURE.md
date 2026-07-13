# Полная архитектура проекта "OpenFlow CRM"

## Философия проекта

**Миссия:** Свободная AI-native бизнес-платформа, заменяющая 1С для малого и среднего бизнеса. Развертывается одной командой Docker, работает on-premise, использует нейросети как ядро автоматизации.

**Принципы:**
- **Compose, don't code** — собираем из готовых open-source компонентов
- **AI-first** — нейросеть генерирует формы, процессы и аналитику
- **On-premise ready** — данные клиента не покидают его периметр
- **Zero license cost** — всё open source, зарабатываем на внедрении

---

## Архитектурная схема

```
+-----------------------------------------------------------------------------+
|                           ПОЛЬЗОВАТЕЛЬСКИЙ СЛОЙ                              |
|                                                                              |
|  +--------------+    +------------------+    +--------------------------+   |
 |  |   Directus   |    |   Temporal Web   |    |       Metabase           |   |
 |  |   (CRUD UI)  |    |  (Workflow UI)   |    |   (Дашборды, отчеты)     |   |
 |  |  :8055       |    |  :8233           |    |   :3000                  |   |
|  +------+-------+    +--------+---------+    +------------+-------------+   |
|         |                     |                           |                 |
|  +------+---------------------+---------------------------+-------------+   |
 |  |                    Temporal Server (:7233)                          |   |
 |  |              (Workflow Runtime & SDK gRPC endpoint)                  |   |
|  +----------------------------------+------------------------------------+   |
|                                     |                                      |
---------------------------------------+--------------------------------------┘
                                      | REST API / Webhooks
+-------------------------------------+--------------------------------------+
|                      BACKEND СЛОЙ (Kotlin)                                  |
|                                     v                                      |
|  +---------------------------------------------------------------------+   |
 |  |              Spring Boot 3 + Temporal SDK                          |   |
 |  |  +-------------+  +--------------+  +--------------------------+   |   |
 |  |  |  REST API   |  |  Workflow    |  |  Business Services       |   |   |
 |  |  |  Endpoints  |  |  Executor    |  |  (Integrations, Logic)   |   |   |
|  |  +-------------+  +--------------+  +--------------------------+   |   |
|  +----------------------------------+--------------------------------+   |
|                                     |                                      |
+-------------------------------------+--------------------------------------+
                                      |
+-------------------------------------+--------------------------------------+
|                           AI СЛОЙ                                          |
|                                     v                                      |
|  +---------------------------------------------------------------------+   |
|  |                         Langflow (:7860)                            |   |
|  |  +----------------+  +--------------+  +------------------------+   |   |
 |  |  | Chat-to-Workflow|  | Text-to-Form |  |  RAG Pipeline          |   |   |
 |  |  | (JSON DSL)     |  | (Directus    |  |  (Chroma + Prompts)    |   |   |
 |  |  |                |  |  Schema API) |  |                        |   |   |
|  |  +----------------+  +--------------+  +------------------------+   |   |
|  +----------------------------------+--------------------------------+   |
|                                     |                                      |
|  +------------------+           |           +--------------------------+   |
|  |    Ollama        |<----------+---------->|      ChromaDB            |   |
|  |  (LLM Engine)    |           |           |  (Vector Storage)        |   |
|  |  :11434          |           |           |  :8000                   |   |
|  |  Qwen2.5:7b      |           |           |                          |   |
|  +------------------+           |           +--------------------------+   |
|                                     |                                      |
+-------------------------------------+--------------------------------------+
                                      |
+-------------------------------------+--------------------------------------+
|                          СЛОЙ ДАННЫХ                                       |
|                                     v                                      |
|  +---------------------------------------------------------------------+   |
|  |                      PostgreSQL 16 (:5432)                          |   |
|  |                                                                     |   |
|  |  +-------------+  +--------------+  +----------+  +------------+   |   |
 |  |  | directus_*  |  |  temporal_* |  | business |  | langflow_* |   |   |
 |  |  | (CRUD data) |  | (Workflow   |  | tables   |  | (AI flows) |   |   |
 |  |  |             |  |  history)   |  | (deals,  |  |            |   |   |
|  |  |             |  |              |  | clients) |  |            |   |   |
|  |  +-------------+  +--------------+  +----------+  +------------+   |   |
|  +---------------------------------------------------------------------+   |
|                                                                             |
|  +---------------------------------------------------------------------+   |
|  |  ChromaDB (отдельный том) — эмбеддинги для RAG                      |   |
|  +---------------------------------------------------------------------+   |
|                                                                             |
+-----------------------------------------------------------------------------+
```

---

## Компоненты и их роли

### 1. **Directus** — Слой данных и CRUD
| Параметр | Значение |
|----------|----------|
| **URL** | `http://localhost:8055` |
| **Роль** | Headless CMS + Instant API |
| **Что делает** | Генерирует UI и REST API из схемы БД |
| **Использует** | Менеджеры, операторы (ввод клиентов, сделок, товаров) |
| **Хранит** | Бизнес-данные: клиенты, товары, документы, файлы |
| **Ключевые фичи** | Flows (автоматизация), Roles/Permissions, Assets |

### 2. **Temporal** — Workflow Engine
| Параметр | Значение |
|----------|----------|
| **Web UI** | `http://localhost:8233` (Workflow обозреватель) |
| **gRPC** | `localhost:7233` (SDK endpoint) |
| **Engine** | Встроен в Kotlin Backend через Temporal SDK |
| **Роль** | Исполнение долгоиграющих workflow (Workflow-as-Code) |
| **Что делает** | Согласования, эскалации, таймеры, saga, retry |
| **Использует** | Директора, руководители (задачи на согласование) |
| **Хранит** | Историю workflow, текущие задачи, сигналы, таймеры |

### 3. **Kotlin Backend (Spring Boot 3)** — Мозг системы
| Параметр | Значение |
|----------|----------|
| **URL** | `http://localhost:8080` |
| **Роль** | Бизнес-логика, интеграции, оркестрация |
| **Что делает** | Связывает Langflow (AI) ↔ Temporal (Workflow) ↔ Directus (UI) |
| **Стек** | Kotlin + Spring Boot 3 + Temporal SDK |
| **Ключевые фичи** | DynamicWorkflow (интерпретатор JSON DSL без codegen'а), WebhookHandler для Langflow, Directus Schema Generator |
| **Принцип** | Один `DynamicWorkflowImpl` на все процессы. JSON DSL → Temporal → Activities → Directus API |

### 4. **Metabase** — BI & Аналитика
| Параметр | Значение |
|----------|----------|
| **URL** | `http://localhost:3000` |
| **Роль** | Бизнес-аналитика и визуализация |
| **Что делает** | Дашборды, ad-hoc запросы, отчеты по расписанию |
| **Использует** | Директора, аналитики, менеджеры |
| **Подключается к** | PostgreSQL напрямую (native query layer) |

### 5. **Langflow** — AI-конфигуратор
| Параметр | Значение |
|----------|----------|
| **URL** | `http://localhost:7860` |
| **Роль** | Чат-интерфейс для администратора + AI-пайплайны |
| **Что делает** | Принимает описание на русском → генерирует JSON DSL, схемы Directus, отчёты Metabase |
| **Пайплайны** | Chat-to-Workflow (JSON DSL), Text-to-Form (Directus Schema), RAG Chatbot |

### 6. **Ollama** — Локальный LLM
| Параметр | Значение |
|----------|----------|
| **URL** | `http://localhost:11434` |
| **Роль** | Запуск GGUF-моделей локально |
| **Модели** | `qwen2.5:7b` (основная), `deepseek-coder:6.7b` (для кода) |
| **Плюс** | Данные не уходят в интернет |

### 7. **ChromaDB** — Векторная БД
| Параметр | Значение |
|----------|----------|
| **URL** | `http://localhost:8000` |
| **Роль** | Хранение эмбеддингов для RAG |
| **Что хранит** | Базы знаний, шаблоны процессов, документы |

### 8. **PostgreSQL 16** — Единая база данных
| Параметр | Значение |
|----------|----------|
| **URL** | `jdbc:postgresql://postgres:5432/crm_db` |
| **Роль** | Хранение всех реляционных данных |
| **Схемы** | `directus_*`, `temporal_*` (Temporal), `business`, `langflow_*` |
| **Расширения** | `pgvector` (опционально, для векторов) |

### 9. **DynamicWorkflow** — JSON DSL для бизнес-процессов
| Параметр | Значение |
|----------|----------|
| **Роль** | Generic Temporal Workflow, интерпретирующий JSON-описание шагов |
| **Где живёт** | Kotlin Backend — один класс `DynamicWorkflowImpl`, все процессы — это JSON |
| **JSON DSL** | Набор типов шагов: `human_task`, `condition`, `timer`, `action`, `parallel` |

#### Типы шагов JSON DSL

```json
// human_task — задача человеку (через Directus)
{ "type": "human_task", "name": "approve", "assignee": "manager",
  "form": "deal_approval", "timeout": "72h", "on_timeout": "escalate" }

// condition — ветвление
{ "type": "condition", "if": "amount > 100000",
  "then": [ { "type": "human_task", ... } ],
  "else": [ { "type": "action", ... } ] }

// timer — ожидание
{ "type": "timer", "duration": "7d", "on_fire": [ { "type": "action", ... } ] }

// action — вызов API (Directus, Telegram, Email)
{ "type": "action", "api": "directus", "endpoint": "/items/deals/{id}",
  "method": "PATCH", "body": { "status": "approved" } }

// parallel — параллельное выполнение
{ "type": "parallel", "branches": [
  [ { "type": "human_task", "assignee": "manager" } ],
  [ { "type": "action", "api": "telegram", "message": "..." } ]
] }
```

#### Как работает DynamicWorkflow

```
1. Temporal получает сигнал startWorkflow(name, input)
2. DynamicWorkflowImpl загружает JSON-definition по name из БД
3. Исполняет шаги последовательно (или параллельно)
4. Для human_task — создаёт запись в Directus (коллекция tasks),
   ждёт сигнала от пользователя
5. Для action — вызывает API (Directus, Telegram, Email, Webhook)
6. Для condition — вычисляет выражение (через простой script engine)
7. Для timer — Temporal.sleep()
8. История исполнения — в Temporal Server (temporal_* таблицы)
```

---

## Потоки данных (Data Flows)

### Сценарий 1: Согласование сделки (Основной)
```
[Менеджер в Directus]
    | меняет статус сделки на "needs_approval"
[Directus Flow (Webhook)]
    | POST /api/workflow/start-approval
[Kotlin Backend]
    | TemporalClient.startWorkflow("DealApprovalWorkflow")
[Temporal Server]
    | запускает Workflow-экзекутор
[Temporal Worker (в Backend)]
    | Activity "SendApprovalTask"
    | отправляет сигнал директору (email/TG)
[Директор отвечает "Approve"]
    | SignalDealApproval(true)
[Temporal Workflow]
    | Activity "UpdateDealStatus" -> PATCH /items/deals/{id}
[Directus]
    <- статус меняется на "approved"
```

### Сценарий 2: AI генерирует workflow
```
[Админ пишет в чат: "Если клиент не оплатил 7 дней — отправь SMS"]
    |
[Langflow Chat UI]
    | встроенный чат-интерфейс Langflow
[Langflow Pipeline]
    | Chat Input → Prompt Template → Ollama → JSON Parser → Webhook
[Ollama]
    | возвращает JSON DSL (шаги workflow)
[Kotlin Backend — WebhookHandler]
    | парсит JSON → сохраняет в БД (workflow_definitions)
    | → регистрирует в Temporal как DynamicWorkflow
[Temporal Server]
    <- workflow доступен для запуска (по имени)
```

### Сценарий 3: AI автозаполнение клиента
```
[Менеджер вводит "ООО Ромашка" в Directus]
    | Directus Flow (Event Hook)
[Kotlin Backend]
    | отправляет название в Langflow
[Langflow + Ollama]
    | ищет в ChromaDB (база ИНН/ОКВЭД)
[Ollama]
    | возвращает ИНН, ОКВЭД, адрес
[Kotlin Backend]
    | PATCH /items/clients/{id}
[Directus]
    <- поля заполнены автоматически
```

### Сценарий 4: Дашборд директора
```
[Директор открывает Metabase]
    |
[Metabase Dashboard]
    | SQL Query -> PostgreSQL (native query)
[PostgreSQL]
    <- агрегированные данные (сумма сделок по статусам)
[Metabase]
    <- визуализация: графики, воронки, KPI
```

### Сценарий 5: Админ описывает новый процесс через чат
```
[Админ открывает Langflow Chat UI (:7860)]
    |
[Пишет: "Сделай заявку на отпуск. Согласование: руководитель.
         Если >14 дней, то директор. При отказе — уведомление в Telegram."]
    |
[Langflow Pipeline "Chat-to-Workflow"]
    | Chat Input → Prompt Template (инструкция формата)
    | → Ollama (Qwen2.5) → JSON Parser → Webhook Node
    |
[Kotlin Backend — POST /api/ai/langflow-webhook]
    |
    | 1. Парсит JSON → валидирует
    | 2. Directus Schema API: создаёт коллекцию leave_request
    |    (поля: dates, type, comment, status)
    | 3. Сохраняет JSON DSL в таблицу business.workflow_definitions
    | 4. Регистрирует в Temporal: newWorkflowDefinition("LeaveApproval")
    | 5. Привязывает Directus Flow: при создании leave_request → Temporal
    |
[Directus]
    ← форма "Заявка на отпуск" доступна сотрудникам
[Temporal]
    ← workflow "LeaveApproval" готов к запуску
```

## Распределение данных

| Данные | Где хранятся | Кто пишет | Кто читает |
|--------|--------------|-----------|------------|
| Клиенты, Сделки, Товары | PostgreSQL (`directus_*`) | Directus | Directus, Metabase, Backend |
| Workflow-определения (JSON DSL) | PostgreSQL (`business.workflow_definitions`) | Админ через Langflow чат | DynamicWorkflow, Temporal Server |
| История workflow | PostgreSQL (`temporal_*`) | Temporal Server | Temporal Web, Backend |
| AI-пайплайны | PostgreSQL (`langflow_*`) | Langflow UI | Backend, Langflow |
| Векторы (эмбеддинги) | ChromaDB | Langflow (RAG pipeline) | Langflow (при запросах) |
| Файлы (сканы, фото) | Directus uploads (диск) | Directus | Directus, Metabase |
| Бизнес-логика | Kotlin Backend (код) | Разработчики | Все сервисы через API |

---

## Безопасность

### Сетевая изоляция
- Все сервисы в одном `docker network`
- Внешние порты: только 3000, 8055, 7860, 8233
- Внутренние порты (Postgres, Ollama, Chroma) — только для контейнеров

### Аутентификация
- **Directus:** Встроенная (JWT + роли)
- **Temporal:** mTLS (dev — без авторизации, для продакшена настроить)
- **Metabase:** Встроенная (email + пароль, SSO)
- **Langflow:** Без авторизации — **нужно закрыть через nginx!**
- **Backend:** API Key / JWT

### Рекомендации для продакшена
1. Поставить **Nginx** как reverse proxy + SSL (Let's Encrypt)
2. Закрыть Langflow и Ollama от внешнего доступа
3. Сменить все дефолтные пароли через `.env` файл
4. Настроить бэкапы PostgreSQL (`pg_dump` по cron)

---

## Быстрый старт

```bash
# 1. Клонировать репозиторий
git clone https://github.com/your-org/openflow-crm.git
cd openflow-crm

# 2. Настроить переменные окружения
cp .env.example .env
nano .env  # поменять пароли

# 3. Запустить весь стек
docker compose up -d

# 4. Подождать 2-3 минуты (скачивание моделей Ollama)
docker compose logs -f ollama

# 5. Открыть сервисы
# Directus:    http://localhost:8055     (admin@crm.local / admin)
# Temporal:    http://localhost:8233     (Web UI)
# Temporal:    localhost:7233            (gRPC SDK endpoint)
# Metabase:    http://localhost:3000     (регистрация)
# Langflow:    http://localhost:7860
# Backend API: http://localhost:8080
```

---

## Масштабирование

### Для малого бизнеса (до 50 пользователей)
- 1 сервер: 4 vCPU, 16 GB RAM, 100 GB SSD
- Все сервисы на одной машине
- SQLite можно использовать вместо Postgres (но не рекомендуется)

### Для среднего бизнеса (50-500 пользователей)
- 1 сервер: 8 vCPU, 32 GB RAM, 500 GB SSD
- Выделить GPU для Ollama (RTX 3090/4090)
- Настроить бэкапы PostgreSQL

### Для Enterprise (500+ пользователей)
- Kubernetes вместо Docker Compose
- Отдельные инстансы Postgres (master-slave)
- Отдельный кластер Ollama с балансировкой
- Redis для кэширования
- S3-совместимое хранилище для файлов

---

## Что дальше?

Архитектура готова. Следующие шаги:

1. **Создать GitHub репозиторий** с этим `ARCHITECTURE.md`
2. **Добавить `docker-compose.yml`** и `.env.example`
3. **Записать демо-видео** (3 минуты: запуск -> создание сделки -> согласование)
4. **Написать `ROADMAP.md`** с этапами разработки
5. **Пригласить первых контрибьюторов** (Kotlin, Temporal, Langflow разработчиков)

**Готово к запуску!**
