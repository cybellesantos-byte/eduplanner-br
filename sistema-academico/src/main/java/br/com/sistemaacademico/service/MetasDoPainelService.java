package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.MetaDeQuantidadeResponse;
import br.com.sistemaacademico.dto.MetaDeTempoResponse;
import br.com.sistemaacademico.dto.MetasDoPainel;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Junta as metas de tempo e de quantidade e escolhe as que o painel mostra. */
public class MetasDoPainelService {

    static final int QUANTAS = 3;

    private final MetaDeTempoService metasDeTempo;
    private final MetaDeQuantidadeService metasDeQuantidade;

    public MetasDoPainelService(MetaDeTempoService metasDeTempo, MetaDeQuantidadeService metasDeQuantidade) {
        this.metasDeTempo = metasDeTempo;
        this.metasDeQuantidade = metasDeQuantidade;
    }

    /** Ordem: atrasadas, depois com prazo (o mais próximo antes), as de tempo da semana e as sem prazo. */
    public MetasDoPainel de(Long usuarioId) {
        List<MetaDeTempoResponse> tempo = metasDeTempo.daSemana(usuarioId);
        List<MetaDeQuantidadeResponse> quantidade = metasDeQuantidade.listarPorUsuario(usuarioId);

        List<MetaDeQuantidadeResponse> pendentes = quantidade.stream().filter(q -> !q.cumprida()).toList();

        List<MetasDoPainel.Item> itens = new ArrayList<>();

        pendentes.stream()
                .filter(q -> q.prazo() != null)
                // quem está atrasada tem o prazo mais antigo: ordenar pelo prazo já a põe na frente
                .sorted(Comparator.comparing(MetaDeQuantidadeResponse::prazo))
                .forEach(q -> itens.add(item(q)));

        tempo.stream()
                .filter(t -> !t.cumprida())
                .forEach(t -> itens.add(new MetasDoPainel.Item(
                        t.nome(),
                        t.estudadoTexto() + " de " + t.metaTexto() + " nesta semana",
                        t.faltaTexto(),
                        t.percentual(),
                        false)));

        pendentes.stream()
                .filter(q -> q.prazo() == null)
                .forEach(q -> itens.add(item(q)));

        return new MetasDoPainel(
                itens.stream().limit(QUANTAS).toList(),
                !tempo.isEmpty() || !quantidade.isEmpty());
    }

    private static MetasDoPainel.Item item(MetaDeQuantidadeResponse q) {
        LocalDate prazo = q.prazo();
        String quando = prazo == null ? "" : (q.atrasada() ? " · atrasada, era até " : " · até ") + q.prazoTexto();

        return new MetasDoPainel.Item(
                q.titulo(), q.progressoTexto() + quando, q.faltaTexto(), q.percentual(), q.atrasada());
    }
}
