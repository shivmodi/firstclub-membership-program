-- ============================================================
-- V1__init_schema.sql
-- Core membership schema
-- ============================================================

-- Membership Tiers (Silver, Gold, Platinum)
CREATE TABLE membership_tier (
    id          VARCHAR(36)  NOT NULL PRIMARY KEY,
    name        VARCHAR(20)  NOT NULL UNIQUE,  -- SILVER, GOLD, PLATINUM
    tier_rank   INT          NOT NULL UNIQUE,  -- 1=Silver, 2=Gold, 3=Platinum (used for upgrade/downgrade ordering)
    description VARCHAR(255) NOT NULL
);

-- Membership Plans (Monthly, Quarterly, Yearly)
CREATE TABLE membership_plan (
    id            VARCHAR(36)    NOT NULL PRIMARY KEY,
    name          VARCHAR(100)   NOT NULL,
    duration_type VARCHAR(20)    NOT NULL,  -- MONTHLY, QUARTERLY, YEARLY
    duration_days INT            NOT NULL,  -- 30, 90, 365
    price         DECIMAL(10, 2) NOT NULL,
    is_active     BOOLEAN        NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- User Subscriptions (one active subscription per user at a time)
CREATE TABLE user_subscription (
    id          VARCHAR(36)  NOT NULL PRIMARY KEY,
    user_id     VARCHAR(64)  NOT NULL,  -- external user-service IDs are not always 36-char UUIDs
    plan_id     VARCHAR(36)  NOT NULL REFERENCES membership_plan(id),
    tier_id     VARCHAR(36)  NOT NULL REFERENCES membership_tier(id),
    status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',  -- ACTIVE, CANCELLED, EXPIRED
    start_date  DATE         NOT NULL,
    end_date    DATE         NOT NULL,
    auto_renew  BOOLEAN      NOT NULL DEFAULT TRUE,
    version     BIGINT       NOT NULL DEFAULT 0,  -- optimistic locking
    -- active_marker = user_id while the subscription is ACTIVE, NULL otherwise.
    -- A UNIQUE index on it gives a hard DB-level guarantee of "at most one ACTIVE
    -- subscription per user" that works on BOTH H2 and PostgreSQL (standard SQL
    -- allows many NULLs in a unique index, so non-active rows don't collide).
    -- This is the concurrency-safe backstop behind the service-layer guard.
    active_marker VARCHAR(64),
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_user_status ON user_subscription(user_id, status);

-- Hard guarantee: one ACTIVE subscription per user, enforced atomically by the DB
-- even under concurrent subscribe requests (the service-layer check-then-insert
-- alone is racy). The entity keeps active_marker in sync via @PrePersist/@PreUpdate.
CREATE UNIQUE INDEX uq_active_subscription_per_user ON user_subscription(active_marker);

-- Tier Criteria Config (configurable thresholds — no hardcoded values in Java)
CREATE TABLE tier_criteria_config (
    id              VARCHAR(36)    NOT NULL PRIMARY KEY,
    tier_id         VARCHAR(36)    NOT NULL REFERENCES membership_tier(id),
    criteria_type   VARCHAR(30)    NOT NULL,  -- ORDER_COUNT, MONTHLY_SPEND, COHORT
    threshold_value DECIMAL(12, 2),           -- e.g. 5 orders or 5000.00 spend
    period_days     INT,                      -- evaluation window, e.g. 30
    cohort_key      VARCHAR(100),             -- for COHORT type, e.g. "CORPORATE_EMPLOYEE"
    is_active       BOOLEAN        NOT NULL DEFAULT TRUE
);

-- Benefit Config (configurable per tier — driven from DB, not code)
CREATE TABLE benefit_config (
    id           VARCHAR(36)    NOT NULL PRIMARY KEY,
    tier_id      VARCHAR(36)    NOT NULL REFERENCES membership_tier(id),
    benefit_type VARCHAR(50)    NOT NULL,  -- FREE_DELIVERY, DISCOUNT_PERCENTAGE, EARLY_ACCESS, EXCLUSIVE_DEALS, PRIORITY_SUPPORT
    benefit_value DECIMAL(10, 2),          -- e.g. 10.00 for 10% discount; NULL for boolean benefits
    is_active    BOOLEAN        NOT NULL DEFAULT TRUE
);

-- Subscription History (append-only audit log)
CREATE TABLE subscription_history (
    id              VARCHAR(36) NOT NULL PRIMARY KEY,
    subscription_id VARCHAR(36) NOT NULL REFERENCES user_subscription(id),
    change_type     VARCHAR(20) NOT NULL,  -- SUBSCRIBED, UPGRADED, DOWNGRADED, CANCELLED, EXPIRED, RENEWED
    from_tier_id    VARCHAR(36) REFERENCES membership_tier(id),
    to_tier_id      VARCHAR(36) REFERENCES membership_tier(id),
    from_plan_id    VARCHAR(36) REFERENCES membership_plan(id),
    to_plan_id      VARCHAR(36) REFERENCES membership_plan(id),
    changed_by      VARCHAR(50) NOT NULL DEFAULT 'SYSTEM',  -- SYSTEM or USER
    changed_at      TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    notes           VARCHAR(500)
);
