package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.AnotacaoResponse;
import br.com.sistemaacademico.dto.CadernosDeAnotacoes;
import br.com.sistemaacademico.dto.DisciplinaResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Anotações separadas em cadernos")
class CadernosDeAnotacoesTest {

    private static DisciplinaResponse disciplina(long id, String nome) {
        DisciplinaResponse d = mock(DisciplinaResponse.class);
        when(d.getId()).thenReturn(id);
        when(d.getNome()).thenReturn(nome);
        when(d.getCor()).thenReturn(null);
        return d;
    }

    private final List<DisciplinaResponse> disciplinas = List.of(disciplina(1, "Cálculo"), disciplina(2, "Banco"));

    private final List<AnotacaoResponse> anotacoes = List.of(
            new AnotacaoResponse(1L, "Derivadas", "Regra da cadeia", 1L),
            new AnotacaoResponse(2L, "Normalização", "Formas normais", 2L),
            new AnotacaoResponse(3L, "Comprar caderno", "Na papelaria", null));

    private CadernosDeAnotacoes montar(String caderno, String busca) {
        return CadernosDeAnotacoes.montar(anotacoes, disciplinas, caderno, busca);
    }

    private static List<Long> ids(CadernosDeAnotacoes tela) {
        return tela.anotacoes().stream().map(i -> i.anotacao().getId()).toList();
    }

    @Test
    @DisplayName("Com limite, só as primeiras aparecem, o resto vira 'ocultas' e os totais dos cadernos continuam inteiros")
    void limiteDeItens() {
        var tela = CadernosDeAnotacoes.montar(anotacoes, disciplinas, null, null, 2);

        assertEquals(List.of(1L, 2L), ids(tela));
        assertEquals(1, tela.ocultas());
        assertEquals(2, tela.limite());
        assertEquals(3L, tela.cadernos().get(0).quantidade());
        assertEquals(0, CadernosDeAnotacoes.montar(anotacoes, disciplinas, null, null, 3).ocultas());
    }

    @Test
    @DisplayName("Um caderno por disciplina, mais Todas e Soltas, com as quantidades")
    void listaDeCadernos() {
        var cadernos = montar(null, null).cadernos();

        assertEquals(List.of("Todas", "Cálculo", "Banco", "Soltas"),
                cadernos.stream().map(CadernosDeAnotacoes.Caderno::nome).toList());
        assertEquals(List.of(3L, 1L, 1L, 1L),
                cadernos.stream().map(CadernosDeAnotacoes.Caderno::quantidade).toList());
    }

    @Test
    @DisplayName("Vale a cor escolhida; sem escolha, a automática pela ordem de cadastro")
    void cores() {
        DisciplinaResponse escolhida = disciplina(2, "Banco");
        when(escolhida.getCor()).thenReturn(4);

        var cadernos = CadernosDeAnotacoes
                .montar(anotacoes, List.of(disciplina(1, "Cálculo"), escolhida), null, null)
                .cadernos();

        assertEquals(List.of("cor-neutra", "cor-0", "cor-4", "cor-neutra"),
                cadernos.stream().map(CadernosDeAnotacoes.Caderno::cor).toList());
    }

    @Test
    @DisplayName("Cada caderno mostra só o que é dele")
    void filtraPorCaderno() {
        assertEquals(List.of(1L), ids(montar("1", null)));
        assertEquals(1L, montar("1", null).disciplinaId());
        assertEquals(List.of(3L), ids(montar("soltas", null)));
        assertEquals(List.of(1L, 2L, 3L), ids(montar("todas", null)));
    }

    @Test
    @DisplayName("Caderno que não existe (ou de outra pessoa) abre Todas")
    void cadernoDesconhecido() {
        assertEquals("todas", montar("999", null).aberto());
        assertEquals("todas", montar("abc", null).aberto());
    }

    @Test
    @DisplayName("A busca ignora acento e maiúscula, olha título e texto, e fica dentro do caderno")
    void busca() {
        assertEquals(List.of(2L), ids(montar("todas", "NORMALIZACAO")));
        assertEquals(List.of(1L), ids(montar("todas", "cadeia")));
        assertEquals(List.of(), ids(montar("1", "normal")));
    }
}
