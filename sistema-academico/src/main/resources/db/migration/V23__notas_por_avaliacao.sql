-- Notas de cada avaliação (prova, trabalho...). Quando a disciplina tem notas, a coluna disciplinas.media
-- passa a ser a média simples delas, calculada pelo sistema. Sem notas, continua o valor digitado (ou vazio).
CREATE TABLE notas (
    id             BIGSERIAL     PRIMARY KEY,
    disciplina_id  BIGINT        NOT NULL,
    descricao      VARCHAR(60)   NOT NULL,
    valor          NUMERIC(4, 2) NOT NULL,
    criada_em      TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT fk_notas_disciplina
        FOREIGN KEY (disciplina_id) REFERENCES disciplinas (id) ON DELETE CASCADE,
    CONSTRAINT ck_notas_valor CHECK (valor BETWEEN 0 AND 10)
);

CREATE INDEX idx_notas_disciplina ON notas (disciplina_id);
