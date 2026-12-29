-- Cronômetro de estudo: cada vez que a pessoa estuda com o relógio ligado vira uma sessão.
--
-- QUEM GUARDA O TEMPO É O SERVIDOR, não o navegador: assim fechar a aba, atualizar a página ou abrir no celular
-- não perde nada. A conta do tempo corrido é sempre:
--     acumulado_seg + (agora - retomada_em, se estiver rodando)
-- Ao pausar, o trecho que estava rodando é somado em acumulado_seg e retomada_em volta a ser vazio.
-- Estado da sessão:  rodando = retomada_em preenchido | pausada = retomada_em vazio | encerrada = finalizada_em preenchido.
CREATE TABLE sessoes_estudo (
    id            BIGSERIAL    PRIMARY KEY,
    usuario_id    BIGINT       NOT NULL,
    disciplina_id BIGINT,
    modo          VARCHAR(12)  NOT NULL,

    -- configuração do modo: regressiva usa alvo_min; pomodoro usa foco_min e pausa_min; livre não usa nenhum
    alvo_min      INTEGER,
    foco_min      INTEGER,
    pausa_min     INTEGER,

    iniciada_em   TIMESTAMPTZ  NOT NULL,
    acumulado_seg INTEGER      NOT NULL DEFAULT 0,
    retomada_em   TIMESTAMPTZ,
    finalizada_em TIMESTAMPTZ,

    -- tempo EFETIVO de estudo, gravado ao encerrar (no pomodoro, as pausas não contam)
    estudado_seg  INTEGER,

    CONSTRAINT fk_sessao_usuario
        FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,

    -- apagar a disciplina não apaga a sessão: ela só perde o vínculo
    CONSTRAINT fk_sessao_disciplina
        FOREIGN KEY (disciplina_id) REFERENCES disciplinas (id) ON DELETE SET NULL,

    CONSTRAINT ck_sessao_modo
        CHECK (modo IN ('LIVRE', 'REGRESSIVA', 'POMODORO')),

    -- cada modo só aceita a sua própria configuração.
    -- Atenção: em SQL, "NULL BETWEEN 1 AND 720" não é falso, é "desconhecido", e o CHECK deixa passar o
    -- desconhecido. Por isso o IS NOT NULL aparece escrito: sem ele, uma regressiva SEM tempo seria aceita.
    CONSTRAINT ck_sessao_configuracao CHECK (
        (modo = 'LIVRE'      AND alvo_min IS NULL AND foco_min IS NULL AND pausa_min IS NULL)
     OR (modo = 'REGRESSIVA' AND alvo_min IS NOT NULL AND alvo_min BETWEEN 1 AND 720
                             AND foco_min IS NULL AND pausa_min IS NULL)
     OR (modo = 'POMODORO'   AND alvo_min IS NULL
                             AND foco_min IS NOT NULL AND foco_min BETWEEN 1 AND 180
                             AND pausa_min IS NOT NULL AND pausa_min BETWEEN 1 AND 60)
    ),

    CONSTRAINT ck_sessao_acumulado
        CHECK (acumulado_seg >= 0),

    -- encerrada = com tempo de estudo gravado e sem relógio rodando; em andamento = sem nenhum dos dois
    CONSTRAINT ck_sessao_encerramento CHECK (
        (finalizada_em IS NULL AND estudado_seg IS NULL)
     OR (finalizada_em IS NOT NULL AND estudado_seg IS NOT NULL AND estudado_seg >= 0 AND retomada_em IS NULL)
    )
);

-- UM cronômetro em andamento por pessoa: o banco recusa a segunda sessão aberta,
-- mesmo que dois pedidos cheguem ao mesmo tempo.
CREATE UNIQUE INDEX ux_sessao_em_andamento ON sessoes_estudo (usuario_id) WHERE finalizada_em IS NULL;

CREATE INDEX idx_sessoes_usuario_inicio ON sessoes_estudo (usuario_id, iniciada_em);
