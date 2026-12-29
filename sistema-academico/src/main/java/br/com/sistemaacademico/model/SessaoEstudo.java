package br.com.sistemaacademico.model;

import java.time.Instant;

/**
 * Uma sessão de estudo com o cronômetro. Quem guarda o tempo é o servidor:
 * o tempo corrido é {@code acumuladoSeg} + (agora - {@code retomadaEm}, se estiver rodando).
 */
public class SessaoEstudo {

    private Long id;
    private Long usuarioId;
    private Long disciplinaId;
    private Long atividadeId;
    private ModoDeEstudo modo;
    private Integer alvoMin;
    private Integer focoMin;
    private Integer pausaMin;
    private Integer pausaLongaMin;
    private Instant iniciadaEm;
    private int acumuladoSeg;
    private Instant retomadaEm;
    private Instant finalizadaEm;
    private Integer estudadoSeg;

    public SessaoEstudo() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public void setUsuarioId(Long usuarioId) {
        this.usuarioId = usuarioId;
    }

    public Long getDisciplinaId() {
        return disciplinaId;
    }

    public void setDisciplinaId(Long disciplinaId) {
        this.disciplinaId = disciplinaId;
    }

    public Long getAtividadeId() {
        return atividadeId;
    }

    public void setAtividadeId(Long atividadeId) {
        this.atividadeId = atividadeId;
    }

    public ModoDeEstudo getModo() {
        return modo;
    }

    public void setModo(ModoDeEstudo modo) {
        this.modo = modo;
    }

    public Integer getAlvoMin() {
        return alvoMin;
    }

    public void setAlvoMin(Integer alvoMin) {
        this.alvoMin = alvoMin;
    }

    public Integer getFocoMin() {
        return focoMin;
    }

    public void setFocoMin(Integer focoMin) {
        this.focoMin = focoMin;
    }

    public Integer getPausaLongaMin() {
        return pausaLongaMin;
    }

    public void setPausaLongaMin(Integer pausaLongaMin) {
        this.pausaLongaMin = pausaLongaMin;
    }

    public Integer getPausaMin() {
        return pausaMin;
    }

    public void setPausaMin(Integer pausaMin) {
        this.pausaMin = pausaMin;
    }

    public Instant getIniciadaEm() {
        return iniciadaEm;
    }

    public void setIniciadaEm(Instant iniciadaEm) {
        this.iniciadaEm = iniciadaEm;
    }

    public int getAcumuladoSeg() {
        return acumuladoSeg;
    }

    public void setAcumuladoSeg(int acumuladoSeg) {
        this.acumuladoSeg = acumuladoSeg;
    }

    public Instant getRetomadaEm() {
        return retomadaEm;
    }

    public void setRetomadaEm(Instant retomadaEm) {
        this.retomadaEm = retomadaEm;
    }

    public Instant getFinalizadaEm() {
        return finalizadaEm;
    }

    public void setFinalizadaEm(Instant finalizadaEm) {
        this.finalizadaEm = finalizadaEm;
    }

    public Integer getEstudadoSeg() {
        return estudadoSeg;
    }

    public void setEstudadoSeg(Integer estudadoSeg) {
        this.estudadoSeg = estudadoSeg;
    }

    public boolean isEncerrada() {
        return finalizadaEm != null;
    }

    public boolean isRodando() {
        return finalizadaEm == null && retomadaEm != null;
    }
}
