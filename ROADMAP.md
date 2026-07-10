# ROADMAP — OpenFlow CRM

**Ресурсы:** Solo dev + AI (vibecoding)
**Подход:** Directus/Appsmith для UI, приоритет — backend и процессы

---

## Этап 0 — Инфраструктура (1 неделя)

- [ ] GitHub репозиторий
- [ ] `docker-compose.yml` (8 сервисов)
- [ ] `.env.example`
- [ ] Health-check скрипты
- [ ] `Makefile` (up, down, logs, backup)

**Результат:** `docker compose up -d` → весь стек работает.

---

## Этап 1 — Data Layer (2 недели)

- [ ] Directus: схема БД (клиенты, сделки, товары, документы)
- [ ] PostgreSQL: миграции, индексы, тестовые данные
- [ ] Roles/Permissions (менеджер, директор, админ)
- [ ] CRUD через Directus API + UI

**Результат:** Данные вводятся и управляются через Directus.

---

## Этап 2 — Process Engine ★ ПРИОРИТЕТ (3 недели)

- [ ] Spring Boot 3 + Flowable Starter
- [ ] BPMN «Согласование сделки»
- [ ] Webhook: Directus → Backend → Flowable
- [ ] Flowable Task App: задачи для директора
- [ ] Второй BPMN-процесс (например, «Новый клиент»)

**Результат:** Бизнес-процессы работают через Flowable.

---

## Этап 3 — Kotlin Backend (2 недели)

- [ ] REST API: `/api/deals`, `/api/clients`, `/api/approvals`
- [ ] Интеграция с Directus API
- [ ] Webhook handlers
- [ ] Логирование, ошибки, retry

**Результат:** Бэкенд связывает Directus ↔ Flowable.

---

## Этап 4 — Dashboards (отложен)

- [ ] Metabase → PostgreSQL
- [ ] Дашборд директора (воронка, суммы)
- [ ] Отчёт по менеджерам

> Запускается после стабильности Этапов 0-3.

---

## Этап 5 — Security & Production (1 неделя)

- [ ] Nginx reverse proxy + SSL
- [ ] Смена паролей
- [ ] Закрытие Langflow/Ollama
- [ ] Бэкапы PostgreSQL

**Результат:** Готово к реальному использованию.

---

## Этап 6 — AI Layer (2 недели)

- [ ] Ollama: загрузка моделей
- [ ] Langflow: Text-to-BPMN
- [ ] ChromaDB: база знаний
- [ ] RAG-pipeline

**Результат:** AI-функции работают.

---

## Этап 7 — Testing & Docs (параллельно)

- [ ] Unit-тесты Backend
- [ ] E2E-тесты сценариев
- [ ] API-документация
- [ ] README

---

## Таймлайн

| Этап | Длительность | Кумулятивно |
|------|-------------|-------------|
| 0 — Инфраструктура | 1 неделя | 1 неделя |
| 1 — Data Layer | 2 недели | 3 недели |
| 2 — Process Engine ★ | 3 недели | 6 недель |
| 3 — Backend Core | 2 недели | 8 недель |
| 4 — Dashboards (отложен) | — | — |
| 5 — Security | 1 неделя | 9 недель |
| 6 — AI Layer | 2 недели | 11 недель |
| 7 — Testing & Docs | параллельно | — |

**MVP готов через ~11 недель.**

---

## Зависимости

```
0 → 1 → 2 → 3 → 5 → 6
            ↓
          4 (Dashboards, отложен)
```

Все этапы последовательные. Dashboards (Этап 4) — когда основное работает стабильно.
