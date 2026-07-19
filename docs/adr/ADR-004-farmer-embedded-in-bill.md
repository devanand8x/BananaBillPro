# ADR-004: Farmer Data Embedded in Bill Document

## Status
**Accepted** — June 2026

## Context
Each `Bill` document contains an embedded `Farmer` object (name, mobile, village) as a snapshot at the time of bill creation.

If a farmer's name or mobile number changes after the bill is created, the bill will still show the **old** farmer data.

## Decision
**This is intentional.** Bills are **immutable financial records**.

### Why Embedding is Correct:
1. **Legal Compliance**: A bill must reflect the farmer's identity at the time of the transaction, not their current profile
2. **Audit Trail**: Changing historical records would break financial audit requirements
3. **Query Performance**: No need to JOIN/lookup farmer collection for bill display — single document read
4. **Offline Resilience**: Bills are self-contained, work even if farmer-service is down

### What This Means:
- `Bill.farmer` = snapshot at creation time (immutable)
- `Bill.farmerId` = reference to current farmer document (for linking)
- To show **current** farmer data, fetch from farmer-service using `farmerId`
- Historical bill reports will always show data as it was when the bill was created

## Consequences
- **Pro**: Financial records are immutable and auditable
- **Pro**: No N+1 queries when listing bills — farmer data is embedded
- **Con**: Farmer profile changes (name correction) won't reflect on old bills
- **Mitigation**: For admin correction, a dedicated "amend bill" API could be created if legally required
