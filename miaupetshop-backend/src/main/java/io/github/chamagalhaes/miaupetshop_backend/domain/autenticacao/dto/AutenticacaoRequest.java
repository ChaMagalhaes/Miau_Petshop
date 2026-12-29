package io.github.chamagalhaes.miaupetshop_backend.domain.autenticacao.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Locale;

public record AutenticacaoRequest(
        @Email
        @NotBlank
        @Size(max = 128)
        String email,

        @NotBlank
        String senha
) {
    public AutenticacaoRequest {
        email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }
}