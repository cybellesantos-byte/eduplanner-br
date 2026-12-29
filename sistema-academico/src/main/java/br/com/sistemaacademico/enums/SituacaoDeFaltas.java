package br.com.sistemaacademico.enums;

/**
 * Como estão as faltas de uma disciplina em relação ao limite que a PESSOA informou
 * (cada instituição tem a sua regra, então o sistema não inventa um limite).
 */
public enum SituacaoDeFaltas {

    /** A pessoa não informou o limite: não há o que acompanhar. */
    SEM_LIMITE("Sem limite informado", "sem-limite"),

    OK("Dentro do limite", "ok"),

    /** Já usou 80% ou mais das faltas permitidas. */
    ATENCAO("Atenção: perto do limite", "atencao"),

    /** Usou todas as faltas permitidas: mais uma passa do limite. */
    NO_LIMITE("No limite", "limite"),

    EXCEDIDO("Acima do limite", "excedido");

    private final String texto;
    private final String classe;

    SituacaoDeFaltas(String texto, String classe) {
        this.texto = texto;
        this.classe = classe;
    }

    public String texto() {
        return texto;
    }

    /** Sufixo da classe CSS da tela (faltas--ok, faltas--atencao...). */
    public String classe() {
        return classe;
    }

    public static SituacaoDeFaltas de(int faltas, Integer permitidas) {
        if (permitidas == null) {
            return SEM_LIMITE;
        }

        if (faltas > permitidas) {
            return EXCEDIDO;
        }

        if (faltas == permitidas) {
            return NO_LIMITE;
        }

        return faltas * 100 >= permitidas * 80 ? ATENCAO : OK;
    }
}
