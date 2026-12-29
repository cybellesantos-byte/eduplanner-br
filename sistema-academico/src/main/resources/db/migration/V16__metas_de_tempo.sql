-- Metas de TEMPO: "estudar 10h por semana" (geral) ou "4h por semana de Cálculo".
-- O quanto já foi estudado NÃO fica gravado aqui: é somado das sessões do cronômetro da semana.
-- A tabela antiga "metas" (com % manual) continua intacta, só para consulta.
CREATE TABLE metas_de_tempo (
    id                  BIGSERIAL   PRIMARY KEY,
    usuario_id          BIGINT      NOT NULL,
    disciplina_id       BIGINT,
    minutos_por_semana  INTEGER     NOT NULL,
    criada_em           TIMESTAMPTZ NOT NULL DEFAULT now(),
    atualizada_em       TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT fk_meta_tempo_usuario
        FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    -- apagar a disciplina apaga a meta dela (uma meta "de Cálculo" sem Cálculo não faz sentido)
    CONSTRAINT fk_meta_tempo_disciplina
        FOREIGN KEY (disciplina_id) REFERENCES disciplinas (id) ON DELETE CASCADE,
    -- de 30 minutos a 7 dias inteiros por semana
    CONSTRAINT ck_meta_tempo_minutos
        CHECK (minutos_por_semana BETWEEN 30 AND 10080)
);

-- Uma meta por disciplina e uma só meta geral (disciplina vazia) por pessoa.
CREATE UNIQUE INDEX ux_meta_tempo_por_disciplina
    ON metas_de_tempo (usuario_id, COALESCE(disciplina_id, 0));
