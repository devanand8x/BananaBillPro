# ADR-003: API Versioning Strategy

**Date**: 2026-06-26  
**Status**: ACCEPTED  
**Deciders**: BananaBillPro Engineering Team

---

## Context

APIs without versioning cannot evolve without breaking existing clients. As BananaBillPro onboards more clients (mobile apps, integrations), breaking API changes must be managed gracefully.

## Decision

### Gateway-Level URL Versioning

All APIs are available at TWO prefixes simultaneously:

| Version | URL Pattern | Status |
|---|---|---|
| v1 (current) | `/api/v1/bills/**` | ✅ Active, recommended |
| legacy | `/api/bills/**` | ⚠️ Deprecated, backward-compat |

**Implementation**: Spring Cloud Gateway routes handle stripping:
- `/api/v1/bills/` → `StripPrefix=2` → billing-service `/bills/`
- `/api/bills/` → `StripPrefix=1` → billing-service `/bills/`

### Deprecation Policy

1. A new version (v2) is created when there are **breaking changes** to request/response schema
2. Old version (v1) is supported for **6 months** after v2 release
3. Deprecation is communicated via `Deprecation` response header
4. Breaking changes include: removing fields, changing field types, changing status codes

### What Constitutes a Breaking Change?

| Change | Breaking? |
|---|---|
| Add new optional field to response | ✅ NOT breaking |
| Remove field from response | ❌ BREAKING — needs v2 |
| Add new optional request field | ✅ NOT breaking |
| Change field type (String → Number) | ❌ BREAKING — needs v2 |
| Add new endpoint | ✅ NOT breaking |
| Remove endpoint | ❌ BREAKING — needs v2 |
| Change HTTP status codes | ❌ BREAKING — needs v2 |

### Controller Annotation Convention

```java
// v1 controller (current)
@RequestMapping("/bills")  // Backend doesn't need /v1 — gateway handles it

// When v2 is needed:
// Option A: New controller class BillControllerV2.java 
// Option B: Separate billing-service-v2 microservice
```

## Consequences

**Positive**:
- Frontend can migrate to v1 URLs and future v2 without downtime
- Gateway is the single versioning point — backend services are version-agnostic
- Backward compatible: old frontend still works during migration

**Negative**:
- Two route configurations per service in gateway
- Must remember to add v1 routes when adding new services
