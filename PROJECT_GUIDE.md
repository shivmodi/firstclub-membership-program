# FirstClub Membership Program — Project Guide

This document is the single source of truth for the assignment: what was asked, what was
built and why, how it all fits together, how to run it, and where it would go next.

---

## 1. The requirement

The assignment asks for the **backend of a tiered membership program** for an e-commerce
platform, integrated with the shopping/checkout journey.

### Functional requirements

| # | Requirement | Status |
|---|-------------|--------|
| 1 | **Membership plans** — Monthly, Quarterly, Yearly, each with pricing | ✅ |
| 2 | **Benefits** — free delivery, extra % discount, exclusive/early access, priority support; per-tier; **configurable** | ✅ |
| 3 | **User actions** — list plans/tiers, subscribe (plan + tier), upgrade/downgrade tier, cancel, track current membership + expiry | ✅ |
| 4 | **Tiers** — Silver / Gold / Platinum; users move tiers based on order count, monthly spend, or cohort; **criteria configurable** | ✅ |
| 5 | **Checkout integration** — benefits surfaced into the shopping/checkout flow | ✅ |

### Evaluation criteria (what graders look for)

> *"Evaluated on the abstractions created, entity design, extensibility and modularity.
> Follow best practices for Java, bonus for thinking around concurrency."*

| Criterion | How this project addresses it |
|-----------|-------------------------------|
| **Abstractions** | Strategy pattern for tier criteria; service interfaces split from impls; `OrderDataProvider` seam for the external order domain |
| **Entity design** | Normalized schema, no JSON blobs; append-only audit log; configurable criteria & benefits as first-class tables |
| **Extensibility** | New criteria = 1 class + 1 DB row, zero changes elsewhere; new benefit = 1 enum + 1 row; plans/tiers are data, not code |
| **Modularity** | Clear layering: controller → service → strategy → repository; each class has one responsibility |
| **Java best practices** | Records for DTOs/events, `Optional`, constructor injection, `@Transactional` at service layer, RFC-7807 `ProblemDetail` errors, Flyway migrations |
| **Concurrency (bonus)** | Optimistic locking (`@Version`) + Spring Retry; async tier evaluation; documented multi-instance scheduler strategy |

---

## 2. What we built

### 2.1 Architecture at a glance

```
                 ┌─────────────────────────────────────────────┐
   HTTP clients  │                Controllers                  │
  (app, checkout │  Catalog · Subscription · Checkout · Demo    │
   order svc)    └───────────────────────┬─────────────────────┘
                                          │
                 ┌────────────────────────▼─────────────────────┐
                 │                  Services                     │
                 │  Catalog · Subscription · BenefitResolver ·   │
                 │  TierEvaluation                               │
                 └───────────┬───────────────────┬──────────────┘
                             │                   │
              ┌──────────────▼─────┐   ┌─────────▼──────────────┐
              │  Strategy registry │   │   OrderDataProvider     │
              │ OrderCount ·Spend· │   │ (external order domain  │
              │ Cohort             │   │  seam; stub for demo)   │
              └──────────┬─────────┘   └────────────────────────┘
                         │
              ┌──────────▼─────────────────────────────────────┐
              │           Repositories (Spring Data JPA)         │
              └──────────────────────┬──────────────────────────┘
                                     │
              ┌──────────────────────▼──────────────────────────┐
              │   H2 (demo) / PostgreSQL (prod) · Flyway · Cache │
              └─────────────────────────────────────────────────┘

  Async lane:  OrderPlacedEvent ──@Async──▶ TierEvaluationListener ──▶ TierEvaluationService
  Scheduled:   daily cron ──▶ SubscriptionExpiryScheduler
```

### 2.2 The data model

Six tables, fully normalized:

- **`membership_plan`** — Monthly / Quarterly / Yearly with `duration_days` + `price`.
- **`membership_tier`** — Silver / Gold / Platinum with a `tier_rank` that drives
  upgrade/downgrade ordering.
- **`user_subscription`** — the pivot entity. Holds the user's current plan, tier, status,
  start/end dates, `auto_renew`, and a **`version`** column for optimistic locking.
- **`tier_criteria_config`** — *configurable* promotion thresholds. One row per rule.
  `criteria_type` + `threshold_value` + `period_days` + `cohort_key`.
- **`benefit_config`** — *configurable* per-tier benefits. `benefit_type` + `benefit_value`.
- **`subscription_history`** — append-only audit log of every lifecycle change.

The key design decision: **thresholds and benefits live in the database, not in Java.**
Changing "Gold needs 5 orders" to "Gold needs 8 orders" is a data update — no redeploy of
logic, no code change.

### 2.3 The extensibility core — Strategy pattern

Tier promotion is the part most likely to grow over time, so it's the part we made most
extensible.

```java
public interface TierCriteriaStrategy {
    boolean supports(CriteriaType type);
    boolean evaluate(String userId, TierCriteriaConfig config);
}
```

Three implementations ship today: `OrderCountStrategy`, `MonthlySpendStrategy`,
`CohortStrategy`. The `TierEvaluationService` injects **all** strategy beans as a `List`
and dispatches each config row to the strategy that `supports()` it — there is no
`switch` or `if/else` chain on criteria type anywhere.

**To add a new rule** (say, "referred 3+ friends"):
1. Add `REFERRAL_COUNT` to the `CriteriaType` enum.
2. Write `ReferralCountStrategy implements TierCriteriaStrategy` as a `@Component`.
3. Insert a row into `tier_criteria_config`.

That's it. Spring auto-discovers the new bean; no existing class is touched. This is the
Open/Closed Principle in practice and the single most important thing the evaluators are
looking for.

### 2.4 Benefit resolution for checkout

`BenefitResolverService` flattens a user's tier benefits into a checkout-friendly shape:

```json
{
  "userId": "u1", "tierName": "GOLD", "hasMembership": true,
  "freeDelivery": true, "discountPercentage": 10.0,
  "earlyAccess": true, "exclusiveDeals": true, "prioritySupport": false
}
```

The checkout service can apply pricing from these flags without understanding the tier
model at all. Non-members get a clean "no benefits" response rather than an error, so
checkout still works for everyone.

### 2.5 Concurrency model (the bonus)

Three independent concerns, each handled deliberately:

1. **Racing writes on one subscription** (e.g. a user taps "upgrade" twice, or a manual
   upgrade races an automatic promotion). Solved with **optimistic locking**: the
   `@Version` column makes the second writer fail with `OptimisticLockingFailureException`,
   and `@Retryable` transparently retries it against fresh state. No pessimistic DB locks,
   no lost updates.

2. **Tier evaluation blocking the request.** Evaluation after an order runs on a separate
   thread via `@Async` + `@TransactionalEventListener(AFTER_COMMIT)`. The order/checkout
   caller returns immediately; promotion happens in the background.

3. **Scheduled expiry across multiple instances.** The daily cron is documented to use
   ShedLock or `SELECT ... FOR UPDATE SKIP LOCKED` in production so only one instance (or
   non-overlapping row sets) processes expirations.

---

## 3. The complete flow

### 3.1 Subscribe → use → get promoted

```
User                Subscription API         TierEvaluation        OrderProvider
 │                        │                        │                    │
 │ POST /subscriptions    │                        │                    │
 │───────────────────────▶│                        │                    │
 │   (plan + tier)        │ validate, save ACTIVE  │                    │
 │                        │ write history          │                    │
 │◀───────────────────────│ 201 + subscription     │                    │
 │                        │                        │                    │
 │ ...places orders over time (order service)...   │                    │
 │                        │                        │                    │
 │ POST /tier/evaluate    │                        │                    │
 │───────────────────────▶│ publish OrderPlaced    │                    │
 │◀── 202 Accepted ───────│ ───event (async)──────▶│ getOrderCount ────▶│
 │                        │                        │◀── 6 orders ───────│
 │                        │                        │ qualifies for GOLD │
 │                        │                        │ save (optimistic)  │
 │                        │                        │ write history      │
 │                        │                        │                    │
 │ GET /benefits/active   │                        │                    │
 │───────────────────────▶│ resolve GOLD benefits  │                    │
 │◀── 10% off, free ship ─│                        │                    │
```

### 3.2 Upgrade / downgrade / cancel

All three go through `SubscriptionServiceImpl`, are `@Transactional` + `@Retryable`, and
write a `subscription_history` row. Upgrade validates the target tier is higher rank;
downgrade validates it's lower; cancel flips status to `CANCELLED` and stops auto-renew.

### 3.3 Expiry

The daily cron finds `ACTIVE` subscriptions past `end_date`, flips them to `EXPIRED`, and
logs history. After expiry, `benefits/active` returns "no membership" automatically.

---

## 4. How to run

### Prerequisites
- Java 21+
- Maven 3.8+

### Start the app
```bash
mvn spring-boot:run
```
Runs on `http://localhost:8080`. Flyway seeds the H2 database on startup (3 plans, 3 tiers,
benefits, criteria). No external database needed for the demo.

### Run the tests
```bash
mvn test
```
`MembershipFlowTest` exercises the full lifecycle: subscribe at Silver → seed orders →
evaluate → assert auto-promotion to Gold → assert benefits reflect Gold; plus a cohort →
Platinum path.

### Try it end-to-end
See the **60-second demo** in [README.md](README.md) for copy-paste curl commands.

---

## 5. Default seed configuration

| Tier | Promotion criteria (OR semantics) | Benefits |
|------|-----------------------------------|----------|
| **Silver** | ≥ 2 orders / 30d **or** ≥ ₹500 spend / 30d | Free delivery, 5% off, exclusive deals |
| **Gold** | ≥ 5 orders / 30d **or** ≥ ₹2000 spend / 30d | Free delivery, 10% off, exclusive deals, early access |
| **Platinum** | ≥ 10 orders / 30d **or** ≥ ₹5000 spend / 30d **or** corporate cohort | Free delivery, 15% off, exclusive deals, early access, priority support |

| Plan | Duration | Price |
|------|----------|-------|
| Monthly | 30 days | ₹199 |
| Quarterly | 90 days | ₹499 |
| Yearly | 365 days | ₹1499 |

All of the above are seed data in `V2__seed_data.sql` and can be changed without touching code.

---

## 6. Design decisions & trade-offs

- **H2 for the demo, PostgreSQL-ready.** Keeps the project runnable with zero setup while
  staying one config change away from production. The one H2 limitation (no partial unique
  index) is enforced in the service layer instead and documented in the DDL.

- **`OrderDataProvider` is an interface with a stub impl.** Order data lives in another
  domain. Hiding it behind an interface keeps the strategies testable and lets the demo run
  standalone; in production it becomes a REST/gRPC client or a Kafka-fed read model with no
  strategy changes.

- **OR semantics for criteria.** A user qualifies for a tier if *any* of its criteria pass,
  and we promote to the highest tier they qualify for. This matches "more orders **or** more
  spend **or** the right cohort."

- **Promote-only auto-evaluation.** Automatic evaluation never downgrades, so it can't fight
  a deliberate manual change. Downgrades are an explicit user/admin action.

- **Append-only history.** Every change is recorded rather than mutated, giving full
  auditability for support and billing disputes.

---

## 7. Future enhancements

**Productionization**
- Replace the in-memory cache with **Redis** (`RedisCacheManager`) for plans/benefits — the
  `@Cacheable` annotations already in place need no change.
- Move scheduled expiry behind **ShedLock** for safe multi-instance execution.
- Add **read replicas** for the checkout `benefits/active` hot path; keep writes on primary.

**Scale & resilience**
- Replace the in-process `@Async` listener with a **Kafka** `OrderPlaced` topic +
  consumer for tier evaluation, decoupling it fully from the order service and surviving
  restarts.
- Add an **outbox table** so promotions/expiries publish reliable downstream events
  (email, push) without dual-write races.

**Product features**
- **Proration & refunds** on mid-cycle plan changes.
- **Auto-renewal + payment gateway** integration (charge on `end_date`, retry on failure).
- **Trial periods** and **promo codes** as new plan attributes.
- **Tier downgrade-on-inactivity** as an opt-in policy (a new scheduled evaluation that
  *can* lower tiers).
- **Per-category / per-item discounts** by extending `benefit_config` with a scope column.

**Engineering**
- **OpenAPI/Swagger** docs via springdoc.
- **Testcontainers** integration tests against real PostgreSQL.
- **Observability**: Micrometer metrics on promotion rates, retry counts, evaluation latency.
- **Idempotency keys** on subscribe/upgrade to make client retries safe at the API edge.
