package br.com.sistemaacademico.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Um semestre encerrado e as disciplinas que ficaram nele, para a tela de Histórico. */
public record SemestreArquivado(
        Long id,
        String nome,
        LocalDate encerradoEm,
        List<Materia> materias
) {

    public record Materia(
            Long id,
            String nome,
            String professor,
            BigDecimal media,
            int faltas,
            Integer faltasPermitidas,
            boolean concluida
    ) {

        /** A média como na lista de Disciplinas ("7,25"); sem nota, um traço. */
        public String mediaTexto() {
            return media == null ? "\u2014" : DisciplinaResponse.formatarNota(media);
        }

        /** "6 de 7 permitidas"; sem limite informado, só "1 falta" / "2 faltas". */
        public String faltasTexto() {
            if (faltasPermitidas == null) {
                return faltas + (faltas == 1 ? " falta" : " faltas");
            }
            return faltas + " de " + faltasPermitidas + " permitidas";
        }
    }
}
