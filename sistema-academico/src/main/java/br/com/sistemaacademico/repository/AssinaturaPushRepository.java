package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.model.AssinaturaPush;

import java.util.List;

public interface AssinaturaPushRepository {

    /**
     * Guarda o aparelho. Se o mesmo endereço já existia (mesmo navegador), ele passa a pertencer
     * à conta de quem inscreveu agora e as chaves são renovadas.
     */
    void salvar(AssinaturaPush assinatura);

    List<AssinaturaPush> listarPorUsuario(Long usuarioId);

    /** As contas ativas que têm pelo menos um aparelho inscrito (quem pode receber o aviso diário). */
    List<Long> listarUsuariosComAssinatura();

    /** Apaga só se o aparelho for DESTA conta. Devolve se apagou algo. */
    boolean excluirDoUsuario(Long usuarioId, String endpoint);

    /** Apaga o aparelho que o serviço de push disse não existir mais. */
    void excluirPorEndpoint(String endpoint);
}
