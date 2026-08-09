#!/usr/bin/env bash
# ===========================================
# OpenFlow CRM — Health Check Script
# ===========================================
# Usage: ./scripts/health-check.sh
# ===========================================

set -euo pipefail

RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

# Через Nginx (основной вход)
SERVICES=(
  "Nginx|http://localhost:80|5"
  "Directus (через nginx)|http://localhost/server/info|10"
  "Backend API (через nginx)|http://localhost/api/workflow/list|10"
  "Backend Health|http://localhost:8080/actuator/health|10"
  "Temporal Web (через nginx)|http://localhost/workflow|10"
  "Metabase (через nginx)|http://localhost/analytics/api/health|10"
  "Langflow (через nginx)|http://localhost/ai|10"
)

echo "==========================================="
echo " OpenFlow CRM — Health Check"
echo "==========================================="
echo ""

HEALTHY=0
UNHEALTHY=0

for service in "${SERVICES[@]}"; do
  IFS='|' read -r name url timeout <<< "$service"
  printf "Checking %-35s " "$name..."
  if curl -sfk --max-time "$timeout" "$url" > /dev/null 2>&1; then
    echo -e "${GREEN}✓ HEALTHY${NC}"
    ((HEALTHY++))
  else
    echo -e "${RED}✗ UNHEALTHY${NC}"
    ((UNHEALTHY++))
  fi
done

echo ""
echo "==========================================="
echo -e "Results: ${GREEN}$HEALTHY healthy${NC} | ${RED}$UNHEALTHY unhealthy${NC}"
echo "==========================================="
echo ""

# Direct internal checks (if direct ports are open)
for svc in "Ollama|http://localhost:11434/api/tags|5" "ChromaDB|http://localhost:8000/api/v1/heartbeat|5"; do
  IFS='|' read -r name url timeout <<< "$svc"
  if curl -sfk --max-time "$timeout" "$url" > /dev/null 2>&1; then
    printf "Checking %-35s " "$name..."
    echo -e "${YELLOW}⚠ INTERNAL${NC}"
  fi
done

if [ "$UNHEALTHY" -gt 0 ]; then
  exit 1
fi
