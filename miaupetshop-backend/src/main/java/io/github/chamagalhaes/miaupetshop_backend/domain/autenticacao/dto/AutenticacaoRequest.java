package io.github.chamagalhaes.miaupetshop_backend.domain.autenticacao.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// A política de senha fica só no cadastro, para não trancar contas antigas
public record AutenticacaoRequest(
        @Email
        @NotBlank
        @Size(max = 128)
        String email,

        @NotBlank
        String senha
) {
}