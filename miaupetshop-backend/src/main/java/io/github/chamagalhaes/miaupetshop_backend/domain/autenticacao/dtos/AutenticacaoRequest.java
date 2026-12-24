package io.github.chamagalhaes.miaupetshop_backend.domain.autenticacao.dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AutenticacaoRequest(
    @Email
    @NotBlank
    String email,

    @NotBlank
    @Size(min = 8, max = 64) //norma NIST SP 800-63B
    String senha
) {
}
