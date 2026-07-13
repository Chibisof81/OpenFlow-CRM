# ===========================================
# OpenFlow CRM — Makefile
# ===========================================

.PHONY: help up down restart logs status health backup restore setup seed

# Default target
help:
	@echo ""
	@echo "OpenFlow CRM — Available Commands:"
	@echo "==========================================="
	@echo "  make setup      - Copy .env.example to .env"
	@echo "  make up         - Start all services"
	@echo "  make down       - Stop all services"
	@echo "  make restart    - Restart all services"
	@echo "  make logs       - Tail logs from all services"
	@echo "  make status     - Show container status"
	@echo "  make health     - Run health checks"
	@echo "  make backup     - Backup PostgreSQL database"
	@echo "  make restore    - Restore from backup"
	@echo "  make build      - Build backend Docker image"
	@echo "  make seed       - Seed Directus schema (collections, fields, roles)"
	@echo "  make pull       - Pull latest Docker images"
	@echo "  make clean      - Remove all volumes (DESTRUCTIVE)"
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
