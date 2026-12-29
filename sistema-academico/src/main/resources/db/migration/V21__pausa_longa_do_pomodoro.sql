-- Pomodoro: pausa longa opcional a cada 4 ciclos. Vazio = sem pausa longa (é como as sessões antigas ficam).
ALTER TABLE sessoes_estudo
    ADD COLUMN pausa_longa_min INTEGER;

ALTER TABLE sessoes_estudo
    ADD CONSTRAINT ck_sessao_pausa_longa CHECK (
        pausa_longa_min IS NULL OR (modo = 'POMODORO' AND pausa_longa_min BETWEEN 1 AND 90)
    );
