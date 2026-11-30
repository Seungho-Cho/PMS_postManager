package com.mason.core.config.dto;

import jakarta.validation.constraints.NotBlank;

public record UpdateAppConfigRequest(
    @NotBlank String value
) {
}