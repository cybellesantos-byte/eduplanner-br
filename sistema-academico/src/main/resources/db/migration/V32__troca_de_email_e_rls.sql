-- Troca de e-mail: o e-mail da conta só muda depois de a pessoa abrir o link enviado ao endereço novo.
CREATE TABLE tokens_troca_email (
    token_hash  VARCHAR(64)  PRIMARY KEY,
    usuario_id  BIGINT       NOT NULL REFERENCES usuarios (id) ON DELETE CASCADE,
    email_novo  VARCHAR(120) NOT NULL,
    criado_em   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    expira_em   TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_troca_email_usuario ON tokens_troca_email (usuario_id);

-- Segunda tranca do banco (Row Level Security). A hospedagem do banco pode oferecer uma porta própria, fora do
-- sistema, para ler as tabelas; com a RLS ligada e nenhuma regra criada, essa porta não enxerga nada. O sistema
-- continua igual, porque conecta como dono das tabelas. TODA tabela nova precisa do mesmo comando (há um teste).
DO $$
DECLARE
    tabela record;
BEGIN
    -- a tabela do próprio Flyway fica de fora aqui (mexer nela durante a migração trava); ver MigracaoBanco
    FOR tabela IN SELECT tablename FROM pg_tables
                  WHERE schemaname = current_schema() AND tablename <> 'flyway_schema_history' LOOP
        EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY', tabela.tablename);
    END LOOP;
END $$;
