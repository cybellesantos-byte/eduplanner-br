package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.model.SituacaoDeAcesso;
import br.com.sistemaacademico.model.Usuario;

import java.util.Optional;

public interface UsuarioRepository {

    Usuario salvar(Usuario usuario);

    Optional<Usuario> buscarPorId(Long id);

    Optional<Usuario> buscarPorEmail(String email);

    boolean existePorEmail(String email);

    void atualizar(Usuario usuario);

    void desativar(Long id);

    /** Apaga a conta e TUDO o que é dela (as chaves estrangeiras apagam em cascata). Não tem volta. */
    void excluir(Long id);

    /**
     * Troca só a senha e registra o instante da troca, o que invalida todos os
     * tokens de login emitidos antes dele.
     */
    void atualizarSenha(Long id, String novaSenhaHash);

    /**
     * Regrava o hash da MESMA senha (por exemplo, com outro custo). Não encerra sessões, e não faz
     * nada se o hash já não for o antigo.
     */
    void atualizarHash(Long id, String hashAntigo, String hashNovo);

    /** Troca só a cor do tema da conta. */
    void atualizarTemaCor(Long id, String temaCor);

    /** Troca só quais avisos a pessoa quer ver (tarefas, eventos, resumo da semana). */
    void atualizarPreferenciasDeNotificacao(Long id, boolean tarefas, boolean eventos, boolean resumo);

    /** Troca só o modo claro/escuro da conta. */
    void atualizarTemaModo(Long id, String temaModo);

    /**
     * Consulta leve, feita a cada pedido autenticado: a conta está ativa e
     * quando a senha mudou pela última vez?
     */
    Optional<SituacaoDeAcesso> buscarSituacaoDeAcesso(Long id, String jti);

    /** Encerra um token antes de ele vencer. Aproveita para apagar os que já venceram. */
    void revogarToken(String jti, java.time.Instant expiraEm);
}
