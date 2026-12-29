package br.com.sistemaacademico.dto;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

/** A semana inteira (segunda a domingo), com os totais da semana. */
public class SemanaPlanejada {

    /** Minutos planejados por disciplina (null = atividades sem disciplina). */
    public record TempoPorDisciplina(String nome, int minutos, int cor, int percentual) {

        public String getNome() {
            return nome;
        }

        public int getMinutos() {
            return minutos;
        }

        public int getCor() {
            return cor;
        }

        public int getPercentual() {
            return percentual;
        }

        public String getMinutosTexto() {
            return AtividadePlanejadaResponse.textoDeDuracao(minutos);
        }
    }

    private static final Locale PT_BR = Locale.of("pt", "BR");

    private final LocalDate inicio;
    private final boolean estaSemana;
    private final List<DiaPlanejado> dias;
    private final List<TempoPorDisciplina> tempoPorDisciplina;

    public SemanaPlanejada(
            LocalDate inicio,
            boolean estaSemana,
            List<DiaPlanejado> dias,
            List<TempoPorDisciplina> tempoPorDisciplina
    ) {
        this.inicio = inicio;
        this.estaSemana = estaSemana;
        this.dias = dias;
        this.tempoPorDisciplina = tempoPorDisciplina;
    }

    /** A segunda-feira. */
    public LocalDate getInicio() {
        return inicio;
    }

    public LocalDate getFim() {
        return inicio.plusDays(6);
    }

    public LocalDate getSemanaAnterior() {
        return inicio.minusWeeks(1);
    }

    public LocalDate getProximaSemana() {
        return inicio.plusWeeks(1);
    }

    public boolean isEstaSemana() {
        return estaSemana;
    }

    public List<DiaPlanejado> getDias() {
        return dias;
    }

    public List<TempoPorDisciplina> getTempoPorDisciplina() {
        return tempoPorDisciplina;
    }

    public int getTotal() {
        return dias.stream().mapToInt(DiaPlanejado::getTotal).sum();
    }

    public int getFeitas() {
        return dias.stream().mapToInt(DiaPlanejado::getFeitas).sum();
    }

    public int getPercentual() {
        return getTotal() == 0 ? 0 : Math.round(100f * getFeitas() / getTotal());
    }

    public int getMinutos() {
        return dias.stream().mapToInt(DiaPlanejado::getMinutos).sum();
    }

    public String getMinutosTexto() {
        return getMinutos() == 0 ? "" : AtividadePlanejadaResponse.textoDeDuracao(getMinutos());
    }

    /** "16 a 22 de novembro" ou, se a semana cruza dois meses, "30 de nov. a 6 de dez.". */
    public String getTitulo() {
        return tituloDaSemana(inicio);
    }

    /** O mesmo título para qualquer tela que mostre uma semana começando em {@code inicio} (uma segunda-feira). */
    public static String tituloDaSemana(LocalDate inicio) {
        LocalDate fim = inicio.plusDays(6);

        if (inicio.getMonth() == fim.getMonth()) {
            return inicio.getDayOfMonth() + " a " + fim.getDayOfMonth() + " de "
                    + fim.getMonth().getDisplayName(TextStyle.FULL, PT_BR);
        }

        return inicio.getDayOfMonth() + " de " + inicio.getMonth().getDisplayName(TextStyle.SHORT, PT_BR)
                + " a " + fim.getDayOfMonth() + " de " + fim.getMonth().getDisplayName(TextStyle.SHORT, PT_BR);
    }
}
