package br.com.sistemaacademico.dto;

/** Uma etapa como a tela a mostra. */
public record EtapaResponse(Long id, String titulo, boolean concluida) {

    // Os "get" existem para o Thymeleaf, que lê propriedades (etapa.titulo) pelos métodos getX.
    public Long getId() {
        return id;
    }

    public String getTitulo() {
        return titulo;
    }

    public boolean isConcluida() {
        return concluida;
    }
}
