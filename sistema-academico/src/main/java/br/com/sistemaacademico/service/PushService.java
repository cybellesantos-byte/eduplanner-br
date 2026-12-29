package br.com.sistemaacademico.service;

import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.AssinaturaPush;
import br.com.sistemaacademico.push.ConfiguracaoPush;
import br.com.sistemaacademico.push.EnviadorPush;
import br.com.sistemaacademico.repository.AssinaturaPushRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Notificações push: guarda os aparelhos da pessoa e envia mensagens a eles.
 *
 * SEGURANÇA: o endereço (endpoint) do aparelho vem do navegador, e é para ele que o SERVIDOR
 * faz o envio. Se aceitássemos qualquer endereço, alguém poderia fazer o servidor chamar
 * sites à escolha dele (SSRF). Por isso só são aceitos endereços HTTPS dos serviços de push
 * conhecidos (Google, Firefox, Apple e Windows).
 */
public class PushService {

    private static final Logger logger = LoggerFactory.getLogger(PushService.class);

    static final int TAMANHO_MAXIMO_ENDPOINT = 1000;
    private static final Pattern BASE64_URL = Pattern.compile("^[A-Za-z0-9_-]{16,200}$");

    /** Servidores de push dos navegadores. O endereço tem de ser exatamente um destes (ou um subdomínio). */
    static final List<String> SERVIDORES_CONHECIDOS = List.of(
            "fcm.googleapis.com",
            "updates.push.services.mozilla.com",
            "push.services.mozilla.com",
            "push.apple.com",
            "notify.windows.com"
    );

    private final AssinaturaPushRepository repositorio;
    private final EnviadorPush enviador;
    private final ConfiguracaoPush configuracao;

    public PushService(
            AssinaturaPushRepository repositorio,
            EnviadorPush enviador,
            ConfiguracaoPush configuracao
    ) {
        this.repositorio = repositorio;
        this.enviador = enviador;
        this.configuracao = configuracao;
    }

    /** As chaves foram configuradas? Sem elas nada é enviado. */
    public boolean disponivel() {
        return configuracao.configurado();
    }

    public String chavePublica() {
        return configuracao.chavePublica();
    }

    public void inscrever(Long usuarioId, String endpoint, String chaveP256dh, String chaveAuth) {
        validarEndpoint(endpoint);

        if (chaveP256dh == null || !BASE64_URL.matcher(chaveP256dh).matches()
                || chaveAuth == null || !BASE64_URL.matcher(chaveAuth).matches()) {
            throw new ValidationException("Chaves do aparelho inválidas.");
        }

        repositorio.salvar(new AssinaturaPush(null, usuarioId, endpoint.trim(), chaveP256dh, chaveAuth));

        logger.info("Aparelho inscrito para notificações. UsuarioId={}", usuarioId);
    }

    /** Remove o aparelho, mas só se for desta conta. */
    public boolean cancelar(Long usuarioId, String endpoint) {
        if (endpoint == null || endpoint.isBlank()) {
            throw new ValidationException("Aparelho não informado.");
        }

        boolean apagou = repositorio.excluirDoUsuario(usuarioId, endpoint.trim());

        if (apagou) {
            logger.info("Aparelho removido das notificações. UsuarioId={}", usuarioId);
        }

        return apagou;
    }

    public int quantidadeDeAparelhos(Long usuarioId) {
        return repositorio.listarPorUsuario(usuarioId).size();
    }

    /**
     * Envia uma notificação a todos os aparelhos da conta. Aparelhos que não existem mais
     * (404/410) são apagados no caminho.
     *
     * @return quantos aparelhos receberam
     */
    public int enviar(Long usuarioId, String titulo, String corpo, String link) {
        if (!disponivel()) {
            return 0;
        }

        String mensagem = montarMensagem(titulo, corpo, link);
        int entregues = 0;

        for (AssinaturaPush assinatura : repositorio.listarPorUsuario(usuarioId)) {
            EnviadorPush.Resultado resultado = enviador.enviar(assinatura, mensagem);

            if (resultado == EnviadorPush.Resultado.ENTREGUE) {
                entregues++;
            } else if (resultado == EnviadorPush.Resultado.EXPIRADA) {
                repositorio.excluirPorEndpoint(assinatura.endpoint());
                logger.info("Aparelho expirado removido. UsuarioId={}", usuarioId);
            }
        }

        return entregues;
    }

    public int enviarTeste(Long usuarioId) {
        return enviar(usuarioId, "EduPlanner", "Tudo certo! Os avisos chegam neste aparelho.", "/notificacoes");
    }

    // ------------------------------------------------------------------ interno

    static void validarEndpoint(String endpoint) {
        if (endpoint == null || endpoint.isBlank() || endpoint.length() > TAMANHO_MAXIMO_ENDPOINT) {
            throw new ValidationException("Endereço do aparelho inválido.");
        }

        URI uri;
        try {
            uri = URI.create(endpoint.trim());
        } catch (IllegalArgumentException erro) {
            throw new ValidationException("Endereço do aparelho inválido.");
        }

        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);

        boolean conhecido = SERVIDORES_CONHECIDOS.stream()
                .anyMatch(servidor -> host.equals(servidor) || host.endsWith("." + servidor));

        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getUserInfo() != null || !conhecido
                || (uri.getPort() != -1 && uri.getPort() != 443)) {
            throw new ValidationException("Este navegador não é aceito para notificações.");
        }
    }

    /** JSON simples e escapado à mão, para não depender de biblioteca para três campos. */
    static String montarMensagem(String titulo, String corpo, String link) {
        return "{\"titulo\":\"" + escapar(titulo) + "\",\"corpo\":\"" + escapar(corpo)
                + "\",\"link\":\"" + escapar(link) + "\"}";
    }

    private static String escapar(String texto) {
        if (texto == null) {
            return "";
        }

        StringBuilder saida = new StringBuilder();

        for (char c : texto.toCharArray()) {
            switch (c) {
                case '"' -> saida.append("\\\"");
                case '\\' -> saida.append("\\\\");
                case '\n' -> saida.append("\\n");
                case '\r' -> saida.append("\\r");
                case '\t' -> saida.append("\\t");
                default -> {
                    if (c < 0x20) {
                        saida.append(String.format("\\u%04x", (int) c));
                    } else {
                        saida.append(c);
                    }
                }
            }
        }

        return saida.toString();
    }
}
