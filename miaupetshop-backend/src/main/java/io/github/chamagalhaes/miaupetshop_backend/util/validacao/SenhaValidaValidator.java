package io.github.chamagalhaes.miaupetshop_backend.util.validacao;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.nio.charset.StandardCharsets;

public class SenhaValidaValidator implements ConstraintValidator<SenhaValida, String> {

    /**
     * Mínimo aceito pelo OWASP ASVS 5.0 (6.2.1), que recomenda fortemente 15.
     * O NIST SP 800-63B-4 só admite 8 quando há segundo fator (MFA); sem MFA, exige 15.
     */
    private static final int MINIMO_CARACTERES = 15;

    /** O NIST SP 800-63B-4 recomenda que o limite máximo seja de pelo menos 64. */
    private static final int MAXIMO_CARACTERES = 64;

    /** Limite do BCrypt, contado em bytes: letras acentuadas ocupam mais de um. */
    private static final int MAXIMO_BYTES = 72;

    @Override
    public boolean isValid(String senha, ConstraintValidatorContext context) {
        if (senha == null || senha.isBlank()) {
            return true; // responsabilidade do @NotBlank
        }

        int caracteres = senha.codePointCount(0, senha.length());

        if (caracteres < MINIMO_CARACTERES) {
            return recusar(context, "A senha deve ter ao menos " + MINIMO_CARACTERES + " caracteres");
        }
        if (caracteres > MAXIMO_CARACTERES) {
            return recusar(context, "A senha deve ter no máximo " + MAXIMO_CARACTERES + " caracteres");
        }
        if (senha.getBytes(StandardCharsets.UTF_8).length > MAXIMO_BYTES) {
            return recusar(context, "A senha é muito longa. Use menos acentos ou emojis");
        }
        return true;
    }

    private boolean recusar(ConstraintValidatorContext context, String mensagem) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(mensagem).addConstraintViolation();
        return false;
    }
}