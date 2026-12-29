package br.com.sistemaacademico.security;

import br.com.sistemaacademico.config.Hospedagem;
import io.javalin.http.Context;

/**
 * Descobre de qual endereço (IP) o visitante está acessando, para os freios de tentativas.
 *
 * Na hospedagem, todo acesso passa por um intermediário (proxy). Sem este cuidado, {@code ctx.ip()} devolve o endereço
 * dele, igual para todo mundo, e os erros de senha de pessoas diferentes se somam e bloqueiam a todos.
 *
 * No Render há mais de um intermediário, e a última entrada do X-Forwarded-For é o endereço de um deles, que ainda
 * muda de um pedido para outro. Lá vale o cabeçalho CF-Connecting-IP: o Cloudflare o escreve com o endereço do
 * visitante, apagando o que ele mesmo tiver mandado. Fora do Render esse cabeçalho é ignorado, porque qualquer um
 * poderia inventá-lo.
 *
 * Nos outros casos, o intermediário ACRESCENTA no fim do cabeçalho X-Forwarded-For o endereço de quem se conectou a ele. Por isso vale a
 * última entrada: o começo da lista pode ser escrito pelo próprio visitante, e confiar nele deixaria qualquer um
 * fugir do freio trocando o cabeçalho. Sem o cabeçalho (acesso direto, testes, computador local), vale o endereço da
 * conexão.
 */
public final class OrigemDoVisitante {

    private OrigemDoVisitante() {
    }

    public static String de(Context ctx) {
        String informado = Hospedagem.noRender() ? ctx.header("CF-Connecting-IP") : null;
        return escolher(informado, ctx.header("X-Forwarded-For"), ctx.ip());
    }

    static String escolher(String doCloudflare, String encaminhados, String enderecoDaConexao) {
        if (doCloudflare != null && !doCloudflare.isBlank() && doCloudflare.trim().length() <= 64) {
            return doCloudflare.trim();
        }
        return escolher(encaminhados, enderecoDaConexao);
    }

    static String escolher(String cabecalho, String enderecoDaConexao) {
        if (cabecalho == null || cabecalho.isBlank()) {
            return enderecoDaConexao;
        }

        String[] entradas = cabecalho.split(",", -1);
        String ultima = entradas[entradas.length - 1].trim();

        return ultima.isEmpty() || ultima.length() > 64 ? enderecoDaConexao : ultima;
    }
}
