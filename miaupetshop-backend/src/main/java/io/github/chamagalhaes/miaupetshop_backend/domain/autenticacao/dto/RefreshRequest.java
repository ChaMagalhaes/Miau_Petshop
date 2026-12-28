package io.github.chamagalhaes.miaupetshop_backend.domain.autenticacao.dto;

import jakarta.validation.constraints.NotBlank;

public record RefreshRequest(@NotBlank String refreshToken) {
}