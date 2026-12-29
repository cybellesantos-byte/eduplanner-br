-- Semestres: cada disciplina pertence a um semestre. Encerrar o semestre tira as disciplinas dele do dia a dia
-- (Dashboard, Grade, Planejamento...) e as guarda no Histórico. Cada pessoa tem no máximo UM semestre aberto.
CREATE TABLE semestres (
    id           BIGSERIAL PRIMARY KEY,
    usuario_id   BIGINT       NOT NULL REFERENCES usuarios (id) ON DELETE CASCADE,
    nome         VARCHAR(40)  NOT NULL,
    criado_em    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    encerrado_em TIMESTAMPTZ
);

CREATE UNIQUE INDEX uq_semestres_aberto ON semestres (usuario_id) WHERE encerrado_em IS NULL;

ALTER TABLE disciplinas
    ADD COLUMN semestre_id BIGINT REFERENCES semestres (id) ON DELETE SET NULL;

CREATE INDEX idx_disciplinas_semestre ON disciplinas (semestre_id);

-- Quem já tem disciplinas ganha um semestre aberto (nomeado pela data de hoje, ex.: 2026.2) com todas elas dentro.
INSERT INTO semestres (usuario_id, nome)
SELECT DISTINCT usuario_id,
       to_char(now(), 'YYYY') || '.' || CASE WHEN extract(month FROM now()) >= 7 THEN '2' ELSE '1' END
FROM disciplinas;

UPDATE disciplinas d
SET semestre_id = s.id
FROM semestres s
WHERE s.usuario_id = d.usuario_id;
