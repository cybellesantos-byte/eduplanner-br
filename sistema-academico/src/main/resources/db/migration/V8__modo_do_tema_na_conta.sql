-- Modo claro/escuro de cada conta. Quem já existe fica em 'automatico' (segue o computador).
ALTER TABLE usuarios
    ADD COLUMN tema_modo VARCHAR(12) NOT NULL DEFAULT 'automatico';

ALTER TABLE usuarios
    ADD CONSTRAINT ck_usuarios_tema_modo
        CHECK (tema_modo IN ('automatico', 'claro', 'escuro'));
