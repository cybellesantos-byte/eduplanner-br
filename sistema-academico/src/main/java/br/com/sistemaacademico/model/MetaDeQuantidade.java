package br.com.sistemaacademico.model;

import java.time.LocalDate;

/** Uma meta de quantidade: "ler 100 páginas", "resolver 50 exercícios". Pode ou não ter prazo e disciplina. */
public class MetaDeQuantidade {

    private Long id;
    private Long usuarioId;
    private String titulo;
    private String unidade;
    private int alvo;
    private int atual;
    private LocalDate prazo;
    private Long disciplinaId;

    public MetaDeQuantidade() {
    }

    public MetaDeQuantidade(Long id, Long usuarioId, String titulo, String unidade, int alvo, int atual,
                            LocalDate prazo, Long disciplinaId) {
        this.id = id;
        this.usuarioId = usuarioId;
        this.titulo = titulo;
        this.unidade = unidade;
        this.alvo = alvo;
        this.atual = atual;
        this.prazo = prazo;
        this.disciplinaId = disciplinaId;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getUsuarioId() { return usuarioId; }
    public void setUsuarioId(Long usuarioId) { this.usuarioId = usuarioId; }

    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }

    public String getUnidade() { return unidade; }
    public void setUnidade(String unidade) { this.unidade = unidade; }

    public int getAlvo() { return alvo; }
    public void setAlvo(int alvo) { this.alvo = alvo; }

    public int getAtual() { return atual; }
    public void setAtual(int atual) { this.atual = atual; }

    /** Pode ser nulo (meta sem prazo). */
    public LocalDate getPrazo() { return prazo; }
    public void setPrazo(LocalDate prazo) { this.prazo = prazo; }

    /** Pode ser nulo (meta sem disciplina). */
    public Long getDisciplinaId() { return disciplinaId; }
    public void setDisciplinaId(Long disciplinaId) { this.disciplinaId = disciplinaId; }
}
