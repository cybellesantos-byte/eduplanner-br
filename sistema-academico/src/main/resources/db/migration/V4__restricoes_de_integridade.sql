-- =====================================================
-- EduPlanner - V4: regras de integridade no próprio banco
--
-- O Java já valida tudo isto antes de gravar. Estas restrições são a "última
-- barreira": se um dia um bug, um script ou uma alteração manual tentar gravar
-- um valor inválido, o banco recusa na hora. Sem elas, uma única linha inválida
-- fazia a listagem inteira de uma pessoa falhar (o sistema não sabia ler a linha).
--
-- Os valores são os mesmos dos validadores:
--   * disciplinas: carga horária de 1 a 500, aulas de 1 a 300, média de 0 a 10;
--   * tarefas: prioridade e status são os nomes dos enums;
--   * eventos: categoria em maiúsculas (o serviço já grava assim).
--
-- Se alguma linha já existente violar uma regra, a migração falha e o sistema
-- não liga: é melhor saber do dado inválido agora do que esconder o problema.
--
-- (A regra "faltas não podem passar do total de aulas" fica para a migração
-- que acompanha a correção no serviço, para os dois mudarem juntos.)
-- =====================================================

-- Bancos criados pelo schema.sql antigo já podem ter estas duas restrições;
-- apagar antes de criar deixa a migração segura nos dois casos.
ALTER TABLE disciplinas DROP CONSTRAINT IF EXISTS ck_disciplinas_status;
ALTER TABLE disciplinas DROP CONSTRAINT IF EXISTS ck_disciplinas_media;

ALTER TABLE disciplinas
    ADD CONSTRAINT ck_disciplinas_status
        CHECK (status IN ('EM_ANDAMENTO', 'CONCLUIDA')),
    ADD CONSTRAINT ck_disciplinas_media
        CHECK (media IS NULL OR (media >= 0 AND media <= 10)),
    ADD CONSTRAINT ck_disciplinas_carga_horaria
        CHECK (carga_horaria BETWEEN 1 AND 500),
    ADD CONSTRAINT ck_disciplinas_total_aulas
        CHECK (total_aulas BETWEEN 1 AND 300),
    ADD CONSTRAINT ck_disciplinas_faltas
        CHECK (faltas >= 0);

ALTER TABLE tarefas
    ADD CONSTRAINT ck_tarefas_prioridade
        CHECK (prioridade IN ('BAIXA', 'MEDIA', 'ALTA')),
    ADD CONSTRAINT ck_tarefas_status
        CHECK (status IN ('PENDENTE', 'EM_ANDAMENTO', 'CONCLUIDA', 'ATRASADA'));

-- A coluna aceita NULL (como sempre aceitou); o CHECK só recusa valores
-- que existam e não sejam uma categoria conhecida.
ALTER TABLE eventos
    ADD CONSTRAINT ck_eventos_categoria
        CHECK (categoria IN ('PROVA', 'TRABALHO', 'SEMINARIO', 'ENTREGA', 'LEMBRETE', 'OUTRO'));
