package br.com.sistemaacademico.front;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Confere as ligações da tela de Planejamento que só quebram "de verdade" no navegador:
 * o botão que abre a janela, os campos que o janelas.js preenche e os arquivos carregados.
 */
@DisplayName("Tela de Planejamento (ligações entre botões, janela, campos e arquivos)")
class PlanejamentoFrontTest {

    private static String ler(String caminho) throws IOException {
        try (InputStream in = PlanejamentoFrontTest.class.getResourceAsStream(caminho)) {
            assertNotNull(in, "arquivo não encontrado: " + caminho);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    @DisplayName("Carrega os estilos e scripts certos, e cada um existe")
    void arquivosCarregados() throws IOException {
        String html = ler("/templates/planejamento.html");

        for (String arquivo : new String[]{"/css/planejamento.css", "/js/planejamento.js", "/js/janelas.js",
                "/js/sino.js", "/js/appPages.js", "/css/avisos.css"}) {
            assertTrue(html.contains("@{" + arquivo + "}"), "a tela não carrega " + arquivo);
            ler("/static" + arquivo);
        }
    }

    @Test
    @DisplayName("Cada atividade pendente leva ao Cronômetro e mostra o tempo já estudado")
    void comecarAEstudar() throws IOException {
        String html = ler("/templates/planejamento.html");
        String css = ler("/static/css/planejamento.css");

        assertTrue(html.contains("/cronometro(atividade=${a.id})"), "falta o link para o Cronômetro com a atividade");
        assertTrue(html.contains("Começar a estudar"));
        assertTrue(html.contains("th:unless=\"${a.concluida}\""), "atividade concluída não deve ter o botão");
        assertTrue(html.contains("a.estudadoTexto"), "falta mostrar o tempo estudado");
        assertTrue(css.contains(".plan-estudar") && css.contains(".plan-estudou"));
    }

    @Test
    @DisplayName("Tarefas e Planejamento se ligam: botão Planejar, janela, prazos no dia e a tarefa de cada atividade")
    void tarefasLigadasAoPlanejamento() throws IOException {
        String tarefas = ler("/templates/tarefas.html");
        String plano = ler("/templates/planejamento.html");
        String css = ler("/static/css/planejamento.css");

        // Tarefas: o botão abre a janela certa, que envia para a criação de atividade já com a tarefa
        assertTrue(tarefas.contains("data-editar=\"janelaPlanejarTarefa\"") && tarefas.contains("id=\"janelaPlanejarTarefa\""));
        assertTrue(tarefas.contains("data-acao=\"/planejamento/atividades\"") && tarefas.contains("action=\"/planejamento/atividades\""));
        assertTrue(tarefas.contains("name=\"tarefaId\"") && tarefas.contains("data-campo-tarefa-id"));
        assertTrue(tarefas.contains("th:min=\"${hoje}\""), "a janela não deixa escolher dia que já passou");
        assertTrue(tarefas.contains("planejadas.get(tarefa.id)"), "falta mostrar 'Planejada para'");

        // Planejamento: prazos do dia, o botão Planejar do prazo, o marcador na faixa e a tarefa na atividade
        for (String ponto : new String[]{"plan-prazos", "diaSelecionado.prazos", "p.jaPlanejada", "plan-dia__prazo",
                "d.totalPrazos", "a.daTarefa", "a.tarefaPrazoTexto", "data-campo-tarefa-id"}) {
            assertTrue(plano.contains(ponto), "o Planejamento não tem " + ponto);
        }
        assertTrue(plano.contains("<input type=\"hidden\" name=\"tarefaId\">"), "a janela de atividade precisa do campo tarefaId");

        for (String classe : new String[]{".plan-prazos", ".plan-prazo", ".plan-dia__prazo", ".plan-prazo__atraso", ".plan-tarefa"}) {
            assertTrue(css.contains(classe), "o estilo não tem " + classe);
        }
    }

    @Test
    @DisplayName("O dashboard tem menu próprio: precisa trazer o item Planejamento também")
    void dashboardTemOItemPlanejamento() throws IOException {
        String dashboard = ler("/templates/dashboard.html");

        assertTrue(dashboard.contains("href=\"/planejamento\""), "o menu do dashboard esqueceu o Planejamento");
        assertTrue(dashboard.contains("<span>Planejamento</span>"));
    }

    @Test
    @DisplayName("Todo botão que edita aponta para a janela que existe, e o menu tem o item Planejamento")
    void botoesApontamParaAJanela() throws IOException {
        String html = ler("/templates/planejamento.html");

        Matcher m = Pattern.compile("data-editar=\"([^\"]+)\"").matcher(html);
        int botoes = 0;
        while (m.find()) {
            botoes++;
            assertTrue(html.contains("id=\"" + m.group(1) + "\""), "janela inexistente: " + m.group(1));
        }
        assertTrue(botoes >= 2, "falta o botão de editar e o de adicionar");

        String menu = ler("/templates/fragmentos/app.html");
        assertTrue(menu.contains("href=\"/planejamento\"") && menu.contains("ativo == 'planejamento'"));
    }

    @Test
    @DisplayName("Cada data-campo-* dos botões tem um campo de mesmo nome na janela")
    void camposDaJanela() throws IOException {
        String html = ler("/templates/planejamento.html");

        Matcher m = Pattern.compile("data-campo-([a-z-]+)=").matcher(html);
        int achados = 0;
        while (m.find()) {
            achados++;
            // data-campo-hora-inicio -> horaInicio (é o que o janelas.js procura em form.elements)
            String[] partes = m.group(1).split("-");
            StringBuilder nome = new StringBuilder(partes[0]);
            for (int i = 1; i < partes.length; i++) {
                nome.append(Character.toUpperCase(partes[i].charAt(0))).append(partes[i].substring(1));
            }
            assertTrue(html.contains("name=\"" + nome + "\""), "a janela não tem o campo " + nome);
        }
        assertTrue(achados >= 5);
    }

    @Test
    @DisplayName("O script de marcar como feita e o estilo usam as mesmas classes e atributos da tela")
    void scriptEEstiloCombinam() throws IOException {
        String html = ler("/templates/planejamento.html");
        String js = ler("/static/js/planejamento.js");
        String css = ler("/static/css/planejamento.css");

        for (String ponto : new String[]{"plan-marca", "plan-atividade--feita", "data-dia-feitas", "data-dia-total",
                "data-semana-feitas", "data-semana-total", "data-semana-barra"}) {
            assertTrue(js.contains(ponto), "o script não usa " + ponto);
        }
        for (String classe : new String[]{"plan-dia", "plan-dia--selecionado", "plan-atividade--feita", "plan-marca__botao",
                "plan-etiqueta", "plan-adicionar", "barra"}) {
            assertTrue(css.contains("." + classe), "o estilo não tem ." + classe);
        }
        // Parte B: etapas (marcar sem recarregar), setas e botão de copiar
        for (String ponto : new String[]{"plan-etapa__marca", "plan-etapa--feita", "data-etapas-texto"}) {
            assertTrue(js.contains(ponto), "o script não usa " + ponto);
        }
        for (String ponto : new String[]{"data-etapas-texto", "plan-etapa__marca", "plan-etapa-nova", "plan-ordem",
                "plan-copiar", "/planejamento/copiar-semana", "th:open"}) {
            assertTrue(html.contains(ponto), "a tela não tem " + ponto);
        }
        for (String classe : new String[]{"plan-etapas", "plan-etapa--feita", "plan-etapa__botao", "plan-ordem__seta",
                "plan-copiar", "plan-etapa-nova"}) {
            assertTrue(css.contains("." + classe), "o estilo não tem ." + classe);
        }
        assertTrue(html.contains("data-dia=\"${d.dia}\"") || html.contains("data-dia=${d.dia}"),
                "a faixa dos dias precisa de data-dia, que o script usa para atualizar a contagem");
    }
}
