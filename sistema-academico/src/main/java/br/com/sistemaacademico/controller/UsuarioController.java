package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.config.TemaDeCor;
import br.com.sistemaacademico.dto.AtualizarSenhaRequest;
import br.com.sistemaacademico.dto.ConfirmarSenhaRequest;
import br.com.sistemaacademico.dto.PreferenciasNotificacao;
import br.com.sistemaacademico.dto.TemaCorRequest;
import br.com.sistemaacademico.dto.TemaModoRequest;
import br.com.sistemaacademico.dto.UsuarioRequest;
import br.com.sistemaacademico.dto.UsuarioResponse;
import br.com.sistemaacademico.exception.ConflictException;
import br.com.sistemaacademico.exception.MuitasTentativasException;
import br.com.sistemaacademico.exception.UnauthorizedException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.security.LimiteDiario;
import br.com.sistemaacademico.security.LimiteDeTentativasDeLogin;
import br.com.sistemaacademico.security.OrigemDoVisitante;
import br.com.sistemaacademico.service.ConfirmacaoDeEmailService;
import br.com.sistemaacademico.service.UsuarioService;
import io.javalin.http.Context;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class UsuarioController {

    private static final String USUARIO_ID_ATTRIBUTE =
            "usuarioId";

    private static final String USUARIO_NOME_SESSION =
            "usuarioNome";

    private final UsuarioService usuarioService;
    private final LimiteDeTentativasDeLogin limiteDaSenha;
    private final LimiteDeTentativasDeLogin limiteDeCadastro;

    public UsuarioController(
            UsuarioService usuarioService
    ) {
        this(usuarioService, new LimiteDeTentativasDeLogin(), new LimiteDeTentativasDeLogin());
    }

    /**
     * @param limiteDaSenha    freio para quem erra a SENHA ATUAL ao trocar o e-mail, a senha ou desativar a conta
     *                         (uma sessao roubada nao pode tentar adivinhar a senha sem limite)
     * @param limiteDeCadastro freio para criar contas em massa (conta cada pedido, certo ou errado)
     */
    public UsuarioController(
            UsuarioService usuarioService,
            LimiteDeTentativasDeLogin limiteDaSenha,
            LimiteDeTentativasDeLogin limiteDeCadastro
    ) {
        this.usuarioService = usuarioService;
        this.limiteDaSenha = limiteDaSenha;
        this.limiteDeCadastro = limiteDeCadastro;
    }

    /** O servico de usuario com o freio de tentativas a frente das acoes que pedem senha (ou criam conta). */
    private ComFreio comFreio(Context ctx) {
        return new ComFreio(ctx);
    }

    private final class ComFreio {

        private final Context ctx;

        ComFreio(Context ctx) {
            this.ctx = ctx;
        }

        private <T> T confirmandoSenha(java.util.function.Supplier<T> acao) {
            String chave = "conta:" + obterUsuarioId(ctx);

            limiteDaSenha.verificar(OrigemDoVisitante.de(ctx), chave);

            try {
                T resultado = acao.get();
                limiteDaSenha.registrarSucesso(OrigemDoVisitante.de(ctx), chave);
                return resultado;

            } catch (UnauthorizedException erro) {
                limiteDaSenha.registrarFalha(OrigemDoVisitante.de(ctx), chave);
                throw erro;
            }
        }

        UsuarioResponse atualizar(Long id, UsuarioRequest request) {
            return confirmandoSenha(() -> usuarioService.atualizar(id, request));
        }

        void atualizarSenha(Long id, AtualizarSenhaRequest request) {
            confirmandoSenha(() -> {
                usuarioService.atualizarSenha(id, request);
                return null;
            });
        }

        void desativar(Long id, String senhaAtual) {
            confirmandoSenha(() -> {
                usuarioService.desativar(id, senhaAtual);
                return null;
            });
        }

        void excluir(Long id, String senhaAtual) {
            confirmandoSenha(() -> {
                usuarioService.excluir(id, senhaAtual);
                return null;
            });
        }

        UsuarioResponse cadastrar(UsuarioRequest request) {
            String email = request == null ? null : request.getEmail();

            limiteDeCadastro.verificar(OrigemDoVisitante.de(ctx), email);
            limiteDeCadastro.registrarFalha(OrigemDoVisitante.de(ctx), email);

            return usuarioService.cadastrar(request);
        }
    }

    private ConfirmacaoDeEmailService confirmacao;

    /** Sem isto (testes) ou sem envio de e-mail, a conta entra direto. */
    public void usarConfirmacao(ConfirmacaoDeEmailService confirmacao) {
        this.confirmacao = confirmacao;
    }

    /** Cadastros que enviam e-mail, por origem e por dia: folga para uma turma no mesmo Wi-Fi. */
    private final LimiteDiario cadastrosPorDia = new LimiteDiario(40);

    private boolean comConfirmacao() {
        return confirmacao != null && confirmacao.ativo();
    }

    /** Cadastra e pede a confirmação; com e-mail já usado, avisa o dono e não revela nada a quem pediu. */
    private void cadastrarPedindoConfirmacao(Context ctx, UsuarioRequest request) {
        cadastrosPorDia.exigir(OrigemDoVisitante.de(ctx));

        try {
            UsuarioResponse novo = comFreio(ctx).cadastrar(request);
            confirmacao.iniciar(novo.getId(), novo.getNome(), novo.getEmail());
        } catch (ConflictException jaExiste) {
            confirmacao.avisarContaExistente(request.getEmail());
        }
    }

    public void cadastrar(
            Context ctx
    ) {
        UsuarioRequest request =
                ctx.bodyAsClass(
                        UsuarioRequest.class
                );

        if (comConfirmacao()) {
            cadastrarPedindoConfirmacao(ctx, request);
            ctx.status(202).json(java.util.Map.of("mensagem", ConfirmacaoDeEmailService.MENSAGEM_CADASTRO));
            return;
        }

        ctx.status(201).json(
                comFreio(ctx).cadastrar(
                        request
                )
        );
    }

    public void cadastrarFormulario(
            Context ctx
    ) {
        UsuarioRequest request =
                new UsuarioRequest(
                        ctx.formParam("nome"),
                        ctx.formParam("email"),
                        ctx.formParam("senha")
                );

        request.setTemaCor(ctx.formParam("temaCor"));
        request.setTemaModo(ctx.formParam("temaModo"));

        try {

            if (comConfirmacao()) {
                cadastrarPedindoConfirmacao(ctx, request);
                ctx.sessionAttribute("mensagemLogin", ConfirmacaoDeEmailService.MENSAGEM_CADASTRO);
            } else {
                comFreio(ctx).cadastrar(request);
            }

            ctx.redirect(
                    "/login"
            );

        } catch (ValidationException | ConflictException | MuitasTentativasException exception) {

            Map<String, Object> model =
                    new HashMap<>();

            model.put(
                    "titulo",
                    "Cadastro - EduPlanner"
            );

            model.put(
                    "erro",
                    exception.getMessage()
            );

            model.put(
                    "nome",
                    ctx.formParam("nome")
            );

            model.put(
                    "email",
                    ctx.formParam("email")
            );

            // Quem errou outro campo não perde a cor que já tinha escolhido.
            model.put(
                    "temaCorEscolhida",
                    ctx.formParam("temaCor")
            );

            model.put(
                    "temaModoEscolhido",
                    ctx.formParam("temaModo")
            );

            ctx.status(400).render(
                    "templates/cadastro.html",
                    model
            );
        }
    }

    /*
     * PÁGINA DO PERFIL
     */
    public void exibirPerfil(
            Context ctx
    ) {
        Long usuarioId =
                obterUsuarioId(ctx);

        UsuarioResponse usuario =
                usuarioService.buscarPorId(
                        usuarioId
                );

        Map<String, Object> model =
                new HashMap<>();

        model.put(
                "usuario",
                usuario
        );

        model.put(
                "usuarioNome",
                usuario.getNome()
        );

        model.put(
                "titulo",
                "Meu perfil - EduPlanner"
        );

        String erroPerfil =
                ctx.sessionAttribute(
                        "erroPerfil"
                );

        String mensagemSucessoPerfil =
                ctx.sessionAttribute(
                        "mensagemSucessoPerfil"
                );

        String erroSenha =
                ctx.sessionAttribute(
                        "erroSenha"
                );

        String mensagemSucessoSenha =
                ctx.sessionAttribute(
                        "mensagemSucessoSenha"
                );

        model.put(
                "erroPerfil",
                erroPerfil
        );

        model.put(
                "mensagemSucessoPerfil",
                mensagemSucessoPerfil
        );

        model.put(
                "erroSenha",
                erroSenha
        );

        model.put(
                "mensagemSucessoSenha",
                mensagemSucessoSenha
        );

        /*
         * Limpa as mensagens depois que elas
         * forem exibidas uma vez.
         */
        ctx.sessionAttribute(
                "erroPerfil",
                null
        );

        ctx.sessionAttribute(
                "mensagemSucessoPerfil",
                null
        );

        ctx.sessionAttribute(
                "erroSenha",
                null
        );

        ctx.sessionAttribute(
                "mensagemSucessoSenha",
                null
        );

        model.put(
                "erroExcluir",
                ctx.sessionAttribute("erroExcluir")
        );
        ctx.sessionAttribute("erroExcluir", null);

        model.put(
                "erroDesativar",
                ctx.sessionAttribute("erroDesativar")
        );

        ctx.sessionAttribute(
                "erroDesativar",
                null
        );

        ctx.render(
                "templates/perfil.html",
                model
        );
    }

    /*
     * API - BUSCAR PERFIL
     */
    public void buscarPerfil(
            Context ctx
    ) {
        ctx.status(200).json(
                usuarioService.buscarPorId(
                        obterUsuarioId(ctx)
                )
        );
    }

    /*
     * API - ATUALIZAR PERFIL
     */
    public void atualizar(
            Context ctx
    ) {
        UsuarioRequest request =
                ctx.bodyAsClass(
                        UsuarioRequest.class
                );

        ctx.status(200).json(
                comFreio(ctx).atualizar(
                        obterUsuarioId(ctx),
                        request
                )
        );
    }

    /*
     * FORMULÁRIO HTML - ATUALIZAR PERFIL
     */
    public void atualizarFormulario(
            Context ctx
    ) {
        try {
            UsuarioRequest request =
                    new UsuarioRequest(
                            ctx.formParam("nome"),
                            ctx.formParam("email"),
                            null
                    );

            // Só é exigida (e conferida) se o e-mail mudou; trocar só o nome não pede senha.
            request.setSenhaAtual(ctx.formParam("senhaAtual"));

            UsuarioResponse usuarioAtualizado =
                    comFreio(ctx).atualizar(
                            obterUsuarioId(ctx),
                            request
                    );

            /*
             * Atualiza o nome salvo na sessão.
             * Assim o Dashboard e as outras páginas
             * já mostram o novo nome.
             */
            ctx.sessionAttribute(
                    USUARIO_NOME_SESSION,
                    usuarioAtualizado.getNome()
            );

            ctx.sessionAttribute(
                    "mensagemSucessoPerfil",
                    usuarioAtualizado.getEmail().equalsIgnoreCase(request.getEmail().trim())
                            ? "Perfil atualizado com sucesso."
                            : "Enviamos um link para " + request.getEmail().trim() + ". Abra o link para confirmar "
                                    + "o e-mail novo; até lá, continua valendo o atual."
            );

            ctx.redirect(
                    "/perfil"
            );

        } catch (
                ValidationException
                | ConflictException
                | UnauthorizedException
                | MuitasTentativasException exception
        ) {

            ctx.sessionAttribute(
                    "erroPerfil",
                    exception.getMessage()
            );

            ctx.redirect(
                    "/perfil"
            );
        }
    }

    /*
     * FORMULÁRIO HTML - TROCAR A COR DO TEMA (tela de Configurações)
     */
    public void trocarTemaFormulario(
            Context ctx
    ) {
        try {
            String escolhida =
                    usuarioService.atualizarTemaCor(
                            obterUsuarioId(ctx),
                            ctx.formParam("temaCor")
                    );

            // A sessão passa a usar a cor nova já na próxima tela.
            ctx.sessionAttribute(TemaDeCor.CHAVE_NA_SESSAO, escolhida);

            if (querJson(ctx)) {
                ctx.json(Map.of("ok", true, "valor", escolhida));
                return;
            }

            ctx.sessionAttribute(
                    "mensagemSucessoTema",
                    "Cor atualizada com sucesso."
            );

        } catch (ValidationException exception) {

            if (querJson(ctx)) {
                ctx.status(400).json(Map.of("ok", false, "erro", exception.getMessage()));
                return;
            }

            ctx.sessionAttribute(
                    "erroTema",
                    exception.getMessage()
            );
        }

        ctx.redirect("/configuracoes");
    }

    /** O salvar-ao-escolher da tela de Configurações pede JSON; o formulário comum, não. */
    private static boolean querJson(Context ctx) {
        String aceita = ctx.header("Accept");

        return aceita != null && aceita.contains("application/json");
    }

    /** Os avisos que a pessoa ligou, para a tela de Configurações marcar as caixas. */
    public PreferenciasNotificacao preferenciasDe(
            Context ctx
    ) {
        return usuarioService.preferenciasDeNotificacao(
                obterUsuarioId(ctx)
        );
    }

    /*
     * FORMULÁRIO HTML - QUAIS AVISOS APARECEM NO SINO (tela de Configurações)
     *
     * Caixa desmarcada não é enviada pelo navegador: campo ausente = desligado.
     */
    public void salvarNotificacoesFormulario(
            Context ctx
    ) {
        usuarioService.atualizarPreferenciasDeNotificacao(
                obterUsuarioId(ctx),
                ctx.formParam("lembretesTarefas") != null,
                ctx.formParam("eventosAgenda") != null,
                ctx.formParam("resumoSemanal") != null
        );

        if (querJson(ctx)) {
            ctx.json(Map.of("ok", true));
            return;
        }

        ctx.sessionAttribute(
                "mensagemSucessoNotificacoes",
                "Preferências de aviso salvas."
        );

        ctx.redirect("/configuracoes");
    }

    /*
     * FORMULÁRIO HTML - TROCAR O MODO CLARO/ESCURO (tela de Configurações)
     */
    public void trocarModoFormulario(
            Context ctx
    ) {
        try {
            String escolhido =
                    usuarioService.atualizarTemaModo(
                            obterUsuarioId(ctx),
                            ctx.formParam("temaModo")
                    );

            ctx.sessionAttribute(TemaDeCor.CHAVE_MODO_NA_SESSAO, escolhido);

            if (querJson(ctx)) {
                ctx.json(Map.of("ok", true, "valor", escolhido));
                return;
            }

            ctx.sessionAttribute(
                    "mensagemSucessoModo",
                    "Modo atualizado com sucesso."
            );

        } catch (ValidationException exception) {

            if (querJson(ctx)) {
                ctx.status(400).json(Map.of("ok", false, "erro", exception.getMessage()));
                return;
            }

            ctx.sessionAttribute(
                    "erroModo",
                    exception.getMessage()
            );
        }

        ctx.redirect("/configuracoes");
    }

    /*
     * API - TROCAR O MODO CLARO/ESCURO
     */
    public void atualizarModo(
            Context ctx
    ) {
        TemaModoRequest request =
                ctx.bodyAsClass(TemaModoRequest.class);

        String escolhido =
                usuarioService.atualizarTemaModo(
                        obterUsuarioId(ctx),
                        request.getTemaModo()
                );

        ctx.status(200).json(
                Map.of("temaModo", escolhido)
        );
    }

    /*
     * API - TROCAR A COR DO TEMA
     */
    public void atualizarTema(
            Context ctx
    ) {
        TemaCorRequest request =
                ctx.bodyAsClass(TemaCorRequest.class);

        String escolhida =
                usuarioService.atualizarTemaCor(
                        obterUsuarioId(ctx),
                        request.getTemaCor()
                );

        ctx.status(200).json(
                Map.of("temaCor", escolhida)
        );
    }

    /*
     * API - ATUALIZAR SENHA
     */
    public void atualizarSenha(
            Context ctx
    ) {
        AtualizarSenhaRequest request =
                ctx.bodyAsClass(
                        AtualizarSenhaRequest.class
                );

        comFreio(ctx).atualizarSenha(
                obterUsuarioId(ctx),
                request
        );

        ctx.status(204);
    }

    /*
     * FORMULÁRIO HTML - ATUALIZAR SENHA
     */
    public void atualizarSenhaFormulario(
            Context ctx
    ) {
        try {
            AtualizarSenhaRequest request =
                    new AtualizarSenhaRequest();

            request.setSenhaAtual(
                    ctx.formParam(
                            "senhaAtual"
                    )
            );

            request.setNovaSenha(
                    ctx.formParam(
                            "novaSenha"
                    )
            );

            // Conferido aqui, antes do serviço: um erro de digitação não pode virar a senha da conta.
            if (!Objects.equals(request.getNovaSenha(), ctx.formParam("confirmarSenha"))) {
                throw new ValidationException("A confirmação da senha não confere.");
            }

            comFreio(ctx).atualizarSenha(
                    obterUsuarioId(ctx),
                    request
            );

            // Trocar a senha invalida todos os logins antigos, inclusive o desta
            // sessão. Em vez de a pessoa descobrir isso no próximo clique, a
            // sessão é encerrada aqui e ela entra de novo com a senha nova.
            ctx.req()
                    .getSession()
                    .invalidate();

            ctx.sessionAttribute(
                    "mensagemLogin",
                    "Senha atualizada com sucesso. Entre novamente com a nova senha."
            );

            ctx.redirect(
                    "/login"
            );

        } catch (
                ValidationException
                | UnauthorizedException
                | MuitasTentativasException exception
        ) {

            ctx.sessionAttribute(
                    "erroSenha",
                    exception.getMessage()
            );

            ctx.redirect(
                    "/perfil#senha"
            );
        }
    }

    /*
     * API - DESATIVAR
     */
    public void desativar(
            Context ctx
    ) {
        // DELETE com corpo {"senhaAtual": "..."}: desativar a conta exige a senha de hoje.
        ConfirmarSenhaRequest request =
                ctx.bodyAsClass(
                        ConfirmarSenhaRequest.class
                );

        comFreio(ctx).desativar(
                obterUsuarioId(ctx),
                request.getSenhaAtual()
        );

        ctx.status(204);
    }

    /*
     * FORMULÁRIO HTML - DESATIVAR
     */
    public void desativarFormulario(
            Context ctx
    ) {
        try {
            comFreio(ctx).desativar(
                    obterUsuarioId(ctx),
                    ctx.formParam("senhaAtual")
            );

        } catch (
                ValidationException
                | UnauthorizedException
                | MuitasTentativasException exception
        ) {
            // Senha em branco ou errada: a conta NÃO é desativada e a pessoa continua logada.
            ctx.sessionAttribute(
                    "erroDesativar",
                    exception.getMessage()
            );
            ctx.redirect(
                    "/perfil#desativar-conta"
            );
            return;
        }

        ctx.req()
                .getSession()
                .invalidate();

        ctx.sessionAttribute(
                "mensagemLogin",
                "Conta desativada. Para voltar, use \"Esqueceu sua senha?\"."
        );

        ctx.redirect(
                "/login"
        );
    }
    /*
     * FORMULÁRIO HTML - EXCLUIR A CONTA (e todos os dados)
     */
    public void excluirFormulario(
            Context ctx
    ) {
        try {
            comFreio(ctx).excluir(
                    obterUsuarioId(ctx),
                    ctx.formParam("senhaAtual")
            );

        } catch (
                ValidationException
                | UnauthorizedException
                | MuitasTentativasException exception
        ) {
            // Senha em branco ou errada: nada é apagado e a pessoa continua logada.
            ctx.sessionAttribute(
                    "erroExcluir",
                    exception.getMessage()
            );
            ctx.redirect(
                    "/perfil#excluir-conta"
            );
            return;
        }

        ctx.req()
                .getSession()
                .invalidate();

        ctx.sessionAttribute(
                "mensagemLogin",
                "Conta excluída. Os seus dados foram apagados."
        );

        ctx.redirect(
                "/login"
        );
    }

    private Long obterUsuarioId(
            Context ctx
    ) {
        return ctx.attribute(
                USUARIO_ID_ATTRIBUTE
        );
    }
}