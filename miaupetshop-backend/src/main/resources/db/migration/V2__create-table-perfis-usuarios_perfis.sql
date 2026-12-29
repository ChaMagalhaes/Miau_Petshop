ALTER TABLE usuarios RENAME CONSTRAINT usuarios_email_key TO uk_usuarios_email;

ALTER TABLE usuarios
    ADD COLUMN nome_completo VARCHAR(128) NOT NULL,
    ADD COLUMN conta_ativa   BOOLEAN      NOT NULL DEFAULT TRUE,
    ADD COLUMN criado_em     TIMESTAMPTZ  NOT NULL DEFAULT now();

CREATE TABLE perfis
(
    id    UUID PRIMARY KEY,
    papel VARCHAR(32) NOT NULL UNIQUE
);

INSERT INTO perfis (id, papel)
VALUES (uuidv7(), 'CLIENTE'),
       (uuidv7(), 'FUNCIONARIO'),
       (uuidv7(), 'ADMIN');

CREATE TABLE usuarios_perfis
(
    usuario_id UUID NOT NULL REFERENCES usuarios (id) ON DELETE CASCADE,
    perfil_id  UUID NOT NULL REFERENCES perfis (id),
    PRIMARY KEY (usuario_id, perfil_id)
);