package br.com.sistemaacademico.front;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Mantém o CSS organizado: a paleta mora em UM arquivo (tokens.css) e as telas não
 * voltam a carregar estilos escritos dentro do HTML.
 *
 * Antes, a mesma paleta estava definida 5 vezes, com nomes diferentes, e havia
 * estilos repetidos escritos em cada página (a faixa de erro, por exemplo, 14 vezes).
 */
@DisplayName("CSS organizado: paleta única e sem estilos escritos nas páginas")
class CssOrganizadoTest {

    private static final Path RECURSOS = Path.of("src", "main", "resources");
    private static final Path TEMPLATES = RECURSOS.resolve("templates");
    private static final Path CSS = RECURSOS.resolve("static").resolve("css");
    private static final Path ESTATICOS = RECURSOS.resolve("static");

    private static final List<String> CSS_QUE_USAM_A_PALETA =
            List.of("global.css", "appPages.css", "dashboard.css", "login.css", "recuperar-senha.css", "landing.css");

    // Estilos escritos nas páginas que ainda existem (cada um é pontual). Esta lista só
    // pode ENCOLHER: um estilo novo escrito no HTML faz o teste falhar.
    private static final Set<String> ESTILOS_PONTUAIS_PERMITIDOS = Set.of(
            "position:absolute; right:12px; top:12px;",
            "font-size: 11px;",
            "font-size:15px",
            "max-width: 800px; margin: 0 auto; font-size: 1.1rem;",
            "text-align: center; margin-bottom: 50px;",
            "max-width: 800px;",
            "margin: 15px 0 25px;",
            "font-size: 1.1rem; padding: 15px 35px;",
            "flex:1;",
            "display:flex; align-items:center; gap:10px;",
            "color: inherit; text-decoration: underline;",
            "margin-top: 22px;",
            "display:block;color:#a0929d"
    );

    // Tamanhos que vêm dos DADOS: a altura de cada coluna dos gráficos do Tempo de estudo e a altura de cada
    // linha da régua. O número é calculado pelo servidor (0 a 100%), então não cabe num arquivo de estilo (a
    // alternativa seria 101 classes, de altura-0 a altura-100). É o mesmo caso da largura das barras de progresso.
    // Só estes valores EXATOS, e só em th:style: qualquer outro estilo novo continua falhando.
    private static final Set<String> TAMANHOS_DE_GRAFICO = Set.of(
            "'height:' + ${d.planejadoPct} + '%'",
            "'height:' + ${d.estudadoPct} + '%'",
            "'height:' + ${s.planejadoPct} + '%'",
            "'height:' + ${s.estudadoPct} + '%'",
            "'bottom:' + ${m.posicaoPct} + '%'"
    );

    // ------------------------------------------------------------ apoio

    private static String ler(Path arquivo) throws IOException {
        return Files.readString(arquivo, StandardCharsets.UTF_8);
    }

    private static List<Path> arquivos(Path pasta, String sufixo) throws IOException {
        try (Stream<Path> fluxo = Files.list(pasta)) {
            return fluxo.filter(a -> a.getFileName().toString().endsWith(sufixo)).sorted().toList();
        }
    }

    private static String chave(String valor) {
        return valor.toLowerCase().replaceAll("\\s", "").replaceAll("^#fff$", "#ffffff");
    }

    private static String semRaiz(String css) {
        return css.replaceAll("(?s):root\\s*\\{.*?\\}", "");
    }

    private static Map<String, String> tokens() throws IOException {
        Map<String, String> mapa = new HashMap<>();
        // Só o bloco :root (os temas, mais abaixo, redefinem --matiz e não podem sobrescrever o padrão).
        String css = ler(CSS.resolve("tokens.css"));
        int inicio = css.indexOf(":root");
        String raiz = css.substring(inicio, css.indexOf("\n}", inicio));
        Matcher m = Pattern.compile("(?m)^\\s*(--[\\w-]+):\\s*([^;]+);").matcher(raiz);
        while (m.find()) {
            mapa.put(m.group(1), m.group(2).trim());
        }
        return mapa;
    }

    private static final List<String> TEMAS = List.of("ameixa", "azul", "verde-azulado", "terracota", "verde-musgo", "rosa");

    // ------------------------------------------------------------ testes

    @Test
    @DisplayName("tokens.css existe, tem os parâmetros do tema e a cor da marca é calculada a partir deles")
    void tokensExiste() throws IOException {
        Map<String, String> tokens = tokens();

        assertTrue(tokens.size() >= 25, "poucos tokens: " + tokens.size());

        for (String parametro : List.of("--matiz", "--croma-marca", "--croma-tom")) {
            assertTrue(tokens.containsKey(parametro), "falta o parâmetro de tema " + parametro);
        }

        for (String cor : List.of("--cor-primaria", "--cor-destaque", "--cor-apoio", "--cor-fundo")) {
            String valor = tokens.get(cor);
            assertTrue(valor != null && (valor.startsWith("oklch(") || valor.startsWith("light-dark(oklch(")) && valor.contains("var(--matiz)"),
                    cor + " deveria derivar do tema, mas é: " + valor);
        }
    }

    @Test
    @DisplayName("As duas rampas (--tom-* e --marca-*) são calculadas a partir do tema, nunca escritas em hexadecimal")
    void rampasDerivamDoTema() throws IOException {
        List<String> erradas = new ArrayList<>();
        int total = 0;

        for (Map.Entry<String, String> e : tokens().entrySet()) {
            if (!e.getKey().matches("--(tom|marca)-\\d+")) {
                continue;
            }
            total++;
            if (!(e.getValue().startsWith("oklch(") || e.getValue().startsWith("light-dark(oklch(")) || !e.getValue().contains("var(--matiz)")) {
                erradas.add(e.getKey() + ": " + e.getValue());
            }
        }

        assertTrue(total >= 20, "poucos degraus nas rampas: " + total);
        assertTrue(erradas.isEmpty(), "degraus que não seguem o tema: " + erradas);
    }

    @Test
    @DisplayName("Os seis temas existem no CSS, cada um com matiz próprio e bem diferente dos outros")
    void seisTemasNoCss() throws IOException {
        String css = ler(CSS.resolve("tokens.css"));
        Map<String, String> tokens = tokens();
        Map<String, Double> matizes = new HashMap<>();

        for (String tema : TEMAS) {
            // Os números de cada tema ficam num lugar só: os parâmetros --tema-<nome>-* do :root.
            String matiz = tokens.get("--tema-" + tema + "-matiz");
            String marca = tokens.get("--tema-" + tema + "-croma-marca");
            String tom = tokens.get("--tema-" + tema + "-croma-tom");
            assertTrue(matiz != null && marca != null && tom != null,
                    tema + " precisa de --tema-" + tema + "-matiz, -croma-marca e -croma-tom");

            double h = Double.parseDouble(matiz);
            assertTrue(h >= 0 && h < 360, tema + ": matiz fora de 0-360");
            assertTrue(Double.parseDouble(marca) > 0 && Double.parseDouble(tom) > 0, tema + ": croma deve ser positivo");
            matizes.put(tema, h);

            // Os temas que não são o padrão (ameixa) têm um bloco que aponta para esses parâmetros.
            if (!tema.equals("ameixa")) {
                Matcher bloco = Pattern.compile("html\\[data-cor=\"" + tema + "\"\\]\\s*\\{(.*?)\\}", Pattern.DOTALL).matcher(css);
                assertTrue(bloco.find(), "tema sem bloco no CSS: " + tema);
                String corpo = bloco.group(1);
                assertTrue(corpo.contains("--matiz: var(--tema-" + tema + "-matiz)")
                                && corpo.contains("--croma-marca: var(--tema-" + tema + "-croma-marca)")
                                && corpo.contains("--croma-tom: var(--tema-" + tema + "-croma-tom)"),
                        tema + ": o bloco precisa apontar para os parâmetros do próprio tema");
            }
        }

        // O padrão do :root é a ameixa.
        assertEquals("var(--tema-ameixa-matiz)", tokens.get("--matiz"));

        List<String> nomes = new ArrayList<>(matizes.keySet());
        for (int i = 0; i < nomes.size(); i++) {
            for (int j = i + 1; j < nomes.size(); j++) {
                double d = Math.abs(matizes.get(nomes.get(i)) - matizes.get(nomes.get(j)));
                d = Math.min(d, 360 - d);
                assertTrue(d >= 15, nomes.get(i) + " e " + nomes.get(j) + " são parecidos demais (" + d + " graus)");
            }
        }
    }

    @Test
    @DisplayName("Os nomes de tema no CSS são exatamente os do enum CorDoTema (o que o banco aceita)")
    void nomesDoCssIguaisAoEnum() {
        assertEquals(new java.util.TreeSet<>(TEMAS), new java.util.TreeSet<>(br.com.sistemaacademico.enums.CorDoTema.valores()));
    }

    @Test
    @DisplayName("O seletor de cores tem uma amostra para cada tema")
    void amostrasDoSeletor() throws IOException {
        String css = ler(CSS.resolve("escolha-de-cor.css"));
        for (String tema : TEMAS) {
            assertTrue(css.contains("data-cor=\"" + tema + "\"") || css.contains("[data-cor=" + tema + "]"),
                    "sem amostra para " + tema);
        }
    }

    // Cores de SIGNIFICADO que não acompanham o tema (sucesso é verde, erro é vermelho...).
    // A lista só pode encolher: um tom malva novo escrito na mão faz o teste falhar.
    private static final Set<String> CORES_DE_SIGNIFICADO = Set.of(
            "#1f5133", "#67806f", "#6d8878", "#6f8577", "#7a2836", "#7c9a89", "#9a7280", "#9a7b45",
            "#9b5b6a", "#a0aec0", "#a45669", "#a4576a", "#b65d76", "#b7dcc4", "#e5eee8", "#e6efe9",
            "#e6f4ea", "#e8bcc7", "#edf4ef", "#f1e3e8", "#f7edef", "#f8e9ed", "#f8f1e3", "#faecef",
            "#faedf0", "#fbe9ed", "#fffaf1", "#ffffff", "#000000"
    );

    @Test
    @DisplayName("Fora do tokens.css só restam cores de significado (verde, vermelho, dourado); nenhum tom do tema escrito na mão")
    void soCoresDeSignificadoSobram() throws IOException {
        Pattern hex = Pattern.compile("(?<![\\w#&-])#(?:[0-9a-fA-F]{6}|[0-9a-fA-F]{3})(?![\\w-])");
        List<String> novas = new ArrayList<>();

        for (String nome : CSS_QUE_USAM_A_PALETA) {
            Matcher m = hex.matcher(semRaiz(ler(CSS.resolve(nome))));
            while (m.find()) {
                String cor = chave(m.group());
                if (cor.length() == 4) {
                    cor = "#" + cor.charAt(1) + cor.charAt(1) + cor.charAt(2) + cor.charAt(2) + cor.charAt(3) + cor.charAt(3);
                }
                if (!CORES_DE_SIGNIFICADO.contains(cor)) {
                    novas.add(nome + " usa " + m.group() + " (use um token --tom-* ou --marca-*)");
                }
            }
        }

        assertTrue(novas.isEmpty(), "tons escritos na mão: " + novas);
    }

    @Test
    @DisplayName("Nenhuma cor aparece duas vezes em tokens.css (cada valor tem um nome só)")
    void semCoresDuplicadasNosTokens() throws IOException {
        Map<String, String> porValor = new HashMap<>();
        List<String> repetidas = new ArrayList<>();

        for (Map.Entry<String, String> e : tokens().entrySet()) {
            String valor = chave(e.getValue());

            // Só cores contam (os parâmetros do tema, como --croma-tom: 1, podem coincidir).
            if (!(valor.startsWith("#") || valor.startsWith("oklch(") || valor.startsWith("rgb"))) {
                continue;
            }

            if (porValor.containsKey(valor)) {
                repetidas.add(e.getKey() + " e " + porValor.get(valor) + " valem " + e.getValue());
            }
            porValor.put(valor, e.getKey());
        }

        assertTrue(repetidas.isEmpty(), "valores repetidos: " + repetidas);
    }

    @Test
    @DisplayName("Toda tela carrega tokens.css ANTES de qualquer outro CSS")
    void telasCarregamTokensPrimeiro() throws IOException {
        Pattern link = Pattern.compile("<link[^>]*href=\"(?:@\\{)?(/css/[\\w.-]+)");

        for (Path tela : arquivos(TEMPLATES, ".html")) {
            if (tela.getFileName().toString().equals("app.html")) {
                continue;
            }

            Matcher m = link.matcher(ler(tela));
            List<String> css = new ArrayList<>();
            while (m.find()) {
                css.add(m.group(1));
            }

            assertTrue(!css.isEmpty(), tela.getFileName() + " não carrega CSS nenhum");
            assertEquals("/css/tokens.css", css.get(0), tela.getFileName() + " carrega o CSS na ordem: " + css);
        }
    }

    @Test
    @DisplayName("Os CSS não definem cores próprias no :root: só apontam para os tokens")
    void rootSoApontaParaTokens() throws IOException {
        List<String> literais = new ArrayList<>();

        for (String nome : CSS_QUE_USAM_A_PALETA) {
            Matcher raiz = Pattern.compile("(?s):root\\s*\\{(.*?)\\}").matcher(ler(CSS.resolve(nome)));
            if (!raiz.find()) {
                continue;
            }
            Matcher cor = Pattern.compile("--[\\w-]+:\\s*[^;]*(#[0-9a-fA-F]{3,8}\\b|rgba?\\()[^;]*;").matcher(raiz.group(1));
            while (cor.find()) {
                literais.add(nome + ": " + cor.group().trim());
            }
        }

        assertTrue(literais.isEmpty(), "cores definidas fora do tokens.css: " + literais);
    }

    @Test
    @DisplayName("Nenhuma cor da paleta é escrita na mão nas regras (usa var(--...))")
    void coresDaPaletaNaoSaoEscritasNaMao() throws IOException {
        Set<String> coresDaPaleta = new HashSet<>();
        for (String valor : tokens().values()) {
            if (valor.matches("#[0-9a-fA-F]{6}")) {
                coresDaPaleta.add(chave(valor));
            }
        }

        List<String> achadas = new ArrayList<>();
        Pattern hex = Pattern.compile("(?<![\\w#&-])#(?:[0-9a-fA-F]{6}|[0-9a-fA-F]{3})(?![\\w-])");

        for (String nome : CSS_QUE_USAM_A_PALETA) {
            Matcher m = hex.matcher(semRaiz(ler(CSS.resolve(nome))));
            while (m.find()) {
                if (coresDaPaleta.contains(chave(m.group()))) {
                    achadas.add(nome + " usa " + m.group() + " direto");
                }
            }
        }

        assertTrue(achadas.isEmpty(), "use var(--token) no lugar de: " + achadas);
    }

    @Test
    @DisplayName("Todo var(--token) usado existe (nenhum token apagado ou digitado errado)")
    void tokensUsadosExistem() throws IOException {
        // Variáveis definidas em qualquer CSS do projeto (a página inicial, por exemplo,
        // usa as do global.css, que ela também carrega).
        Set<String> definidos = new HashSet<>(tokens().keySet());
        for (Path css : arquivos(CSS, ".css")) {
            Matcher def = Pattern.compile("(--[\\w-]+)\\s*:").matcher(ler(css));
            while (def.find()) {
                definidos.add(def.group(1));
            }
        }

        List<String> faltando = new ArrayList<>();

        for (Path css : arquivos(CSS, ".css")) {
            Matcher uso = Pattern.compile("var\\((--[\\w-]+)").matcher(ler(css));
            while (uso.find()) {
                if (!definidos.contains(uso.group(1))) {
                    faltando.add(css.getFileName() + " usa " + uso.group(1) + " que não existe");
                }
            }
        }
        assertTrue(faltando.isEmpty(), "variáveis inexistentes: " + faltando);
    }

    @Test
    @DisplayName("As telas não escrevem a faixa de erro/sucesso no HTML: usam as classes do CSS")
    void faixasSaoClasses() throws IOException {
        String appPages = ler(CSS.resolve("appPages.css"));

        for (String classe : List.of(".mensagem-erro", ".mensagem-sucesso", ".mensagem-texto", ".texto-apoio")) {
            assertTrue(appPages.contains(classe), "classe ausente em appPages.css: " + classe);
        }

        for (Path tela : arquivos(TEMPLATES, ".html")) {
            String html = ler(tela);

            assertTrue(!html.contains("border-left: 4px solid"), tela.getFileName() + " ainda escreve a faixa no HTML");
        }
    }

    @Test
    @DisplayName("Estilos escritos nas páginas: só os pontuais conhecidos, as larguras das barras e as alturas dos gráficos")
    void estilosNoHtmlSoOsConhecidos() throws IOException {
        Pattern atributo = Pattern.compile("(?s)\\s(th:style|style)=\"(.*?)\"");
        List<String> novos = new ArrayList<>();

        for (Path tela : arquivos(TEMPLATES, ".html")) {
            Matcher m = atributo.matcher(ler(tela));
            while (m.find()) {
                String valor = m.group(2).replaceAll("\\s+", " ").trim();
                boolean larguraDaBarra = m.group(1).equals("th:style") && valor.startsWith("'width:'");
                boolean tamanhoDeGrafico = m.group(1).equals("th:style") && TAMANHOS_DE_GRAFICO.contains(valor);

                if (!larguraDaBarra && !tamanhoDeGrafico && !ESTILOS_PONTUAIS_PERMITIDOS.contains(valor)) {
                    novos.add(tela.getFileName() + ": " + valor);
                }
            }
        }

        assertTrue(novos.isEmpty(), "estilo novo escrito no HTML (crie uma classe no CSS): " + novos);
    }

    @Test
    @DisplayName("Todo CSS e JS citado pelas telas existe (antes a página inicial pedia 2 arquivos que não existiam)")
    void cssEJsCitadosExistem() throws IOException {
        Pattern citado = Pattern.compile("(?:href|src)=\"(?:@\\{)?(/(?:css|js)/[\\w.-]+)");
        List<String> faltando = new ArrayList<>();

        for (Path tela : arquivos(TEMPLATES, ".html")) {
            Matcher m = citado.matcher(ler(tela));
            while (m.find()) {
                if (!Files.exists(ESTATICOS.resolve(m.group(1).substring(1)))) {
                    faltando.add(tela.getFileName() + " pede " + m.group(1));
                }
            }
        }

        assertTrue(faltando.isEmpty(), "arquivos citados que não existem: " + faltando);
    }

    // ------------------------------------------------------- modo claro/escuro

    private static final Pattern CLARO_ESCURO =
            Pattern.compile("^light-dark\\(oklch\\(([\\d.]+)\\s.*\\),\\s*oklch\\(([\\d.]+)\\s.*\\)\\)$");

    @Test
    @DisplayName("O CSS declara os três modos (claro, escuro, automático) pelo color-scheme")
    void tresModosNoCss() throws IOException {
        String css = ler(CSS.resolve("tokens.css"));

        assertTrue(Pattern.compile("html\\[data-modo=\"claro\"\\]\\s*\\{[^}]*color-scheme:\\s*light;").matcher(css).find());
        assertTrue(Pattern.compile("html\\[data-modo=\"escuro\"\\]\\s*\\{[^}]*color-scheme:\\s*dark;").matcher(css).find());
        assertTrue(Pattern.compile("html\\[data-modo=\"automatico\"\\]\\s*\\{[^}]*color-scheme:\\s*light dark;").matcher(css).find());
        assertTrue(Pattern.compile(":root\\s*\\{\\s*color-scheme:\\s*light;").matcher(css).find(),
                "sem data-modo, a tela é clara");
    }

    @Test
    @DisplayName("Os nomes dos modos no CSS são exatamente os do enum ModoDoTema (o que o banco aceita)")
    void nomesDosModosIguaisAoEnum() throws IOException {
        String css = ler(CSS.resolve("tokens.css"));
        java.util.Set<String> noCss = new java.util.TreeSet<>();
        Matcher m = Pattern.compile("html\\[data-modo=\"([\\w-]+)\"\\]").matcher(css);
        while (m.find()) {
            noCss.add(m.group(1));
        }

        assertEquals(new java.util.TreeSet<>(br.com.sistemaacademico.enums.ModoDoTema.valores()), noCss);
    }

    @Test
    @DisplayName("Fundos e textos têm versão escura: o fundo escurece e o texto clareia (nada de texto escuro sobre fundo escuro)")
    void escuroInverteFundosETextos() throws IOException {
        Map<String, String> tokens = tokens();

        for (String fundo : List.of("--cor-fundo", "--cor-fundo-secundario", "--app-fundo-suave", "--app-linha",
                "--painel-suave", "--painel-borda", "--tom-98", "--tom-94", "--tom-88")) {
            Matcher m = CLARO_ESCURO.matcher(tokens.get(fundo));
            assertTrue(m.matches(), fundo + " precisa de light-dark(): " + tokens.get(fundo));
            assertTrue(Double.parseDouble(m.group(1)) >= 0.8, fundo + " no claro deveria ser claro");
            assertTrue(Double.parseDouble(m.group(2)) <= 0.3, fundo + " no escuro deveria ser escuro");
        }

        for (String texto : List.of("--app-texto", "--painel-texto", "--tom-38")) {
            Matcher m = CLARO_ESCURO.matcher(tokens.get(texto));
            assertTrue(m.matches(), texto + " precisa de light-dark(): " + tokens.get(texto));
            assertTrue(Double.parseDouble(m.group(1)) <= 0.5, texto + " no claro deveria ser escuro");
            assertTrue(Double.parseDouble(m.group(2)) >= 0.6, texto + " no escuro deveria ser claro");
        }

        String superficie = tokens.get("--superficie");
        assertTrue(superficie != null && superficie.startsWith("light-dark(#ffffff"),
                "a superfície dos cartões é branca no claro: " + superficie);
    }

    @Test
    @DisplayName("Cartões e botões usam a superfície do tema, não branco escrito na mão")
    void cartoesUsamASuperficie() throws IOException {
        List<String> brancos = new ArrayList<>();
        Pattern fundoBranco = Pattern.compile("background(?:-color)?:\\s*(?:white|#fff(?:fff)?|var\\(--cor-branco\\))\\s*;");

        for (String nome : List.of("appPages.css", "dashboard.css", "global.css")) {
            Matcher m = fundoBranco.matcher(ler(CSS.resolve(nome)));
            while (m.find()) {
                brancos.add(nome + ": " + m.group());
            }
        }

        // O botão deslizante (slider) é a única peça que fica branca nos dois modos.
        assertEquals(List.of("appPages.css: background: white;"), brancos);
    }
}
