-- Cor que a pessoa escolhe para a disciplina (0 a 5, as cores .cor-N do CSS). Vazio = automática.
ALTER TABLE disciplinas ADD COLUMN cor SMALLINT;

ALTER TABLE disciplinas ADD CONSTRAINT ck_disciplinas_cor CHECK (cor BETWEEN 0 AND 5);
