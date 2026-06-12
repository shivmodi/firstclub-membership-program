package com.firstclub.membership.dto.request;

import jakarta.validation.constraints.NotBlank;

public record ChangeTierRequest(
        @NotBlank(message = "targetTierId is required") String targetTierId
) {}
