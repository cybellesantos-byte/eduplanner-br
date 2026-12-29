-- Materiais da disciplina: cada um é um link (videoaula, site) ou um PDF enviado, nunca os dois.
CREATE TABLE materiais (
    id             BIGSERIAL     PRIMARY KEY,
    disciplina_id  BIGINT        NOT NULL,
    titulo         VARCHAR(80)   NOT NULL,
    url            VARCHAR(500),
    arquivo        BYTEA,
    tamanho        INTEGER,
    criado_em      TIMESTAMP     NOT NULL DEFAULT now(),

    CONSTRAINT fk_materiais_disciplina
        FOREIGN KEY (disciplina_id) REFERENCES disciplinas (id) ON DELETE CASCADE,
    CONSTRAINT ck_materiais_link_ou_arquivo
        CHECK ((url IS NULL) <> (arquivo IS NULL) AND (arquivo IS NULL) = (tamanho IS NULL))
);

CREATE INDEX idx_materiais_disciplina ON materiais (disciplina_id);
