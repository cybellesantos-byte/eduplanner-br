package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.Material;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.repository.MaterialRepository;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Materiais de estudo de uma disciplina: links e PDFs. Toda operação confere antes que a disciplina é da pessoa. */
public class MaterialService {

    public static final int LIMITE_DE_MATERIAIS = 30;
    public static final int TAMANHO_DO_TITULO = 80;
    public static final int TAMANHO_DO_LINK = 500;
    public static final int MAXIMO_POR_PDF = 5 * 1024 * 1024;
    public static final long MAXIMO_POR_PESSOA = 10L * 1024 * 1024;
    /** O banco gratuito é pequeno: somando todo mundo, os PDFs param aqui. */
    public static final long MAXIMO_GERAL = 200L * 1024 * 1024;

    public static final String PDF_GRANDE = "O PDF pode ter no máximo 5 MB. Para arquivos maiores, use um link do Drive.";

    private static final String NAO_ENCONTRADO = "Material não encontrado.";
    private static final String SEM_ARQUIVO = "Escolha o arquivo PDF.";
    private static final String LINK_INVALIDO = "Cole um link válido, como https://drive.google.com/...";

    private final DisciplinaService disciplinaService;
    private final MaterialRepository repository;

    public MaterialService(DisciplinaService disciplinaService, MaterialRepository repository) {
        this.disciplinaService = disciplinaService;
        this.repository = repository;
    }

    public List<Material> listar(Long disciplinaId, Long usuarioId) {
        disciplinaService.buscarPorId(disciplinaId, usuarioId);
        return repository.listar(disciplinaId);
    }

    public synchronized void criar(Long disciplinaId, Long usuarioId, String titulo, String link) {
        disciplinaService.buscarPorId(disciplinaId, usuarioId);

        String nome = limparTitulo(titulo);
        String url = limparLink(link);

        if (repository.listar(disciplinaId).size() >= LIMITE_DE_MATERIAIS) {
            throw new ValidationException("Cada disciplina aceita até 30 materiais.");
        }

        repository.salvar(disciplinaId, nome, url);
    }

    public void atualizar(Long id, Long disciplinaId, Long usuarioId, String titulo, String link) {
        disciplinaService.buscarPorId(disciplinaId, usuarioId);

        Material atual = repository.listar(disciplinaId).stream()
                .filter(m -> m.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new NotFoundException(NAO_ENCONTRADO));

        boolean salvou = atual.pdf()
                ? repository.renomear(id, disciplinaId, limparTitulo(titulo))
                : repository.atualizar(id, disciplinaId, limparTitulo(titulo), limparLink(link));

        if (!salvou) {
            throw new NotFoundException(NAO_ENCONTRADO);
        }
    }

    public void excluir(Long id, Long disciplinaId, Long usuarioId) {
        disciplinaService.buscarPorId(disciplinaId, usuarioId);

        if (!repository.excluir(id, disciplinaId)) {
            throw new NotFoundException(NAO_ENCONTRADO);
        }
    }

    /**
     * Guarda um PDF. Sem nome, vale o nome do arquivo. {@code synchronized} para dois envios ao mesmo tempo não
     * passarem juntos pela conta do espaço (o sistema roda em um servidor só).
     */
    public synchronized void enviarPdf(Long disciplinaId, Long usuarioId, String titulo, byte[] conteudo,
                                       String nomeDoArquivo) {
        disciplinaService.buscarPorId(disciplinaId, usuarioId);

        if (conteudo == null || conteudo.length == 0) {
            throw new ValidationException(SEM_ARQUIVO);
        }
        if (conteudo.length > MAXIMO_POR_PDF) {
            throw new ValidationException(PDF_GRANDE);
        }
        // todo PDF começa com "%PDF-": não basta o nome terminar em .pdf
        if (conteudo.length < 5 || !new String(conteudo, 0, 5, StandardCharsets.US_ASCII).equals("%PDF-")) {
            throw new ValidationException("Esse arquivo não é um PDF.");
        }

        String nome = titulo == null || titulo.isBlank() ? nomeSemExtensao(nomeDoArquivo) : limparTitulo(titulo);

        if (repository.listar(disciplinaId).size() >= LIMITE_DE_MATERIAIS) {
            throw new ValidationException("Cada disciplina aceita até 30 materiais.");
        }
        if (repository.espacoDoUsuario(usuarioId) + conteudo.length > MAXIMO_POR_PESSOA) {
            throw new ValidationException("Você chegou ao limite de 10 MB em PDFs. Exclua algum ou use um link do Drive.");
        }
        if (repository.espacoTotal() + conteudo.length > MAXIMO_GERAL) {
            throw new ValidationException("O espaço para arquivos do sistema está cheio. Use um link do Drive.");
        }

        repository.salvarPdf(disciplinaId, nome, conteudo);
    }

    /** O material PDF e seu conteúdo; dá "não encontrado" se for de outra pessoa ou se for um link. */
    public Arquivo abrirPdf(Long id, Long disciplinaId, Long usuarioId) {
        disciplinaService.buscarPorId(disciplinaId, usuarioId);

        byte[] conteudo = repository.arquivo(id, disciplinaId);
        if (conteudo == null) {
            throw new NotFoundException(NAO_ENCONTRADO);
        }

        String titulo = repository.listar(disciplinaId).stream()
                .filter(m -> m.id().equals(id))
                .map(Material::titulo)
                .findFirst()
                .orElse("material");

        return new Arquivo(titulo, conteudo);
    }

    public record Arquivo(String titulo, byte[] conteudo) {
    }

    /** "3,2 MB de 10 MB". */
    public String espacoTexto(Long usuarioId) {
        long usado = repository.espacoDoUsuario(usuarioId);
        return (usado == 0 ? "0 MB" : Material.tamanhoTexto(usado)) + " de 10 MB";
    }

    private static String nomeSemExtensao(String arquivo) {
        String nome = arquivo == null ? "" : arquivo.replaceFirst("(?i)\\.pdf$", "").trim();

        if (nome.isEmpty()) {
            return "Arquivo PDF";
        }
        return nome.length() > TAMANHO_DO_TITULO ? nome.substring(0, TAMANHO_DO_TITULO) : nome;
    }

    private static String limparTitulo(String texto) {
        String limpo = texto == null ? "" : texto.trim();

        if (limpo.isEmpty()) {
            throw new ValidationException("Dê um nome para o material.");
        }
        if (limpo.length() > TAMANHO_DO_TITULO) {
            throw new ValidationException("O nome pode ter no máximo 80 letras.");
        }

        return limpo;
    }

    /**
     * Só aceita endereço de página (http ou https). Sem isso, um "javascript:..." guardado viraria código rodando
     * quando a pessoa tocasse no link. Quem cola sem o "https://" na frente ganha ele.
     */
    static String limparLink(String texto) {
        String limpo = texto == null ? "" : texto.trim();

        if (limpo.isEmpty()) {
            throw new ValidationException("Cole o link do material.");
        }
        if (!limpo.matches("(?i)^[a-z][a-z0-9+.-]*:.*")) {
            limpo = "https://" + limpo;
        }
        if (limpo.length() > TAMANHO_DO_LINK) {
            throw new ValidationException("Esse link é longo demais (máximo de 500 caracteres).");
        }

        try {
            URI endereco = new URI(limpo);
            String esquema = endereco.getScheme();
            boolean pagina = "http".equalsIgnoreCase(esquema) || "https".equalsIgnoreCase(esquema);

            if (!pagina || endereco.getHost() == null || !endereco.getHost().contains(".")) {
                throw new ValidationException(LINK_INVALIDO);
            }
        } catch (URISyntaxException invalido) {
            throw new ValidationException(LINK_INVALIDO);
        }

        return limpo;
    }
}
