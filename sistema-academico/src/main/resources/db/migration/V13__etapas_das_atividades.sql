-- Etapas: a mini-lista de dentro de uma atividade planejada.
--
-- Exemplo: a atividade "Estudar derivação" pode ter as etapas "Ler o capítulo", "Fazer 5 exercícios"
-- e "Revisar". Cada etapa é marcada sozinha; marcar todas NÃO conclui a atividade (quem decide é a pessoa).
--
-- A etapa guarda também o usuario_id: assim "essa etapa é desta pessoa?" se responde direto na etapa,
-- sem precisar passar pela atividade.
CREATE TABLE atividade_etapas (
    id           BIGSERIAL    PRIMARY KEY,
    usuario_id   BIGINT       NOT NULL,
    atividade_id BIGINT       NOT NULL,
    titulo       VARCHAR(120) NOT NULL,
    concluida    BOOLEAN      NOT NULL DEFAULT FALSE,
    ordem        INTEGER      NOT NULL DEFAULT 0,
    criada_em    TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT fk_etapa_usuario
        FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,

    -- apagar a atividade apaga as etapas dela
    CONSTRAINT fk_etapa_atividade
        FOREIGN KEY (atividade_id) REFERENCES atividades_planejadas (id) ON DELETE CASCADE,

    CONSTRAINT ck_etapa_titulo
        CHECK (length(btrim(titulo)) > 0)
);

CREATE INDEX idx_etapas_atividade ON atividade_etapas (atividade_id, ordem, id);
