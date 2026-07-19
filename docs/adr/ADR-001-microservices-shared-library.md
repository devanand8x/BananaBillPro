# ADR-001: Microservices Architecture with Shared Common Library

**Date**: 2026-01-15  
**Status**: ACCEPTED  
**Deciders**: BananaBillPro Engineering Team

---

## Context

BananaBillPro is a billing and farmer management system for agricultural produce traders. The initial design decision was whether to build a monolith, a modular monolith, or microservices.

## Decision

We chose a **microservices architecture with a two-tier shared library**:

```
common-contracts  (Tier 1 — Contracts)
      ↑
common            (Tier 2 — Infrastructure)  
      ↑
[identity-service, farmer-service, billing-service, analytics-service]
      ↑
gateway           (entry point, cross-cutting concerns)
```

### Why Microservices (not monolith)?

1. **Independent deployment**: Billing and Analytics can be deployed and scaled independently
2. **Fault isolation**: Analytics service failure doesn't affect bill creation
3. **Team scalability**: Each service has a clear ownership boundary
4. **Technology optionality**: Analytics could switch to a different DB without affecting billing

### Why Shared Library (not full microservices purity)?

Full microservices purity (each service owns its own models, no shared code) was rejected because:
- We are a small team — the operational overhead of managing 5 separate model definitions is not justified
- The data model is stable — `Bill`, `Farmer`, `User` are unlikely to diverge
- Shared `common` reduces code duplication by ~60%

**Accepted trade-off**: Tight coupling via `common` library. Any model change requires rebuilding all services. This is acceptable at current scale.

## Consequences

**Positive**:
- Fast development velocity
- Single source of truth for domain models
- Shared security, validation, and error handling

**Negative**:
- Breaking `common` breaks all services (mitigated by CI/CD)
- Services cannot have divergent model representations

## Scale Threshold

| DAU | Recommended Architecture |
|---|---|
| < 10,000 | Current architecture — sufficient |
| 10,000 – 100,000 | Add horizontal scaling, Redis session cluster |
| > 100,000 | Consider service mesh (Istio), separate DB per service |
