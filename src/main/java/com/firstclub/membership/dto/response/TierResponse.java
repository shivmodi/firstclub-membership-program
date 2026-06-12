package com.firstclub.membership.dto.response;

import java.util.List;

public record TierResponse(
        String id, String name, int rank, String description, List<BenefitResponse> benefits
) {}
