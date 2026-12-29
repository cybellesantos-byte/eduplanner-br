package br.com.sistemaacademico.dto;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * A tela de anotações dividida em cadernos: "Todas", um por disciplina e "Soltas" (sem disciplina).
 *
 * @param cadernos     a lista da lateral, já com a quantidade de cada um
 * @param aberto       a chave do caderno aberto: "todas", "soltas" ou o número da disciplina
 * @param nome         o nome do caderno aberto
 * @param disciplinaId a disciplina do caderno aberto (nulo em "todas" e "soltas")
 * @param busca        o texto procurado (vazio = sem busca)
 * @param anotacoes    o que aparece: as do caderno aberto que combinam com a busca (só as primeiras, até o limite)
 * @param ocultas      quantas combinam mas ainda não aparecem ("mostrar mais")
 * @param limite       quantas aparecem agora
 */
public record CadernosDeAnotacoes(List<Caderno> cadernos, String aberto, String nome, Long disciplinaId,
                                  String busca, List<Item> anotacoes, int ocultas, int limite) {

    public static final String TODAS = "todas";
    public static final String SOLTAS = "soltas";

    /** Quantas cores de caderno existem no appPages.css (cor-0 a cor-5). */
    private static final int CORES = 6;

    public record Caderno(String chave, String nome, long quantidade, String cor) {
    }

    /** Uma anotação, o nome do caderno em que ela está e a cor dele. */
    public record Item(AnotacaoResponse anotacao, String caderno, String cor) {
    }

    public static CadernosDeAnotacoes montar(List<AnotacaoResponse> anotacoes, List<DisciplinaResponse> disciplinas,
                                             String pedido, String busca) {
        return montar(anotacoes, disciplinas, pedido, busca, Integer.MAX_VALUE);
    }

    public static CadernosDeAnotacoes montar(List<AnotacaoResponse> anotacoes, List<DisciplinaResponse> disciplinas,
                                             String pedido, String busca, int limite) {
        List<Caderno> cadernos = new ArrayList<>();
        cadernos.add(new Caderno(TODAS, "Todas", anotacoes.size(), "cor-neutra"));

        // A cor segue a ordem de cadastro: as seis primeiras matérias nunca repetem.
        List<Long> porCadastro = disciplinas.stream().map(DisciplinaResponse::getId).sorted().toList();

        for (DisciplinaResponse disciplina : disciplinas) {
            cadernos.add(new Caderno(String.valueOf(disciplina.getId()), disciplina.getNome(),
                    anotacoes.stream().filter(a -> Objects.equals(a.getDisciplinaId(), disciplina.getId())).count(),
                    // A cor que a pessoa escolheu; sem escolha, a automática.
                    "cor-" + (disciplina.getCor() != null
                            ? disciplina.getCor()
                            : porCadastro.indexOf(disciplina.getId()) % CORES)));
        }

        cadernos.add(new Caderno(SOLTAS, "Soltas",
                anotacoes.stream().filter(a -> a.getDisciplinaId() == null).count(), "cor-neutra"));

        // Pedido que não existe (ou disciplina de outra pessoa) cai em "Todas".
        Caderno aberto = cadernos.stream().filter(c -> c.chave().equals(pedido)).findFirst().orElse(cadernos.get(0));
        Long disciplinaId = aberto.chave().equals(TODAS) || aberto.chave().equals(SOLTAS)
                ? null
                : Long.valueOf(aberto.chave());

        String texto = busca == null ? "" : busca.strip();
        String procurado = simplificar(texto);

        List<Item> itens = anotacoes.stream()
                .filter(a -> aberto.chave().equals(TODAS)
                        || Objects.equals(a.getDisciplinaId(), disciplinaId))
                .filter(a -> procurado.isEmpty()
                        || simplificar(a.getTitulo() + " " + a.getConteudo()).contains(procurado))
                .map(a -> {
                    Caderno dono = cadernoDe(cadernos, a.getDisciplinaId());
                    return new Item(a, dono.nome(), dono.cor());
                })
                .toList();

        List<Item> visiveis = itens.size() > limite ? itens.subList(0, limite) : itens;

        return new CadernosDeAnotacoes(cadernos, aberto.chave(), aberto.nome(), disciplinaId, texto, visiveis,
                itens.size() - visiveis.size(), limite);
    }

    private static Caderno cadernoDe(List<Caderno> cadernos, Long disciplinaId) {
        String chave = disciplinaId == null ? SOLTAS : String.valueOf(disciplinaId);

        // A última da lista é "Soltas": vale também para uma disciplina que não veio.
        return cadernos.stream().filter(c -> c.chave().equals(chave)).findFirst()
                .orElse(cadernos.get(cadernos.size() - 1));
    }

    /** Sem acento e em minúsculas: "calculo" acha "Cálculo". */
    private static String simplificar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }
}
