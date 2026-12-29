package br.com.sistemaacademico.dto;

/**
 * O que aconteceu ao copiar a semana anterior: quantas atividades foram copiadas e por que as outras não foram.
 *
 * @param origemVazia       a semana anterior não tinha nenhuma atividade
 * @param copiadas          atividades criadas na semana de agora
 * @param puladasPorPassado dias que já passaram (o sistema não aceita atividade em dia passado)
 * @param jaExistiam        já havia uma igual (mesmo dia, título, disciplina e horário): não duplica
 */
public record ResultadoDaCopia(boolean origemVazia, int copiadas, int puladasPorPassado, int jaExistiam) {

    /** A frase que a tela mostra, ex.: "6 atividades copiadas. 2 puladas porque o dia já passou." */
    public String getMensagem() {
        if (origemVazia) {
            return "A semana anterior não tem nenhuma atividade para copiar.";
        }

        StringBuilder texto = new StringBuilder();

        if (copiadas == 0) {
            texto.append("Nenhuma atividade copiada.");
        } else {
            texto.append(copiadas == 1 ? "1 atividade copiada." : copiadas + " atividades copiadas.");
        }

        if (puladasPorPassado > 0) {
            texto.append(puladasPorPassado == 1
                    ? " 1 pulada porque o dia já passou."
                    : " " + puladasPorPassado + " puladas porque o dia já passou.");
        }

        if (jaExistiam > 0) {
            texto.append(jaExistiam == 1
                    ? " 1 já existia e não foi repetida."
                    : " " + jaExistiam + " já existiam e não foram repetidas.");
        }

        return texto.toString();
    }
}
