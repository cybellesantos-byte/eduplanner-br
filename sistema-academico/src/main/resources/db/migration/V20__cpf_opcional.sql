-- O CPF deixa de ser obrigatorio no cadastro. Quem nao informa fica com o campo vazio (NULL).
-- A restricao UNIQUE continua: o Postgres aceita varios NULL, mas nao dois CPFs iguais.
ALTER TABLE usuarios ALTER COLUMN cpf DROP NOT NULL;
