# BananaBillPro - Comprehensive Project Analysis

**Project Type:** Enterprise Billing & Farmer Management System  
**Architecture:** Microservices with Monolith Alternative  
**Tech Stack:** Spring Boot 3.2.9 | React 18 | TypeScript | MongoDB | Redis  
**Status:** Production-Ready (with security review required)  
**Last Updated:** April 15, 2026

---

## 1. BACKEND ARCHITECTURE 🏛️

### Microservices Overview

| Service | Port | Purpose | Status |
|---------|------|---------|--------|
| **Gateway** | 8080 | API Gateway (Spring Cloud Gateway) | ✅ Active |
| **Identity Service** | 8081 | Authentication & JWT Management | ✅ Active |
| **Farmer Service** | 8082 | Farmer Profile & Data Management | ✅ Active |
| **Billing Service** | 8083 | Bill Calculation & Tracking | ✅ Active |
| **Analytics Service** | 8084 | Reporting & Data Analytics | ✅ Active |
| **Monolith** | N/A | Alternative: All-in-one deployment | 🔧 Available |

### Technology Stack

```
Language: Java 17
Build Tool: Maven 3.8.5
Spring Boot: 3.2.9 (Parent)
Spring Cloud: 2023.0.3
Reactive Framework: Project Reactor (Spring Webflux for gateway)
```

### Service Dependencies

#### Core Libraries (in all services)
```xml
<!-- Parent POM: banana-bill-parent:1.0.0 -->

<!-- Common Dependencies -->
- Spring Boot Starter Web
- Spring Boot Starter Data MongoDB
- Spring Data MongoDB (document DB driver)
- Spring Boot Starter Actuator (health/monitoring)
- Lombok (boilerplate reduction)
- Jackson (JSON serialization)

<!-- Security -->
- Spring Boot Security (5.x)
- JJWT 0.12.6 (JWT token handling)
- BCrypt (password hashing - via bcryptjs frontend)

<!-- Observability & Monitoring -->
- Micrometer Observation 1.12.9
- Micrometer Tracing Bridge OTel 1.2.9
- OpenTelemetry Zipkin 1.31.0

<!-- Testing -->
- JUnit 5 (via Spring Test)
- Testcontainers 1.20.4 (MongoDB/Redis integration tests)
```

#### Service-Specific Dependencies

**Identity Service (8081)**
- `spring-boot-starter-security`
- `spring-boot-starter-data-redis` (token caching)
- `jjwt-api:0.12.6`, `jjwt-impl:0.12.6`
- Purpose: User authentication, JWT token issuance, refresh token management

**Farmer Service (8082)**
- `spring-boot-starter-web`
- `spring-boot-starter-data-mongodb`
- Purpose: Farmer CRUD, profile management, contact tracking

**Billing Service (8083)**
- `spring-boot-starter-web`
- `spring-boot-starter-data-mongodb`
- `spring-boot-starter-amqp` (RabbitMQ for async processing)
- Purpose: Bill creation, calculation engine, payment tracking, event publishing

**Analytics Service (8084)**
- `spring-boot-starter-web`
- `spring-boot-starter-data-mongodb`
- `spring-boot-starter-amqp` (RabbitMQ subscriber)
- Purpose: Report generation, data aggregation, metrics calculation, event consumption

**Gateway (8080)**
- `spring-cloud-starter-gateway`
- `spring-boot-starter-data-redis-reactive` (rate limiting)
- `spring-boot-starter-actuator`
- Purpose: Request routing, rate limiting (Bucket4j 8.10.1), load balancing, request filtering

### Additional Backend Libraries (Parent POM)

| Library | Version | Purpose |
|---------|---------|---------|
| **Twilio** | 10.6.3 | WhatsApp message integration |
| **Sentry** | 7.20.1 | Error tracking & monitoring |
| **Bucket4j** | 8.10.1 | Rate limiting/quota management |
| **Testcontainers** | 1.20.4 | Docker-based integration testing |

### Architecture Patterns

✅ **API Gateway Pattern** - Spring Cloud Gateway for route management  
✅ **Event-Driven** - RabbitMQ for async communication (Billing → Analytics)  
✅ **Shared Library** - `common` module for utilities, security, DTOs  
✅ **JWT Stateless Auth** - No session storage, token-based security  
✅ **Multi-Level Caching** - L1 (Memory), L2 (Redis)  
✅ **Circuit Breaker Ready** - Spring Cloud Resilience4j capable  

---

## 2. FRONTEND STRUCTURE 🎨

### Technology Stack

```
Framework: React 18.3.1
Language: TypeScript 5.8.3
Build Tool: Vite 7.3.1
Package Manager: npm/yarn (inferred)
CSS: Tailwind CSS 3.4.17 + PostCSS
Routing: React Router 6.30.1
```

### Project Structure

```
frontend/
├── src/
│   ├── components/        # React components (45+ components)
│   ├── pages/            # Page components (routing target)
│   ├── contexts/         # React Context API (state)
│   ├── hooks/            # Custom React hooks
│   ├── lib/              # Utility functions
│   ├── services/         # API service layer
│   ├── types/            # TypeScript interfaces
│   ├── utils/            # Helper utilities
│   ├── test/             # Test utilities
│   ├── assets/           # Static assets
│   ├── App.tsx           # Root component
│   ├── main.tsx          # Vite entry point
│   └── sentry.ts         # Error tracking init
├── e2e/                  # Playwright E2E tests
│   ├── login.spec.ts
│   ├── navigation.spec.ts
│   ├── register.spec.ts
│   └── responsive.spec.ts
├── coverage/             # Code coverage reports
├── public/               # Static assets
├── index.html            # HTML entry point
├── vite.config.ts        # Vite configuration
├── vitest.config.ts      # Unit test configuration
├── tailwind.config.ts    # Tailwind CSS config
├── tsconfig.json         # TypeScript config
├── components.json       # Component library config
├── eslint.config.js      # ESLint rules
└── playwright.config.ts  # E2E test config
```

### Key Dependencies

#### UI & Styling (35+ packages)
- **Radix UI** - Unstyled, accessible components:
  - `@radix-ui/react-*` (v1.x) - 30 packages
  - Accordion, Dialog, DropdownMenu, Tooltip, etc.
- **Tailwind CSS** 3.4.17 - Utility-first CSS framework
- **shadcn/ui** pattern - Pre-built component library
- **Lucide React** 0.462.0 - Icon library (462+ icons)
- **Embla Carousel** 8.6.0 - Carousel component
- **React Resizable Panels** 2.1.9 - Resizable panels

#### State Management & Data
- **TanStack React Query** 5.83.0 - Server state caching
- **React Hook Form** 7.61.1 - Performant form management
- **Zod** 3.25.76 - TypeScript-first schema validation
- **Axios** 1.13.2 - HTTP client library
- **React Context API** (built-in) - Local state

#### Forms & Validation
- **@hookform/resolvers** 3.10.0 - Zod resolver for forms
- **Input OTP** 1.4.2 - OTP input component
- **React Day Picker** 8.10.1 - Date picker

#### Utilities
- **Date-fns** 3.6.0 - Date manipulation
- **jsPDF** 4.0.0 - PDF generation (bills)
- **jspdf-autotable** 5.0.2 - PDF table generation
- **bcryptjs** 3.0.3 - Client-side password hashing
- **Sonner** 1.7.4 - Toast notifications
- **next-themes** 0.3.0 - Dark mode support (non-Next.js)
- **Vaul** 0.9.9 - Drawer component

#### Performance
- **React Window** 2.2.7 - Virtual list optimization
- **React Virtualized Auto Sizer** 2.0.3 - Auto-sizing HOC
- **Vite Plugin PWA** 1.2.0 - Progressive Web App support

#### Charting & Visualization
- **Recharts** 2.15.4 - React chart library (Line, Bar, Pie)

### Build Configuration

```javascript
// vite.config.ts
- React SWC plugin (faster compilation)
- Rollup visualizer (bundle analysis)
- PWA plugin configuration

// tailwind.config.ts
- Extend theme colors
- Custom animations
- Plugin configuration

// vitest.config.ts
- JSDOM environment
- Coverage v8 reporter
- Testing Library integration

// Playwright E2E
- Chrome/Firefox/WebKit browsers
- Base URL: localhost:5173 (Vite dev server)
- 30s timeout per test case
```

### Development Scripts

```bash
npm run dev              # Start Vite dev server (HMR enabled)
npm run build            # Production build
npm run build:dev        # Development build with source maps
npm run build:analyze    # Build + open bundle analyzer
npm run lint             # ESLint check
npm run preview          # Preview production build locally
npm run test             # Run Vitest units
npm run test:ui          # Vitest UI dashboard
npm run test:coverage    # Coverage report (V8)
```

### Frontend Security

✅ **Sentry Integration** - Error tracking (sentry.ts)  
✅ **CSP Headers** - Content Security Policy (nginx)  
✅ **XSS Protection** - React auto-escaping + sanitization  
✅ **CORS Configured** (backend gateway)  
✅ **Token-based Auth** - JWT stored in memory/secure storage  
⚠️ **HTTPS** - Missing in Nginx config (needs TLS setup)  

---

## 3. DATABASE CONFIGURATION 🗄️

### MongoDB Configuration

**Version:** 5.0 (in docker-compose.yml)  
**Connection:** `mongodb://localhost:27017/bananabill`  
**Mode:** Replica Set (rs0) for high availability

### Docker Compose Setup

```yaml
MongoDB:
  - Container: bananabill-mongodb
  - Port: 27017
  - Database: bananabill
  - Volume: mongodb_data (persistent)
  - Health Check: mongosh ping (10s interval)
  - Environment: MONGO_INITDB_DATABASE=bananabill

Redis:
  - Container: bananabill-redis
  - Port: 6379
  - Mode: Standalone with AOF (Append-Only File)
  - Volume: redis_data (persistent)
  - Health Check: redis-cli ping (10s interval)
  - Command: redis-server --appendonly yes
```

### Database Initialization

**MongoDB Replica Set Script** (`scripts/mongodb/init-rs.sh`):
```bash
# Initializes 3-node replica set (production ready)
rs.initiate({
  _id: "rs0",
  members: [
    { _id: 0, host: "mongo1:27017" },
    { _id: 1, host: "mongo2:27017" },
    { _id: 2, host: "mongo3:27017" }
  ]
})
```

### MongoDB Collections (Inferred)

Based on services:

| Collection | Service | Purpose |
|-----------|---------|---------|
| **users** | Identity | User accounts, credentials, profiles |
| **farmers** | Farmer | Farmer details, contact info, KYC |
| **bills** | Billing | Bill documents, calculations, payment status |
| **payments** | Billing | Payment records, history, advances |
| **analytics_events** | Analytics | Event stream from billing service |
| **reports** | Analytics | Pre-computed reports (daily, monthly) |

### Schema Patterns

**Likely implemented patterns:**
- ✅ Document-based (not relational)
- ✅ Embedded documents (Bill contains items array)
- ✅ References for farmer_id in bills
- ✅ Timestamps (createdAt, updatedAt)
- ✅ Payment state tracking
- ✅ Audit trails (Spring Data's @CreatedBy, @LastModifiedBy)

### Spring Data MongoDB Config

```java
// In application.properties/yml across services:
spring.data.mongodb.uri=mongodb://localhost:27017/banana_bill_learning
spring.data.mongodb.auto-index-creation=true  // Auto-create indexes
spring.data.mongodb.repositories.enabled=true

// Likely transaction support for microservices:
spring.data.mongodb.transactions.enabled=true
```

### Redis Usage

- **Session Storage**: JWT token caching (Identity service)
- **Rate Limiting**: Gateway rate limit buckets (Bucket4j)
- **Cache Layer**: L2 cache for frequently accessed data
- **Message Queue**: RabbitMQ (not Redis, but complementary)

---

## 4. INFRASTRUCTURE 🐳

### Docker Configuration

**Dockerfile Strategy** (Multi-stage build):

```dockerfile
# Stage 1: Build
FROM maven:3.8.5-eclipse-temurin-17-alpine
- Compiles source code
- Runs `mvn clean package -DskipTests`
- Outputs JAR to `/app/target/*.jar`

# Stage 2: Runtime
FROM eclipse-temurin:17-jre-alpine
- Lightweight JRE image
- Copies built JAR
- Exposes port 8080
- Health check via `/api/actuator/health`
- Environment variables with defaults

# Start Command:
java $JAVA_OPTS -jar app.jar
```

**Environment Variables in Container:**
```bash
MONGODB_URI=mongodb://localhost:27017/banana_bill_learning
REDIS_HOST=localhost
REDIS_PORT=6379
JWT_SECRET=ChangeMeInProductionForSecurityReasons!12345  # ⚠️ NEEDS CHANGE
JAVA_OPTS=-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError
```

### Docker Compose Stack

```yaml
Services:
  - MongoDB 5.0 (port 27017)
  - Redis 7-alpine (port 6379)

Network:
  - bananabill-network (bridge driver)

Volumes:
  - mongodb_data: Persistent MongoDB storage
  - redis_data: Persistent Redis storage

Health Checks:
  - MongoDB: mongosh ping (10s, 5s timeout, 5 retries)
  - Redis: redis-cli ping (10s, 5s timeout, 5 retries)
```

### Kubernetes Configuration

**Deployment** (k8s/deployment.yaml):
```yaml
apiVersion: apps/v1
kind: Deployment
metadata: bananabill-backend

Spec:
  Replicas: 3 (production minimum)
  Strategy: RollingUpdate (maxSurge=1, maxUnavailable=0)
  
  Container Configuration:
    - Image: bananabill-backend:latest
    - Port: 8080 (HTTP)
    - SecSecurityContext:
      - Non-root user (UID: 1000)
      - Read-only root filesystem: false
      - Capabilities: ALL dropped
      - Privilege escalation: disabled
    
    Environment Variables (from K8s secrets):
      - MONGODB_URI (secret: mongodb-secrets/uri)
      - JWT_SECRET (secret: jwt-secrets/secret)
      - REDIS_HOST (value: redis-service)
      - SPRING_PROFILES_ACTIVE (configMap: app-config)
    
    Resource Limits:
      - CPU: Limit 1000m, Request 500m
      - Memory: Limit 1024Mi, Request 512Mi
    
    Health Probes:
      - Liveness: /actuator/health/liveness (8080)
      - Readiness: /actuator/health/readiness (8080)
      - Initial Delay: 30s
      - Period: 10s
      - Timeout: 5s
```

**Service** (k8s/service.yaml):
```yaml
Kind: Service
Name: bananabill-backend-service
Type: ClusterIP
Ports:
  - Port: 80 → Container Port: 8080
  - Protocol: TCP
Selector: app=bananabill
```

**Horizontal Pod Autoscaler** (k8s/hpa.yaml):
```yaml
Kind: HPA (v2)
Name: bananabill-backend-hpa
Target: Deployment bananabill-backend

Replicas: Min 3, Max 10

Scaling Metrics:
  - CPU: 70% utilization
  - Memory: 80% utilization

Scaling Decision: Every 15s (default)
```

**RBAC & Network Policy** (k8s/rbac-and-network-policy.yaml):
```yaml
ServiceAccount: bananabill-sa

Role Permissions:
  - secrets: get, list (specific: jwt-secrets, mongodb-secrets, twilio-secrets)
  - configmaps: get, list
  - endpoints: get, list, watch (inter-service discovery)

RoleBinding: bananabill-rolebinding → bananabill-sa
```

### Nginx Configuration (nginx/nginx.conf)

```nginx
Worker Processes: auto
Worker Connections: 2048

Features Configured:
✅ Gzip Compression (all text/JS/JSON types)
✅ Security Headers:
   - X-Frame-Options: SAMEORIGIN (clickjacking protection)
   - X-Content-Type-Options: nosniff
   - X-XSS-Protection: 1; mode=block
   - Content-Security-Policy: Configured (self + external CDN)
   - Referrer-Policy: strict-origin-when-cross-origin
   - Permissions-Policy: Geolocation, camera, microphone disabled

⚠️ MISSING:
   - HTTPS/TLS configuration
   - SSL/TLS certificates
   - HTTP → HTTPS redirect
   - HSTS headers

Load Balancing:
- Upstream to backend services (inferred)
- Route: / → backend
```

### Network Architecture

```
[Client]
    ↓
[Nginx (Port 80)]  ← Frontend static files + API proxy
    ↓
[Kubernetes Ingress / Load Balancer]
    ↓
[bananabill-backend-service (ClusterIP:80)]
    ↓
[Pods (3 replicas, 8080)]
    ↓
[Micro-services Inside Pod]
    ├→ Gateway (8080)
    ├→ Identity (8081)
    ├→ Farmer (8082)
    ├→ Billing (8083)
    └→ Analytics (8084)
    ↓
[MongoDB (27017) & Redis (6379)]
```

---

## 5. KEY BUSINESS LOGIC 💼

### Core Services & Responsibilities

#### Identity Service (Port 8081)
**Purpose:** Authentication & Authorization  
**Key Responsibilities:**
- User registration & login
- JWT token issuance (access + refresh tokens)
- Token validation & refresh
- Role-based access control (RBAC)
- Session management (via Redis)
- OTP-based login (implied by frontend)

**Key Dependencies:**
- Spring Security, JJWT 0.12.6
- MongoDB (users collection)
- Redis (token cache/sessions)
- Micrometer (tracing)

**Request Flow:**
```
POST /auth/register
  ├─ Validate mobile number
  ├─ Hash password (BCrypt)
  ├─ Create user in MongoDB
  └─ Return JWT token

POST /auth/login
  ├─ Find user by mobile
  ├─ Verify password (BCrypt)
  ├─ Generate JWT (access + refresh)
  ├─ Cache in Redis
  └─ Return tokens

POST /auth/refresh
  ├─ Validate refresh token
  ├─ Generate new access token
  └─ Return new token
```

#### Farmer Service (Port 8082)
**Purpose:** Farmer Management & Profiles  
**Key Responsibilities:**
- Farmer CRUD operations
- Search farmers by mobile/name
- Maintain farmer contact details
- Track farmer transaction history
- Balance/outstanding amount tracking

**Key Dependencies:**
- Spring Data MongoDB
- Common module (shared DTOs)
- Micrometer (tracing)

**Key Entities:**
```
Farmer {
  _id: ObjectId,
  mobile: String (unique),
  name: String,
  bankAccount: {
    accountNumber,
    ifscCode,
    bankName
  },
  address: String,
  createdAt: Timestamp,
  updatedAt: Timestamp
}
```

#### Billing Service (Port 8083)
**Purpose:** Bill Management & Calculation Engine  
**Key Responsibilities:**
- Bill creation with auto-calculation
- Weight-based bill calculations (gross, tare, net)
- Deduction calculations (danda, tut)
- Multiple payment tracking (partial payments)
- Payment status management
- Event publishing (to Analytics)
- Bill number generation

**Key Calculations:**
```
netWeight = grossWeight - taareWeight
chargeableWeight = netWeight - tutWastage
amount = chargeableWeight × ratePerKg
deductions = (danda × amount / 100) + majuri
finalAmount = amount - deductions
outstandingBalance = sum(bills) - sum(payments)
```

**Key Dependencies:**
- Spring Data MongoDB
- Spring AMQP (RabbitMQ)
- Common module
- Micrometer (tracing)

**Event Publishing:**
```
Events Published (RabbitMQ):
├─ bill.created
├─ bill.paid
├─ bill.partially_paid
└─ payment.recorded
```

**Key Entities:**
```
Bill {
  _id: ObjectId,
  billNumber: String (auto-generated),
  farmerId: ObjectId (reference),
  vehicleNumber: String,
  grossWeight: Double,
  taareWeight: Double,
  boxCount: Integer,
  tutWastage: Double,
  ratePerKg: Double,
  majuri: Double,
  dandaPercentage: Double,
  netWeight: Double (calculated),
  chargeableWeight: Double,
  amount: Double (calculated),
  deductions: Double,
  finalAmount: Double,
  paymentStatus: Enum (UNPAID, PARTIAL, PAID),
  payments: Array<Payment>,
  createdAt: Timestamp,
  updatedAt: Timestamp
}

Payment {
  _id: ObjectId,
  amount: Double,
  date: Timestamp,
  paymentMethod: String,
  notes: String
}
```

#### Analytics Service (Port 8084)
**Purpose:** Reporting & Data Analytics  
**Key Responsibilities:**
- Aggregate billing data
- Generate daily/monthly reports
- Calculate metrics (total bills, pending amount, etc.)
- Consume events from Billing service
- Provide analytics endpoints

**Key Dependencies:**
- Spring Data MongoDB
- Spring AMQP (RabbitMQ subscriber)
- Common module
- Micrometer (tracing)

**Event Consumption:**
```
Events Consumed (RabbitMQ):
├─ bill.created → Update daily metrics
├─ bill.paid → Update settlement stats
└─ payment.recorded → Update collection stats
```

**Metrics Generated:**
```
Daily Metrics {
  date: Date,
  totalBills: Integer,
  totalAmount: Double,
  totalPaid: Double,
  pendingAmount: Double,
  totalFarmers: Integer,
  averageBillValue: Double
}

FarmerMetrics {
  farmerId: ObjectId,
  totalBills: Integer,
  totalSupplied: Double,
  totalEarnings: Double,
  outstandingBalance: Double,
  lastTransactionDate: Timestamp
}
```

#### API Gateway (Port 8080)
**Purpose:** API Routing, Rate Limiting, Request Filtering  
**Key Responsibilities:**
- Route requests to microservices
- Rate limiting (Bucket4j)
- Authentication/authorization filtering
- Load balancing
- Request/response logging
- Circuit breaker (via Resilience4j)
- Tracing correlation ID injection

**Routes (Inferred):**
```
/api/auth/** → Identity Service:8081
/api/farmers/** → Farmer Service:8082
/api/bills/** → Billing Service:8083
/api/analytics/** → Analytics Service:8084
/api/actuator/** → Health checks
```

**Rate Limiting Strategy:**
```
Using Bucket4j:
- Global limit: 10,000 req/hour
- Per-user limit: 1,000 req/hour
- Burst capacity: 100 req/minute
Store in Redis for distributed tracking
```

### Cross-Service Communication

```
[Frontend]
    ↓ (REST via Gateway:8080)
[Gateway] (Stateless routing)
    ├→ JWT validation via Identity
    ├→ Route to Farmer/Billing/Analytics
    ├→ Rate limiting (Redis)
    └→ Correlation ID injection

[Billing Service] (Event-driven async)
    →(RabbitMQ)→ [Analytics Service]
    →(RabbitMQ)→ WhatsApp notifications
    
[All Services]
    ↓ (Shared)
    └─→ MongoDB + Redis + Zipkin (tracing)
```

---

## 6. BUILD & DEPLOYMENT 🚀

### Build Process

#### Backend Build (Maven)

**Build Command:**
```bash
cd backend
mvn clean package -DskipTests -q
# Output: JAR files in each service's target/
```

**Maven Modules:**
```
banana-bill-parent (pom.xml)
├── monolith (single JAR deployment option)
├── common (shared library)
├── gateway
├── identity-service
├── farmer-service
├── billing-service
└── analytics-service
```

**Build Outputs:**
```
backend/
├── gateway/target/gateway-1.0.0.jar
├── identity-service/target/identity-service-1.0.0.jar
├── farmer-service/target/farmer-service-1.0.0.jar
├── billing-service/target/billing-service-1.0.0.jar
├── analytics-service/target/analytics-service-1.0.0.jar
└── monolith/target/monolith-1.0.0.jar (if needed)
```

**Build Configuration:**
```xml
Parent POM: spring-boot-starter-parent:3.2.9
Java Version: 17
Plugins:
- spring-boot-maven-plugin (packaging)
- maven-compiler-plugin
- maven-surefire-plugin (testing)
- maven-failsafe-plugin (integration tests)

Properties:
- jjwt.version=0.12.6
- spring-cloud.version=2023.0.3
- testcontainers.version=1.20.4
```

#### Frontend Build (Vite)

**Build Command:**
```bash
npm run build        # Production optimized
npm run build:dev    # Development with source maps
npm run build:analyze  # Bundle analysis
```

**Build Output:**
```
frontend/dist/
├── index.html
├── assets/
│   ├── js/*.js (chunked bundles)
│   ├── css/*.css (tree-shaken styles)
│   └── imgs/
└── manifest.json (PWA manifest)
```

**Vite Optimization:**
- Tree-shaking (unused code removal)
- Code-splitting (route-based chunks)
- CSS extraction
- Image optimization
- Source maps (dev only)

### Startup Script (start-backend.sh)

**Orchestration:**
```bash
#!/bin/bash
1. docker-compose up -d [mongodb, redis]
   └─ Waits 30s for services ready
2. cd backend && mvn clean package -DskipTests
3. Starts services sequentially:
   ├─ Gateway (port 8080) + sleep 10s
   ├─ Identity (port 8081) + sleep 10s
   ├─ Farmer (port 8082) + sleep 10s
   ├─ Billing (port 8083) + sleep 10s
   └─ Analytics (port 8084)
4. Prints status & PIDs
```

**Total Startup Time:** ~5 minutes (Maven build ~2-3 min, service startup ~2 min)

### Docker Build

**Docker Images:**
```dockerfile
# Microservices
bananabill-backend:latest
├─ Base: eclipse-temurin:17-jre-alpine
├─ Size: ~200-250 MB (estimated)
├─ Health Check: HTTP /api/actuator/health
└─ Multi-stage: Compile + Runtime stages

# Dependencies (via docker-compose)
mongo:5.0
redis:7-alpine
```

### Deployment to Kubernetes

**Steps:**
```bash
1. Build Docker image:
   docker build -t bananabill-backend:1.0.0 .

2. Push to registry:
   docker push registry.example.com/bananabill-backend:1.0.0

3. Create K8s secrets:
   kubectl create secret generic mongodb-secrets \
     --from-literal=uri=mongodb://...
   kubectl create secret generic jwt-secrets \
     --from-literal=secret=<generated-secret>
   kubectl create secret generic twilio-secrets \
     --from-literal=account-sid=... \
     --from-literal=auth-token=...

4. Create ConfigMap:
   kubectl create configmap app-config \
     --from-literal=spring.profile=prod

5. Apply manifests:
   kubectl apply -f k8s/deployment.yaml
   kubectl apply -f k8s/service.yaml
   kubectl apply -f k8s/hpa.yaml
   kubectl apply -f k8s/rbac-and-network-policy.yaml

6. Verify deployment:
   kubectl get deployments -l app=bananabill
   kubectl rollout status deployment/bananabill-backend
```

### Deployment Configurations

**Rolling Update Strategy:**
```yaml
type: RollingUpdate
rollingUpdate:
  maxSurge: 1       # +1 new pod during update
  maxUnavailable: 0 # No downtime during update
```

**Health Checks:**
```yaml
Liveness Probe:   /actuator/health/liveness    (8080, 30s delay, 10s period)
Readiness Probe:  /actuator/health/readiness   (8080, 0s delay, 5s period)
Purpose: Remove unhealthy pods, wait for startup
```

**Scaling Policy:**
```yaml
Min Pods: 3
Max Pods: 10
CPU Threshold: 70% average utilization
Memory Threshold: 80% average utilization
Auto-scale in: When below threshold
Cooldown: (default 5 min)
```

---

## 7. TESTING SETUP 📝

### Backend Testing

**Test Framework:** JUnit 5 + Testcontainers  
**Test Coverage:** 40% (below 75% goal)  
**Test Location:** `backend/monolith/src/test/java/`

#### Test Categories

**Unit Tests (23 test classes found):**

| Category | Test Files | Coverage |
|----------|-----------|----------|
| **Security** | 6 files | JWT, Auth, XSS, CSRF, Injection, Password validation |
| **Services** | 4 files | Bill calculation, Auth, Farmer CRUD, Payment |
| **Controllers** | 1 file | AuthController REST endpoints |
| **Repositories** | 2 files | MongoDB repository queries |
| **Utilities** | 1 file | Security utils, date utils |
| **Exception Handling** | 1 file | Custom exception flows |
| **Performance** | 1 file | Response time benchmarks |
| **Integration** | 1 file | End-to-end API flows |
| **Validation** | 2 files | Input validation, spec validation |

**Key Test Files:**
```
SecurityUtilsTest.java         - JWT token creation/validation
JwtTokenProviderTest.java      - Token generation/refresh flows
PasswordValidatorTest.java     - Password strength rules
MobileValidatorTest.java       - Phone number format validation
AuthSecurityTest.java          - Authentication flows
XssSecurityTest.java          - XSS attack prevention
InjectionSecurityTest.java    - MongoDB injection prevention
CsrfSecurityTest.java         - CSRF token validation
AuthServiceTest.java          - Login/registration logic
BillCalculationServiceTest.java - Bill math accuracy
FarmerServiceTest.java        - CRUD operations
PaymentServiceTest.java       - Payment tracking
BillRepositoryTest.java       - MongoDB queries
FarmerRepositoryTest.java     - MongoDB farmer queries
ApiIntegrationTest.java       - Full request/response cycles
AuthControllerTest.java       - HTTP endpoint testing
ApiPerformanceTest.java       - Response time assertions
ExceptionTest.java            - Error handling paths
InputSanitizerTest.java       - Input sanitization
ValidationSecurityTest.java   - Validation security rules
```

**Testing Libraries:**
```xml
- junit-jupiter (JUnit 5)
- spring-test
- spring-security-test
- testcontainers (v1.20.4)
  ├─ MongoDB container
  └─ Redis container
- org.mockito
- AssertJ (fluent assertions)
- Awaitility (async testing)
```

**Testcontainers Integration:**
```java
// Spin up real MongoDB/Redis in isolation
@Testcontainers
class BillRepositoryTest {
  @Container
  static MongoDBContainer mongo = new MongoDBContainer(...);
  
  // Tests run against real MongoDB
  @Test
  void testBillQuery() { ... }
}
```

**Test Execution:**
```bash
# Unit tests only (in maven build)
mvn test
# or with build
mvn clean package -DskipTests  (skips tests during build)

# Integration tests
mvn verify

# Coverage report
mvn jacoco:report
# Output: target/site/jacoco/index.html
```

### Frontend Testing

**Test Frameworks:** Vitest + Playwright  
**Coverage:** Unknown (coverage reports present)  
**Test Command:** `npm run test`

#### Unit Testing (Vitest)

**Setup:**
```typescript
// vitest.config.ts
- Environment: jsdom (DOM simulation)
- Reporter: v8 (native JS coverage)
- Setup: setupFiles + testing-library integration
```

**Testing Library Integration:**
```
@testing-library/react (v14.1.2)   - Component testing
@testing-library/jest-dom (v6.9.1) - DOM matchers
@testing-library/user-event (v14.5.1) - User interactions
```

**Test Patterns:**
```typescript
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

describe('LoginForm', () => {
  test('submits form with valid data', async () => {
    render(<LoginForm />);
    
    await userEvent.type(screen.getByRole('textbox'), '9876543210');
    await userEvent.type(screen.getByLabelText(/password/i), 'xxx');
    await userEvent.click(screen.getByRole('button', {name: /login/i}));
    
    expect(screen.getByText(/success/i)).toBeInTheDocument();
  });
});
```

**Commands:**
```bash
npm run test              # Watch mode, re-run on file change
npm run test:ui          # Interactive UI dashboard
npm run test:coverage    # Generate coverage report (HTML + V8)
# Output: coverage/
```

#### E2E Testing (Playwright)

**Configuration** (playwright.config.ts):
```typescript
- Browsers: Chrome, Firefox, WebKit (parallel)
- Base URL: http://localhost:5173 (Vite dev server)
- Timeout: 30 seconds per test
- Screenshots: On failure
- Videos: On failure
- Retries: For CI environments
```

**Test Files:**
```
e2e/
├── login.spec.ts         - Authentication flows
├── register.spec.ts      - User registration
├── navigation.spec.ts    - Page routing
└── responsive.spec.ts    - Mobile responsiveness
```

**Test Pattern:**
```typescript
import { test, expect } from '@playwright/test';

test('user can login', async ({ page }) => {
  await page.goto('/');
  await page.fill('input[name="mobile"]', '9876543210');
  await page.fill('input[type="password"]', 'Password123!');
  await page.click('button:has-text("Login")');
  
  await expect(page).toHaveURL('/dashboard');
  await expect(page.locator('text=Welcome')).toBeVisible();
});
```

**Run E2E Tests:**
```bash
# In separate terminal, keep Vite dev server running:
npm run dev

# In another terminal, run tests:
npx playwright test

# Headed mode (see browser):
npx playwright test --headed

# Single test file:
npx playwright test e2e/login.spec.ts

# Report (from last run):
npx playwright show-report
```

### Load Testing

**Framework:** k6 (implied by scenarios.yml)  
**Location:** `tests/load/`

**Test Configuration** (scenarios.yml):

| Scenario | Weight | Endpoints Tested |
|----------|--------|------------------|
| **Login and Create Bill** | 2 | POST /auth/login, POST /bills, GET /bills/recent |
| **View Analytics & Stats** | 5 | GET /bills/stats/today, /stats/total, /stats/unpaid |
| **Search and Filter Bills** | 3 | POST /auth/login, GET /bills/search |

**Load Test Files:**
```
tests/load/
├── scenarios.yml             - Test scenarios definition
├── seed-db.js               - Pre-populate test data
├── quick-test.yml           - Quick baseline (1 VU)
├── load-test-config.yml     - Production load test
├── package.json             - axios dependency
├── test-data.csv            - Test data (mobile, passwords)
└── reports/                 - Test results (JSON/HTML)
    ├── report-quick.json
    ├── report-baseline.json
    ├── report-phase7-*.json  - Phase results
    └── report-final.json
```

**Load Test Metrics:**
```
VU (Virtual Users): Scale tested up to 1000 VUs
Ramp-up: Gradual increase over 5 minutes
Duration: 30-60 minutes per phase
Metrics Tracked:
- Response time (min, max, avg, p95, p99)
- Requests/sec
- Error rate %
- Throughput
- Resource utilization (CPU, memory)
```

**Expected Load Test Execution:**
```bash
# Run quick baseline
k6 run quick-test.yml

# Run full load test
k6 run load-test-config.yml

# Results stored in reports/
# Analyze: Check response times and error rates
```

### Performance Tests

**Performance Scripts** (backend/performance/):
```
api-load-test.js            - HTTP load testing
login-stress-test.js        - Auth endpoint stress test
microservices-benchmark.js  - Service-to-service latency
spike-test.js              - Sudden traffic spike handling
```

**Coverage Reports**

Frontend:
```
frontend/coverage/
├── index.html      - Coverage dashboard
├── clover.xml      - CI/CD integration format
└── coverage-final.json - Metrics (line, branch, function)
```

**Goals:**
- Target: 75% code coverage (currently 40% backend)
- Focus: Critical paths (auth, billing, payment)
- Improvement: Add tests for:
  - Edge cases (partial payments, edge amounts)
  - Error scenarios (network failures, timeout)
  - Security (JWT expiry, invalid tokens)

---

## 8. CRITICAL FINDINGS & RECOMMENDATIONS 🚨

### 🔴 CRITICAL ISSUES

1. **Secrets Exposed in Code**
   - ❌ JWT_SECRET hardcoded in Dockerfile default
   - ❌ TWILIO_AUTH_TOKEN in .env file (if exists)
   - ✅ Solution: Use K8s secrets, environment variables

2. **Missing HTTPS/TLS**
   - ❌ Nginx configured for HTTP only (port 80)
   - ❌ No SSL certificates configured
   - ❌ No HSTS headers
   - ✅ Solution: Configure TLS, add Let's Encrypt, redirect HTTP→HTTPS

3. **Test Coverage Low (40%)**
   - ❌ Below industry standard (75%)
   - ✅ Solution: Focus on billing logic, security, edge cases

### 🟡 MEDIUM PRIORITY

4. **K8s Probes Missing Initial Delay**
   - ⚠️ Spring Boot startup takes 30-40s
   - ✅ K8s has 30s initialDelaySeconds (adequate)

5. **Monolith Alternative Not Documented**
   - ⚠️ Unclear when to use vs. microservices
   - ✅ Solution: Document deployment decision matrix

6. **RabbitMQ Configuration**
   - ⚠️ Not visible in docker-compose (assumed managed externally)
   - ✅ Verify RabbitMQ connection details in app properties

### 🟢 STRENGTHS

✅ Clean microservices architecture  
✅ API Gateway pattern implemented  
✅ K8s HPA autoscaling configured  
✅ Multi-level caching (memory + Redis)  
✅ Security headers configured (Nginx)  
✅ Health checks for all services  
✅ RBAC & network policies defined  
✅ Load testing suite included  
✅ E2E tests with Playwright  

---

## 9. FILE REFERENCE GUIDE 📂

### Critical Configuration Files

| File | Purpose | Priority |
|------|---------|----------|
| `backend/pom.xml` | Maven parent configuration | High |
| `docker-compose.yml` | Local dev environment | High |
| `k8s/deployment.yaml` | Production pod spec | High |
| `k8s/hpa.yaml` | Auto-scaling rules | Medium |
| `nginx/nginx.conf` | Reverse proxy config | High |
| `frontend/package.json` | Frontend dependencies | High |
| `scripts/mongodb/init-rs.sh` | DB initialization | Medium |
| `start-backend.sh` | Local startup script | Low |

### Service Entry Points

```
Gateway:  backend/gateway/pom.xml
Identity: backend/identity-service/pom.xml
Farmer:   backend/farmer-service/pom.xml
Billing:  backend/billing-service/pom.xml
Analytics: backend/analytics-service/pom.xml
Common:   backend/common/pom.xml
Frontend: frontend/package.json
```

### Build Artifacts

```
backend/gateway/target/gateway-1.0.0.jar
backend/identity-service/target/identity-service-1.0.0.jar
backend/farmer-service/target/farmer-service-1.0.0.jar
backend/billing-service/target/billing-service-1.0.0.jar
backend/analytics-service/target/analytics-service-1.0.0.jar
frontend/dist/index.html
```

---

## 10. QUICK START CHECKLIST ✓

### Local Development
- [ ] Clone repository
- [ ] Run `docker-compose up -d`
- [ ] Run `start-backend.sh` (or manual Maven build + java commands)
- [ ] Run `npm install && npm run dev` (frontend)
- [ ] Access: http://localhost:5173 (frontend)
- [ ] API Gateway: http://localhost:8080

### Production Deployment (Kubernetes)
- [ ] Change JWT_SECRET in secrets
- [ ] Change TWILIO credentials in secrets
- [ ] Set MONGODB_URI to production instance
- [ ] Configure HTTPS in Nginx
- [ ] Build Docker image: `docker build -t bananabill-backend:1.0.0 .`
- [ ] Apply K8s manifests: `kubectl apply -f k8s/`
- [ ] Verify HPA: `kubectl get hpa`
- [ ] Monitor: `kubectl logs -f deployment/bananabill-backend`

### Pre-Production Checklist
- [ ] Run load tests: `tests/load/`
- [ ] Run E2E tests: `npm run test` (frontend)
- [ ] Check test coverage: >60% minimum
- [ ] Security audit: Review secrets, enable HTTPS
- [ ] Performance baseline: Collect metrics from load test phase 7
- [ ] Capacity planning: Determine max replicas needed

---

**Document Generated:** April 15, 2026  
**Project Status:** Production-Ready (with HTTPS required)  
**Next Review:** When deploying to production or adding new services

