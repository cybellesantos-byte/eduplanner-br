package br.com.sistemaacademico.dto;

import java.math.BigDecimal;

/** Uma nota de avaliação, como a tela mostra. */
public record NotaResponse(Long id, String descricao, BigDecimal valor, BigDecimal peso) {

    public String valorTexto() {
        return DisciplinaResponse.formatarNota(valor);
    }

    /** "2" ou "1,5": o peso sem zeros sobrando. */
    public String pesoTexto() {
        return peso.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    public boolean temPesoDiferente() {
        return peso.compareTo(BigDecimal.ONE) != 0;
    }
}
