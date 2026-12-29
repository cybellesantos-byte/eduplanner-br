-- "Fale com a gente": problemas, reclamações e sugestões enviados por quem usa o sistema.
CREATE TABLE relatos (
    id           BIGSERIAL PRIMARY KEY,
    usuario_id   BIGINT        NOT NULL REFERENCES usuarios (id) ON DELETE CASCADE,
    tipo         VARCHAR(12)   NOT NULL,
    mensagem     VARCHAR(2000) NOT NULL,
    tela         VARCHAR(200),
    criado_em    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    resolvido_em TIMESTAMPTZ,

    CONSTRAINT ck_relatos_tipo CHECK (tipo IN ('PROBLEMA', 'RECLAMACAO', 'SUGESTAO'))
);

CREATE INDEX idx_relatos_usuario ON relatos (usuario_id);

ALTER TABLE relatos ENABLE ROW LEVEL SECURITY;
