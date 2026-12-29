package br.com.sistemaacademico.dto;

import java.util.List;

/** Uma disciplina sugerida no "O que estudar hoje", com os motivos que a puseram na frente. */
public record SugestaoDeEstudo(Long disciplinaId, String disciplina, Integer cor, int pontos, List<String> motivos) {

    public String classeDaCor() {
        return "cor-" + Math.floorMod(cor != null ? cor : disciplinaId.intValue(), 6);
    }

    public String motivosTexto() {
        String texto = String.join(" · ", motivos);
        return Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }
}
