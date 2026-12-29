package br.com.sistemaacademico.enums;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Os seis temas de cor do sistema. É a lista ÚNICA: o banco, o cadastro, as
 * Configurações e as telas de dentro usam estes mesmos nomes.
 *
 * O nome que viaja pela rede, pelo banco e pelo CSS é o {@link #valor()} (por
 * exemplo "verde-azulado"); o {@link #rotulo()} é o que a pessoa lê na tela.
 */
public enum CorDoTema {

    AMEIXA("ameixa", "Ameixa"),
    AZUL("azul", "Azul"),
    VERDE_AZULADO("verde-azulado", "Verde-azulado"),
    TERRACOTA("terracota", "Terracota"),
    VERDE_MUSGO("verde-musgo", "Verde-musgo"),
    ROSA("rosa", "Rosa");

    /** A cor de quem ainda não escolheu (telas de dentro). */
    public static final CorDoTema PADRAO = AZUL;

    /** A cor da identidade do sistema (telas de fora), igual para todo mundo. */
    public static final CorDoTema IDENTIDADE = AZUL;

    private final String valor;
    private final String rotulo;

    CorDoTema(String valor, String rotulo) {
        this.valor = valor;
        this.rotulo = rotulo;
    }

    public String valor() {
        return valor;
    }

    public String rotulo() {
        return rotulo;
    }

    // Os métodos abaixo também servem aos templates (Thymeleaf lê getValor/getRotulo).
    public String getValor() {
        return valor;
    }

    public String getRotulo() {
        return rotulo;
    }

    /** O tema com este nome (exato, em minúsculas), se existir. */
    public static Optional<CorDoTema> deValor(String valor) {
        return Arrays.stream(values())
                .filter(cor -> cor.valor.equals(valor))
                .findFirst();
    }

    public static boolean valida(String valor) {
        return deValor(valor).isPresent();
    }

    public static List<String> valores() {
        return Arrays.stream(values()).map(CorDoTema::valor).toList();
    }
}