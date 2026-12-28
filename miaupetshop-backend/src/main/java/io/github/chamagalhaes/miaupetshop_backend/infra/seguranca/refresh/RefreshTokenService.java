package io.github.chamagalhaes.miaupetshop_backend.infra.seguranca.refresh;

import io.github.chamagalhaes.miaupetshop_backend.domain.usuario.Usuario;
import io.github.chamagalhaes.miaupetshop_backend.domain.usuario.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class RefreshTokenService {

    private static final Duration VALIDADE = Duration.ofDays(3);

    private final SecureRandom aleatorio = new SecureRandom();
    private final RefreshTokenRepository repository;
    private final UsuarioRepository usuarioRepository;

    public RefreshTokenService(RefreshTokenRepository repository, UsuarioRepository usuarioRepository) {
        this.repository = repository;
        this.usuarioRepository = usuarioRepository;
    }

    public record Renovacao(Usuario usuario, String refreshToken) {
    }

    // Login
    @Transactional
    public String gerarRefreshToken(UUID idUsuario) {
        Instant agora = Instant.now();

        repository.apagarExpirados(idUsuario, agora);

        String token = gerarValor();
        repository.save(new RefreshToken(idUsuario, hash(token), agora.plus(VALIDADE)));
        return token;
    }

    // Cada token vale uma única vez. O noRollbackFor mantém a exclusão quando há reuso
    @Transactional(noRollbackFor = RefreshTokenInvalidoException.class)
    public Renovacao renovar(String token) {
        Instant agora = Instant.now();

        var atual = repository.findByTokenHash(hash(token))
                .filter(t -> t.getExpiraEm().isAfter(agora))
                .orElseThrow(RefreshTokenInvalidoException::new);

        if (repository.marcarComoUsado(atual.getId(), agora) == 0) {
            // Reuso indica possível roubo: encerra todas as sessões do usuário
            repository.apagarDoUsuario(atual.getUsuarioId());
            throw new RefreshTokenInvalidoException();
        }

        var usuario = usuarioRepository.findById(atual.getUsuarioId())
                .filter(Usuario::isEnabled)
                .orElseThrow(RefreshTokenInvalidoException::new);

        return new Renovacao(usuario, gerarRefreshToken(usuario.getId()));
    }

    // Logout
    @Transactional
    public void revogar(String token) {
        repository.apagarPorHash(hash(token));
    }

    // Troca de senha ou conta desativada
    @Transactional
    public void revogarTodos(UUID idUsuario) {
        repository.apagarDoUsuario(idUsuario);
    }

    private String gerarValor() {
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }
}