package com.firstclub.membership.dto.response;

import java.time.LocalDateTime;

public record SubscriptionHistoryResponse(
        String changeType, String fromTier, String toTier,
        String changedBy, LocalDateTime changedAt, String notes
) {}
