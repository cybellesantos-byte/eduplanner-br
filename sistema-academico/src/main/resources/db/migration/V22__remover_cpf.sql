-- O sistema não usa o CPF para nada além de evitar cadastro repetido (e o e-mail já faz isso).
-- Guardar um dado pessoal sem uso é só risco: a coluna sai, junto com os valores gravados. NÃO TEM VOLTA.
ALTER TABLE usuarios DROP COLUMN cpf;
