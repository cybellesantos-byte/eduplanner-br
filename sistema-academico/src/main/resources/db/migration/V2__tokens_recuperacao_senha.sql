-- =====================================================
-- EduPlanner - V2: tokens de recuperação de senha
--
-- Guarda apenas o HASH (SHA-256) do token, nunca o token em si.
-- Quem ler esta tabela não consegue montar um link de recuperação.
-- Datas e validade são calculadas pelo próprio banco (now()) e guardadas com
-- fuso (TIMESTAMPTZ): são instantes absolutos, que não mudam se o fuso do
-- servidor Java ou da sessão for diferente.
-- =====================================================

CREATE TABLE tokens_recuperacao_senha (
    id BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT NOT NULL,
    token_hash CHAR(64) NOT NULL UNIQUE,
    criado_em TIMESTAMPTZ NOT NULL,
    expira_em TIMESTAMPTZ NOT NULL,
    usado_em TIMESTAMPTZ,

    CONSTRAINT fk_tokens_recuperacao_usuario
        FOREIGN KEY (usuario_id)
        REFERENCES usuarios(id)
        ON DELETE CASCADE,

    CONSTRAINT ck_tokens_recuperacao_validade
        CHECK (expira_em > criado_em)
);

-- Usado para contar quantos pedidos uma conta fez na última hora
-- e para invalidar os tokens pendentes de uma conta.
CREATE INDEX idx_tokens_recuperacao_usuario
    ON tokens_recuperacao_senha(usuario_id, criado_em);
