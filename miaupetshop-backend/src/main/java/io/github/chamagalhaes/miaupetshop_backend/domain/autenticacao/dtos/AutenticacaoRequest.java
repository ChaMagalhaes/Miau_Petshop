package io.github.chamagalhaes.miaupetshop_backend.domain.autenticacao.dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record AutenticacaoRequest(
    @Email
    @NotBlank
    String email,

    @NotBlank
    String senha
) {
}
