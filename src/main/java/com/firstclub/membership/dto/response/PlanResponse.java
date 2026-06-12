package com.firstclub.membership.dto.response;

import java.math.BigDecimal;

public record PlanResponse(
        String id, String name, String durationType, int durationDays, BigDecimal price
) {}
