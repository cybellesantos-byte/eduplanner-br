-- "Atrasada" passa a ser calculada na leitura (tarefa não concluída com data de
-- entrega anterior a hoje) e não é mais gravada. Antes, simplesmente abrir a
-- lista gravava ATRASADA no banco e nada desfazia: adiar a data não tirava o
-- selo de atraso.

-- 1) Quem estava gravada como ATRASADA volta a PENDENTE. Se a data continuar no
--    passado, a tela segue mostrando "Atrasada", agora por cálculo.
UPDATE tarefas
   SET status = 'PENDENTE'
 WHERE status = 'ATRASADA';

-- 2) O banco passa a aceitar só os três status que existem de verdade.
ALTER TABLE tarefas DROP CONSTRAINT ck_tarefas_status;

ALTER TABLE tarefas
    ADD CONSTRAINT ck_tarefas_status
        CHECK (status IN ('PENDENTE', 'EM_ANDAMENTO', 'CONCLUIDA'));