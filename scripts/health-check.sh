#!/usr/bin/env bash
# ===========================================
# OpenFlow CRM — Health Check Script
# ===========================================
# Usage: ./scripts/health-check.sh
# ===========================================

set -euo pipefail

# Colors
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

# Services to check: name|url|timeout
SERVICES=(
  "PostgreSQL|http://localhost:5432|5"
  "Directus|http://localhost:8055/server/info|10"
  "Flowable Task|http://localhost:8081/flowable-task|10"
  "Flowable Modeler|http://localhost:8082/flowable-modeler|10"
  "Appsmith|http://localhost:80/api/health|10"
  "Backend|http://localhost:8080/actuator/health|10"
  "Langflow|http://localhost:7860/api/v1/health|10"
  "Ollama|http://localhost:11434/api/tags|10"
  "ChromaDB|http://localhost:8000/api/v1/heartbeat|10"
)

echo "==========================================="
echo " OpenFlow CRM — Health Check"
echo "==========================================="
echo ""

HEALTHY=0
UNHEALTHY=0

for service in "${SERVICES[@]}"; do
  IFS='|' read -r name url timeout <<< "$service"
  
  printf "Checking %-20s " "$name..."
  
  if curl -sf --max-time "$timeout" "$url" > /dev/null 2>&1; then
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

if [ "$UNHEALTHY" -gt 0 ]; then
  exit 1
fi
