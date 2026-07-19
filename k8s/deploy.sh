#!/bin/bash
# ===================================================================
# 🍌 BananaBillPro — Kubernetes Deploy Script
# ===================================================================
# Usage:
#   ./k8s/deploy.sh                  # Full deploy
#   ./k8s/deploy.sh --build          # Build & push images first
#   ./k8s/deploy.sh --rollback       # Rollback all deployments
# ===================================================================

set -e

REGISTRY="${REGISTRY:-bananabill}"
TAG="${TAG:-latest}"
NAMESPACE="${NAMESPACE:-default}"
SERVICES=("gateway" "identity-service" "farmer-service" "billing-service" "analytics-service")

RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; BLUE='\033[0;34m'; NC='\033[0m'
log()  { echo -e "${BLUE}[INFO]${NC}  $1"; }
ok()   { echo -e "${GREEN}[OK]${NC}    $1"; }
warn() { echo -e "${YELLOW}[WARN]${NC}  $1"; }
err()  { echo -e "${RED}[ERROR]${NC} $1"; exit 1; }

# ---- Parse args ----
BUILD=false; ROLLBACK=false
for arg in "$@"; do
  case $arg in
    --build)    BUILD=true ;;
    --rollback) ROLLBACK=true ;;
  esac
done

# ---- Rollback ----
if [ "$ROLLBACK" = true ]; then
  warn "Rolling back all deployments..."
  for svc in "${SERVICES[@]}"; do
    kubectl rollout undo deployment/$svc -n $NAMESPACE && ok "Rolled back $svc" || warn "Could not rollback $svc"
  done
  exit 0
fi

echo ""
echo "======================================================"
echo "  🍌 BananaBillPro — Kubernetes Deployment"
echo "  Registry: ${REGISTRY}  Tag: ${TAG}  NS: ${NAMESPACE}"
echo "======================================================"
echo ""

# ---- Build & Push images ----
if [ "$BUILD" = true ]; then
  log "Building and pushing Docker images..."
  SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
  BACKEND_DIR="$(dirname "$SCRIPT_DIR")/backend"

  for svc in "${SERVICES[@]}"; do
    log "Building ${REGISTRY}/${svc}:${TAG}..."
    docker build \
      --build-arg SERVICE=$svc \
      -f "$BACKEND_DIR/Dockerfile.service" \
      -t "${REGISTRY}/${svc}:${TAG}" \
      "$BACKEND_DIR"
    docker push "${REGISTRY}/${svc}:${TAG}"
    ok "Pushed ${REGISTRY}/${svc}:${TAG}"
  done
fi

# ---- Apply K8s manifests (order matters) ----
K8S_DIR="$(cd "$(dirname "$0")" && pwd)"

log "Step 1/5 — Applying ConfigMap & Secrets..."
kubectl apply -f "$K8S_DIR/configmap.yaml" -n $NAMESPACE
ok "ConfigMap & Secrets applied"

log "Step 2/5 — Applying RBAC & Network Policies..."
kubectl apply -f "$K8S_DIR/rbac-and-network-policy.yaml" -n $NAMESPACE
ok "RBAC & Network Policies applied"

log "Step 3/5 — Applying Services..."
kubectl apply -f "$K8S_DIR/service.yaml" -n $NAMESPACE
ok "Services applied"

log "Step 4/5 — Applying Deployments..."
kubectl apply -f "$K8S_DIR/deployment.yaml" -n $NAMESPACE
ok "Deployments applied"

log "Step 5/5 — Applying HPA & Ingress..."
kubectl apply -f "$K8S_DIR/hpa.yaml" -n $NAMESPACE
kubectl apply -f "$K8S_DIR/ingress.yaml" -n $NAMESPACE
ok "HPA & Ingress applied"

# ---- Wait for rollout ----
echo ""
log "Waiting for deployments to be ready..."
for svc in "${SERVICES[@]}"; do
  log "  Waiting: $svc..."
  kubectl rollout status deployment/$svc -n $NAMESPACE --timeout=300s && ok "  $svc is ready" || warn "  $svc rollout timeout"
done

# ---- Status summary ----
echo ""
echo "======================================================"
echo "  📊 Deployment Status"
echo "======================================================"
kubectl get deployments -n $NAMESPACE -l app.kubernetes.io/part-of=bananabill \
  -o custom-columns="NAME:.metadata.name,READY:.status.readyReplicas,DESIRED:.spec.replicas,IMAGE:.spec.template.spec.containers[0].image"

echo ""
echo "======================================================"
echo "  📈 HPA Status"
echo "======================================================"
kubectl get hpa -n $NAMESPACE -l app.kubernetes.io/part-of=bananabill \
  -o custom-columns="NAME:.metadata.name,MIN:.spec.minReplicas,MAX:.spec.maxReplicas,CURRENT:.status.currentReplicas,CPU:.status.currentMetrics[0].resource.current.averageUtilization"

echo ""
ok "🍌 BananaBillPro deployed successfully!"
echo ""
echo "  Gateway:    http://$(kubectl get ingress bananabill-ingress -n $NAMESPACE -o jsonpath='{.status.loadBalancer.ingress[0].hostname}' 2>/dev/null || echo 'pending'):8080"
echo "  Zipkin:     kubectl port-forward svc/zipkin-service 9411:9411 -n $NAMESPACE"
echo "  RabbitMQ:   kubectl port-forward svc/rabbitmq-service 15672:15672 -n $NAMESPACE"
