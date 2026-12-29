package br.com.sistemaacademico.push;

/**
 * Quando o aviso diário é enviado. A hora é a do fuso configurado em APP_TIMEZONE (a mesma que
 * define "que dia é hoje" no resto do sistema).
 *
 * @param hora hora do dia (0 a 23) a partir da qual o aviso do dia pode sair. Padrão: 8.
 */
public record ConfiguracaoAvisos(int hora) {

    public static final int HORA_PADRAO = 8;

    public static ConfiguracaoAvisos lerDoAmbiente() {
        return criar(ler("AVISOS_HORA"));
    }

    public static ConfiguracaoAvisos criar(String texto) {
        if (texto == null || texto.isBlank()) {
            return new ConfiguracaoAvisos(HORA_PADRAO);
        }

        try {
            int hora = Integer.parseInt(texto.trim());

            if (hora < 0 || hora > 23) {
                throw new NumberFormatException();
            }

            return new ConfiguracaoAvisos(hora);

        } catch (NumberFormatException erro) {
            throw new IllegalStateException("AVISOS_HORA deve ser um número de 0 a 23 (veio: " + texto + ")");
        }
    }

    private static String ler(String nome) {
        String valor = System.getProperty(nome);

        if (valor == null || valor.isBlank()) {
            valor = System.getenv(nome);
        }

        return valor;
    }
}
