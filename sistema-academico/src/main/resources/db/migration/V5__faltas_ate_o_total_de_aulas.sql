-- =====================================================
-- EduPlanner - V5: faltas não podem passar do total de aulas
--
-- O serviço já recusava faltas maiores que o total ao registrar faltas, mas a
-- atualização da disciplina podia reduzir o total de aulas abaixo das faltas já
-- registradas, e a frequência ficava negativa (por exemplo, -100%). O serviço
-- agora recusa essa alteração; esta restrição é a última barreira no banco.
--
-- Se algum banco já tiver uma disciplina nessa situação, a migração falha e o
-- sistema não liga: é preciso corrigir o dado antes (ajustar as faltas ou o
-- total de aulas daquela disciplina).
-- =====================================================

ALTER TABLE disciplinas
    ADD CONSTRAINT ck_disciplinas_faltas_ate_total
        CHECK (faltas <= total_aulas);
