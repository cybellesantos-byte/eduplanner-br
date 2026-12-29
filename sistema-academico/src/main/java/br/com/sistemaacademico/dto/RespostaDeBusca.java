package br.com.sistemaacademico.dto;

import java.util.List;
import java.util.Map;

/** O que a busca devolve: o termo, um aviso (se houver) e os resultados agrupados por tipo. */
public class RespostaDeBusca {

    private final String termo;
    private final String aviso;
    private final Map<String, List<ResultadoDeBusca>> grupos;

    public RespostaDeBusca(String termo, String aviso, Map<String, List<ResultadoDeBusca>> grupos) {
        this.termo = termo;
        this.aviso = aviso;
        this.grupos = grupos;
    }

    public String getTermo() {
        return termo;
    }

    public String getAviso() {
        return aviso;
    }

    public Map<String, List<ResultadoDeBusca>> getGrupos() {
        return grupos;
    }

    public int getTotal() {
        return grupos.values().stream().mapToInt(List::size).sum();
    }
}
