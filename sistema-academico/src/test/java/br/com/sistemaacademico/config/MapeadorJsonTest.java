package br.com.sistemaacademico.config;

import br.com.sistemaacademico.dto.TarefaRequest;
import br.com.sistemaacademico.exception.ValidationException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.javalin.json.JavalinJackson;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("MapeadorJson: JSON ruim vira 400, nunca 500")
class MapeadorJsonTest {

    private MapeadorJson mapeador;

    @BeforeEach
    void criar() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mapeador = new MapeadorJson(new JavalinJackson(mapper, false));
    }

    private String erroAoLer(String json) {
        ValidationException erro = assertThrows(
                ValidationException.class,
                () -> mapeador.fromJsonString(json, TarefaRequest.class)
        );
        return erro.getMessage();
    }

    @Test
    @DisplayName("JSON válido continua sendo lido normalmente")
    void jsonValidoPassa() {
        TarefaRequest lida = mapeador.fromJsonString(
                "{\"titulo\":\"Estudar\",\"dataEntrega\":\"2027-03-15\",\"prioridade\":\"ALTA\"}",
                TarefaRequest.class
        );

        assertEquals("Estudar", lida.getTitulo());
        assertEquals(LocalDate.of(2027, 3, 15), lida.getDataEntrega());
    }

    @Test
    @DisplayName("JSON mal formado")
    void jsonMalFormado() {
        assertEquals("JSON mal formado.", erroAoLer("{isto nao e json"));
    }

    @Test
    @DisplayName("Corpo vazio")
    void corpoVazio() {
        assertEquals("Corpo da requisição ausente ou vazio.", erroAoLer(""));
    }

    @Test
    @DisplayName("Corpo 'null'")
    void corpoNull() {
        assertEquals("Corpo da requisição ausente ou vazio.", erroAoLer("null"));
    }

    @Test
    @DisplayName("Lista no lugar de objeto")
    void listaNoLugarDeObjeto() {
        assertEquals("Formato do corpo inválido: envie um objeto JSON.", erroAoLer("[]"));
    }

    @Test
    @DisplayName("Data em formato errado: a mensagem cita o CAMPO, não o valor recebido")
    void dataEmFormatoErrado() {
        String mensagem = erroAoLer("{\"titulo\":\"x\",\"dataEntrega\":\"31/12/2027\"}");

        assertEquals("O campo 'dataEntrega' está com valor, tipo ou formato inválido.", mensagem);
        assertFalse(mensagem.contains("31/12/2027"));
    }

    @Test
    @DisplayName("Texto no lugar de número")
    void textoNoLugarDeNumero() {
        assertEquals(
                "O campo 'disciplinaId' está com valor, tipo ou formato inválido.",
                erroAoLer("{\"titulo\":\"x\",\"disciplinaId\":\"abc\"}")
        );
    }

    @Test
    @DisplayName("Campo que não existe")
    void campoDesconhecido() {
        assertEquals(
                "Campo desconhecido: 'inventado'.",
                erroAoLer("{\"titulo\":\"x\",\"inventado\":1}")
        );
    }

    @Test
    @DisplayName("Nenhuma mensagem vaza detalhes da biblioteca (Jackson, linha, coluna, classe)")
    void mensagensNaoVazamDetalhesInternos() {
        for (String json : new String[]{
                "{isto nao e json", "", "null", "[]",
                "{\"dataEntrega\":\"31/12/2027\"}", "{\"inventado\":1}"}) {

            String mensagem = erroAoLer(json);

            assertFalse(mensagem.contains("jackson"), mensagem);
            assertFalse(mensagem.contains("line:"), mensagem);
            assertFalse(mensagem.contains("TarefaRequest"), mensagem);
            assertFalse(mensagem.contains("Source"), mensagem);
        }
    }

    @Test
    @DisplayName("A leitura por fluxo (stream) também é traduzida")
    void leituraPorStream() {
        assertThrows(
                ValidationException.class,
                () -> mapeador.fromJsonStream(
                        new ByteArrayInputStream("{ruim".getBytes(StandardCharsets.UTF_8)),
                        TarefaRequest.class
                )
        );
    }

    @Test
    @DisplayName("A escrita continua igual: datas em texto ISO")
    void escritaDelega() {
        String json = mapeador.toJsonString(Map.of("data", LocalDate.of(2027, 3, 15)), Map.class);

        assertTrue(json.contains("2027-03-15"), json);
    }
}