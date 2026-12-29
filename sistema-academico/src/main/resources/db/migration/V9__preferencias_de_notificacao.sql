-- Quais avisos a pessoa quer ver no sino (e, no futuro, receber por e-mail).
-- Quem já existe começa com tudo ligado.
ALTER TABLE usuarios
    ADD COLUMN notif_tarefas BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN notif_eventos BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN notif_resumo  BOOLEAN NOT NULL DEFAULT TRUE;
