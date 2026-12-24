package io.github.chamagalhaes.miaupetshop_backend.infra.seguranca;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import io.github.chamagalhaes.miaupetshop_backend.domain.usuarios.Usuario;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

@Service
public class TokenService {

    private static final String EMISSOR = "miaupetshop";
    private static final Duration VALIDADE = Duration.ofMinutes(10);

    private final Algorithm algoritmo;

    public TokenService(@Value("${api.security.token.secret}") String segredo) {
        this.algoritmo = Algorithm.HMAC256(segredo);
    }

    public String gerar(Usuario usuario) {
        return JWT.create()
                .withIssuer(EMISSOR)
                .withSubject(usuario.getEmail())
                .withExpiresAt(Instant.now().plus(VALIDADE))
                .sign(algoritmo);
    }

    public String validar(String token) {
        return JWT.require(algoritmo)
                .withIssuer(EMISSOR)
                .build()
                .verify(token)
                .getSubject();
    }
}
