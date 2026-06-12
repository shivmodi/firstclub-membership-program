-- ============================================================
-- V2__seed_data.sql
-- Seed tiers, plans, criteria, and benefits
-- ============================================================

-- ---- Tiers ----
INSERT INTO membership_tier (id, name, tier_rank, description) VALUES
    ('tier-silver',   'SILVER',   1, 'Entry level tier with basic perks'),
    ('tier-gold',     'GOLD',     2, 'Mid-level tier with enhanced benefits'),
    ('tier-platinum', 'PLATINUM', 3, 'Top tier with all perks unlocked');

-- ---- Plans ----
INSERT INTO membership_plan (id, name, duration_type, duration_days, price, is_active) VALUES
    ('plan-monthly',   'Monthly Plan',   'MONTHLY',   30,  199.00, TRUE),
    ('plan-quarterly', 'Quarterly Plan', 'QUARTERLY', 90,  499.00, TRUE),
    ('plan-yearly',    'Yearly Plan',    'YEARLY',    365, 1499.00, TRUE);

-- ---- Tier Criteria Config ----
-- Silver: >= 2 orders in 30 days OR >= 500 spend in 30 days
INSERT INTO tier_criteria_config (id, tier_id, criteria_type, threshold_value, period_days, cohort_key, is_active) VALUES
    ('crit-silver-orders', 'tier-silver', 'ORDER_COUNT',    2.0,    30, NULL, TRUE),
    ('crit-silver-spend',  'tier-silver', 'MONTHLY_SPEND',  500.0,  30, NULL, TRUE);

-- Gold: >= 5 orders in 30 days OR >= 2000 spend in 30 days
INSERT INTO tier_criteria_config (id, tier_id, criteria_type, threshold_value, period_days, cohort_key, is_active) VALUES
    ('crit-gold-orders', 'tier-gold', 'ORDER_COUNT',   5.0,    30, NULL, TRUE),
    ('crit-gold-spend',  'tier-gold', 'MONTHLY_SPEND', 2000.0, 30, NULL, TRUE);

-- Platinum: >= 10 orders in 30 days OR >= 5000 spend OR corporate cohort
INSERT INTO tier_criteria_config (id, tier_id, criteria_type, threshold_value, period_days, cohort_key, is_active) VALUES
    ('crit-platinum-orders', 'tier-platinum', 'ORDER_COUNT',   10.0,   30, NULL,                  TRUE),
    ('crit-platinum-spend',  'tier-platinum', 'MONTHLY_SPEND', 5000.0, 30, NULL,                  TRUE),
    ('crit-platinum-cohort', 'tier-platinum', 'COHORT',        NULL,   NULL, 'CORPORATE_EMPLOYEE', TRUE);

-- ---- Benefit Config ----
-- Silver benefits
INSERT INTO benefit_config (id, tier_id, benefit_type, benefit_value, is_active) VALUES
    ('ben-silver-delivery',  'tier-silver', 'FREE_DELIVERY',        NULL,  TRUE),
    ('ben-silver-discount',  'tier-silver', 'DISCOUNT_PERCENTAGE',  5.0,   TRUE),
    ('ben-silver-deals',     'tier-silver', 'EXCLUSIVE_DEALS',      NULL,  TRUE);

-- Gold benefits
INSERT INTO benefit_config (id, tier_id, benefit_type, benefit_value, is_active) VALUES
    ('ben-gold-delivery',     'tier-gold', 'FREE_DELIVERY',        NULL,  TRUE),
    ('ben-gold-discount',     'tier-gold', 'DISCOUNT_PERCENTAGE',  10.0,  TRUE),
    ('ben-gold-deals',        'tier-gold', 'EXCLUSIVE_DEALS',      NULL,  TRUE),
    ('ben-gold-early-access', 'tier-gold', 'EARLY_ACCESS',         NULL,  TRUE);

-- Platinum benefits
INSERT INTO benefit_config (id, tier_id, benefit_type, benefit_value, is_active) VALUES
    ('ben-plat-delivery',      'tier-platinum', 'FREE_DELIVERY',        NULL,  TRUE),
    ('ben-plat-discount',      'tier-platinum', 'DISCOUNT_PERCENTAGE',  15.0,  TRUE),
    ('ben-plat-deals',         'tier-platinum', 'EXCLUSIVE_DEALS',      NULL,  TRUE),
    ('ben-plat-early-access',  'tier-platinum', 'EARLY_ACCESS',         NULL,  TRUE),
    ('ben-plat-priority',      'tier-platinum', 'PRIORITY_SUPPORT',     NULL,  TRUE);
