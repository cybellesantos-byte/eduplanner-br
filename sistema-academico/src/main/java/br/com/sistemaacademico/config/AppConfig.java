package br.com.sistemaacademico.config;

import br.com.sistemaacademico.controller.MeusDadosController;
import br.com.sistemaacademico.repository.MeusDadosRepositoryJdbc;
import br.com.sistemaacademico.controller.*;
import br.com.sistemaacademico.email.ConfiguracaoEmail;
import br.com.sistemaacademico.email.EnviadorEmail;
import br.com.sistemaacademico.email.EnviadorEmailIndisponivel;
import br.com.sistemaacademico.controller.CronometroController;
import br.com.sistemaacademico.controller.PlanejamentoController;
import br.com.sistemaacademico.repository.AtividadePlanejadaRepositoryJdbc;
import br.com.sistemaacademico.repository.SessaoEstudoRepositoryJdbc;
import br.com.sistemaacademico.service.CronometroService;
import br.com.sistemaacademico.service.TempoDeEstudoService;
import br.com.sistemaacademico.repository.EtapaAtividadeRepositoryJdbc;
import br.com.sistemaacademico.service.PlanejamentoService;
import br.com.sistemaacademico.push.AgendadorDeAvisos;
import br.com.sistemaacademico.push.ConfiguracaoAvisos;
import br.com.sistemaacademico.push.ConfiguracaoPush;
import br.com.sistemaacademico.repository.EnvioDeAvisoRepositoryJdbc;
import br.com.sistemaacademico.service.AvisosPorPushService;
import br.com.sistemaacademico.push.EnviadorPushIndisponivel;
import br.com.sistemaacademico.push.EnviadorPushWebPush;
import br.com.sistemaacademico.repository.AssinaturaPushRepositoryJdbc;
import br.com.sistemaacademico.controller.PushController;
import br.com.sistemaacademico.service.PushService;
import br.com.sistemaacademico.email.EnviadorEmailSmtp;
import br.com.sistemaacademico.exception.*;
import br.com.sistemaacademico.repository.*;
import br.com.sistemaacademico.security.CabecalhosDeSeguranca;
import br.com.sistemaacademico.security.FiltroAutenticacao;
import br.com.sistemaacademico.security.LimiteDeTentativasDeLogin;
import br.com.sistemaacademico.security.ProtecaoContraRequisicaoDeOutroSite;
import br.com.sistemaacademico.security.JwtTokenService;
import br.com.sistemaacademico.security.TokenService;
import br.com.sistemaacademico.service.*;
import io.javalin.config.RoutesConfig;
import io.javalin.http.BadRequestResponse;
import io.javalin.http.Context;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executors;

public final class AppConfig {

    private static final Logger logger =
            LoggerFactory.getLogger(
                    AppConfig.class
            );

    private AppConfig() {
        throw new UnsupportedOperationException(
                "Classe utilitária não pode ser instanciada."
        );
    }

    public static void configurar(
            RoutesConfig app
    ) {

        // Primeiro de tudo, para valer em TODAS as respostas (inclusive erros).
        app.before(new CabecalhosDeSeguranca());
        app.before(new TemaDeCor());
        app.before(new ProtecaoContraRequisicaoDeOutroSite());

        configurarRotasPublicas(
                app
        );

        /*
         * REPOSITORIES
         */

        UsuarioRepository usuarioRepository =
                new UsuarioRepositoryJdbc();

        DisciplinaRepository disciplinaRepository =
                new DisciplinaRepositoryJdbc();

        TarefaRepository tarefaRepository =
                new TarefaRepositoryJdbc();

        EventoRepository eventoRepository =
                new EventoRepositoryJdbc();

        AnotacaoRepository anotacaoRepository =
                new AnotacaoRepositoryJdbc();

        MetaDeQuantidadeRepository metaDeQuantidadeRepository =
                new MetaDeQuantidadeRepositoryJdbc();

        TokenRecuperacaoSenhaRepository tokenRecuperacaoSenhaRepository =
                new TokenRecuperacaoSenhaRepositoryJdbc();


        /*
         * SERVICES
         */

        UsuarioService usuarioService =
                new UsuarioService(
                        usuarioRepository
                );

        ConfiguracaoEmail configuracaoEmail =
                ConfiguracaoEmail.lerDoAmbiente();

        EnviadorEmail enviadorEmail =
                criarEnviadorEmail(configuracaoEmail);

        RecuperacaoSenhaService recuperacaoSenhaService =
                new RecuperacaoSenhaService(
                        usuarioRepository,
                        tokenRecuperacaoSenhaRepository,
                        enviadorEmail,
                        configuracaoEmail.urlBase(),
                        Executors.newSingleThreadExecutor(tarefa -> {
                            Thread thread = new Thread(
                                    tarefa,
                                    "envio-de-email"
                            );
                            thread.setDaemon(true);
                            return thread;
                        })
                );

        br.com.sistemaacademico.service.ConfirmacaoDeEmailService confirmacaoDeEmail =
                new br.com.sistemaacademico.service.ConfirmacaoDeEmailService(
                        new br.com.sistemaacademico.repository.ConfirmacaoDeEmailRepositoryJdbc(),
                        enviadorEmail,
                        configuracaoEmail.urlBase(),
                        Executors.newSingleThreadExecutor(tarefa -> {
                            Thread thread = new Thread(tarefa, "envio-de-confirmacao");
                            thread.setDaemon(true);
                            return thread;
                        })
                );

        DisciplinaService disciplinaService =
                new DisciplinaService(
                        disciplinaRepository
                );

        TarefaService tarefaService =
                new TarefaService(
                        tarefaRepository,
                        disciplinaRepository
                );

        EventoService eventoService =
                new EventoService(
                        eventoRepository,
                        disciplinaRepository
                );

        AnotacaoService anotacaoService =
                new AnotacaoService(
                        anotacaoRepository,
                        disciplinaRepository
                );

        MetaDeQuantidadeService metaDeQuantidadeService =
                new MetaDeQuantidadeService(
                        metaDeQuantidadeRepository,
                        disciplinaService
                );

        CronometroController cronometroController =
                new CronometroController(
                        new CronometroService(
                                new SessaoEstudoRepositoryJdbc(),
                                new AtividadePlanejadaRepositoryJdbc(),
                                disciplinaService
                        ),
                        disciplinaService
                );

        PlanejamentoService planejamentoService =
                new PlanejamentoService(
                        new AtividadePlanejadaRepositoryJdbc(),
                        new EtapaAtividadeRepositoryJdbc(),
                        new SessaoEstudoRepositoryJdbc(),
                        tarefaRepository,
                        disciplinaService,
                        eventoRepository
                );

        PlanejamentoController planejamentoController =
                new PlanejamentoController(
                        planejamentoService,
                        disciplinaService
                );

        BuscaController buscaController =
                new BuscaController(
                        new BuscaService(
                                tarefaService,
                                disciplinaService,
                                eventoService,
                                anotacaoService,
                                metaDeQuantidadeService
                        )
                );

        NotificacaoService notificacaoService =
                new NotificacaoService(
                        tarefaService,
                        eventoService,
                        usuarioService
                );

        NotificacaoController notificacaoController =
                new NotificacaoController(
                        notificacaoService,
                        usuarioService
                );

        ConfiguracaoPush configuracaoPush = ConfiguracaoPush.lerDoAmbiente();

        AssinaturaPushRepositoryJdbc assinaturaPushRepository = new AssinaturaPushRepositoryJdbc();

        PushService pushService =
                new PushService(
                        assinaturaPushRepository,
                        configuracaoPush.configurado()
                                ? new EnviadorPushWebPush(configuracaoPush)
                                : new EnviadorPushIndisponivel(),
                        configuracaoPush
                );

        PushController pushController = new PushController(pushService);

        // O aviso diário só liga se as chaves de push existirem; sem elas não há para quem enviar.
        if (configuracaoPush.configurado()) {
            new AgendadorDeAvisos(
                    new AvisosPorPushService(
                            notificacaoService,
                            pushService,
                            assinaturaPushRepository,
                            new EnvioDeAvisoRepositoryJdbc(),
                            ConfiguracaoAvisos.lerDoAmbiente()
                    )
            ).iniciar();
        }

        DashboardService dashboardService =
                new DashboardService(
                        tarefaService,
                        eventoService,
                        anotacaoService
                );

        ProgressoService progressoService =
                new ProgressoService(
                        tarefaService
                );

        // As metas de tempo aparecem na tela Metas e na tela Progresso.
        MetaDeTempoService metaDeTempoService =
                new MetaDeTempoService(
                        new MetaDeTempoRepositoryJdbc(),
                        new SessaoEstudoRepositoryJdbc(),
                        disciplinaService
                );


        /*
         * SEGURANÇA
         */

        TokenService tokenService =
                new JwtTokenService();

        AutenticacaoService autenticacaoService =
                new AutenticacaoService(
                        usuarioRepository,
                        tokenService
                );


        /*
         * CONTROLLERS
         */

        UsuarioController usuarioController =
                new UsuarioController(
                        usuarioService,
                        new LimiteDeTentativasDeLogin(),
                        LimiteDeTentativasDeLogin.paraCadastro()
                );

        usuarioController.usarConfirmacao(confirmacaoDeEmail);
        usuarioService.usarConfirmacao(confirmacaoDeEmail);

        RecuperacaoSenhaController recuperacaoSenhaController =
                new RecuperacaoSenhaController(
                        recuperacaoSenhaService,
                        new LimiteDeTentativasDeLogin()
                );

        DisciplinaController disciplinaController =
                new DisciplinaController(
                        disciplinaService
                );

        br.com.sistemaacademico.repository.SemestreRepositoryJdbc semestres =
                new br.com.sistemaacademico.repository.SemestreRepositoryJdbc();

        disciplinaController.usarSemestres(semestres);

        TarefaController tarefaController =
                new TarefaController(
                        tarefaService,
                        disciplinaService,
                        planejamentoService
                );

        EventoController eventoController =
                new EventoController(
                        eventoService
                );

        AnotacaoController anotacaoController =
                new AnotacaoController(
                        anotacaoService,
                        disciplinaService
                );

        MetaController metaController =
                new MetaController(
                        metaDeQuantidadeService,
                        metaDeTempoService,
                        disciplinaService
                );

        br.com.sistemaacademico.service.GradeService gradeService =
                new br.com.sistemaacademico.service.GradeService(
                        disciplinaService,
                        new br.com.sistemaacademico.repository.AulaRepositoryJdbc()
                );

        br.com.sistemaacademico.controller.GradeController gradeController =
                new br.com.sistemaacademico.controller.GradeController(gradeService, disciplinaService);

        br.com.sistemaacademico.controller.CartaoController cartaoController =
                new br.com.sistemaacademico.controller.CartaoController(
                        new br.com.sistemaacademico.service.CartaoService(
                                disciplinaService,
                                new br.com.sistemaacademico.repository.CartaoRepositoryJdbc()
                        ),
                        disciplinaService
                );

        TempoDeEstudoService tempoDeEstudoService =
                new TempoDeEstudoService(
                        new AtividadePlanejadaRepositoryJdbc(),
                        new SessaoEstudoRepositoryJdbc(),
                        disciplinaService
                );

        DashboardController dashboardController =
                new DashboardController(
                        dashboardService,
                        disciplinaService,
                        new PrimeirosPassosService(
                                disciplinaService,
                                tarefaService,
                                new AtividadePlanejadaRepositoryJdbc()
                        ),
                        new br.com.sistemaacademico.service.MetasDoPainelService(
                                metaDeTempoService,
                                metaDeQuantidadeService
                        ),
                        gradeService,
                        new br.com.sistemaacademico.service.SugestaoDeEstudoService(
                                disciplinaService,
                                tarefaService,
                                eventoService,
                                tempoDeEstudoService,
                                new AtividadePlanejadaRepositoryJdbc()
                        )
                );

        br.com.sistemaacademico.service.MaterialService materialService =
                new br.com.sistemaacademico.service.MaterialService(
                        disciplinaService,
                        new br.com.sistemaacademico.repository.MaterialRepositoryJdbc()
                );

        br.com.sistemaacademico.controller.MaterialController materialController =
                new br.com.sistemaacademico.controller.MaterialController(materialService);

        DisciplinaDetalheController disciplinaDetalheController =
                new DisciplinaDetalheController(
                        new DisciplinaDetalheService(
                                disciplinaService,
                                tarefaService,
                                eventoService,
                                anotacaoService,
                                tempoDeEstudoService,
                                metaDeTempoService,
                                metaDeQuantidadeService
                        ),
                        new br.com.sistemaacademico.service.NotaService(
                                disciplinaService,
                                new br.com.sistemaacademico.repository.NotaRepositoryJdbc()
                        ),
                        gradeService,
                        materialService
                );

        ProgressoController progressoController =
                new ProgressoController(
                        progressoService,
                        tempoDeEstudoService,
                        disciplinaService,
                        metaDeTempoService,
                        metaDeQuantidadeService
                );

        AutenticacaoController autenticacaoController =
                new AutenticacaoController(
                        autenticacaoService,
                        new LimiteDeTentativasDeLogin()
                );


        autenticacaoController.usarConfirmacao(confirmacaoDeEmail);

        br.com.sistemaacademico.controller.ConfirmacaoDeEmailController confirmacaoController =
                new br.com.sistemaacademico.controller.ConfirmacaoDeEmailController(confirmacaoDeEmail);
        app.get("/confirmar-email", confirmacaoController::exibir);
        app.post("/confirmar-email", confirmacaoController::confirmar);
        app.get("/confirmar-troca-email", confirmacaoController::exibirTroca);
        app.post("/confirmar-troca-email", confirmacaoController::confirmarTroca);

        br.com.sistemaacademico.controller.RelatoController relatoController =
                new br.com.sistemaacademico.controller.RelatoController(
                        new br.com.sistemaacademico.repository.RelatoRepository(),
                        System.getenv("ADMIN_EMAIL"),
                        enviadorEmail,
                        configuracaoEmail.urlBase(),
                        Executors.newSingleThreadExecutor(tarefa -> {
                            Thread thread = new Thread(tarefa, "aviso-de-relato");
                            thread.setDaemon(true);
                            return thread;
                        }));
        app.get("/fale-conosco", relatoController::exibirFormulario);
        app.post("/fale-conosco", relatoController::enviar);
        app.get("/relatos", relatoController::exibirRecebidos);
        app.post("/relatos/{id}/resolver", relatoController::resolver);
        app.post("/relatos/{id}/reabrir", relatoController::reabrir);

        /*
         * CONFIGURAÇÃO
         */

        configurarTratamentoDeErros(
                app
        );

        configurarRotasDeAutenticacao(
                app,
                autenticacaoController
        );

        configurarFiltroDeAutenticacao(
                app,
                usuarioRepository
        );

        configurarRotasDeUsuario(
                app,
                usuarioController
        );

        configurarRotasDeRecuperacaoDeSenha(
                app,
                recuperacaoSenhaController
        );

        configurarRotasDeDisciplina(
                app,
                disciplinaController,
                new SemestreController(semestres)
        );

        configurarRotasDeTarefa(
                app,
                tarefaController
        );

        configurarRotasDeEvento(
                app,
                eventoController
        );

        configurarRotasDeAnotacao(
                app,
                anotacaoController
        );

        configurarRotasDeMeta(
                app,
                metaController
        );

        configurarRotasDeProgresso(
                app,
                progressoController
        );

        configurarRotasDeRelatorio(
                app
        );

        configurarRotasDeDashboard(
                app,
                dashboardController
        );

        app.get("/cronometro", cronometroController::exibirPagina);
        app.get("/cronometro/estado", cronometroController::estado);
        app.post("/cronometro/iniciar", cronometroController::iniciar);
        app.post("/cronometro/pausar", cronometroController::pausar);
        app.post("/cronometro/retomar", cronometroController::retomar);
        app.post("/cronometro/finalizar", cronometroController::finalizar);
        app.post("/cronometro/sessoes/{id}/corrigir", cronometroController::corrigirSessao);
        app.post("/cronometro/sessoes/{id}/excluir", cronometroController::excluirSessao);

        app.get("/planejamento", planejamentoController::exibirPagina);
        app.get("/grade", gradeController::exibirPagina);
        app.post("/grade/aulas", gradeController::cadastrar);
        app.post("/grade/aulas/{id}/editar", gradeController::editar);
        app.post("/grade/aulas/{id}/excluir", gradeController::excluir);
        app.get("/disciplinas/{id}", disciplinaDetalheController::exibirPagina);
        app.post("/disciplinas/{id}/materiais", materialController::criar);
        app.post("/disciplinas/{id}/materiais/pdf", materialController::enviarPdf);
        app.get("/disciplinas/{id}/materiais/{materialId}/arquivo", materialController::abrirPdf);
        app.post("/disciplinas/{id}/materiais/{materialId}/editar", materialController::editar);
        app.post("/disciplinas/{id}/materiais/{materialId}/excluir", materialController::excluir);
        app.get("/disciplinas/{id}/cartoes", cartaoController::exibirPagina);
        app.post("/disciplinas/{id}/cartoes", cartaoController::criar);
        app.post("/disciplinas/{id}/cartoes/{cartaoId}/editar", cartaoController::editar);
        app.post("/disciplinas/{id}/cartoes/{cartaoId}/excluir", cartaoController::excluir);
        app.post("/disciplinas/{id}/notas", disciplinaDetalheController::lancarNota);
        app.post("/disciplinas/{id}/notas/{notaId}/excluir", disciplinaDetalheController::excluirNota);
        app.post("/planejamento/atividades", planejamentoController::criar);
        app.post("/planejamento/atividades/{id}/editar", planejamentoController::editar);
        app.post("/planejamento/atividades/{id}/concluir", planejamentoController::concluir);
        app.post("/planejamento/atividades/{id}/dia", planejamentoController::moverDeDia);
        app.post("/planejamento/atividades/{id}/excluir", planejamentoController::excluir);
        app.post("/planejamento/atividades/{id}/mover", planejamentoController::mover);
        app.post("/planejamento/atividades/{id}/etapas", planejamentoController::adicionarEtapa);
        app.post("/planejamento/etapas/{id}/concluir", planejamentoController::marcarEtapa);
        app.post("/planejamento/etapas/{id}/excluir", planejamentoController::excluirEtapa);
        app.post("/planejamento/copiar-semana", planejamentoController::copiarSemana);

        app.get("/busca", buscaController::exibirPagina);
        app.get("/notificacoes", notificacaoController::exibirPagina);
        app.get("/notificacoes/resumo", notificacaoController::resumo);

        app.get("/push/estado", pushController::estado);
        app.post("/push/inscrever", pushController::inscrever);
        app.post("/push/cancelar", pushController::cancelar);
        app.post("/push/teste", pushController::teste);
    }


    /*
     * ROTAS PÚBLICAS
     */

    private static void configurarRotasPublicas(
            RoutesConfig app
    ) {

        app.get(
                "/login",
                ctx -> {

                    String mensagemLogin =
                            ctx.sessionAttribute(
                                    "mensagemLogin"
                            );

                    ctx.sessionAttribute(
                            "mensagemLogin",
                            null
                    );

                    Map<String, Object> model =
                            new HashMap<>();

                    model.put(
                            "titulo",
                            "Login - EduPlanner"
                    );

                    model.put(
                            "mensagemLogin",
                            mensagemLogin
                    );

                    ctx.render(
                            "templates/login.html",
                            model
                    );
                }
        );

        app.get(
                "/cadastro",
                ctx -> ctx.render(
                        "templates/cadastro.html",
                        Map.of(
                                "titulo",
                                "Cadastro - EduPlanner"
                        )
                )
        );

        // Aviso de privacidade: público. O e-mail de contato é opcional (variável CONTATO_EMAIL).
        app.get(
                "/privacidade",
                ctx -> ctx.render(
                        "templates/privacidade.html",
                        Map.of(
                                "contato",
                                Objects.requireNonNullElse(System.getenv("CONTATO_EMAIL"), "")
                        )
                )
        );

        app.get(
                "/saude",
                new SaudeController(DatabaseConnection::bancoResponde)::verificar
        );

        app.get(
                "/ping",
                ctx -> ctx.json(
                        Map.of(
                                "status",
                                "ok",
                                "service",
                                "eduplanner",
                                "timestamp",
                                Instant.now().toString()
                        )
                )
        );
    }


    /*
     * AUTENTICAÇÃO
     */

    private static void configurarRotasDeAutenticacao(
            RoutesConfig app,
            AutenticacaoController autenticacaoController
    ) {

        app.post(
                "/api/login",
                autenticacaoController::login
        );

        app.post(
                "/login",
                autenticacaoController::loginFormulario
        );

        app.post("/api/logout", autenticacaoController::logoutApi);

        // Pública de propósito: sair precisa funcionar mesmo com a sessão já vencida.
        app.post(
                "/logout",
                autenticacaoController::logout
        );
    }


    /*
     * FILTRO DE AUTENTICAÇÃO
     */

    private static void configurarFiltroDeAutenticacao(
            RoutesConfig app,
            UsuarioRepository usuarioRepository
    ) {

        FiltroAutenticacao filtroAutenticacao =
                new FiltroAutenticacao(usuarioRepository);


        // Usuário API
        app.before(
                "/api/logout",
                filtroAutenticacao
        );

        app.before(
                "/usuarios/perfil",
                filtroAutenticacao
        );

        app.before(
                "/usuarios/perfil/*",
                filtroAutenticacao
        );


        // Perfil
        app.before(
                "/perfil",
                filtroAutenticacao
        );

        app.before(
                "/perfil/*",
                filtroAutenticacao
        );


        // Disciplinas
        app.before(
                "/disciplinas",
                filtroAutenticacao
        );

        app.before(
                "/disciplinas/*",
                filtroAutenticacao
        );

        app.before(
                "/api/disciplinas",
                filtroAutenticacao
        );

        app.before(
                "/api/disciplinas/*",
                filtroAutenticacao
        );


        // Tarefas
        app.before(
                "/tarefas",
                filtroAutenticacao
        );

        app.before(
                "/tarefas/*",
                filtroAutenticacao
        );

        app.before(
                "/api/tarefas",
                filtroAutenticacao
        );

        app.before(
                "/api/tarefas/*",
                filtroAutenticacao
        );


        // Eventos
        app.before(
                "/eventos",
                filtroAutenticacao
        );

        app.before(
                "/eventos/*",
                filtroAutenticacao
        );

        app.before(
                "/api/eventos",
                filtroAutenticacao
        );

        app.before(
                "/api/eventos/*",
                filtroAutenticacao
        );


        // Anotações
        app.before(
                "/anotacoes",
                filtroAutenticacao
        );

        app.before(
                "/anotacoes/*",
                filtroAutenticacao
        );

        app.before(
                "/api/anotacoes",
                filtroAutenticacao
        );

        app.before(
                "/api/anotacoes/*",
                filtroAutenticacao
        );


        // Grade de aulas
        app.before("/grade", filtroAutenticacao);
        app.before("/grade/*", filtroAutenticacao);

        // Metas
        app.before(
                "/metas",
                filtroAutenticacao
        );

        app.before(
                "/metas/*",
                filtroAutenticacao
        );

        app.before(
                "/api/metas",
                filtroAutenticacao
        );

        app.before(
                "/api/metas/*",
                filtroAutenticacao
        );


        // Progresso
        app.before(
                "/progresso",
                filtroAutenticacao
        );

        app.before(
                "/progresso/*",
                filtroAutenticacao
        );


        // Relatórios
        app.before(
                "/relatorios",
                filtroAutenticacao
        );

        app.before(
                "/relatorios/*",
                filtroAutenticacao
        );


        // Dashboard
        app.before(
                "/dashboard",
                filtroAutenticacao
        );

        app.before(
                "/dashboard/*",
                filtroAutenticacao
        );


        // Cronômetro de estudo
        app.before("/cronometro", filtroAutenticacao);
        app.before("/cronometro/*", filtroAutenticacao);

        // Planejamento semanal
        app.before("/planejamento", filtroAutenticacao);
        app.before("/planejamento/*", filtroAutenticacao);

        // Busca e notificações
        app.before("/busca", filtroAutenticacao);
        app.before("/fale-conosco", filtroAutenticacao);
        app.before("/relatos", filtroAutenticacao);
        app.before("/relatos/*", filtroAutenticacao);
        app.before("/notificacoes", filtroAutenticacao);
        app.before("/notificacoes/*", filtroAutenticacao);
        app.before("/push/*", filtroAutenticacao);

        // Configurações
        app.before(
                "/configuracoes",
                filtroAutenticacao
        );

        app.before(
                "/configuracoes/*",
                filtroAutenticacao
        );
    }


    /*
     * USUÁRIO
     */

    private static EnviadorEmail criarEnviadorEmail(
            ConfiguracaoEmail configuracaoEmail
    ) {
        if (!configuracaoEmail.configurado()) {
            logger.warn(
                    "MAIL_HOST não definido: a recuperação de senha por e-mail "
                            + "ficará indisponível."
            );

            return new EnviadorEmailIndisponivel();
        }

        logger.info(
                "Envio de e-mail configurado: {}",
                configuracaoEmail
        );

        return new EnviadorEmailSmtp(configuracaoEmail);
    }

    /*
     * RECUPERAÇÃO DE SENHA (rotas públicas: a pessoa esqueceu a senha, então
     * não está logada)
     */

    private static void configurarRotasDeRecuperacaoDeSenha(
            RoutesConfig app,
            RecuperacaoSenhaController recuperacaoSenhaController
    ) {

        app.get(
                "/esqueci-senha",
                recuperacaoSenhaController::exibirEsqueciSenha
        );

        app.post(
                "/esqueci-senha",
                recuperacaoSenhaController::solicitarLink
        );

        app.get(
                "/redefinir-senha",
                recuperacaoSenhaController::exibirRedefinirSenha
        );

        app.post(
                "/redefinir-senha",
                recuperacaoSenhaController::redefinirSenha
        );
    }

    private static void configurarRotasDeUsuario(
            RoutesConfig app,
            UsuarioController usuarioController
    ) {

        app.post(
                "/usuarios",
                usuarioController::cadastrar
        );

        app.post(
                "/cadastro",
                usuarioController::cadastrarFormulario
        );


        // Perfil
        app.get(
                "/perfil",
                usuarioController::exibirPerfil
        );

        app.post(
                "/perfil/atualizar",
                usuarioController::atualizarFormulario
        );

        app.post(
                "/perfil/senha",
                usuarioController::atualizarSenhaFormulario
        );

        app.post(
                "/perfil/desativar",
                usuarioController::desativarFormulario
        );

        app.post(
                "/perfil/excluir",
                usuarioController::excluirFormulario
        );

        app.get(
                "/perfil/meus-dados",
                new MeusDadosController(new MeusDadosRepositoryJdbc())::baixar
        );


        // API Perfil
        app.get(
                "/usuarios/perfil",
                usuarioController::buscarPerfil
        );

        app.put(
                "/usuarios/perfil",
                usuarioController::atualizar
        );

        app.patch(
                "/usuarios/perfil/senha",
                usuarioController::atualizarSenha
        );

        app.put(
                "/usuarios/perfil/tema",
                usuarioController::atualizarTema
        );

        app.put(
                "/usuarios/perfil/modo",
                usuarioController::atualizarModo
        );

        app.delete(
                "/usuarios/perfil",
                usuarioController::desativar
        );


        /*
         * CONFIGURAÇÕES
         */

        app.get(
                "/configuracoes",
                ctx -> {
                    Map<String, Object> model = new HashMap<>();

                    model.put("titulo", "Configurações - EduPlanner");

                    // Para o topo mostrar o nome de quem está logada (antes ficava
                    // sempre "Estudante").
                    model.put("usuarioNome", ctx.sessionAttribute("usuarioNome"));

                    // A cor atual (marcada no seletor) e os avisos da última troca.
                    model.put(
                            "temaCorAtual",
                            TemaDeCor.escolher(ctx.sessionAttribute(TemaDeCor.CHAVE_NA_SESSAO))
                    );
                    model.put(
                            "temaModoAtual",
                            TemaDeCor.escolherModo(ctx.sessionAttribute(TemaDeCor.CHAVE_MODO_NA_SESSAO))
                    );
                    model.put(
                            "preferencias",
                            usuarioController.preferenciasDe(ctx)
                    );
                    model.put("pushDisponivel", ConfiguracaoPush.lerDoAmbiente().configurado());
                    model.put("mensagemSucessoNotificacoes", consumirDaSessao(ctx, "mensagemSucessoNotificacoes"));
                    model.put("mensagemSucessoModo", consumirDaSessao(ctx, "mensagemSucessoModo"));
                    model.put("erroModo", consumirDaSessao(ctx, "erroModo"));
                    model.put("mensagemSucessoTema", consumirDaSessao(ctx, "mensagemSucessoTema"));
                    model.put("erroTema", consumirDaSessao(ctx, "erroTema"));

                    ctx.render("templates/configuracoes.html", model);
                }
        );

        app.post(
                "/configuracoes/tema",
                usuarioController::trocarTemaFormulario
        );

        app.post(
                "/configuracoes/notificacoes",
                usuarioController::salvarNotificacoesFormulario
        );

        app.post(
                "/configuracoes/modo",
                usuarioController::trocarModoFormulario
        );
    }

    /** Lê um aviso guardado na sessão e o apaga: ele aparece uma vez só. */
    private static Object consumirDaSessao(Context ctx, String chave) {
        Object valor = ctx.sessionAttribute(chave);
        ctx.sessionAttribute(chave, null);
        return valor;
    }


    /*
     * DISCIPLINAS
     */

    private static void configurarRotasDeDisciplina(
            RoutesConfig app,
            DisciplinaController disciplinaController,
            SemestreController semestreController
    ) {

        app.get(
                "/disciplinas",
                disciplinaController::exibirPagina
        );

        // Antes de "/disciplinas/{id}": senão "historico" seria lido como número de disciplina.
        app.get(
                "/disciplinas/historico",
                semestreController::exibirHistorico
        );

        app.post(
                "/disciplinas/semestre/encerrar",
                semestreController::encerrar
        );

        app.post(
                "/disciplinas/semestre/{id}/reabrir",
                semestreController::reabrir
        );

        app.post(
                "/disciplinas/{id}/editar",
                disciplinaController::editarFormulario
        );

        app.post(
                "/disciplinas/{id}/faltas",
                disciplinaController::ajustarFaltasFormulario
        );

        app.post(
                "/disciplinas/{id}/excluir",
                disciplinaController::excluirFormulario
        );

        app.post(
                "/disciplinas",
                disciplinaController::cadastrarFormulario
        );

        app.get(
                "/api/disciplinas",
                disciplinaController::listar
        );

        app.post(
                "/api/disciplinas",
                disciplinaController::cadastrar
        );

        app.get(
                "/api/disciplinas/dashboard",
                disciplinaController::obterResumoDashboard
        );

        app.get(
                "/api/disciplinas/{id}",
                disciplinaController::buscarPorId
        );

        app.put(
                "/api/disciplinas/{id}",
                disciplinaController::atualizar
        );

        app.delete(
                "/api/disciplinas/{id}",
                disciplinaController::excluir
        );

        app.patch(
                "/api/disciplinas/{id}/faltas",
                disciplinaController::atualizarFaltas
        );
    }


    /*
     * TAREFAS
     */

    private static void configurarRotasDeTarefa(
            RoutesConfig app,
            TarefaController tarefaController
    ) {

        app.get(
                "/tarefas",
                tarefaController::exibirPagina
        );

        app.post(
                "/tarefas",
                tarefaController::cadastrarFormulario
        );

        app.post(
                "/tarefas/{id}/editar",
                tarefaController::editarFormulario
        );

        app.post(
                "/tarefas/{id}/status",
                tarefaController::alterarStatusFormulario
        );

        app.post(
                "/tarefas/{id}/excluir",
                tarefaController::excluirFormulario
        );

        app.get(
                "/api/tarefas",
                tarefaController::listar
        );

        app.post(
                "/api/tarefas",
                tarefaController::cadastrar
        );

        app.get(
                "/api/disciplinas/{disciplinaId}/tarefas",
                tarefaController::listarPorDisciplina
        );

        app.get(
                "/api/tarefas/{id}",
                tarefaController::buscarPorId
        );

        app.put(
                "/api/tarefas/{id}",
                tarefaController::atualizar
        );

        app.delete(
                "/api/tarefas/{id}",
                tarefaController::excluir
        );
    }


    /*
     * EVENTOS
     */

    private static void configurarRotasDeEvento(
            RoutesConfig app,
            EventoController eventoController
    ) {

        app.get(
                "/eventos",
                eventoController::exibirPagina
        );

        app.post(
                "/eventos",
                eventoController::cadastrarFormulario
        );

        app.post(
                "/eventos/{id}/editar",
                eventoController::editarFormulario
        );

        app.post(
                "/eventos/{id}/excluir",
                eventoController::excluirFormulario
        );

        app.get(
                "/api/eventos",
                eventoController::listar
        );

        app.post(
                "/api/eventos",
                eventoController::cadastrar
        );

        app.get(
                "/api/eventos/semana",
                eventoController::eventosDaSemana
        );

        app.get(
                "/api/eventos/{id}",
                eventoController::buscarPorId
        );

        app.put(
                "/api/eventos/{id}",
                eventoController::atualizar
        );

        app.delete(
                "/api/eventos/{id}",
                eventoController::excluir
        );
    }


    /*
     * ANOTAÇÕES
     */

    private static void configurarRotasDeAnotacao(
            RoutesConfig app,
            AnotacaoController anotacaoController
    ) {

        app.get(
                "/anotacoes",
                anotacaoController::exibirPagina
        );

        app.post(
                "/anotacoes",
                anotacaoController::cadastrarFormulario
        );

        app.post(
                "/anotacoes/{id}/editar",
                anotacaoController::editarFormulario
        );

        app.post(
                "/anotacoes/{id}/excluir",
                anotacaoController::excluirFormulario
        );

        app.get(
                "/api/anotacoes",
                anotacaoController::listar
        );

        app.post(
                "/api/anotacoes",
                anotacaoController::cadastrar
        );

        app.get(
                "/api/disciplinas/{disciplinaId}/anotacoes",
                anotacaoController::listarPorDisciplina
        );

        app.get(
                "/api/anotacoes/{id}",
                anotacaoController::buscarPorId
        );

        app.put(
                "/api/anotacoes/{id}",
                anotacaoController::atualizar
        );

        app.delete(
                "/api/anotacoes/{id}",
                anotacaoController::excluir
        );
    }


    /*
     * METAS
     */

    private static void configurarRotasDeMeta(
            RoutesConfig app,
            MetaController metaController
    ) {

        app.get(
                "/metas",
                metaController::exibirPagina
        );

        app.post(
                "/metas/tempo",
                metaController::cadastrarMetaDeTempo
        );

        app.post(
                "/metas/tempo/{id}/editar",
                metaController::editarMetaDeTempo
        );

        app.post(
                "/metas/tempo/{id}/excluir",
                metaController::excluirMetaDeTempo
        );

        app.post(
                "/metas/quantidade",
                metaController::cadastrarMetaDeQuantidade
        );

        app.post(
                "/metas/quantidade/{id}/editar",
                metaController::editarMetaDeQuantidade
        );

        app.post(
                "/metas/quantidade/{id}/somar",
                metaController::somarMetaDeQuantidade
        );

        app.post(
                "/metas/quantidade/{id}/excluir",
                metaController::excluirMetaDeQuantidade
        );


        // API
        app.get(
                "/api/metas",
                metaController::listar
        );
    }


    /*
     * PROGRESSO
     */

    private static void configurarRotasDeProgresso(
            RoutesConfig app,
            ProgressoController progressoController
    ) {

        app.get(
                "/progresso",
                progressoController::exibirPagina
        );
    }


    /*
     * RELATÓRIOS
     */

    private static void configurarRotasDeRelatorio(
            RoutesConfig app
    ) {

        // Os Relatórios foram incorporados ao Progresso: o endereço antigo leva para lá.
        app.get(
                "/relatorios",
                ctx -> ctx.redirect("/progresso")
        );
    }


    /*
     * DASHBOARD
     */

    private static void configurarRotasDeDashboard(
            RoutesConfig app,
            DashboardController dashboardController
    ) {

        app.get(
                "/dashboard",
                dashboardController::exibirDashboard
        );

        app.get(
                "/dashboard/resumo",
                dashboardController::obterResumo
        );
    }


    /*
     * TRATAMENTO DE ERROS
     */

    private static void configurarTratamentoDeErros(
            RoutesConfig app
    ) {

        app.exception(
                ValidationException.class,
                (exception, ctx) ->
                        responderErro(
                                ctx,
                                400,
                                "Erro de validação",
                                exception.getMessage()
                        )
        );

        app.exception(
                ConflictException.class,
                (exception, ctx) ->
                        responderErro(
                                ctx,
                                409,
                                "Conflito",
                                exception.getMessage()
                        )
        );

        app.exception(
                NotFoundException.class,
                (exception, ctx) ->
                        responderErro(
                                ctx,
                                404,
                                "Não encontrado",
                                exception.getMessage()
                        )
        );

        app.exception(
                UnauthorizedException.class,
                (exception, ctx) -> {

                    // Quem navega pelo site (e não um programa chamando a API)
                    // deve voltar para a tela de login, e não ver um JSON.
                    if (pedidoDeNavegador(ctx)) {
                        encerrarSessaoERedirecionarParaLogin(ctx);
                        return;
                    }

                    responderErro(
                            ctx,
                            401,
                            "Não autorizado",
                            exception.getMessage()
                    );
                }
        );

        app.exception(
                MuitasTentativasException.class,
                (exception, ctx) -> {
                    ctx.header(
                            "Retry-After",
                            String.valueOf(exception.getSegundosParaTentarDeNovo())
                    );

                    responderErro(
                            ctx,
                            429,
                            "Muitas tentativas",
                            exception.getMessage()
                    );
                }
        );

        app.exception(
                ForbiddenException.class,
                (exception, ctx) ->
                        responderErro(
                                ctx,
                                403,
                                "Acesso negado",
                                exception.getMessage()
                        )
        );

        app.exception(
                BadRequestResponse.class,
                (exception, ctx) ->
                        responderErro(
                                ctx,
                                400,
                                "Requisição inválida",
                                "Os dados enviados estão inválidos ou mal formatados."
                        )
        );

        app.exception(
                NumberFormatException.class,
                (exception, ctx) ->
                        responderErro(
                                ctx,
                                400,
                                "Parâmetro inválido",
                                "O identificador informado é inválido."
                        )
        );

        app.exception(
                RepositoryException.class,
                (exception, ctx) -> {

                    if (textoRecusadoPeloBanco(exception)) {
                        responderErro(ctx, 400, "Erro de validação", TEXTO_INVALIDO);
                        return;
                    }

                    logger.error(
                            "Erro de repositório na rota {}",
                            ctx.path(),
                            exception
                    );

                    responderErro(
                            ctx,
                            500,
                            "Erro de banco de dados",
                            "Não foi possível concluir a operação no banco de dados."
                    );
                }
        );

        // Rota que não existe e corpo grande demais: o Jetty/Javalin responderiam
        // texto solto ("Endpoint GET /x not found") que ainda repete o endereço
        // digitado. Aqui viram o mesmo JSON de todos os outros erros.
        app.error(404, ctx -> responderErroSeNaoForJson(
                ctx, 404, "Não encontrado", "Endereço não encontrado."));

        app.error(413, ctx -> responderErroSeNaoForJson(
                ctx, 413, "Corpo grande demais",
                "O corpo da requisição excede o tamanho permitido."));

        app.exception(
                Exception.class,
                (exception, ctx) -> {

                    if (textoRecusadoPeloBanco(exception)) {
                        responderErro(ctx, 400, "Erro de validação", TEXTO_INVALIDO);
                        return;
                    }

                    logger.error(
                            "Erro inesperado na rota {}",
                            ctx.path(),
                            exception
                    );

                    responderErro(
                            ctx,
                            500,
                            "Erro interno",
                            "Erro interno no servidor."
                    );
                }
        );
    }


    private static final String TEXTO_INVALIDO = "O texto tem um caractere que não é aceito.";

    /** O PostgreSQL não guarda o caractere nulo: é um valor errado de quem enviou, não uma falha do sistema. */
    static boolean textoRecusadoPeloBanco(Throwable erro) {
        for (Throwable causa = erro; causa != null; causa = causa.getCause()) {
            if (causa instanceof java.sql.SQLException sql && "22021".equals(sql.getSQLState())) {
                return true;
            }
        }
        return false;
    }

    /**
     * É um navegador abrindo uma página? (e não um programa usando a API)
     */
    static boolean pedidoDeNavegador(Context ctx) {
        String aceita = ctx.header("Accept");
        String caminho = ctx.path();

        return aceita != null
                && aceita.contains("text/html")
                && !caminho.startsWith("/api/")
                && !caminho.startsWith("/usuarios");
    }

    private static void encerrarSessaoERedirecionarParaLogin(Context ctx) {
        if (ctx.req().getSession(false) != null) {
            ctx.req().getSession(false).invalidate();
        }

        ctx.sessionAttribute(
                "mensagemLogin",
                "Sua sessão terminou. Faça login novamente."
        );

        ctx.redirect("/login");
    }

    /**
     * Só troca a resposta se ela ainda não for um erro nosso em JSON (por
     * exemplo, "Tarefa não encontrada" já foi respondida e deve ser mantida).
     */
    /** Só para quem abriu a página no navegador (GET pedindo HTML) e só nos erros 404 e 500. */
    static boolean querPaginaDeErro(Context ctx, int status) {
        String aceita = ctx.header("Accept");

        return (status == 404 || status == 500)
                && "GET".equals(ctx.method().name())
                && aceita != null
                && aceita.contains("text/html")
                && !ctx.path().startsWith("/api/");
    }

    static void responderErroSeNaoForJson(
            Context ctx,
            int status,
            String erro,
            String mensagem
    ) {
        String tipo = ctx.res().getContentType();

        if (tipo != null && tipo.contains("json")) {
            return;
        }

        responderErro(ctx, status, erro, mensagem);
    }

    private static void responderErro(
            Context ctx,
            int status,
            String erro,
            String mensagem
    ) {

        // Quem digitou um endereço errado num navegador vê uma página do sistema, não texto técnico.
        if (querPaginaDeErro(ctx, status)) {
            ctx.status(status).contentType("text/html; charset=utf-8").render(
                    "templates/erro.html",
                    Map.of("status", status, "titulo", erro, "mensagem", mensagem)
            );
            return;
        }

        ctx.status(
                status
        ).json(
                Map.of(
                        "status",
                        status,
                        "erro",
                        erro,
                        "mensagem",
                        mensagem
                )
        );
    }
}