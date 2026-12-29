-- Acessos encerrados pelo "Sair": o token deixa de valer na hora, sem esperar vencer.
CREATE TABLE tokens_revogados (
    jti        VARCHAR(36)  PRIMARY KEY,
    expira_em  TIMESTAMPTZ  NOT NULL
);
