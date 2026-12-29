package br.com.sistemaacademico.email;

/**
 * Configuração do envio de e-mail, lida de variáveis de ambiente (ou de
 * propriedades da JVM, como -DMAIL_HOST=...). Nenhuma senha fica no código.
 *
 * @param host      servidor SMTP. Vazio = envio de e-mail desligado.
 * @param porta     porta do servidor SMTP.
 * @param usuario   usuário do SMTP (vazio = sem autenticação).
 * @param senha     senha do SMTP.
 * @param remetente endereço que aparece como "De".
 * @param startTls  usar STARTTLS (criptografia) na conexão.
 * @param urlBase   endereço público do sistema, usado nos links dos e-mails.
 */
public record ConfiguracaoEmail(
        String host,
        int porta,
        String usuario,
        String senha,
        String remetente,
        boolean startTls,
        String urlBase
) {

    static final int PORTA_PADRAO = 587;
    static final String URL_BASE_PADRAO = "http://localhost:8080";
    static final String REMETENTE_PADRAO = "nao-responda@eduplanner.local";

    public boolean configurado() {
        return host != null && !host.isBlank();
    }

    public boolean usaAutenticacao() {
        return usuario != null && !usuario.isBlank();
    }

    public static ConfiguracaoEmail lerDoAmbiente() {
        return criar(
                ler("MAIL_HOST"),
                ler("MAIL_PORT"),
                ler("MAIL_USER"),
                ler("MAIL_PASSWORD"),
                ler("MAIL_FROM"),
                ler("MAIL_STARTTLS"),
                urlBaseDoAmbiente()
        );
    }

    /**
     * APP_BASE_URL manda. Sem ela, usa o endereço que o próprio Render informa (RENDER_EXTERNAL_URL),
     * para os links dos e-mails não apontarem para o localhost no site publicado.
     */
    private static String urlBaseDoAmbiente() {
        String configurada = ler("APP_BASE_URL");
        return configurada != null && !configurada.isBlank() ? configurada : ler("RENDER_EXTERNAL_URL");
    }

    /**
     * Monta a configuração a partir dos textos recebidos. Valores ausentes
     * ganham padrões; valores inválidos impedem o sistema de ligar, para o erro
     * aparecer cedo e não na hora de enviar o primeiro e-mail.
     */
    static ConfiguracaoEmail criar(
            String host,
            String porta,
            String usuario,
            String senha,
            String remetente,
            String startTls,
            String urlBase
    ) {
        return new ConfiguracaoEmail(
                vazioParaNulo(host),
                interpretarPorta(porta),
                vazioParaNulo(usuario),
                vazioParaNulo(senha),
                remetente == null || remetente.isBlank()
                        ? (vazioParaNulo(usuario) != null
                                && usuario.contains("@")
                                ? usuario.trim()
                                : REMETENTE_PADRAO)
                        : remetente.trim(),
                startTls == null || startTls.isBlank()
                        || Boolean.parseBoolean(startTls.trim()),
                normalizarUrlBase(urlBase)
        );
    }

    static int interpretarPorta(String porta) {
        if (porta == null || porta.isBlank()) {
            return PORTA_PADRAO;
        }

        try {
            int valor = Integer.parseInt(porta.trim());

            if (valor < 1 || valor > 65535) {
                throw new IllegalStateException(
                        "MAIL_PORT fora do intervalo: " + valor + "."
                );
            }

            return valor;

        } catch (NumberFormatException e) {
            throw new IllegalStateException(
                    "MAIL_PORT inválida: \"" + porta + "\".",
                    e
            );
        }
    }

    /**
     * O endereço dos links vem sempre da configuração, nunca do cabeçalho
     * "Host" da requisição: um atacante poderia mandar um Host falso e fazer
     * o sistema enviar links de recuperação apontando para o site dele.
     */
    static String normalizarUrlBase(String urlBase) {
        if (urlBase == null || urlBase.isBlank()) {
            return URL_BASE_PADRAO;
        }

        String url = urlBase.trim();

        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            throw new IllegalStateException(
                    "APP_BASE_URL deve começar com http:// ou https://."
            );
        }

        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }

        return url;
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

    @Override
    public String toString() {
        // Nunca imprime a senha.
        return "ConfiguracaoEmail[host=" + host
                + ", porta=" + porta
                + ", usuario=" + usuario
                + ", remetente=" + remetente
                + ", startTls=" + startTls
                + ", urlBase=" + urlBase + "]";
    }
}
