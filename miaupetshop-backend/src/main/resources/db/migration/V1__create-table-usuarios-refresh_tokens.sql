CREATE TABLE usuarios
(
    id         UUID PRIMARY KEY,
    email      VARCHAR(128) NOT NULL UNIQUE,
    senha_hash VARCHAR(128) NOT NULL
);

CREATE TABLE refresh_tokens
(
    id         UUID PRIMARY KEY,
    usuario_id UUID        NOT NULL REFERENCES usuarios (id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expira_em  TIMESTAMPTZ NOT NULL,
    usado_em   TIMESTAMPTZ
);

CREATE INDEX idx_refresh_tokens_usuario ON refresh_tokens (usuario_id);