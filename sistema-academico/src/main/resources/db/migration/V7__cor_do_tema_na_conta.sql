-- =====================================================
-- EduPlanner - V7: cor do tema escolhida por cada pessoa
--
-- Cada conta guarda a cor com que a pessoa quer ver as telas de dentro do
-- sistema (painel, tarefas, disciplinas...). Quem ainda não escolheu fica com
-- "azul", inclusive as contas que já existem.
--
-- O banco só aceita os seis nomes de cor que o sistema conhece: assim um valor
-- inventado (por um bug ou por quem mexer no banco à mão) é recusado na
-- gravação, e não aparece como tela quebrada.
-- =====================================================

ALTER TABLE usuarios
    ADD COLUMN tema_cor VARCHAR(20) NOT NULL DEFAULT 'azul';

ALTER TABLE usuarios
    ADD CONSTRAINT ck_usuarios_tema_cor
        CHECK (tema_cor IN ('ameixa', 'azul', 'verde-azulado', 'terracota', 'verde-musgo', 'rosa'));