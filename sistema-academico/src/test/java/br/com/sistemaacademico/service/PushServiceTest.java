package br.com.sistemaacademico.service;

import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.AssinaturaPush;
import br.com.sistemaacademico.push.ConfiguracaoPush;
import br.com.sistemaacademico.push.EnviadorPush;
import br.com.sistemaacademico.repository.AssinaturaPushRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("PushService: aparelhos, segurança do endereço e envio")
class PushServiceTest {

    private static final Long USUARIO = 7L;
    private static final String ENDPOINT = "https://fcm.googleapis.com/fcm/send/abc123";
    private static final String CHAVE = "BNcRdreALRFXTkOOUHK1EtK2wtaz5Ry4YfYCA_0QTpQtUbVlUls0VJXg7A8u";
    private static final String AUTENTICACAO = "tBHItJI5svbpez7KI4CCXg";

    @Mock private AssinaturaPushRepository repositorio;
    @Mock private EnviadorPush enviador;

    private PushService servico;

    @BeforeEach
    void preparar() {
        servico = new PushService(repositorio, enviador, ConfiguracaoPush.criar("publica", "privada", null));
    }

    private PushService semChaves() {
        return new PushService(repositorio, enviador, ConfiguracaoPush.criar(null, null, null));
    }

    // ------------------------------------------------ segurança do endereço (SSRF)

    @Test
    @DisplayName("Aceita só endereços HTTPS dos serviços de push conhecidos (Google, Firefox, Apple, Windows)")
    void aceitaOsServicosConhecidos() {
        for (String ok : List.of(
                "https://fcm.googleapis.com/fcm/send/x",
                "https://updates.push.services.mozilla.com/wpush/v2/x",
                "https://web.push.apple.com/x",
                "https://wns2-par02p.notify.windows.com/x",
                "https://FCM.GoogleAPIs.com/fcm/send/x")) {
            PushService.validarEndpoint(ok); // não pode lançar
        }
    }

    @Test
    @DisplayName("Recusa endereço de outro site, http, com usuário, porta estranha, interno ou truque de subdomínio")
    void recusaEnderecosPerigosos() {
        for (String ruim : new String[]{
                null, "", "   ", "lixo", "ftp://fcm.googleapis.com/x",
                "http://fcm.googleapis.com/x",
                "https://exemplo.com/x",
                "https://fcm.googleapis.com.evil.com/x",
                "https://evilfcm.googleapis.com.br/x",
                "https://notfcm.googleapis.com@evil.com/x",
                "https://user:senha@fcm.googleapis.com/x",
                "https://fcm.googleapis.com:8443/x",
                "https://localhost/x", "https://127.0.0.1/x", "https://169.254.169.254/latest/meta-data",
                "https://" + "a".repeat(1100) + ".push.apple.com/x"}) {

            assertThrows(ValidationException.class, () -> PushService.validarEndpoint(ruim), "[" + ruim + "]");
        }
    }

    @Test
    @DisplayName("Inscrever recusa chaves que não são Base64 url-safe e não grava nada")
    void recusaChavesInvalidas() {
        assertThrows(ValidationException.class, () -> servico.inscrever(USUARIO, ENDPOINT, null, AUTENTICACAO));
        assertThrows(ValidationException.class, () -> servico.inscrever(USUARIO, ENDPOINT, CHAVE, null));
        assertThrows(ValidationException.class, () -> servico.inscrever(USUARIO, ENDPOINT, "chave com espaço!", AUTENTICACAO));
        assertThrows(ValidationException.class, () -> servico.inscrever(USUARIO, ENDPOINT, "curta", AUTENTICACAO));

        verify(repositorio, never()).salvar(any());
    }

    @Test
    @DisplayName("Inscrever grava o aparelho na conta de quem pediu")
    void inscreverGrava() {
        servico.inscrever(USUARIO, ENDPOINT, CHAVE, AUTENTICACAO);

        ArgumentCaptor<AssinaturaPush> captor = ArgumentCaptor.forClass(AssinaturaPush.class);
        verify(repositorio).salvar(captor.capture());
        assertEquals(USUARIO, captor.getValue().usuarioId());
        assertEquals(ENDPOINT, captor.getValue().endpoint());
        assertEquals(CHAVE, captor.getValue().chaveP256dh());
        assertEquals(AUTENTICACAO, captor.getValue().chaveAuth());
    }

    @Test
    @DisplayName("Cancelar só apaga o aparelho da própria conta")
    void cancelarSoDoDono() {
        when(repositorio.excluirDoUsuario(USUARIO, ENDPOINT)).thenReturn(true);
        when(repositorio.excluirDoUsuario(99L, ENDPOINT)).thenReturn(false);

        assertTrue(servico.cancelar(USUARIO, " " + ENDPOINT + " "));
        assertFalse(servico.cancelar(99L, ENDPOINT));
        assertThrows(ValidationException.class, () -> servico.cancelar(USUARIO, " "));
    }

    // ---------------------------------------------------------------- envio

    @Test
    @DisplayName("Sem as chaves configuradas, não envia nada")
    void semChavesNaoEnvia() {
        assertFalse(semChaves().disponivel());
        assertEquals(0, semChaves().enviar(USUARIO, "T", "C", "/x"));

        verify(enviador, never()).enviar(any(), anyString());
    }

    @Test
    @DisplayName("Envia a todos os aparelhos da conta e conta os que receberam")
    void enviaATodos() {
        AssinaturaPush a = new AssinaturaPush(1L, USUARIO, ENDPOINT, CHAVE, AUTENTICACAO);
        AssinaturaPush b = new AssinaturaPush(2L, USUARIO, ENDPOINT + "2", CHAVE, AUTENTICACAO);
        when(repositorio.listarPorUsuario(USUARIO)).thenReturn(List.of(a, b));
        when(enviador.enviar(any(), anyString())).thenReturn(EnviadorPush.Resultado.ENTREGUE);

        assertEquals(2, servico.enviarTeste(USUARIO));
    }

    @Test
    @DisplayName("Aparelho expirado (404/410) é apagado; falha passageira não apaga nada")
    void expiradaApagaFalhouNao() {
        AssinaturaPush morta = new AssinaturaPush(1L, USUARIO, ENDPOINT + "morta", CHAVE, AUTENTICACAO);
        AssinaturaPush lenta = new AssinaturaPush(2L, USUARIO, ENDPOINT + "lenta", CHAVE, AUTENTICACAO);
        AssinaturaPush boa = new AssinaturaPush(3L, USUARIO, ENDPOINT + "boa", CHAVE, AUTENTICACAO);
        when(repositorio.listarPorUsuario(USUARIO)).thenReturn(List.of(morta, lenta, boa));
        when(enviador.enviar(morta, "{\"titulo\":\"T\",\"corpo\":\"C\",\"link\":\"/x\"}")).thenReturn(EnviadorPush.Resultado.EXPIRADA);
        when(enviador.enviar(lenta, "{\"titulo\":\"T\",\"corpo\":\"C\",\"link\":\"/x\"}")).thenReturn(EnviadorPush.Resultado.FALHOU);
        when(enviador.enviar(boa, "{\"titulo\":\"T\",\"corpo\":\"C\",\"link\":\"/x\"}")).thenReturn(EnviadorPush.Resultado.ENTREGUE);

        assertEquals(1, servico.enviar(USUARIO, "T", "C", "/x"));

        verify(repositorio).excluirPorEndpoint(ENDPOINT + "morta");
        verify(repositorio, never()).excluirPorEndpoint(ENDPOINT + "lenta");
        verify(repositorio, never()).excluirPorEndpoint(ENDPOINT + "boa");
    }

    @Test
    @DisplayName("Sem aparelhos inscritos, envia para ninguém e devolve zero")
    void semAparelhos() {
        when(repositorio.listarPorUsuario(USUARIO)).thenReturn(List.of());

        assertEquals(0, servico.enviarTeste(USUARIO));
        verify(enviador, never()).enviar(any(), anyString());
    }

    @Test
    @DisplayName("A mensagem é um JSON válido mesmo com aspas, barras e quebras de linha no texto")
    void mensagemEscapada() {
        String json = PushService.montarMensagem("Prova \"final\"", "linha1\nlinha2 \\ tab\t", "/tarefas");

        assertEquals("{\"titulo\":\"Prova \\\"final\\\"\",\"corpo\":\"linha1\\nlinha2 \\\\ tab\\t\",\"link\":\"/tarefas\"}", json);
        assertEquals("{\"titulo\":\"\",\"corpo\":\"\",\"link\":\"\"}", PushService.montarMensagem(null, null, null));
    }
}
