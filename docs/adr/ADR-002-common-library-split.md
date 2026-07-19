# ADR-002: Two-Tier Common Library Split (contracts vs infrastructure)

**Date**: 2026-06-26  
**Status**: ACCEPTED  
**Deciders**: BananaBillPro Engineering Team

---

## Context

The original `common` module mixed concerns:
- **API Contracts** (DTOs, Events, Service Interfaces) — should be stable, minimal dependencies
- **Infrastructure** (Models, Repositories, Security) — can have heavy Spring deps

This made it impossible to depend on just the "contracts" part without pulling in all of Spring Data, Security, and RabbitMQ.

## Decision

Split `common` into two Maven modules:

### `common-contracts` (this PR)
**Purpose**: API contract definitions  
**Dependencies**: ONLY validation + jackson + lombok (no Spring Data, no Security)  
**Contents**:
- DTOs: `CreateBillRequest`, `FarmerRequest`, `LoginRequest`, etc.
- Response types: `ApiResponse<T>`, `BillResponse`, `FarmerResponse`
- Domain Events: `BillCreationEvent`, `FarmerDeletedEvent`
- Service Interfaces: `IBillService`, `IFarmerService`, `IAuthService`, etc.
- Domain Exceptions: `BusinessException`, `ResourceNotFoundException`, etc.

### `common` (renamed to common-impl conceptually)
**Purpose**: Infrastructure implementations  
**Dependencies**: Spring Data MongoDB, Spring Security, Redis, RabbitMQ  
**Contents**:
- Domain Models: `Bill`, `Farmer`, `User`, `PaymentHistory`, etc.
- Repositories: `BillRepository`, `FarmerRepository`, `UserRepository`, etc.
- Security: `JwtTokenProvider`, `JwtAuthenticationFilter`, `RateLimitingFilter`
- Service implementations: `BillCalculationService`, `WhatsAppService`, etc.

## Dependency Chain

```
common-contracts
      ↑
    common  (depends on common-contracts)
      ↑
  all microservices  (depend on common, which transitively includes contracts)
```

## Consequences

**Positive**:
- Future services could depend on `common-contracts` ONLY for lightweight integration
- Clear separation: changing a DTO is a contracts change (breaking); changing implementation is not
- `common-contracts` can be published as a standalone artifact for API consumers

**Negative**:
- Two modules to maintain instead of one
- Must keep contracts and implementations in sync

## Migration Path to Full Microservices Purity

If scale demands true independence in the future:
1. Move `Bill` model + `BillRepository` → billing-service own package
2. Move `Farmer` model + `FarmerRepository` → farmer-service own package
3. Inter-service communication via REST calls or events only (no shared models)
4. `common-contracts` remains for shared event schemas
