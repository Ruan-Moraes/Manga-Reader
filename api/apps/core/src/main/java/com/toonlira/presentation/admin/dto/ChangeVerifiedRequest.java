package com.toonlira.presentation.admin.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Payload administrativo para alterar o selo verificado de um usuário (DT-48).
 */
public record ChangeVerifiedRequest(
        @NotNull Boolean verified
) {
}
