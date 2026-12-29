package br.com.sistemaacademico.push;

/**
 * Configuração das notificações push, lida de variáveis de ambiente (ou de propriedades
 * da JVM, como -DVAPID_PUBLIC_KEY=...). A chave privada nunca fica no código nem no Git.
 *
 * As chaves são geradas UMA vez (veja {@link GeradorDeChavesVapid}) e identificam este
 * servidor perante os serviços de push dos navegadores. Se forem trocadas, os aparelhos
 * já inscritos deixam de receber e precisam ativar de novo.
 *
 * @param chavePublica  entregue ao navegador na hora de ativar (não é segredo)
 * @param chavePrivada  assina os envios (segredo)
 * @param contato       "mailto:..." ou "https://..." de quem opera o servidor
 */
public record ConfiguracaoPush(String chavePublica, String chavePrivada, String contato) {

    static final String CONTATO_PADRAO = "mailto:nao-responda@eduplanner.local";

    /** Sem as duas chaves, as notificações push ficam desligadas (a tela avisa "indisponível"). */
    public boolean configurado() {
        return chavePublica != null && !chavePublica.isBlank()
                && chavePrivada != null && !chavePrivada.isBlank();
    }

    public static ConfiguracaoPush lerDoAmbiente() {
        return criar(ler("VAPID_PUBLIC_KEY"), ler("VAPID_PRIVATE_KEY"), ler("VAPID_SUBJECT"));
    }

    public static ConfiguracaoPush criar(String publica, String privada, String contato) {
        String contatoLimpo = contato == null || contato.isBlank() ? CONTATO_PADRAO : contato.trim();

        if (!contatoLimpo.startsWith("mailto:") && !contatoLimpo.startsWith("https://")) {
            throw new IllegalStateException(
                    "VAPID_SUBJECT deve começar com mailto: ou https:// (veio: " + contatoLimpo + ")"
            );
        }

        return new ConfiguracaoPush(vazioParaNulo(publica), vazioParaNulo(privada), contatoLimpo);
    }

    private static String vazioParaNulo(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private static String ler(String nome) {
        String valor = System.getProperty(nome);

        if (valor == null || valor.isBlank()) {
            valor = System.getenv(nome);
        }

        return valor;
    }
}
