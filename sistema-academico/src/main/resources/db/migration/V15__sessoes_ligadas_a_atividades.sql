-- Liga o cronômetro ao planejamento: cada sessão de estudo pode pertencer a uma atividade planejada
-- ("Começar a estudar" na atividade). Somando as sessões da atividade, o Planejamento mostra quanto
-- a pessoa já estudou nela.
--
-- Apagar a atividade NÃO apaga a sessão: o histórico de estudo continua, só perde o vínculo
-- (a mesma regra que já vale para a disciplina).
ALTER TABLE sessoes_estudo
    ADD COLUMN atividade_id BIGINT;

ALTER TABLE sessoes_estudo
    ADD CONSTRAINT fk_sessao_atividade
        FOREIGN KEY (atividade_id) REFERENCES atividades_planejadas (id) ON DELETE SET NULL;

-- Só as sessões ligadas a uma atividade entram no índice (a maioria das sessões pode não ter).
CREATE INDEX idx_sessoes_atividade ON sessoes_estudo (atividade_id) WHERE atividade_id IS NOT NULL;
