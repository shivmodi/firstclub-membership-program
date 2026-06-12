package com.firstclub.membership.dto.response;

import java.time.LocalDate;

public record SubscriptionResponse(
        String subscriptionId, String userId, String planName, String tierName,
        String status, LocalDate startDate, LocalDate endDate, boolean autoRenew
) {}
