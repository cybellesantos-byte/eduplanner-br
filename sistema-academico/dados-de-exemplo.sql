-- Dados de EXEMPLO para conhecer o EduPlanner sem digitar nada: disciplinas, tarefas, eventos,
-- atividades planejadas, sessões do cronômetro, metas e anotações.
--
-- O jeito mais fácil: rode .\subir-demo.ps1 (liga um banco descartável, o sistema, cria a conta demo
-- e carrega este arquivo sozinho).
--
-- Uso manual, numa conta de teste que você criou na tela "Criar conta":
--   1. Troque o e-mail abaixo (v_email) pelo e-mail dessa conta.
--   2. No PowerShell, na pasta sistema-academico (docker cp, e não "pipe": o PowerShell 5.1 estraga acentos):
--        docker cp .\dados-de-exemplo.sql eduplanner-postgres-local:/tmp/dados.sql
--        docker exec eduplanner-postgres-local psql -U postgres -d eduplanner_test -f /tmp/dados.sql
--
-- Segurança: o script RECUSA rodar se a conta já tiver disciplinas, para nunca misturar exemplo com dados reais.
-- Use só numa conta de teste. As datas são relativas a hoje (fuso de Recife), então sempre fazem sentido.

DO $$
DECLARE
    v_email text := 'COLOQUE_AQUI_O_E-MAIL_DA_CONTA';
    uid     bigint;
    hoje    date := (now() AT TIME ZONE 'America/Recife')::date;
BEGIN
    SELECT id INTO uid FROM usuarios WHERE email = v_email;

    IF uid IS NULL THEN
        RAISE EXCEPTION 'E-mail "%" não encontrado. Crie a conta no sistema e troque o v_email no topo do script.', v_email;
    END IF;

    IF EXISTS (SELECT 1 FROM disciplinas WHERE usuario_id = uid) THEN
        RAISE EXCEPTION 'Essa conta já tem disciplinas. Use uma conta nova, só de teste, para não misturar com dados reais.';
    END IF;

    -- Disciplinas: duas com faltas permitidas (uma perto do limite) e uma sem limite informado.
    INSERT INTO disciplinas (nome, professor, carga_horaria, total_aulas, faltas, faltas_permitidas, media,
                             usuario_id, data_criacao, data_atualizacao)
    VALUES ('Programação Orientada a Objetos', 'Prof. Silva', 60, 30, 2, 7, 8.5, uid, now(), now()),
           ('Banco de Dados',                  'Profa. Lima', 60, 30, 6, 7, 7.0, uid, now(), now()),
           ('Cálculo I',                       'Prof. Souza', 60, 30, 1, NULL, NULL, uid, now(), now());

    -- Tarefas: uma atrasada, uma concluída, as outras com prazos nos próximos dias.
    INSERT INTO tarefas (titulo, descricao, data_entrega, prioridade, status, usuario_id, disciplina_id,
                         data_criacao, data_atualizacao)
    SELECT t, 'Exemplo', hoje + d, pr, s, uid,
           (SELECT id FROM disciplinas WHERE usuario_id = uid AND nome LIKE dn || '%'), now(), now()
    FROM (VALUES ('Entregar projeto final', 3, 'ALTA',  'PENDENTE',     'Programação'),
                 ('Lista de exercícios 4', 1, 'MEDIA', 'EM_ANDAMENTO', 'Cálculo'),
                 ('Modelagem do banco',    6, 'ALTA',  'PENDENTE',     'Banco'),
                 ('Ler capítulo 5',       -1, 'BAIXA', 'PENDENTE',     'Banco'),
                 ('Resumo da aula 3',     -2, 'BAIXA', 'CONCLUIDA',    'Programação')) AS v(t, d, pr, s, dn);

    -- Eventos da Agenda (aparecem na semana do Planejamento, com hora).
    INSERT INTO eventos (titulo, descricao, categoria, data_evento, usuario_id)
    SELECT t, 'Exemplo', c, (hoje + d)::timestamp + h, uid
    FROM (VALUES ('Prova de Banco de Dados', 'PROVA',     2, interval '14 hours'),
                 ('Seminário de POO',        'SEMINARIO', 2, interval '16 hours'),
                 ('Entrega do TCC',          'ENTREGA',   8, interval '23 hours')) AS v(t, c, d, h);

    -- Anotações: uma em cada caderno (disciplina) e uma solta, para a tela Anotações não aparecer vazia.
    INSERT INTO anotacoes (titulo, conteudo, usuario_id, disciplina_id, data_criacao, data_atualizacao)
    SELECT t, c, uid, (SELECT id FROM disciplinas WHERE usuario_id = uid AND nome LIKE dn || '%'),
           now() - d * interval '1 day', now() - d * interval '1 day'
    FROM (VALUES ('Pilares da orientação a objetos',
                  'Encapsulamento, herança, polimorfismo e abstração. Dica: pensar em "quem é responsável por quê" antes de criar a classe.', 'Programação', 3),
                 ('Normalização: 1FN, 2FN e 3FN',
                  'Cada coluna guarda um valor só (1FN). Nada depende de parte da chave (2FN). Nada depende de coluna que não é chave (3FN).', 'Banco', 2),
                 ('Derivadas: regras básicas',
                  'Derivada da soma é a soma das derivadas. Regra do produto: (f·g)'' = f''·g + f·g''. Fazer a lista 4 antes da prova.', 'Cálculo', 1),
                 ('Ideias para o projeto final',
                  'Separar em camadas (controller, serviço, repositório) e escrever os testes antes de ligar o banco.', NULL, 0))
         AS v(t, c, dn, d);

    -- Atividades planejadas (a de ontem... hoje já vem feita).
    INSERT INTO atividades_planejadas (usuario_id, disciplina_id, dia, titulo, hora_inicio, duracao_min, ordem)
    SELECT uid, (SELECT id FROM disciplinas WHERE usuario_id = uid AND nome LIKE dn || '%'),
           hoje + d, t, h::time, dur, o
    FROM (VALUES ('Estudar derivadas',            0, 'Cálculo',     '08:00',  60, 0),
                 ('Revisar para a prova',         1, 'Banco',       '19:00',  90, 0),
                 ('Montar slides do seminário',   1, 'Programação', '14:00', 120, 1)) AS v(t, d, dn, h, dur, o);

    UPDATE atividades_planejadas
       SET concluida = true, concluida_em = now()
     WHERE usuario_id = uid AND titulo = 'Estudar derivadas';

    -- Sessões do cronômetro já encerradas (alimentam "Tempo de estudo" e as metas de tempo).
    INSERT INTO sessoes_estudo (usuario_id, disciplina_id, modo, iniciada_em, acumulado_seg, finalizada_em, estudado_seg)
    SELECT uid, (SELECT id FROM disciplinas WHERE usuario_id = uid AND nome LIKE dn || '%'), 'LIVRE',
           now() - (h || ' hours')::interval, s,
           now() - (h || ' hours')::interval + (s || ' seconds')::interval, s
    FROM (VALUES ('Banco', 3, 5400), ('Banco', 26, 3600), ('Cálculo', 1, 1800), ('Programação', 50, 7200)) AS v(dn, h, s);

    -- Metas de tempo: 10h por semana no geral e 3h de Banco de Dados.
    INSERT INTO metas_de_tempo (usuario_id, disciplina_id, minutos_por_semana)
    VALUES (uid, NULL, 600),
           (uid, (SELECT id FROM disciplinas WHERE usuario_id = uid AND nome LIKE 'Banco%'), 180);

    -- Uma meta antiga (com % manual), para ver a lista "Metas antigas".
    INSERT INTO metas (titulo, descricao, progresso, prazo, concluida, usuario_id, data_criacao, data_atualizacao)
    VALUES ('Ler 3 livros', 'meta antiga', 40, hoje + 30, false, uid, now(), now());

    RAISE NOTICE 'Dados de exemplo criados para %.', v_email;
END
$$;
