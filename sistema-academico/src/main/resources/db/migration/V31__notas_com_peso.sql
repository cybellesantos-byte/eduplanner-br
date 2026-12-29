-- Peso de cada nota. Antes toda nota valia igual (peso 1); a média passa a ser a média ponderada.
ALTER TABLE notas ADD COLUMN peso NUMERIC(5, 2) NOT NULL DEFAULT 1;
ALTER TABLE notas ADD CONSTRAINT ck_notas_peso CHECK (peso > 0 AND peso <= 100);
