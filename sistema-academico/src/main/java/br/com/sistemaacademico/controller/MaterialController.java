package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.service.MaterialService;
import io.javalin.http.Context;
import io.javalin.http.UploadedFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Formulários dos materiais, na tela da disciplina: POST /disciplinas/{id}/materiais... */
public class MaterialController {

    private final MaterialService servico;

    public MaterialController(MaterialService servico) {
        this.servico = servico;
    }

    public void criar(Context ctx) {
        long disciplinaId = numero(ctx, "id", "Disciplina não encontrada.");
        try {
            servico.criar(disciplinaId, ctx.attribute("usuarioId"), ctx.formParam("titulo"), ctx.formParam("url"));
            voltar(ctx, disciplinaId, RetornoDeFormulario.AVISO_DA_DISCIPLINA, "Material guardado.");
        } catch (ValidationException invalida) {
            voltar(ctx, disciplinaId, RetornoDeFormulario.ERRO_DA_DISCIPLINA, invalida.getMessage());
        }
    }

    /** Quanto de um envio recusado ainda se lê (e joga fora) para o navegador receber o aviso. */
    private static final long MAXIMO_A_DESCARTAR = 30L * 1024 * 1024;

    /**
     * Responder sem ler o envio faz o servidor cortar a conexão, e a pessoa vê "erro de rede" no lugar do aviso.
     * Acima do limite, corta mesmo: ninguém precisa mandar mais que isso.
     */
    private static void descartarEnvio(Context ctx) {
        byte[] bloco = new byte[64 * 1024];
        try (InputStream entrada = ctx.req().getInputStream()) {
            long total = 0;
            for (int lidos; total < MAXIMO_A_DESCARTAR && (lidos = entrada.read(bloco)) != -1; ) {
                total += lidos;
            }
        } catch (IOException interrompido) {
            // quem estava enviando desistiu: não há a quem responder
        }
    }

    /** POST /disciplinas/{id}/materiais/pdf */
    public void enviarPdf(Context ctx) {
        long disciplinaId = numero(ctx, "id", "Disciplina não encontrada.");

        // recusa pelo tamanho anunciado, antes de ler o envio inteiro
        if (ctx.req().getContentLengthLong() > MaterialService.MAXIMO_POR_PDF + 64 * 1024) {
            descartarEnvio(ctx);
            voltar(ctx, disciplinaId, RetornoDeFormulario.ERRO_DA_DISCIPLINA, MaterialService.PDF_GRANDE);
            return;
        }

        try {
            UploadedFile arquivo = ctx.uploadedFile("arquivo");
            byte[] conteudo = null;
            if (arquivo != null) {
                try (InputStream entrada = arquivo.content()) {
                    // um byte a mais que o limite basta para saber que passou
                    conteudo = entrada.readNBytes(MaterialService.MAXIMO_POR_PDF + 1);
                }
            }
            servico.enviarPdf(disciplinaId, ctx.attribute("usuarioId"), ctx.formParam("titulo"), conteudo,
                    arquivo == null ? null : arquivo.filename());
            voltar(ctx, disciplinaId, RetornoDeFormulario.AVISO_DA_DISCIPLINA, "PDF guardado.");
        } catch (ValidationException invalida) {
            voltar(ctx, disciplinaId, RetornoDeFormulario.ERRO_DA_DISCIPLINA, invalida.getMessage());
        } catch (IOException falha) {
            throw new UncheckedIOException(falha);
        }
    }

    /** GET /disciplinas/{id}/materiais/{materialId}/arquivo */
    public void abrirPdf(Context ctx) {
        var arquivo = servico.abrirPdf(numero(ctx, "materialId", "Material não encontrado."),
                numero(ctx, "id", "Disciplina não encontrada."), ctx.attribute("usuarioId"));

        String nome = URLEncoder.encode(arquivo.titulo() + ".pdf", StandardCharsets.UTF_8).replace("+", "%20");
        ctx.header("Content-Disposition", "inline; filename=\"material.pdf\"; filename*=UTF-8''" + nome);
        // a política das telas bloqueia o leitor de PDF do navegador; aqui o conteúdo já foi conferido como PDF
        ctx.header("Content-Security-Policy", "frame-ancestors 'none'");
        ctx.contentType("application/pdf");
        ctx.result(arquivo.conteudo());
    }

    public void editar(Context ctx) {
        long disciplinaId = numero(ctx, "id", "Disciplina não encontrada.");
        try {
            servico.atualizar(numero(ctx, "materialId", "Material não encontrado."), disciplinaId,
                    ctx.attribute("usuarioId"), ctx.formParam("titulo"), ctx.formParam("url"));
            voltar(ctx, disciplinaId, RetornoDeFormulario.AVISO_DA_DISCIPLINA, "Material atualizado.");
        } catch (ValidationException invalida) {
            voltar(ctx, disciplinaId, RetornoDeFormulario.ERRO_DA_DISCIPLINA, invalida.getMessage());
        }
    }

    public void excluir(Context ctx) {
        long disciplinaId = numero(ctx, "id", "Disciplina não encontrada.");
        servico.excluir(numero(ctx, "materialId", "Material não encontrado."), disciplinaId, ctx.attribute("usuarioId"));
        voltar(ctx, disciplinaId, RetornoDeFormulario.AVISO_DA_DISCIPLINA, "Material excluído.");
    }

    private static void voltar(Context ctx, long disciplinaId, String chave, String mensagem) {
        ctx.sessionAttribute(chave, mensagem);
        ctx.redirect("/disciplinas/" + disciplinaId);
    }

    private static long numero(Context ctx, String nome, String mensagem) {
        try {
            return Long.parseLong(ctx.pathParam(nome));
        } catch (NumberFormatException e) {
            throw new NotFoundException(mensagem);
        }
    }
}
