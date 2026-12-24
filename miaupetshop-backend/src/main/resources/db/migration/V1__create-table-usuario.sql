CREATE TABLE usuarios
(
    id         UUID PRIMARY KEY      DEFAULT uuidv7(),
    nome       VARCHAR(120) NOT NULL,
    email      VARCHAR(254) NOT NULL UNIQUE,
    senha_hash VARCHAR(100) NOT NULL,
    criado_em  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    ativo      BOOLEAN      NOT NULL DEFAULT TRUE
);