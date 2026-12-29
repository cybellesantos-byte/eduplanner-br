-- Grade de aulas: os horários fixos da semana de cada disciplina. Cada dia é um registro, então a mesma
-- disciplina pode ter horário e sala diferentes em cada dia.
CREATE TABLE aulas (
    id             BIGSERIAL   PRIMARY KEY,
    disciplina_id  BIGINT      NOT NULL,
    dia_semana     SMALLINT    NOT NULL, -- 1 = segunda ... 7 = domingo
    inicio         TIME        NOT NULL,
    fim            TIME        NOT NULL,
    sala           VARCHAR(40),

    CONSTRAINT fk_aulas_disciplina
        FOREIGN KEY (disciplina_id) REFERENCES disciplinas (id) ON DELETE CASCADE,
    CONSTRAINT ck_aulas_dia CHECK (dia_semana BETWEEN 1 AND 7),
    CONSTRAINT ck_aulas_horario CHECK (fim > inicio)
);

CREATE INDEX idx_aulas_disciplina ON aulas (disciplina_id);
