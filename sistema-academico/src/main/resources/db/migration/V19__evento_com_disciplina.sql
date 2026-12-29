-- Prova, trabalho e outros eventos podem ser ligados a uma disciplina (opcional).
-- Se a disciplina for apagada, o evento continua, so fica sem disciplina.
ALTER TABLE eventos
    ADD COLUMN disciplina_id BIGINT NULL REFERENCES disciplinas (id) ON DELETE SET NULL;

CREATE INDEX idx_eventos_disciplina ON eventos (disciplina_id);
