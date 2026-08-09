# ===========================================
# OpenFlow CRM — Makefile
# ===========================================

.PHONY: help up down restart logs status health backup restore setup seed setup-ssl setup-auth

# Default target
help:
	@echo ""
	@echo "OpenFlow CRM — Available Commands:"
	@echo "==========================================="
	@echo "  make setup       - Copy .env.example to .env"
	@echo "  make up          - Start all services"
	@echo "  make down        - Stop all services"
	@echo "  make restart     - Restart all services"
	@echo "  make logs        - Tail logs from all services"
	@echo "  make status      - Show container status"
	@echo "  make health      - Run health checks"
	@echo "  make backup      - Manual PostgreSQL backup"
	@echo "  make restore     - Restore from backup"
	@echo "  make build       - Build backend Docker image"
	@echo "  make seed        - Seed Directus schema (collections, fields, roles)"
	@echo "  make setup-metabase - Auto-configure Metabase (datasource + dashboards)"
	@echo "  make setup-ssl   - Generate self-signed SSL cert for dev"
	@echo "  make setup-auth  - Create basic auth for /ai (Langflow)"
	@echo "  make seed-kb     - Seed knowledge base for RAG Chatbot"
	@echo "  make pull        - Pull latest Docker images"
	@echo "  make clean       - Remove all volumes (DESTRUCTIVE)"
	@echo "  make prod-check  - Verify production readiness"
	@echo ""

# Setup: create .env from .env.example
setup:
	@if [ ! -f .env ]; then \
		cp .env.example .env; \
		echo ".env created from .env.example — edit it before starting!"; \
	else \
		echo ".env already exists — skipping"; \
	fi

# Start all services
up: setup
	docker compose up -d
	@echo ""
	@echo "Services starting... Run 'make health' to check status."

# Stop all services
down:
	docker compose down

# Restart all services
restart:
	docker compose restart

# Tail logs
logs:
	docker compose logs -f --tail=100

# Logs for specific service
logs-%:
	docker compose logs -f --tail=100 $*

# Show container status
status:
	docker compose ps

# Health check
health:
	@./scripts/health-check.sh

# Backup PostgreSQL database
BACKUP_DIR := ./backups
TIMESTAMP := $(shell date +%Y%m%d_%H%M%S)

backup:
	@mkdir -p $(BACKUP_DIR)
	docker compose exec -T postgres pg_dump -U crm crm_db > $(BACKUP_DIR)/backup_$(TIMESTAMP).sql
	@echo "Backup saved to $(BACKUP_DIR)/backup_$(TIMESTAMP).sql"

# Restore from backup
restore:
	@echo "Usage: make restore FILE=./backups/backup_YYYYMMDD_HHMMSS.sql"
	@test -n "$(FILE)" || (echo "Error: FILE not specified" && exit 1)
	@test -f "$(FILE)" || (echo "Error: File $(FILE) not found" && exit 1)
	docker compose exec -T postgres psql -U crm -d crm_db < $(FILE)
	@echo "Database restored from $(FILE)"

# Pull latest images
pull:
	docker compose pull

# Build backend image
build:
	docker compose build backend

# Seed Directus schema (collections, fields, roles, sample data)
seed:
	@echo "Seeding Directus schema..."
	@./scripts/seed-directus.sh

# Setup Metabase (datasource, dashboards, questions)
setup-metabase:
	@echo "Setting up Metabase..."
	@./scripts/setup-metabase.sh

# Generate self-signed SSL certificate for dev
setup-ssl:
	@./scripts/setup-ssl.sh

# Create basic auth password file for Langflow (/ai)
setup-auth:
	@./scripts/setup-htpasswd.sh

# Seed knowledge base for RAG Chatbot
seed-kb:
	@./scripts/seed-knowledge-base.sh

# Production readiness check
prod-check:
	@echo "==========================================="
	@echo " Production Readiness Check"
	@echo "==========================================="
	@echo ""
	@ERRORS=0; \
	if [ ! -f .env ]; then echo "  [✗] .env file missing"; ERRORS=$$((ERRORS+1)); \
	else \
		grep -q "change_me" .env && { echo "  [✗] .env still has default passwords (change_me)"; ERRORS=$$((ERRORS+1)); } || echo "  [✓] .env passwords changed"; \
	fi; \
	if [ ! -f nginx/.htpasswd ]; then echo "  [✗] nginx/.htpasswd missing (run 'make setup-auth')"; ERRORS=$$((ERRORS+1)); else echo "  [✓] Basic auth configured"; fi; \
	if [ ! -f nginx/ssl/cert.pem ]; then echo "  [✗] SSL cert missing (run 'make setup-ssl')"; ERRORS=$$((ERRORS+1)); else echo "  [✓] SSL certificate present"; fi; \
	if [ -f docker-compose.yml ]; then \
		grep -q "8055:8055" docker-compose.yml && { echo "  [✗] Directus port 8055 is exposed (should be commented in production)"; ERRORS=$$((ERRORS+1)); } || echo "  [✓] Directus port not exposed"; \
		grep -q "3000:3000" docker-compose.yml && { echo "  [✗] Metabase port 3000 is exposed (should be commented in production)"; ERRORS=$$((ERRORS+1)); } || echo "  [✓] Metabase port not exposed"; \
		grep -q "7860:7860" docker-compose.yml && { echo "  [✗] Langflow port 7860 is exposed (should be commented in production)"; ERRORS=$$((ERRORS+1)); } || echo "  [✓] Langflow port not exposed"; \
		grep -q "11434:11434" docker-compose.yml && { echo "  [✗] Ollama port 11434 is exposed (should be removed in production)"; ERRORS=$$((ERRORS+1)); } || echo "  [✓] Ollama port not exposed"; \
	fi; \
	echo ""; \
	if [ "$$ERRORS" -gt 0 ]; then \
		echo "  Found $$ERRORS issue(s) to fix before production."; \
		exit 1; \
	else \
		echo "  All checks passed! Ready for production."; \
	fi

# Clean: remove volumes (DESTRUCTIVE!)
clean:
	@echo "WARNING: This will delete all data volumes!"
	@read -p "Are you sure? (y/N) " confirm; \
	if [ "$$confirm" = "y" ]; then \
		docker compose down -v; \
		echo "Volumes removed."; \
	else \
		echo "Aborted."; \
	fi
