-- Registro do aviso diário por notificação no aparelho: UMA linha por pessoa por dia.
-- Serve para não mandar o mesmo aviso duas vezes (mesmo se o sistema reiniciar ou dois
-- agendamentos rodarem juntos) e para limitar as novas tentativas quando o envio falha.
CREATE TABLE push_envios (
    usuario_id BIGINT      NOT NULL,
    dia        DATE        NOT NULL,
    tentativas SMALLINT    NOT NULL DEFAULT 1,
    entregue   BOOLEAN     NOT NULL DEFAULT FALSE,
    criado_em  TIMESTAMPTZ NOT NULL DEFAULT now(),

    PRIMARY KEY (usuario_id, dia),

    CONSTRAINT fk_push_envios_usuario
        FOREIGN KEY (usuario_id)
        REFERENCES usuarios (id)
        ON DELETE CASCADE,

    CONSTRAINT ck_push_envios_tentativas CHECK (tentativas BETWEEN 1 AND 10)
);
