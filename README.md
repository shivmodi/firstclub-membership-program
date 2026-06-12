# FirstClub Membership Program

A backend system for a subscription-based membership program with configurable tiers,
benefits, and a checkout-integrated benefit resolver. Built with Spring Boot 3 + Java 21.

> **Looking for the full write-up?** See [PROJECT_GUIDE.md](PROJECT_GUIDE.md) for the
> requirement breakdown, design decisions, complete flow, and future enhancements.

---

## Quick start

### Option A — Docker (recommended, no Java/Maven needed)

**Prerequisites:** [Docker Desktop](https://www.docker.com/products/docker-desktop/)

```bash
# 1. Make sure Docker Desktop is open and running (whale icon in menu bar)

# 2. Start the app
docker compose up --build

# 3. To stop
docker compose down
```

First build takes ~2-3 minutes (downloads layers). Every run after that is instant.

### Option B — Local (Java + Maven)

**Prerequisites:** Java 21+, Maven 3.8+

```bash
mvn spring-boot:run

# Run tests
mvn test
```

### Run the tests

```bash
# With Maven installed:
mvn test

# Or with Docker only (no local Java/Maven), reusing a cached .m2 volume:
docker run --rm -v "$PWD":/app -v firstclub-m2:/root/.m2 \
  -w /app maven:3.9-eclipse-temurin-21 mvn -B test
```

**25 tests** cover the full lifecycle, every business-rule guard, all tier-promotion
strategies, the expiry job, and concurrency (optimistic-lock conflicts + the
one-active-subscription-per-user race).

---

The app starts on `http://localhost:8080`. It uses an in-memory H2 database that is
seeded automatically (3 plans, 3 tiers, benefits, and tier criteria) via Flyway on startup.

- H2 console: `http://localhost:8080/h2-console`
  (JDBC URL `jdbc:h2:mem:firstclubdb`, user `sa`, empty password)

---

## 60-second demo

```bash
# 1. Browse available plans and tiers
curl http://localhost:8080/api/v1/membership/plans
curl http://localhost:8080/api/v1/membership/tiers

# 2. Subscribe a user (monthly plan, starting at Silver)
curl -X POST http://localhost:8080/api/v1/subscriptions \
  -H "Content-Type: application/json" \
  -d '{"userId":"u1","planId":"plan-monthly","tierId":"tier-silver"}'

# 3. See their active subscription
curl http://localhost:8080/api/v1/subscriptions/u1/active

# 4. Seed order activity that qualifies for Gold (>= 5 orders / 30 days)
curl -X POST "http://localhost:8080/api/v1/demo/users/u1/order-stats?orderCount=6&totalSpend=1500"

# 5. Trigger tier evaluation -> user auto-promotes to Gold
curl -X POST http://localhost:8080/api/v1/demo/users/u1/evaluate-now

# 6. Confirm promotion + see benefits the checkout flow would apply
curl http://localhost:8080/api/v1/subscriptions/u1/active
curl http://localhost:8080/api/v1/membership/u1/benefits/active
```

---

## API reference

### Catalog (public reads)
| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/v1/membership/plans` | List active plans |
| GET | `/api/v1/membership/plans/{planId}` | Get one plan |
| GET | `/api/v1/membership/tiers` | List tiers with benefits |
| GET | `/api/v1/membership/tiers/{tierId}/benefits` | Benefits for a tier |

### Subscriptions (user lifecycle)
| Method | Path | Description |
|--------|------|-------------|
| POST | `/api/v1/subscriptions` | Subscribe (plan + tier) |
| GET | `/api/v1/subscriptions/{userId}/active` | Current subscription + expiry |
| PATCH | `/api/v1/subscriptions/{subscriptionId}/upgrade` | Upgrade tier |
| PATCH | `/api/v1/subscriptions/{subscriptionId}/downgrade` | Downgrade tier |
| DELETE | `/api/v1/subscriptions/{subscriptionId}` | Cancel |
| GET | `/api/v1/subscriptions/{userId}/history` | Change audit log |

### Checkout integration
| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/v1/membership/{userId}/benefits/active` | Flattened benefits for pricing |
| POST | `/api/v1/membership/{userId}/tier/evaluate` | Async tier re-evaluation (fire-and-forget) |

### Demo helpers (remove in production)
| Method | Path | Description |
|--------|------|-------------|
| POST | `/api/v1/demo/users/{userId}/order-stats?orderCount=&totalSpend=` | Seed order data |
| POST | `/api/v1/demo/users/{userId}/cohort` | Add user to a cohort |
| POST | `/api/v1/demo/users/{userId}/evaluate-now` | Synchronous tier evaluation |

---

## Tech stack

| Concern | Choice |
|---------|--------|
| Framework | Spring Boot 3.2 |
| Language | Java 21 |
| Persistence | Spring Data JPA / Hibernate |
| Database | H2 (demo) — swap to PostgreSQL for production |
| Migrations | Flyway |
| Concurrency | Optimistic locking (`@Version`) + Spring Retry; unique index for one-active-sub-per-user |
| Async | Spring `@Async` + transactional events |
| Caching | Spring Cache (in-memory; Redis-ready) |
| Boilerplate | Lombok |

---

## Switching to PostgreSQL

1. Add the driver to `pom.xml`:
   ```xml
   <dependency>
     <groupId>org.postgresql</groupId>
     <artifactId>postgresql</artifactId>
   </dependency>
   ```
2. Update `application.properties`:
   ```properties
   spring.datasource.url=jdbc:postgresql://localhost:5432/firstclub
   spring.datasource.username=postgres
   spring.datasource.password=secret
   spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect
   ```
That's it. The one-active-subscription-per-user guarantee already works on both H2
and PostgreSQL via the `active_marker` unique index (see `V1__init_schema.sql`), so
nothing else needs to change. On PostgreSQL you may optionally replace it with a
native partial unique index (`... ON user_subscription(user_id) WHERE status='ACTIVE'`)
and drop the marker column — purely cosmetic.
