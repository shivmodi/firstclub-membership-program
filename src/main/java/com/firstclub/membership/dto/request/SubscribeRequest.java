package com.firstclub.membership.dto.request;

import jakarta.validation.constraints.NotBlank;

/**
 * Request to subscribe a user to a plan + starting tier.
 * Java record = immutable, concise DTO (best practice for transport objects).
 */
public record SubscribeRequest(
        @NotBlank(message = "userId is required") String userId,
        @NotBlank(message = "planId is required") String planId,
        @NotBlank(message = "tierId is required") String tierId
) {}
