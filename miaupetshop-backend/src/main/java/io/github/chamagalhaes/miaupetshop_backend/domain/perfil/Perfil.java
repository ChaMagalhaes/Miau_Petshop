package io.github.chamagalhaes.miaupetshop_backend.domain.perfil;

import jakarta.persistence.*;
import org.hibernate.annotations.UuidGenerator;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.GrantedAuthority;

import java.util.UUID;

@Entity
@Table(name = "perfis")
public class Perfil implements GrantedAuthority {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, unique = true, length = 32)
    private PerfilPapel papel;

    //Uso do Hibernate
    protected Perfil() {
    }

    public UUID getId() {
        return id;
    }

    public PerfilPapel getPapel() {
        return papel;
    }

    @Override
    public @Nullable String getAuthority() {
        return "ROLE_" + papel.name();
    }
}
