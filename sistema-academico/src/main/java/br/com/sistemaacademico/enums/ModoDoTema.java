package br.com.sistemaacademico.enums;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * O modo claro/escuro das telas de dentro. É a lista ÚNICA: o banco, as
 * Configurações e o CSS usam estes mesmos nomes.
 *
 * AUTOMATICO segue o que o computador (ou o celular) da pessoa está usando.
 * CLARO e ESCURO ignoram o computador e valem sempre.
 */
public enum ModoDoTema {

    AUTOMATICO("automatico", "Seguir o computador"),
    CLARO("claro", "Claro"),
    ESCURO("escuro", "Escuro");

    /** O modo de quem ainda não escolheu. */
    public static final ModoDoTema PADRAO = AUTOMATICO;

    /** O modo das telas de fora: sempre claro, igual para todo mundo. */
    public static final ModoDoTema IDENTIDADE = CLARO;

    private final String valor;
    private final String rotulo;

    ModoDoTema(String valor, String rotulo) {
        this.valor = valor;
        this.rotulo = rotulo;
    }

    public String valor() {
        return valor;
    }

    public String rotulo() {
        return rotulo;
    }

    // Também servem aos templates (Thymeleaf lê getValor/getRotulo).
    public String getValor() {
        return valor;
    }

    public String getRotulo() {
        return rotulo;
    }

    /** O modo com este nome (exato, em minúsculas), se existir. */
    public static Optional<ModoDoTema> deValor(String valor) {
        return Arrays.stream(values())
                .filter(modo -> modo.valor.equals(valor))
                .findFirst();
    }

    public static boolean valida(String valor) {
        return deValor(valor).isPresent();
    }

    public static List<String> valores() {
        return Arrays.stream(values()).map(ModoDoTema::valor).toList();
    }
}
