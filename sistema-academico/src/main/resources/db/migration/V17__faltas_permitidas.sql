-- Quantas faltas a instituição PERMITE em cada disciplina (a pessoa informa; cada instituição tem a sua regra).
-- Opcional: vazio = sem acompanhamento. As disciplinas que já existem ficam como estão (NULL).
ALTER TABLE disciplinas
    ADD COLUMN faltas_permitidas INTEGER;

-- Não pode passar do total de aulas (e nunca é negativa). Com NULL o CHECK deixa passar de propósito.
ALTER TABLE disciplinas
    ADD CONSTRAINT ck_disciplinas_faltas_permitidas
        CHECK (faltas_permitidas IS NULL OR (faltas_permitidas >= 0 AND faltas_permitidas <= total_aulas));
