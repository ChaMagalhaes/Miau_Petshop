package io.github.chamagalhaes.miaupetshop_backend.domain.usuario;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;


public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {

    @EntityGraph(attributePaths = "perfis")
    Optional<Usuario> findByEmail(String email);

    @Override
    @EntityGraph(attributePaths = "perfis")
    Optional<Usuario> findById(UUID id);

    boolean existsByEmail(String email);
}