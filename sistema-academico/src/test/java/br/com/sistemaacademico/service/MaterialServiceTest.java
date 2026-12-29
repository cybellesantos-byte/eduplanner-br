package br.com.sistemaacademico.service;

import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.repository.MaterialRepository;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MaterialServiceTest {

    @Test
    void aceitaPaginaECompletaOHttps() {
        assertEquals("https://youtu.be/abc", MaterialService.limparLink("  youtu.be/abc "));
        assertEquals("http://site.edu.br/a?b=1", MaterialService.limparLink("http://site.edu.br/a?b=1"));
    }

    @Test
    void recusaOQueNaoEPagina() {
        for (String ruim : new String[]{"", "javascript:alert(1)", "data:text/html,x", "file:///c:/x",
                "https://semponto", "https://com espaco.com"}) {
            assertThrows(ValidationException.class, () -> MaterialService.limparLink(ruim), ruim);
        }
    }

    private final DisciplinaService disciplinas = mock(DisciplinaService.class);
    private final MaterialRepository repositorio = mock(MaterialRepository.class);
    private final MaterialService servico = new MaterialService(disciplinas, repositorio);

    private static byte[] pdf(int tamanho) {
        byte[] conteudo = new byte[tamanho];
        System.arraycopy("%PDF-".getBytes(), 0, conteudo, 0, 5);
        return conteudo;
    }

    @Test
    void guardaPdfUsandoONomeDoArquivo() {
        servico.enviarPdf(1L, 2L, "  ", pdf(100), "Aula 1.PDF");
        verify(repositorio).salvarPdf(eq(1L), eq("Aula 1"), any());
    }

    @Test
    void recusaOQueNaoEPdfOuPassaDosLimites() {
        assertThrows(ValidationException.class, () -> servico.enviarPdf(1L, 2L, "x", "<html>".getBytes(), "x.pdf"));
        assertThrows(ValidationException.class,
                () -> servico.enviarPdf(1L, 2L, "x", pdf(MaterialService.MAXIMO_POR_PDF + 1), "x.pdf"));

        when(repositorio.espacoDoUsuario(2L)).thenReturn(MaterialService.MAXIMO_POR_PESSOA - 50);
        assertThrows(ValidationException.class, () -> servico.enviarPdf(1L, 2L, "x", pdf(100), "x.pdf"));

        when(repositorio.espacoDoUsuario(2L)).thenReturn(0L);
        when(repositorio.espacoTotal()).thenReturn(MaterialService.MAXIMO_GERAL);
        assertThrows(ValidationException.class, () -> servico.enviarPdf(1L, 2L, "x", pdf(100), "x.pdf"));

        verify(repositorio, never()).salvarPdf(any(), any(), any());
    }
}
