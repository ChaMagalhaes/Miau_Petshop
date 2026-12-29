package io.github.chamagalhaes.miaupetshop_backend.domain.perfil;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PerfilRepository extends JpaRepository<Perfil, UUID> {
    Optional<Perfil> findByPapel(PerfilPapel papel);
}
