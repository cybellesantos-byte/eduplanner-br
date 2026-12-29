package br.com.sistemaacademico.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static br.com.sistemaacademico.security.ProtecaoContraRequisicaoDeOutroSite.origemPermitida;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Proteção contra requisição de outro site (M1 / CSRF)")
class ProtecaoContraRequisicaoDeOutroSiteTest {

    private static final String HOST = "localhost:8080";

    @Test
    @DisplayName("Leituras (GET, HEAD, OPTIONS) nunca são bloqueadas, venham de onde vierem")
    void leiturasPassam() {
        for (String metodo : new String[]{"GET", "HEAD", "OPTIONS"}) {
            assertTrue(origemPermitida(metodo, null, "https://malvado.com", "cross-site", HOST), metodo);
        }
    }

    @Test
    @DisplayName("POST vindo de outro site é recusado, em qualquer método que altera dados")
    void alteracaoDeOutroSiteERecusada() {
        for (String metodo : new String[]{"POST", "PUT", "PATCH", "DELETE"}) {
            assertFalse(origemPermitida(metodo, null, "https://malvado.com", "cross-site", HOST), metodo);
        }
    }

    @Test
    @DisplayName("POST do próprio site (Origin igual ao Host) passa")
    void mesmoSitePassa() {
        assertTrue(origemPermitida("POST", null, "http://localhost:8080", "same-origin", HOST));
        assertTrue(origemPermitida("POST", null, "http://LOCALHOST:8080", null, HOST));
    }

    @Test
    @DisplayName("Mesmo endereço em outra porta é outro site")
    void outraPortaEOutroSite() {
        assertFalse(origemPermitida("POST", null, "http://localhost:9999", null, HOST));
    }

    @Test
    @DisplayName("Endereço parecido (sufixo ou prefixo) não é aceito")
    void enderecoParecidoNaoEAceito() {
        assertFalse(origemPermitida("POST", null, "http://localhost:8080.malvado.com", null, HOST));
        assertFalse(origemPermitida("POST", null, "http://malvado-localhost:8080", null, HOST));
    }

    @Test
    @DisplayName("Valores de Origin malformados são recusados")
    void originMalFormado() {
        assertFalse(origemPermitida("POST", null, "::: não é url", null, HOST));
        assertFalse(origemPermitida("POST", null, "", null, HOST));
    }

    @Test
    @DisplayName("Origin 'null' sem Sec-Fetch-Site é recusado (não dá para saber de onde veio)")
    void originNuloSemMaisInformacaoERecusado() {
        assertFalse(origemPermitida("POST", null, "null", null, HOST));
    }

    @Test
    @DisplayName("Origin 'null' + Sec-Fetch-Site same-origin é o formulário do próprio site com Referrer-Policy rígida: passa (defeito achado no navegador real)")
    void originNuloDoProprioSitePassa() {
        assertTrue(origemPermitida("POST", null, "null", "same-origin", HOST));
    }

    @Test
    @DisplayName("Origin 'null' + cross-site (quadro isolado de outro site) é recusado")
    void originNuloDeOutroSiteERecusado() {
        assertFalse(origemPermitida("POST", null, "null", "cross-site", HOST));
    }

    @Test
    @DisplayName("Sem Origin, o Sec-Fetch-Site decide: same-origin e none passam; cross-site e same-site não")
    void secFetchSiteDecideSemOrigin() {
        assertTrue(origemPermitida("POST", null, null, "same-origin", HOST));
        assertTrue(origemPermitida("POST", null, null, "none", HOST));
        assertFalse(origemPermitida("POST", null, null, "cross-site", HOST));
        assertFalse(origemPermitida("POST", null, null, "same-site", HOST));
    }

    @Test
    @DisplayName("Origin vale mais que Sec-Fetch-Site: Origin de fora é recusado mesmo com same-origin")
    void originTemPrioridade() {
        assertFalse(origemPermitida("POST", null, "https://malvado.com", "same-origin", HOST));
    }

    @Test
    @DisplayName("Programas (curl, Postman) sem Origin e sem Sec-Fetch-Site continuam funcionando")
    void programasPassam() {
        assertTrue(origemPermitida("POST", null, null, null, HOST));
    }

    @Test
    @DisplayName("Quem usa Authorization: Bearer não depende de cookie, então não pode ser forjado: passa")
    void bearerPassa() {
        assertTrue(origemPermitida("DELETE", "Bearer abc", "https://malvado.com", "cross-site", HOST));
    }

    @Test
    @DisplayName("Authorization vazio não vale como credencial")
    void authorizationVazioNaoLibera() {
        assertFalse(origemPermitida("POST", "  ", "https://malvado.com", "cross-site", HOST));
    }

    @Test
    @DisplayName("Origin presente sem cabeçalho Host é recusado")
    void semHostRecusa() {
        assertFalse(origemPermitida("POST", null, "http://localhost:8080", null, null));
    }
}