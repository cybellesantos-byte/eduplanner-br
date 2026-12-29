-- Aparelhos (navegadores) que a pessoa autorizou a receber notificações do sistema (Web Push).
-- O "endpoint" é o endereço que o navegador entrega; as duas chaves servem para criptografar a mensagem.
CREATE TABLE push_assinaturas (
    id           BIGSERIAL PRIMARY KEY,
    usuario_id   BIGINT        NOT NULL,
    endpoint     TEXT          NOT NULL,
    chave_p256dh VARCHAR(200)  NOT NULL,
    chave_auth   VARCHAR(100)  NOT NULL,
    criada_em    TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT fk_push_usuario
        FOREIGN KEY (usuario_id)
        REFERENCES usuarios (id)
        ON DELETE CASCADE,

    -- o mesmo aparelho não aparece duas vezes
    CONSTRAINT uq_push_endpoint UNIQUE (endpoint),

    -- só endereços seguros e de tamanho razoável
    CONSTRAINT ck_push_endpoint
        CHECK (endpoint LIKE 'https://%' AND length(endpoint) <= 1000)
);

CREATE INDEX idx_push_usuario ON push_assinaturas (usuario_id);
