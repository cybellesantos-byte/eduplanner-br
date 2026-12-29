package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.AnotacaoResponse;
import br.com.sistemaacademico.dto.DisciplinaResponse;
import br.com.sistemaacademico.dto.EventoResponse;
import br.com.sistemaacademico.dto.MetaDeQuantidadeResponse;
import br.com.sistemaacademico.dto.RespostaDeBusca;
import br.com.sistemaacademico.dto.ResultadoDeBusca;
import br.com.sistemaacademico.dto.TarefaResponse;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A busca do topo: procura o termo nos textos de tarefas, disciplinas, eventos, anotações
 * e metas DA PRÓPRIA PESSOA. Não diferencia maiúsculas nem acentos ("calculo" acha "Cálculo").
 *
 * Os dados vêm dos serviços de cada tela, que já só devolvem o que é da pessoa.
 */
public class BuscaService {

    public static final int MINIMO_DE_LETRAS = 2;
    public static final int MAXIMO_DE_LETRAS = 100;
    static final int MAXIMO_POR_GRUPO = 20;

    private final TarefaService tarefaService;
    private final DisciplinaService disciplinaService;
    private final EventoService eventoService;
    private final AnotacaoService anotacaoService;
    private final MetaDeQuantidadeService metaService;

    public BuscaService(
            TarefaService tarefaService,
            DisciplinaService disciplinaService,
            EventoService eventoService,
            AnotacaoService anotacaoService,
            MetaDeQuantidadeService metaService
    ) {
        this.tarefaService = tarefaService;
        this.disciplinaService = disciplinaService;
        this.eventoService = eventoService;
        this.anotacaoService = anotacaoService;
        this.metaService = metaService;
    }

    public RespostaDeBusca buscar(Long usuarioId, String termoDigitado) {
        String termo = termoDigitado == null ? "" : termoDigitado.trim();
        Map<String, List<ResultadoDeBusca>> grupos = new LinkedHashMap<>();

        if (termo.length() < MINIMO_DE_LETRAS) {
            return new RespostaDeBusca(termo,
                    "Digite pelo menos " + MINIMO_DE_LETRAS + " letras para buscar.", grupos);
        }

        if (termo.length() > MAXIMO_DE_LETRAS) {
            termo = termo.substring(0, MAXIMO_DE_LETRAS);
        }

        String chave = normalizar(termo);

        List<ResultadoDeBusca> tarefas = new ArrayList<>();
        for (TarefaResponse t : tarefaService.listarPorUsuario(usuarioId)) {
            if (casa(chave, t.getTitulo(), t.getDescricao())) {
                tarefas.add(new ResultadoDeBusca(t.getTitulo(), resumo(t.getDescricao()), "/tarefas"));
            }
        }
        adicionar(grupos, "Tarefas", tarefas);

        List<ResultadoDeBusca> disciplinas = new ArrayList<>();
        for (DisciplinaResponse d : disciplinaService.listarPorUsuario(usuarioId)) {
            if (casa(chave, d.getNome(), d.getProfessor())) {
                disciplinas.add(new ResultadoDeBusca(d.getNome(), d.getProfessor(), "/disciplinas"));
            }
        }
        adicionar(grupos, "Disciplinas", disciplinas);

        List<ResultadoDeBusca> eventos = new ArrayList<>();
        for (EventoResponse e : eventoService.listarPorUsuario(usuarioId)) {
            if (casa(chave, e.getTitulo(), e.getDescricao())) {
                eventos.add(new ResultadoDeBusca(e.getTitulo(), resumo(e.getDescricao()), e.enderecoNoPlanejamento()));
            }
        }
        adicionar(grupos, "Eventos", eventos);

        List<ResultadoDeBusca> anotacoes = new ArrayList<>();
        for (AnotacaoResponse a : anotacaoService.listarPorUsuario(usuarioId)) {
            if (casa(chave, a.getTitulo(), a.getConteudo())) {
                anotacoes.add(new ResultadoDeBusca(a.getTitulo(), resumo(a.getConteudo()), "/anotacoes"));
            }
        }
        adicionar(grupos, "Anotações", anotacoes);

        List<ResultadoDeBusca> metas = new ArrayList<>();
        for (MetaDeQuantidadeResponse m : metaService.listarPorUsuario(usuarioId)) {
            if (casa(chave, m.titulo(), m.unidade())) {
                metas.add(new ResultadoDeBusca(m.titulo(), m.progressoTexto(), "/metas"));
            }
        }
        adicionar(grupos, "Metas", metas);

        return new RespostaDeBusca(termo, null, grupos);
    }

    private static void adicionar(Map<String, List<ResultadoDeBusca>> grupos, String nome, List<ResultadoDeBusca> itens) {
        if (itens.isEmpty()) {
            return;
        }

        grupos.put(nome, itens.size() > MAXIMO_POR_GRUPO ? itens.subList(0, MAXIMO_POR_GRUPO) : itens);
    }

    private static boolean casa(String chave, String... textos) {
        for (String texto : textos) {
            if (texto != null && normalizar(texto).contains(chave)) {
                return true;
            }
        }

        return false;
    }

    /** Minúsculas e sem acento: "Cálculo" vira "calculo". */
    static String normalizar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT);
    }

    private static String resumo(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }

        String limpo = texto.trim().replaceAll("\\s+", " ");
        return limpo.length() > 90 ? limpo.substring(0, 90) + "…" : limpo;
    }
}
