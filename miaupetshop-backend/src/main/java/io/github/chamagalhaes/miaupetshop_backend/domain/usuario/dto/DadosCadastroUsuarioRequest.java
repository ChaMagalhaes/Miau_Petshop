package io.github.chamagalhaes.miaupetshop_backend.domain.usuario.dto;

import io.github.chamagalhaes.miaupetshop_backend.util.validacao.SenhaValida;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Locale;

public record DadosCadastroUsuarioRequest(
        @NotBlank(message = "Informe o nome completo")
        @Size(min = 2, max = 128, message = "O nome deve ter no mínimo 2 e máximo 128 caracteres")
        @Pattern(regexp = "^\\p{L}+\\.?(?:[ '’-]\\p{L}+\\.?)*$", message = "O nome contém caracteres inválidos")
        String nomeCompleto,

        @NotBlank(message = "Informe o e-mail")
        @Size(max = 128, message = "O e-mail deve ter no máximo 128 caracteres")
        @Email(regexp = "(.+@.+\\..+)?", message = "Informe um e-mail válido")
        String email,

        @NotBlank(message = "Informe uma senha")
        @SenhaValida
        String senha
) {

    public DadosCadastroUsuarioRequest {
        nomeCompleto = nomeCompleto == null ? null : nomeCompleto.strip();
        email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }

    // Evita que a senha apareça em logs
    @Override
    public String toString() {
        return "DadosCadastroUsuarioRequest[email=" + email + "]";
    }
}
