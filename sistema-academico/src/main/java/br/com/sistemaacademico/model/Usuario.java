package br.com.sistemaacademico.model;

import br.com.sistemaacademico.enums.CorDoTema;
import br.com.sistemaacademico.enums.ModoDoTema;

import java.time.LocalDateTime;

public class Usuario {

    private Long id;
    private String nome;
    private String email;
    private String senha;
    private boolean ativo;
    private LocalDateTime dataCriacao;
    private LocalDateTime dataAtualizacao;
    private String temaCor = CorDoTema.PADRAO.valor();
    private String temaModo = ModoDoTema.PADRAO.valor();
    private boolean notifTarefas = true;
    private boolean notifEventos = true;
    private boolean notifResumo = true;

    public Usuario() {
    }

    public Usuario(Long id, String nome, String email,
                   String senha, boolean ativo,
                   LocalDateTime dataCriacao, LocalDateTime dataAtualizacao) {
        this.id = id;
        this.nome = nome;
        this.email = email;
        this.senha = senha;
        this.ativo = ativo;
        this.dataCriacao = dataCriacao;
        this.dataAtualizacao = dataAtualizacao;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getSenha() {
        return senha;
    }

    public void setSenha(String senha) {
        this.senha = senha;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    public LocalDateTime getDataCriacao() {
        return dataCriacao;
    }

    public void setDataCriacao(LocalDateTime dataCriacao) {
        this.dataCriacao = dataCriacao;
    }

    public String getTemaCor() {
        return temaCor;
    }

    public void setTemaCor(String temaCor) {
        this.temaCor = temaCor;
    }

    public boolean isNotifTarefas() {
        return notifTarefas;
    }

    public void setNotifTarefas(boolean notifTarefas) {
        this.notifTarefas = notifTarefas;
    }

    public boolean isNotifEventos() {
        return notifEventos;
    }

    public void setNotifEventos(boolean notifEventos) {
        this.notifEventos = notifEventos;
    }

    public boolean isNotifResumo() {
        return notifResumo;
    }

    public void setNotifResumo(boolean notifResumo) {
        this.notifResumo = notifResumo;
    }

    public String getTemaModo() {
        return temaModo;
    }

    public void setTemaModo(String temaModo) {
        this.temaModo = temaModo;
    }

    public LocalDateTime getDataAtualizacao() {
        return dataAtualizacao;
    }

    public void setDataAtualizacao(LocalDateTime dataAtualizacao) {
        this.dataAtualizacao = dataAtualizacao;
    }
}
