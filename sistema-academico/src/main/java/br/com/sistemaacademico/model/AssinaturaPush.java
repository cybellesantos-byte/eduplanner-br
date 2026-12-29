package br.com.sistemaacademico.model;

/** Um aparelho (navegador) autorizado a receber notificações push de uma conta. */
public record AssinaturaPush(
        Long id,
        Long usuarioId,
        String endpoint,
        String chaveP256dh,
        String chaveAuth
) {
}
