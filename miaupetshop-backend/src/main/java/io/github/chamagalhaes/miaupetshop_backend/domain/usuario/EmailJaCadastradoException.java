package io.github.chamagalhaes.miaupetshop_backend.domain.usuario;

public class EmailJaCadastradoException extends RuntimeException {
    public EmailJaCadastradoException() {
        super("Este e-mail já está cadastrado");
    }
}
