package br.com.sistemaacademico.repository;

public interface TokenRecuperacaoSenhaRepository {

    /**
     * Guarda um novo token (pelo hash) e invalida os que ainda estavam
     * pendentes para o mesmo usuário, de modo que só o link mais recente vale.
     */
    void criar(
            Long usuarioId,
            String tokenHash,
            long validadeEmSegundos
    );

    /**
     * Quantos tokens o usuário pediu nos últimos segundos informados.
     */
    long contarCriadosNosUltimosSegundos(
            Long usuarioId,
            long segundos
    );

    /**
     * O token existe, não foi usado, não venceu e a conta está ativa?
     */
    boolean estaValido(String tokenHash);

    /**
     * Troca a senha usando o token, tudo numa única transação:
     * consome o token, grava a senha nova e invalida os outros tokens
     * pendentes da conta.
     *
     * @return true se a senha foi trocada; false se o token não vale mais
     * (inexistente, já usado, vencido ou conta desativada). Nesse caso nada
     * é alterado.
     */
    boolean redefinirSenha(
            String tokenHash,
            String novaSenhaHash
    );
}
