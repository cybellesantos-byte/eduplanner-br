-- =====================================================
-- EduPlanner - V1: estrutura inicial
--
-- Esta migração descreve o estado que os bancos já existentes têm.
-- Bancos antigos recebem apenas uma "linha de base" na versão 1 e não
-- executam este arquivo. Bancos novos o executam por inteiro.
--
-- NUNCA edite uma migração depois de aplicada: toda mudança no banco
-- vira um novo arquivo V<n>__descricao.sql.
-- =====================================================

-- ==========================
-- USUARIOS
-- ==========================

CREATE TABLE usuarios (
    id BIGSERIAL PRIMARY KEY,
    nome VARCHAR(120) NOT NULL,
    email VARCHAR(120) NOT NULL UNIQUE,
    cpf VARCHAR(14) NOT NULL UNIQUE,
    senha VARCHAR(255) NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    data_criacao TIMESTAMP NOT NULL,
    data_atualizacao TIMESTAMP NOT NULL
);

-- ==========================
-- DISCIPLINAS
-- ==========================

CREATE TABLE disciplinas (
    id BIGSERIAL PRIMARY KEY,
    nome VARCHAR(120) NOT NULL,
    professor VARCHAR(120),
    carga_horaria INTEGER NOT NULL,
    total_aulas INTEGER NOT NULL,
    faltas INTEGER NOT NULL DEFAULT 0,
    usuario_id BIGINT NOT NULL,
    data_criacao TIMESTAMP NOT NULL,
    data_atualizacao TIMESTAMP NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'EM_ANDAMENTO',
    media NUMERIC(4,2),

    CONSTRAINT fk_disciplinas_usuario
        FOREIGN KEY (usuario_id)
        REFERENCES usuarios(id)
        ON DELETE CASCADE
);

-- ==========================
-- TAREFAS
-- ==========================

CREATE TABLE tarefas (
    id BIGSERIAL PRIMARY KEY,
    titulo VARCHAR(120) NOT NULL,
    descricao TEXT,
    data_entrega DATE NOT NULL,
    prioridade VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    usuario_id BIGINT NOT NULL,
    disciplina_id BIGINT,
    data_criacao TIMESTAMP NOT NULL,
    data_atualizacao TIMESTAMP NOT NULL,

    CONSTRAINT fk_tarefas_usuario
        FOREIGN KEY (usuario_id)
        REFERENCES usuarios(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_tarefas_disciplina
        FOREIGN KEY (disciplina_id)
        REFERENCES disciplinas(id)
        ON DELETE SET NULL
);

-- ==========================
-- ANOTACOES
-- ==========================

CREATE TABLE anotacoes (
    id BIGSERIAL PRIMARY KEY,
    titulo VARCHAR(120) NOT NULL,
    conteudo TEXT NOT NULL,
    usuario_id BIGINT NOT NULL,
    disciplina_id BIGINT,
    data_criacao TIMESTAMP NOT NULL,
    data_atualizacao TIMESTAMP NOT NULL,

    CONSTRAINT fk_anotacoes_usuario
        FOREIGN KEY (usuario_id)
        REFERENCES usuarios(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_anotacoes_disciplina
        FOREIGN KEY (disciplina_id)
        REFERENCES disciplinas(id)
        ON DELETE SET NULL
);

-- ==========================
-- EVENTOS
-- ==========================

CREATE TABLE eventos (
    id BIGSERIAL PRIMARY KEY,
    usuario_id BIGINT NOT NULL,
    titulo VARCHAR(120) NOT NULL,
    descricao TEXT,
    categoria VARCHAR(80),
    data_evento TIMESTAMP NOT NULL,

    CONSTRAINT fk_eventos_usuario
        FOREIGN KEY (usuario_id)
        REFERENCES usuarios(id)
        ON DELETE CASCADE
);

-- ==========================
-- METAS
-- ==========================

CREATE TABLE metas (
    id BIGSERIAL PRIMARY KEY,
    titulo VARCHAR(100) NOT NULL,
    descricao VARCHAR(500),
    progresso INTEGER NOT NULL DEFAULT 0,
    prazo DATE NOT NULL,
    concluida BOOLEAN NOT NULL DEFAULT FALSE,
    usuario_id BIGINT NOT NULL,
    data_criacao TIMESTAMP NOT NULL,
    data_atualizacao TIMESTAMP NOT NULL,

    CONSTRAINT ck_metas_progresso
        CHECK (progresso >= 0 AND progresso <= 100),

    CONSTRAINT fk_metas_usuario
        FOREIGN KEY (usuario_id)
        REFERENCES usuarios(id)
        ON DELETE CASCADE
);

-- ==========================
-- INDICES
-- ==========================

CREATE INDEX idx_usuario_email ON usuarios(email);
CREATE INDEX idx_usuario_cpf ON usuarios(cpf);

CREATE INDEX idx_disciplina_usuario ON disciplinas(usuario_id);

CREATE INDEX idx_tarefa_usuario ON tarefas(usuario_id);
CREATE INDEX idx_tarefa_disciplina ON tarefas(disciplina_id);

CREATE INDEX idx_anotacao_usuario ON anotacoes(usuario_id);
CREATE INDEX idx_anotacao_disciplina ON anotacoes(disciplina_id);

CREATE INDEX idx_evento_usuario ON eventos(usuario_id);
CREATE INDEX idx_evento_data ON eventos(data_evento);

CREATE INDEX idx_meta_usuario ON metas(usuario_id);
