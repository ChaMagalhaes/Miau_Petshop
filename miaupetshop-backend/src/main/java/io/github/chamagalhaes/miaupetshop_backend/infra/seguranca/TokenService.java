package io.github.chamagalhaes.miaupetshop_backend.infra.seguranca;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
public class TokenService {
    private static final String EMISSOR = "miaupetshop";
    private static final Duration VALIDADE = Duration.ofMinutes(10);

    private final Algorithm algoritmo;

    public TokenService(@Value("${api.security.token.secret}") String segredo) {
        if (segredo.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET precisa ter ao menos 32 bytes");
        }
        this.algoritmo = Algorithm.HMAC256(segredo);
    }

    public String gerarToken(UUID idUsuario) {
        return JWT.create()
                .withIssuer(EMISSOR)
                .withSubject(idUsuario.toString())
                .withExpiresAt(Instant.now().plus(VALIDADE))
                .sign(algoritmo);
    }

    public UUID verificarToken(String token){
        String id = JWT.require(algoritmo)
                .withIssuer(EMISSOR)
                .build()
                .verify(token)
                .getSubject();
        return UUID.fromString(id);
    }
}
