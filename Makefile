# =============================================================================
# BananaBillPro — Makefile
# =============================================================================
# Usage:
#   make help          — Show all available commands
#   make dev           — Start full stack locally (docker-compose)
#   make build         — Build all services
#   make test          — Run all tests
#   make deploy-staging — Deploy to staging
# =============================================================================

.PHONY: help dev down build test lint clean docker-build docker-push \
        deploy-staging deploy-prod logs backup restore

# Default
help: ## Show available commands
	@echo ""
	@echo "🍌 BananaBillPro — Available Commands"
	@echo "======================================"
	@grep -E '^[a-zA-Z_-]+:.*?## .*$$' $(MAKEFILE_LIST) | \
		awk 'BEGIN {FS = ":.*?## "}; {printf "  \033[36m%-20s\033[0m %s\n", $$1, $$2}'
	@echo ""

# ======================== DEVELOPMENT ========================

dev: ## Start full stack locally (docker-compose up)
	docker compose up -d
	@echo "✅ Stack started. Frontend: http://localhost | Gateway: http://localhost:8080"

down: ## Stop all services
	docker compose down
	@echo "✅ All services stopped."

dev-logs: ## Follow all service logs
	docker compose logs -f --tail=100

dev-restart: ## Restart all app services (not infra)
	docker compose restart identity-service farmer-service billing-service analytics-service gateway
	@echo "✅ App services restarted."

# ======================== BUILD ========================

build: ## Build all backend services (Maven)
	cd backend && mvn compile -q
	@echo "✅ Backend compiled."

build-frontend: ## Build frontend (Vite)
	cd frontend && npm run build
	@echo "✅ Frontend built."

package: ## Package all services into JARs
	cd backend && mvn package -DskipTests -q
	@echo "✅ JARs packaged."

# ======================== TEST ========================

test: ## Run all backend tests
	cd backend && mvn test

test-frontend: ## Run frontend type check
	cd frontend && npx tsc --noEmit
	@echo "✅ TypeScript: zero errors."

lint: ## TypeScript type check + Maven compile check
	@$(MAKE) build
	@$(MAKE) test-frontend
	@echo "✅ All checks passed."

# ======================== DOCKER ========================

REGISTRY ?= ghcr.io
IMAGE_PREFIX ?= $(REGISTRY)/bananabillpro
TAG ?= latest

docker-build: package ## Build all Docker images
	@for svc in identity-service farmer-service billing-service analytics-service gateway; do \
		echo "→ Building $$svc..."; \
		docker build -t $(IMAGE_PREFIX)/$$svc:$(TAG) backend/$$svc/; \
	done
	docker build -t $(IMAGE_PREFIX)/frontend:$(TAG) frontend/
	docker build -t $(IMAGE_PREFIX)/nginx:$(TAG) nginx/
	@echo "✅ All images built."

docker-push: ## Push all images to registry
	@for svc in identity-service farmer-service billing-service analytics-service gateway frontend nginx; do \
		echo "→ Pushing $$svc..."; \
		docker push $(IMAGE_PREFIX)/$$svc:$(TAG); \
	done
	@echo "✅ All images pushed."

# ======================== DEPLOY ========================

deploy-staging: docker-build docker-push ## Deploy to staging (K8s)
	cd k8s && bash deploy.sh staging $(TAG)
	@echo "✅ Deployed to staging."

deploy-prod: docker-build docker-push ## Deploy to production (K8s)
	cd k8s && bash deploy.sh production $(TAG)
	@echo "✅ Deployed to production."

# ======================== DATABASE ========================

backup: ## Run MongoDB backup now
	docker compose exec mongodb-backup bash /scripts/mongodb-backup.sh
	@echo "✅ Backup complete."

restore: ## Restore MongoDB from backup (usage: make restore BACKUP=/path/to/dir)
	@test -n "$(BACKUP)" || (echo "❌ Usage: make restore BACKUP=/backups/mongodb/xxx" && exit 1)
	bash scripts/mongodb-restore.sh $(BACKUP)

# ======================== CLEANUP ========================

clean: ## Clean all build artifacts
	cd backend && mvn clean -q
	rm -rf frontend/dist frontend/node_modules/.cache
	@echo "✅ Cleaned."

clean-docker: ## Remove all BananaBillPro Docker images
	docker images --filter "reference=$(IMAGE_PREFIX)/*" -q | xargs -r docker rmi -f
	@echo "✅ Docker images cleaned."

# ======================== MONITORING ========================

status: ## Show running services status
	docker compose ps

health: ## Check health of all services
	@echo "Identity:  $$(curl -s http://localhost:8081/actuator/health | head -c 50)"
	@echo "Farmer:    $$(curl -s http://localhost:8082/actuator/health | head -c 50)"
	@echo "Billing:   $$(curl -s http://localhost:8083/actuator/health | head -c 50)"
	@echo "Analytics: $$(curl -s http://localhost:8084/actuator/health | head -c 50)"
	@echo "Gateway:   $$(curl -s http://localhost:8080/actuator/health | head -c 50)"
