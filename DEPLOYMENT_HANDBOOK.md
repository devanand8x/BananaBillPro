# BananaBillPro Deployment Handbook

**Version:** 1.0  
**Date:** April 15, 2026  
**Status:** Complete Analysis & Quick Start Guide

---

## Quick Navigation

1. **[Local Development Setup](#local-development-setup)**
2. **[Kubernetes Deployment](#kubernetes-deployment)**
3. **[Troubleshooting Guide](#troubleshooting)**
4. **[Monitoring & Operations](#monitoring--operations)**
5. **[Security Checklist](#security-checklist)**

---

## Local Development Setup

### Prerequisites
- Docker & Docker Compose installed
- Java 17 JDK
- Maven 3.8.5+
- Node.js 16+ & npm
- Git

### Step 1: Start Infrastructure

```bash
cd d:\BananaBillPro
docker-compose up -d

# Wait for both services to be healthy (30 seconds)
docker-compose ps

# Expected output:
# ✅ bananabill-mongodb: UP, healthy
# ✅ bananabill-redis: UP, healthy
```

### Step 2: Build Backend Services

```bash
cd backend

# Build all microservices
mvn clean package -DskipTests -q

# Expected JARs:
# - gateway/target/gateway-1.0.0.jar
# - identity-service/target/identity-service-1.0.0.jar
# - farmer-service/target/farmer-service-1.0.0.jar
# - billing-service/target/billing-service-1.0.0.jar
# - analytics-service/target/analytics-service-1.0.0.jar

# Total time: ~2-3 minutes (first run)
```

### Step 3: Start Backend Services (Option A: Automated)

```bash
# From project root, run startup script
./start-backend.sh

# Or on Windows (PowerShell):
bash start-backend.sh

# Services will start in order:
# 1. Gateway (8080) - 10s delay
# 2. Identity (8081) - 10s delay  
# 3. Farmer (8082) - 10s delay
# 4. Billing (8083) - 10s delay
# 5. Analytics (8084) - auto

# Total startup: ~5 minutes
```

### Step 3b: Start Backend Services (Option B: Manual)

```bash
# Terminal 1: Gateway
cd backend/gateway
java -jar target/gateway-1.0.0.jar

# Terminal 2: Identity (after Gateway started)
cd backend/identity-service
java -jar target/identity-service-1.0.0.jar

# Terminal 3: Farmer (after Identity started)
cd backend/farmer-service
java -jar target/farmer-service-1.0.0.jar

# Terminal 4: Billing (after Farmer started)
cd backend/billing-service
java -jar target/billing-service-1.0.0.jar

# Terminal 5: Analytics (after Billing started)
cd backend/analytics-service
java -jar target/analytics-service-1.0.0.jar

# Each will print: "Started [ServiceName] in X.XXX seconds"
```

### Step 4: Start Frontend

```bash
cd frontend

# Install dependencies (first run only)
npm install

# Start Vite dev server
npm run dev

# Output:
# ➜  Local:   http://localhost:5173/
# ➜  press h to show help

# Open browser to http://localhost:5173
```

### Step 5: Verify All Services

```bash
# Check all services are responding
curl http://localhost:8080/api/actuator/health     # Gateway
curl http://localhost:8081/api/actuator/health     # Identity
curl http://localhost:8082/api/actuator/health     # Farmer
curl http://localhost:8083/api/actuator/health     # Billing
curl http://localhost:8084/api/actuator/health     # Analytics

# Expected response: {"status":"UP","..."}

# Test login endpoint
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"mobile":"9876543210","password":"Password123!"}'
```

### Step 6: Development Workflow

```bash
# Frontend changes auto-reload (HMR)
# Backend changes require:

# Option A: Restart service manually
# (stop terminal, rebuild JAR, restart)

# Option B: Use Maven Spring Boot plugin (if configured)
mvn spring-boot:run -Dspring-boot.run.mainClass="com.bananabill.service.IdentityServiceApplication"

# Run tests while developing
npm run test:ui           # Frontend unit tests UI
mvn test                  # Backend unit tests

# Load testing (optional)
cd tests/load
npm install
k6 run quick-test.yml     # Quick 1 VU baseline

# E2E testing
cd frontend
npm run build:dev         # Build with source maps
npx playwright test --headed  # Run E2E tests visually
```

---

## Kubernetes Deployment

### Prerequisites
- kubectl configured & cluster access
- Docker registry (Docker Hub, ECR, etc.)
- 3+ worker nodes (for HA)
- PersistentVolume provisioning enabled

### Step 1: Build & Push Docker Image

```bash
# Build Docker image
docker build -t <your-registry>/bananabill-backend:1.0.0 .

# Push to registry
docker push <your-registry>/bananabill-backend:1.0.0

# Update k8s/deployment.yaml:
# FROM: image: bananabill-backend:latest
# TO:   image: <your-registry>/bananabill-backend:1.0.0
```

### Step 2: Create K8s Namespace & Secrets

```bash
# Create namespace (optional)
kubectl create namespace bananabill

# Create MongoDB secret
kubectl create secret generic mongodb-secrets \
  --from-literal=uri=mongodb+srv://user:pass@cluster.mongodb.net/bananabill \
  -n bananabill

# Create JWT secret (generate securely!)
# Generate: openssl rand -base64 32
JWT_SECRET=$(openssl rand -base64 32)
kubectl create secret generic jwt-secrets \
  --from-literal=secret=$JWT_SECRET \
  -n bananabill

# Create Twilio secret
kubectl create secret generic twilio-secrets \
  --from-literal=account-sid=<YOUR_ACCOUNT_SID> \
  --from-literal=auth-token=<YOUR_AUTH_TOKEN> \
  -n bananabill

# Create ConfigMap
kubectl create configmap app-config \
  --from-literal=spring.profile=prod \
  -n bananabill
```

### Step 3: Update Manifests

Edit `k8s/deployment.yaml`:
```yaml
spec:
  template:
    spec:
      containers:
      - name: backend
        image: <YOUR_REGISTRY>/bananabill-backend:1.0.0  # Update this
        imagePullPolicy: Always                          # Update this
```

### Step 4: Deploy to Kubernetes

```bash
# Apply all manifests
kubectl apply -f k8s/deployment.yaml -n bananabill
kubectl apply -f k8s/service.yaml -n bananabill
kubectl apply -f k8s/rbac-and-network-policy.yaml -n bananabill
kubectl apply -f k8s/hpa.yaml -n bananabill

# Expected output:
# deployment.apps/bananabill-backend created
# service/bananabill-backend-service created
# serviceaccount/bananabill-sa created
# role.rbac.authorization.k8s.io/bananabill-role created
# rolebinding.rbac.authorization.k8s.io/bananabill-rolebinding created
# horizontalpodautoscaler.autoscaling/bananabill-backend-hpa created
```

### Step 5: Verify Deployment

```bash
# Check deployment status
kubectl get deployments -n bananabill
kubectl rollout status deployment/bananabill-backend -n bananabill

# Expected: "deployment "bananabill-backend" successfully rolled out"

# Check pods are running
kubectl get pods -n bananabill

# Expected: 3 pods in Running state (initial replicas)

# Check Pod logs
kubectl logs -f deployment/bananabill-backend -n bananabill --tail=50

# Check HPA status
kubectl get hpa -n bananabill

# Expected: 3 pods currently, autoscaling 3-10

# Get service endpoint
kubectl get svc -n bananabill
# Expected: ClusterIP assigned (e.g., 10.x.x.x:80)
```

### Step 6: Expose Service (Choose One)

#### Option A: LoadBalancer (AWS, Azure, GCP)
```bash
kubectl patch svc bananabill-backend-service \
  -p '{"spec":{"type":"LoadBalancer"}}' \
  -n bananabill

# Get external IP
kubectl get svc bananabill-backend-service -n bananabill
# Access via: <EXTERNAL_IP>:80
```

#### Option B: NodePort (self-managed clusters)
```bash
kubectl patch svc bananabill-backend-service \
  -p '{"spec":{"type":"NodePort"}}' \
  -n bananabill

kubectl get svc bananabill-backend-service -n bananabill
# Node Port assigned (e.g., 30123)
# Access via: <NODE_IP>:30123
```

#### Option C: Ingress (recommended for production)
```bash
# Create ingress (requires ingress controller)
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  name: bananabill-ingress
  namespace: bananabill
spec:
  rules:
  - host: api.bananabill.com
    http:
      paths:
      - path: /
        pathType: Prefix
        backend:
          service:
            name: bananabill-backend-service
            port:
              number: 80
```

### Step 7: Setup HTTPS (Critical!)

```bash
# Install cert-manager (if not present)
kubectl apply -f https://github.com/cert-manager/cert-manager/releases/download/v1.10.0/cert-manager.yaml

# Create ClusterIssuer
apiVersion: cert-manager.io/v1
kind: ClusterIssuer
metadata:
  name: letsencrypt-prod
spec:
  acme:
    server: https://acme-v02.api.letsencrypt.org/directory
    email: admin@bananabill.com
    privateKeySecretRef:
      name: letsencrypt-prod
    solvers:
    - http01:
        ingress:
          class: nginx

# Update Ingress with TLS
metadata:
  annotations:
    cert-manager.io/cluster-issuer: "letsencrypt-prod"
spec:
  tls:
  - hosts:
    - api.bananabill.com
    secretName: bananabill-tls-cert
  rules:
  - host: api.bananabill.com
    http:
      paths:
      ...
```

---

## Troubleshooting

### Backend Services Won't Start

**Problem:** `Connection refused` or `Port already in use`

```bash
# Check if ports are in use
netstat -an | grep 808[0-4]  # Linux/Mac
netstat -ano | findstr "808"  # Windows

# Kill process on port
kill -9 $(lsof -t -i:8080)    # Linux
taskkill /PID <PID> /F        # Windows
```

**Problem:** `MongoDB connection failed`

```bash
# Verify MongoDB is running
docker-compose ps

# If not running, start it
docker-compose up -d mongodb

# Wait 30 seconds, check health
docker exec bananabill-mongodb mongosh --eval "db.adminCommand('ping')"

# Check logs
docker logs bananabill-mongodb --tail=20
```

**Problem:** `Java OutOfMemoryError`

```bash
# Increase heap memory in JAVA_OPTS
export JAVA_OPTS="-Xmx2g -Xms1g"

# Or in docker-compose:
environment:
  JAVA_OPTS: "-Xmx2g -Xms1g"
```

### Kubernetes Pod Crashes

**Problem:** `CrashLoopBackOff` status

```bash
# Check pod logs
kubectl logs <pod-name> -n bananabill --all-containers=true --previous

# Describe pod for events
kubectl describe pod <pod-name> -n bananabill

# Common issues:
# - Secret/ConfigMap missing
# - MongoDB URI wrong
# - Image pull failed

# Solution examples:
kubectl get secrets -n bananabill  # Verify secrets exist
kubectl get configmap -n bananabill # Verify configmaps exist
```

**Problem:** `Readiness probe failed`

```bash
# Check if /actuator/health/readiness returns 200
kubectl exec -it <pod-name> -c backend \
  -- curl -s http://localhost:8080/actuator/health/readiness | jq

# If fails, check pod logs:
kubectl logs <pod-name> -n bananabill --tail=100
```

### Frontend Build Issues

**Problem:** `npm install` fails

```bash
# Clear cache and reinstall
rm -rf node_modules package-lock.json
npm install

# If specific package fails:
npm install <package>@latest --save
```

**Problem:** `Vite build fails` with TypeScript errors

```bash
# Type check
npx tsc --noEmit

# Fix type errors
# Edit src/ files, check errors

# Rebuild
npm run build
```

**Problem:** E2E tests timeout

```bash
# Increase timeout in playwright.config.ts
timeout: 60000  // 60 seconds

# Or run with debug
npx playwright test --debug

# Check if Vite server is running:
npm run dev  # in another terminal
```

---

## Monitoring & Operations

### Health Checks

```bash
# All services expose /actuator/health
curl http://localhost:8080/api/actuator/health | jq

# Detailed information
curl http://localhost:8080/api/actuator/health/details | jq

# Expected response:
{
  "status": "UP",
  "components": {
    "mongodb": {"status": "UP"},
    "redis": {"status": "UP"},
    "diskSpace": {"status": "UP"},
    "livenessState": {"status": "UP"}
  }
}
```

### Metrics

```bash
# Prometheus metrics endpoint (if enabled)
curl http://localhost:8080/api/actuator/prometheus

# Metrics include:
# - http_requests_total
# - http_request_duration_seconds
# - mongodb_client_operations
# - redis_commands_duration_seconds
```

### Logs Investigation

```bash
# Local development:
docker-compose logs mongodb        # MongoDB logs
docker-compose logs redis          # Redis logs
tail -f logs/gateway.log           # Service logs (if file logging)

# Kubernetes:
kubectl logs deployment/bananabill-backend -n bananabill --all-containers
kubectl logs pod/<pod-name> -c backend -n bananabill
kubectl logs pod/<pod-name> -c backend -n bananabill --previous

# Follow logs in real-time
kubectl logs -f deployment/bananabill-backend -n bananabill
```

### Performance Monitoring

```bash
# CPU & Memory usage (Kubernetes)
kubectl top nodes -n bananabill
kubectl top pods -n bananabill

# HPA status
kubectl get hpa -w -n bananabill
# Watch real-time scaling decisions

# Database query performance (MongoDB)
# Enable profiling:
mongosh admin
db.setProfilingLevel(1, {slowms: 100})

# View slow queries:
db.system.profile.find({millis: {$gt: 100}}).pretty()
```

### Backup & Recovery

```bash
# MongoDB backup (local)
mongodump --uri="mongodb://localhost:27017/bananabill" \
  --out=./backup/

# MongoDB restore
mongorestore --uri="mongodb://localhost:27017/bananabill" \
  --dir=./backup/bananabill/

# Redis backup (already configured with AOF)
# AOF file: redis data stored at redis_data volume
# Backup mount: docker cp bananabill-redis:/data redis-backup
```

---

## Security Checklist

### Environment
- [ ] Remove `.env` from git history: `git filter-branch --tree-filter 'rm -f .env'`
- [ ] Add `.env` to `.gitignore`
- [ ] Revoke exposed JWT_SECRET
- [ ] Revoke exposed TWILIO credentials

### HTTPS/TLS
- [ ] Configure HTTPS in Nginx (or Ingress)
- [ ] Obtain SSL certificate (Let's Encrypt or commercial CA)
- [ ] Enable HSTS headers: `add_header Strict-Transport-Security "max-age=31536000" always;`
- [ ] Redirect HTTP → HTTPS

### Secrets Management
- [ ] Use K8s Secrets for all credentials
- [ ] Implement secret rotation policy (90-day cycle)
- [ ] Enable audit logging for secret access
- [ ] Use ServiceAccount tokens instead of static credentials

### Network Security
- [ ] Apply NetworkPolicy (K8s)
- [ ] Restrict MongoDB/Redis to internal network only
- [ ] Enable firewall rules on cloud provider
- [ ] Use VPN for remote access

### Code Security
- [ ] Run OWASP dependency check: `mvn dependency-check:check`
- [ ] Enable SpotBugs: `mvn spotbugs:check`
- [ ] SQLi/NoSQLi prevention: Input validation, parameterized queries
- [ ] XSS prevention: React auto-escaping, CSP headers
- [ ] CSRF tokens: Set-Cookie SameSite=Strict

### Testing
- [ ] Increase test coverage to 75%+ (currently 40%)
- [ ] Run security test suite
- [ ] Load test with k6 (stress test)
- [ ] Penetration test (third-party recommended)

### Monitoring & Alerting
- [ ] Enable Sentry error tracking
- [ ] Setup CloudWatch/DataDog monitoring
- [ ] Create alerts for:
  - High error rate (>1%)
  - High latency (p99 >5s)
  - Pod crashloop
  - Disk space <10%
- [ ] Setup centralized logging (ELK, Splunk)

### Deployment Checklist
- [ ] Database backups automated (daily)
- [ ] Backup tested (restore monthly)
- [ ] Disaster recovery plan (RTO <2hrs, RPO <1hr)
- [ ] Runbook created for common issues
- [ ] Incident response procedure documented
- [ ] Team trained on production procedures

---

## Common Operations

### Scale Services Manually

```bash
# Scale to N replicas
kubectl scale deployment/bananabill-backend --replicas=5 -n bananabill

# HPA will manage scaling automatically between 3-10
```

### Disable HPA Temporarily

```bash
# For manual scaling during maintenance
kubectl patch hpa bananabill-backend-hpa \
  -p '{"spec":{"minReplicas":1,"maxReplicas":1}}' \
  -n bananabill

# Re-enable after maintenance
kubectl patch hpa bananabill-backend-hpa \
  -p '{"spec":{"minReplicas":3,"maxReplicas":10}}' \
  -n bananabill
```

### Rolling Restart

```bash
# Graceful restart (preserves connections)
kubectl rollout restart deployment/bananabill-backend -n bananabill

# Monitor progress
kubectl rollout status deployment/bananabill-backend -n bananabill
```

### Execute Command in Pod

```bash
# Interactive shell
kubectl exec -it deployment/bananabill-backend -n bananabill -- /bin/sh

# Run single command
kubectl exec deployment/bananabill-backend -n bananabill \
  -- curl http://localhost:8080/api/actuator/health
```

### Update Deployment Image

```bash
# Update image (triggers rolling update)
kubectl set image deployment/bananabill-backend \
  backend=my-registry/bananabill-backend:2.0.0 \
  -n bananabill

# Check rollout status
kubectl rollout status deployment/bananabill-backend -n bananabill

# Rollback if needed
kubectl rollout undo deployment/bananabill-backend -n bananabill
```

---

## Quick Reference Links

| Component | Port | Health Check |
|-----------|------|--------------|
| Frontend | 5173 | http://localhost:5173 |
| Gateway | 8080 | curl http://localhost:8080/api/actuator/health |
| Identity | 8081 | curl http://localhost:8081/api/actuator/health |
| Farmer | 8082 | curl http://localhost:8082/api/actuator/health |
| Billing | 8083 | curl http://localhost:8083/api/actuator/health |
| Analytics | 8084 | curl http://localhost:8084/api/actuator/health |
| MongoDB | 27017 | mongosh localhost:27017 |
| Redis | 6379 | redis-cli -p 6379 PING |

---

**Document Version:** 1.0  
**Last Updated:** April 15, 2026  
**Maintained By:** Platform Engineering Team

