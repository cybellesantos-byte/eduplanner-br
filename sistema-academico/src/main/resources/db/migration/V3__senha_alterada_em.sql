-- =====================================================
-- EduPlanner - V3: invalidar logins antigos
--
-- Um token de login (JWT) guarda a hora em que foi emitido. Quando a senha
-- muda, esta coluna recebe o instante da troca, e o sistema passa a recusar
-- qualquer token emitido antes dele. Assim, quem roubou um token perde o
-- acesso assim que a dona troca a senha (pelo perfil ou pelo e-mail).
--
-- Contas que já existem recebem 1970-01-01 (o "começo dos tempos"): os logins
-- atuais continuam valendo, e só os tokens emitidos antes de uma troca de
-- senha futura serão recusados.
-- =====================================================

ALTER TABLE usuarios
    ADD COLUMN senha_alterada_em TIMESTAMPTZ NOT NULL DEFAULT to_timestamp(0);
