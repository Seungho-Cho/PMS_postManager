package com.mason.core.config.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateAppConfigRequest(
    @NotBlank String key,
    @NotBlank String value
) {
}