package io.github.chamagalhaes.miaupetshop_backend.domain.usuario.dto;

import io.github.chamagalhaes.miaupetshop_backend.domain.usuario.Usuario;

import java.util.UUID;

public record UsuarioCadastroResponse(
        UUID id,
        String nomeCompleto,
        String email
) {
    public static UsuarioCadastroResponse de(Usuario usuario) {
        return new UsuarioCadastroResponse(usuario.getId(), usuario.getNomeCompleto(), usuario.getEmail());
    }
}
