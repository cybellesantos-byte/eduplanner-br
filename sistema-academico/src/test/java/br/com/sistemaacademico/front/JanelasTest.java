package br.com.sistemaacademico.front;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Janela de confirmação ao excluir: o JavaScript, o CSS e os formulários têm de
 * existir juntos. Um formulário de excluir sem data-confirmar apagaria com um clique.
 */
@DisplayName("Janela de confirmação: todo botão de excluir pede confirmação")
class JanelasTest {

    private static final Path RECURSOS = Path.of("src", "main", "resources");
    private static final Path TEMPLATES = RECURSOS.resolve("templates");

    private static final List<String> TELAS_COM_EXCLUIR = List.of(
            "disciplinas", "tarefas", "planejamento", "anotacoes", "metas"
    );

    private static String ler(Path arquivo) throws IOException {
        return Files.readString(arquivo, StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("As cinco telas com exclusão carregam o janelas.js")
    void telasCarregamOJs() throws IOException {
        for (String tela : TELAS_COM_EXCLUIR) {
            assertTrue(ler(TEMPLATES.resolve(tela + ".html")).contains("/js/janelas.js"),
                    tela + " não carrega o janelas.js (excluiria sem perguntar)");
        }
    }

    @Test
    @DisplayName("Todo formulário que exclui tem data-confirmar com o nome do item")
    void todoExcluirPedeConfirmacao() throws IOException {
        Pattern form = Pattern.compile("<form[^>]*?th:action=\"@\\{/(\\w+(?:/(?:tempo|quantidade))?)/\\{id\\}/excluir[^>]*>", Pattern.DOTALL);
        List<String> semConfirmacao = new ArrayList<>();
        int total = 0;

        for (String tela : TELAS_COM_EXCLUIR) {
            Matcher m = form.matcher(ler(TEMPLATES.resolve(tela + ".html")));
            while (m.find()) {
                total++;
                if (!m.group().contains("data-confirmar=")) {
                    semConfirmacao.add(tela + ": " + m.group(1));
                }
            }
        }

        assertEquals(6, total, "deveria haver 6 formulários de excluir (um por tela, e dois em Metas: tempo e quantidade)");
        assertTrue(semConfirmacao.isEmpty(), "excluem sem confirmar: " + semConfirmacao);
    }

    @Test
    @DisplayName("O janelas.js usa o <dialog> nativo, escreve o texto com textContent e tem plano B sem <dialog>")
    void jsEhSeguroEComPlanoB() throws IOException {
        String js = ler(RECURSOS.resolve("static").resolve("js").resolve("janelas.js"));

        assertTrue(js.contains("showModal()"), "deveria usar o <dialog> nativo");
        assertTrue(js.contains("textContent = mensagem"), "o texto do item deve entrar com textContent, nunca como HTML");
        assertTrue(js.contains("window.confirm"), "sem <dialog>, o plano B é o confirm() do navegador");
        assertTrue(!js.contains("innerHTML = mensagem") && !js.contains("innerHTML += "),
                "a mensagem não pode entrar como HTML");
    }

    @Test
    @DisplayName("O CSS da janela existe, com o fundo escurecido e botões empilhados no celular")
    void cssDaJanela() throws IOException {
        String css = ler(RECURSOS.resolve("static").resolve("css").resolve("appPages.css"));

        assertTrue(css.contains(".janela {") && css.contains(".janela::backdrop"));
        assertTrue(Pattern.compile("\\.janela\\s*\\{[^}]*margin:\\s*auto;").matcher(css).find(),
                "sem margin: auto a janela fica colada no canto (o CSS global zera as margens)");
        assertTrue(Pattern.compile("@media \\(max-width: 480px\\)\\s*\\{\\s*\\.janela__acoes\\s*\\{\\s*flex-direction:\\s*column-reverse;")
                .matcher(css).find(), "no celular os botões da janela devem ficar um sobre o outro");
    }

    @Test
    @DisplayName("Edição de tarefa: botão, janela com formulário e JS que preenche com .value (nunca como HTML)")
    void edicaoDeTarefaEstaLigada() throws IOException {
        String tela = ler(TEMPLATES.resolve("tarefas.html"));
        String js = ler(RECURSOS.resolve("static").resolve("js").resolve("janelas.js"));

        assertTrue(tela.contains("data-editar=\"janelaEditarTarefa\"") && tela.contains("id=\"janelaEditarTarefa\""));
        for (String campo : List.of("titulo", "dataEntrega", "prioridade", "status", "disciplinaId", "descricao")) {
            assertTrue(tela.contains("name=\"" + campo + "\""), "a janela de edição não tem o campo " + campo);
        }

        assertTrue(js.contains("campo.value = valor"), "os campos devem ser preenchidos com .value");
        assertTrue(js.contains("form.reset()"), "sem reset, um campo vazio herdaria o valor da edição anterior");
        assertTrue(js.contains("form.action = botao.dataset.acao"));
    }

    @Test
    @DisplayName("Campo ESCONDIDO volta ao valor original a cada abertura (reset() não faz isso por ele)")
    void jsRestauraCamposEscondidos() throws IOException {
        String js = ler(RECURSOS.resolve("static").resolve("js").resolve("janelas.js"));

        // Sem isso, "Nova atividade" herdava o tarefaId da última vez que o "Planejar" abriu a mesma janela.
        assertTrue(js.contains("input[type=\"hidden\"]"), "o JS precisa tratar os campos escondidos");
        assertTrue(js.contains("oculto.dataset.padrao = oculto.value"), "guarda o valor original na primeira vez");
        assertTrue(js.contains("oculto.value = oculto.dataset.padrao"), "devolve o valor original a cada abertura");

        // e a devolução acontece DEPOIS do reset() e ANTES de preencher os campos do botão
        int reset = js.indexOf("form.reset()");
        int devolve = js.indexOf("oculto.value = oculto.dataset.padrao");
        int preenche = js.indexOf("campo.value = valor");
        assertTrue(reset < devolve && devolve < preenche, "a ordem importa: reset, devolver os escondidos, preencher");

        // as janelas que recebem tarefaId escondido existem nas duas telas
        assertTrue(ler(TEMPLATES.resolve("planejamento.html")).contains("<input type=\"hidden\" name=\"tarefaId\">"));
        assertTrue(ler(TEMPLATES.resolve("tarefas.html")).contains("<input type=\"hidden\" name=\"tarefaId\">"));
    }

    @Test
    @DisplayName("As quatro telas restantes têm botão Editar, janela com formulário e os campos certos")
    void edicaoDasDemaisTelas() throws IOException {
        String[][] telas = {
                {"disciplinas", "janelaEditarDisciplina", "nome,professor,cargaHoraria,totalAulas,status,media"},
                {"metas", "janelaMetaDeTempo", "disciplinaId,horas"},
                {"metas", "janelaMetaDeQuantidade", "titulo,unidade,alvo,prazo,disciplinaId"},
                {"planejamento", "janelaEvento", "titulo,descricao,categoria,dataEvento"},
                {"anotacoes", "janelaEditarAnotacao", "titulo,conteudo,disciplinaId"}
        };
        for (String[] t : telas) {
            String html = ler(TEMPLATES.resolve(t[0] + ".html"));
            assertTrue(html.contains("data-editar=\"" + t[1] + "\"") && html.contains("id=\"" + t[1] + "\""), t[0]);
            assertTrue(html.contains("/js/appPages.js") && html.contains("/js/janelas.js"), t[0] + " sem os scripts");
            for (String campo : t[2].split(",")) {
                assertTrue(html.contains("name=\"" + campo + "\""), t[0] + " sem o campo " + campo);
            }
        }
    }

    @Test
    @DisplayName("Todo botão de adicionar abre a janela (e não expande um formulário na página)")
    void adicionarUsaAJanela() throws IOException {
        String[][] telas = {
                {"tarefas", "janelaEditarTarefa", "/tarefas", "Nova tarefa"},
                {"disciplinas", "janelaEditarDisciplina", "/disciplinas", "Nova disciplina"},
                {"metas", "janelaMetaDeTempo", "/metas/tempo", "Nova meta de tempo"},
                {"metas", "janelaMetaDeQuantidade", "/metas/quantidade", "Nova meta de quantidade"},
                {"anotacoes", "janelaEditarAnotacao", "/anotacoes", "Nova anotação"}
        };
        for (String[] t : telas) {
            String html = ler(TEMPLATES.resolve(t[0] + ".html"));

            assertTrue(!html.contains("<details"), t[0] + " ainda expande um formulário na página");
            assertTrue(html.contains("data-editar=\"" + t[1] + "\"\n                            data-acao=\"" + t[2] + "\"")
                            || html.contains("data-editar=\"" + t[1] + "\"\r\n                            data-acao=\"" + t[2] + "\""),
                    t[0] + ": o botão de adicionar deveria abrir a janela apontando para " + t[2]);
            assertTrue(html.contains("data-janela-titulo=\"" + t[3] + "\""), t[0] + " sem título da janela de adicionar");
            assertTrue(html.contains("data-janela-botao="), t[0] + " sem texto do botão de salvar");
            assertTrue(html.contains("data-rotulo-salvar"), t[0] + ": a janela não deixa trocar o texto do botão");
        }
    }

    @Test
    @DisplayName("O JS troca título e botão da janela conforme o botão que a abriu, e volta ao padrão")
    void jsTrocaTituloEBotao() throws IOException {
        String js = ler(RECURSOS.resolve("static").resolve("js").resolve("janelas.js"));

        assertTrue(js.contains("botao.dataset.janelaTitulo || titulo.dataset.padrao"));
        assertTrue(js.contains("botao.dataset.janelaBotao || rotulo.dataset.padrao"));
    }
}
