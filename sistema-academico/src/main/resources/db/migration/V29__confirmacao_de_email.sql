-- Confirmação de e-mail no cadastro. As contas que já existem continuam valendo (DEFAULT TRUE).
ALTER TABLE usuarios ADD COLUMN email_confirmado BOOLEAN NOT NULL DEFAULT TRUE;

CREATE TABLE tokens_confirmacao_email (
    token_hash  VARCHAR(64)  PRIMARY KEY,
    usuario_id  BIGINT       NOT NULL,
    expira_em   TIMESTAMPTZ  NOT NULL,

    CONSTRAINT fk_confirmacao_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE
);

CREATE INDEX idx_confirmacao_usuario ON tokens_confirmacao_email (usuario_id);
