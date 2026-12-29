-- Cartões de estudo: perguntas e respostas de cada disciplina, para treinar.
CREATE TABLE cartoes (
    id             BIGSERIAL      PRIMARY KEY,
    disciplina_id  BIGINT         NOT NULL,
    pergunta       VARCHAR(300)   NOT NULL,
    resposta       VARCHAR(1000)  NOT NULL,
    criado_em      TIMESTAMP      NOT NULL DEFAULT now(),

    CONSTRAINT fk_cartoes_disciplina
        FOREIGN KEY (disciplina_id) REFERENCES disciplinas (id) ON DELETE CASCADE
);

CREATE INDEX idx_cartoes_disciplina ON cartoes (disciplina_id);
