-- Metas de QUANTIDADE: "ler 100 páginas do livro", "resolver 50 exercícios".
-- Substituem as metas antigas (progresso de 0 a 100% digitado à mão), que são copiadas para cá.
CREATE TABLE metas_de_quantidade (
    id             BIGSERIAL    PRIMARY KEY,
    usuario_id     BIGINT       NOT NULL,
    titulo         VARCHAR(120) NOT NULL,
    unidade        VARCHAR(30)  NOT NULL,
    alvo           INTEGER      NOT NULL,
    atual          INTEGER      NOT NULL DEFAULT 0,
    prazo          DATE,
    disciplina_id  BIGINT,
    criada_em      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    atualizada_em  TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT fk_meta_quantidade_usuario
        FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    -- apagar a disciplina NÃO apaga a meta ("ler o livro" continua valendo): ela só fica sem disciplina
    CONSTRAINT fk_meta_quantidade_disciplina
        FOREIGN KEY (disciplina_id) REFERENCES disciplinas (id) ON DELETE SET NULL,
    CONSTRAINT ck_meta_quantidade_alvo  CHECK (alvo BETWEEN 1 AND 1000000),
    CONSTRAINT ck_meta_quantidade_atual CHECK (atual BETWEEN 0 AND 10000000)
);

CREATE INDEX ix_meta_quantidade_usuario ON metas_de_quantidade (usuario_id);

-- As metas antigas viram metas de quantidade em "%": 40% de 100. A tabela "metas" fica intacta (nada se perde).
INSERT INTO metas_de_quantidade (usuario_id, titulo, unidade, alvo, atual, prazo)
SELECT usuario_id, LEFT(titulo, 120), '%', 100, LEAST(GREATEST(progresso, 0), 100), prazo
FROM metas;
