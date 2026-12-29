-- Planejamento semanal: o que a pessoa pretende fazer em cada dia.
--
-- Uma atividade planejada NÃO é uma tarefa. A tarefa tem um prazo de entrega; a atividade diz
-- QUANDO a pessoa vai trabalhar. Um trabalho com entrega na sexta pode ter uma atividade na segunda
-- (pesquisa) e outra na quarta (escrita). Concluir uma atividade nunca conclui a tarefa.
-- A coluna tarefa_id já existe para ligar as duas, mas a tela ainda não a usa.
CREATE TABLE atividades_planejadas (
    id            BIGSERIAL    PRIMARY KEY,
    usuario_id    BIGINT       NOT NULL,
    disciplina_id BIGINT,
    tarefa_id     BIGINT,
    dia           DATE         NOT NULL,
    titulo        VARCHAR(120) NOT NULL,
    hora_inicio   TIME,
    duracao_min   INTEGER,
    concluida     BOOLEAN      NOT NULL DEFAULT FALSE,
    concluida_em  TIMESTAMPTZ,
    ordem         INTEGER      NOT NULL DEFAULT 0,
    criada_em     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    atualizada_em TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT fk_atividade_usuario
        FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,

    -- apagar a disciplina ou a tarefa não apaga a atividade: ela só perde o vínculo
    CONSTRAINT fk_atividade_disciplina
        FOREIGN KEY (disciplina_id) REFERENCES disciplinas (id) ON DELETE SET NULL,

    CONSTRAINT fk_atividade_tarefa
        FOREIGN KEY (tarefa_id) REFERENCES tarefas (id) ON DELETE SET NULL,

    CONSTRAINT ck_atividade_titulo
        CHECK (length(btrim(titulo)) > 0),

    CONSTRAINT ck_atividade_duracao
        CHECK (duracao_min IS NULL OR duracao_min BETWEEN 1 AND 1440),

    -- "feita" e "quando foi feita" andam juntas
    CONSTRAINT ck_atividade_conclusao
        CHECK ((concluida AND concluida_em IS NOT NULL) OR (NOT concluida AND concluida_em IS NULL))
);

CREATE INDEX idx_atividades_usuario_dia ON atividades_planejadas (usuario_id, dia);
