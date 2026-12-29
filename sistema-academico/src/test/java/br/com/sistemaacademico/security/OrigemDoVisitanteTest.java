package br.com.sistemaacademico.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OrigemDoVisitanteTest {

    @Test
    void semCabecalhoUsaOEnderecoDaConexao() {
        assertEquals("10.0.0.1", OrigemDoVisitante.escolher(null, "10.0.0.1"));
        assertEquals("10.0.0.1", OrigemDoVisitante.escolher("  ", "10.0.0.1"));
    }

    @Test
    void valeAUltimaEntrada_aDoIntermediario() {
        assertEquals("200.1.2.3", OrigemDoVisitante.escolher("200.1.2.3", "10.0.0.1"));
        // quem escreve um endereço falso no começo não consegue fugir do freio
        assertEquals("200.1.2.3", OrigemDoVisitante.escolher("9.9.9.9, 8.8.8.8, 200.1.2.3", "10.0.0.1"));
    }

    @Test
    void naHospedagemValeOEnderecoQueOCloudflareEscreve() {
        assertEquals("200.1.2.3", OrigemDoVisitante.escolher("200.1.2.3", "9.9.9.9, 172.0.0.1", "10.0.0.1"));
        assertEquals("172.0.0.1", OrigemDoVisitante.escolher(null, "9.9.9.9, 172.0.0.1", "10.0.0.1"));
        assertEquals("172.0.0.1", OrigemDoVisitante.escolher("x".repeat(100), "172.0.0.1", "10.0.0.1"));
    }

    @Test
    void entradaVaziaOuAbsurdaCaiNoEnderecoDaConexao() {
        assertEquals("10.0.0.1", OrigemDoVisitante.escolher("1.1.1.1,", "10.0.0.1"));
        assertEquals("10.0.0.1", OrigemDoVisitante.escolher("x".repeat(100), "10.0.0.1"));
    }
}
