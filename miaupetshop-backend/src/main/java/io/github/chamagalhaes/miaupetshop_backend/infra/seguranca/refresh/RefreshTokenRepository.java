package io.github.chamagalhaes.miaupetshop_backend.infra.seguranca.refresh;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    // Devolve 1 se marcou agora, 0 se já tinha sido usado
    @Modifying
    @Query("""
            update RefreshToken t set t.usadoEm = :agora
            where t.id = :id and t.usadoEm is null
            """)
    int marcarComoUsado(UUID id, Instant agora);

    // Logout
    @Modifying
    @Query("delete from RefreshToken t where t.tokenHash = :tokenHash")
    int apagarPorHash(String tokenHash);

    // Reuso detectado, troca de senha ou conta desativada
    @Modifying
    @Query("delete from RefreshToken t where t.usuarioId = :usuarioId")
    int apagarDoUsuario(UUID usuarioId);

    // Limpeza a cada token emitido
    @Modifying
    @Query("""
            delete from RefreshToken t
            where t.usuarioId = :usuarioId and t.expiraEm <= :agora
            """)
    int apagarExpirados(UUID usuarioId, Instant agora);
}
