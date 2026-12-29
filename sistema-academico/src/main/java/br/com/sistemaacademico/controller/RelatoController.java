package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.email.EnviadorEmail;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.repository.RelatoRepository;
import io.javalin.http.Context;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executor;

/**
 * "Fale com a gente" (quem está logado envia um relato) e a tela de relatos recebidos, que só a conta da
 * administração (variável ADMIN_EMAIL) enxerga. Para as outras pessoas ela responde como se não existisse.
 */
public class RelatoController {

    static final int LIMITE_POR_DIA = 5;
    static final int TAMANHO_MAXIMO = 2000;

    private static final Logger logger = LoggerFactory.getLogger(RelatoController.class);

    private static final Map<String, String> TIPOS = Map.of(
            "PROBLEMA", "Problema", "RECLAMACAO", "Reclamação", "SUGESTAO", "Sugestão");

    private final RelatoRepository relatos;
    private final String emailDaAdministracao;
    private final EnviadorEmail enviador;
    private final String urlBase;
    private final Executor executor;

    public RelatoController(RelatoRepository relatos, String emailDaAdministracao, EnviadorEmail enviador,
                            String urlBase, Executor executor) {
        this.relatos = relatos;
        this.emailDaAdministracao = emailDaAdministracao == null
                ? "" : emailDaAdministracao.trim().toLowerCase(Locale.ROOT);
        this.enviador = enviador;
        this.urlBase = urlBase;
        this.executor = executor;
    }

    public void exibirFormulario(Context ctx) {
        renderizarFormulario(ctx, telaDeOrigem(ctx.header("Referer")), "PROBLEMA", "", null);
    }

    public void enviar(Context ctx) {
        Long usuarioId = ctx.attribute("usuarioId");
        String tipo = ctx.formParam("tipo");
        String mensagem = ctx.formParam("mensagem") == null
                ? "" : ctx.formParam("mensagem").replace("\r\n", "\n").trim();
        String tela = caminhoValido(ctx.formParam("tela"));

        String erro = null;
        if (tipo == null || !TIPOS.containsKey(tipo)) {
            erro = "Escolha o tipo do relato.";
        } else if (mensagem.isEmpty()) {
            erro = "Escreva o que aconteceu.";
        } else if (mensagem.length() > TAMANHO_MAXIMO) {
            erro = "A mensagem pode ter até " + TAMANHO_MAXIMO + " letras.";
        } else if (relatos.enviadosNoUltimoDia(usuarioId) >= LIMITE_POR_DIA) {
            erro = "Você já enviou " + LIMITE_POR_DIA + " relatos hoje. Tente de novo amanhã.";
        }

        if (erro != null) {
            ctx.status(400);
            renderizarFormulario(ctx, tela, tipo, mensagem, erro);
            return;
        }

        relatos.salvar(usuarioId, tipo, mensagem, tela);
        avisarAdministracao(tipo);

        ctx.sessionAttribute("avisoRelato", "Recebido, obrigado! Vamos olhar com carinho.");
        ctx.redirect("/fale-conosco");
    }

    public void exibirRecebidos(Context ctx) {
        exigirAdministracao(ctx);

        Map<String, Object> model = new HashMap<>();
        model.put("usuarioNome", ctx.sessionAttribute("usuarioNome"));
        model.put("relatos", relatos.listar());
        model.put("tipos", TIPOS);
        ctx.render("templates/relatos.html", model);
    }

    public void resolver(Context ctx) {
        marcar(ctx, true);
    }

    public void reabrir(Context ctx) {
        marcar(ctx, false);
    }

    private void marcar(Context ctx, boolean resolvido) {
        exigirAdministracao(ctx);

        long id;
        try {
            id = Long.parseLong(ctx.pathParam("id"));
        } catch (NumberFormatException naoENumero) {
            throw new NotFoundException("Relato não encontrado.");
        }

        if (!relatos.marcar(id, resolvido)) {
            throw new NotFoundException("Relato não encontrado.");
        }
        ctx.redirect("/relatos");
    }

    private boolean daAdministracao(Context ctx) {
        return !emailDaAdministracao.isEmpty()
                && relatos.contaDoEndereco(ctx.attribute("usuarioId"), emailDaAdministracao);
    }

    private void exigirAdministracao(Context ctx) {
        if (!daAdministracao(ctx)) {
            throw new NotFoundException("Endereço não encontrado.");
        }
    }

    private void renderizarFormulario(Context ctx, String tela, String tipo, String mensagem, String erro) {
        Map<String, Object> model = new HashMap<>();
        model.put("usuarioNome", ctx.sessionAttribute("usuarioNome"));
        model.put("tela", tela);
        model.put("tipoEscolhido", tipo);
        model.put("mensagem", mensagem);
        model.put("erro", erro);
        model.put("aviso", ctx.sessionAttribute("avisoRelato"));
        model.put("administracao", daAdministracao(ctx));
        ctx.sessionAttribute("avisoRelato", null);
        ctx.render("templates/fale-conosco.html", model);
    }

    /** O e-mail só avisa que chegou: o texto fica no sistema. Se falhar, o relato já está guardado. */
    private void avisarAdministracao(String tipo) {
        if (emailDaAdministracao.isEmpty() || !enviador.disponivel()) {
            return;
        }
        executor.execute(() -> {
            try {
                enviador.enviar(emailDaAdministracao, "EduPlanner: novo relato (" + TIPOS.get(tipo) + ")",
                        "Chegou um relato novo no EduPlanner. Para ler:\n\n" + urlBase + "/relatos\n");
            } catch (RuntimeException erro) {
                logger.warn("Falha ao avisar sobre um relato. Erro={}", erro.getClass().getSimpleName());
            }
        });
    }

    /** A tela em que a pessoa estava antes de abrir o formulário (só o caminho, sem o que vem depois de "?"). */
    static String telaDeOrigem(String enderecoAnterior) {
        if (enderecoAnterior == null) {
            return null;
        }
        try {
            String caminho = caminhoValido(URI.create(enderecoAnterior).getPath());
            return "/fale-conosco".equals(caminho) ? null : caminho;
        } catch (IllegalArgumentException invalido) {
            return null;
        }
    }

    private static String caminhoValido(String caminho) {
        return caminho != null && caminho.length() <= 200 && caminho.matches("/[A-Za-z0-9/_-]*") ? caminho : null;
    }
}
