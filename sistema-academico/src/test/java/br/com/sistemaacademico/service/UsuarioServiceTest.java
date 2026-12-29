package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.AtualizarSenhaRequest;
import br.com.sistemaacademico.dto.UsuarioRequest;
import br.com.sistemaacademico.dto.UsuarioResponse;
import br.com.sistemaacademico.exception.ConflictException;
import br.com.sistemaacademico.exception.UnauthorizedException;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.Usuario;
import br.com.sistemaacademico.repository.UsuarioRepository;
import br.com.sistemaacademico.security.CodificadorSenha;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Testes unitários do UsuarioService")
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private UsuarioService usuarioService;

    private static final Long USUARIO_ID = 1L;
    private static final String NOME = "Maria José";
    private static final String EMAIL = "maria@email.com";
    private static final String SENHA = "Senha@123";

    private static final String NOME_ATUALIZADO =
            "Maria Atualizada";

    private static final String EMAIL_ATUALIZADO =
            "maria.atualizada@email.com";

    private static final String NOVA_SENHA =
            "NovaSenha@123";

    @Test
    @DisplayName("Deve cadastrar usuário quando dados forem válidos")
    void deveCadastrarUsuarioQuandoDadosForemValidos() {

        mockarEmailDisponivel(EMAIL);
        mockarSalvarUsuario(criarUsuarioValido());

        UsuarioResponse response =
                usuarioService.cadastrar(criarUsuarioRequestValido());

        assertEquals(USUARIO_ID, response.getId());
        assertEquals(NOME, response.getNome());
        assertEquals(EMAIL, response.getEmail());
        assertTrue(response.isAtivo());

        verify(usuarioRepository,
                times(1)).salvar(any(Usuario.class));
    }

    @Test
    @DisplayName("Deve normalizar email ao cadastrar usuário")
    void deveNormalizarEmailAoCadastrarUsuario() {

        mockarEmailDisponivel(EMAIL);
        mockarSalvarUsuario(criarUsuarioValido());

        usuarioService.cadastrar(
                criarUsuarioRequestComEmailNaoTratado()
        );

        ArgumentCaptor<Usuario> captor =
                ArgumentCaptor.forClass(Usuario.class);

        verify(usuarioRepository).salvar(captor.capture());

        Usuario usuarioCapturado = captor.getValue();

        assertEquals(EMAIL, usuarioCapturado.getEmail());
    }

    @Test
    @DisplayName("Deve lançar ConflictException quando email já estiver cadastrado")
    void deveLancarConflictExceptionQuandoEmailJaEstiverCadastrado() {

        mockarEmailJaCadastrado(EMAIL);

        ConflictException exception = assertThrows(
                ConflictException.class,
                () ->
                        usuarioService.cadastrar(criarUsuarioRequestValido())
        );

        assertEquals("Email já cadastrado.",
                exception.getMessage());

        verify(usuarioRepository, never()).salvar(any());
    }

    @Test
    @DisplayName("Deve buscar usuário por ID quando existir")
    void deveBuscarUsuarioPorIdQuandoExistir() {

        mockarUsuarioExistente();

        UsuarioResponse response =
                usuarioService.buscarPorId(USUARIO_ID);

        assertEquals(USUARIO_ID, response.getId());
        assertEquals(NOME, response.getNome());
        assertEquals(EMAIL, response.getEmail());

        verify(usuarioRepository,
                times(1)).buscarPorId(USUARIO_ID);
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao buscar usuário inexistente")
    void deveLancarNotFoundExceptionAoBuscarUsuarioInexistente() {

        mockarUsuarioInexistente();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> usuarioService.buscarPorId(USUARIO_ID)
        );

        assertEquals("Usuário não encontrado.",
                exception.getMessage());

        verify(usuarioRepository,
                times(1)).buscarPorId(USUARIO_ID);
    }

    @Test
    @DisplayName("Deve atualizar usuário quando dados forem válidos")
    void deveAtualizarUsuarioQuandoDadosForemValidos() {

        Usuario usuario = criarUsuarioValido();

        mockarUsuarioExistente(usuario);
        mockarEmailDisponivel(EMAIL_ATUALIZADO);

        UsuarioResponse response =
                usuarioService.atualizar(
                        USUARIO_ID,
                        criarUsuarioRequestAtualizacaoValido()
                );

        assertEquals(NOME_ATUALIZADO, response.getNome());
        assertEquals(EMAIL_ATUALIZADO, response.getEmail());

        verify(usuarioRepository,
                times(1)).atualizar(usuario);
    }

    @Test
    @DisplayName("Deve atualizar usuário com dados tratados")
    void deveAtualizarUsuarioComDadosTratados() {

        mockarUsuarioExistente();
        mockarEmailDisponivel(EMAIL_ATUALIZADO);

        usuarioService.atualizar(
                USUARIO_ID,
                criarUsuarioRequestAtualizacaoComEspacos()
        );

        ArgumentCaptor<Usuario> captor =
                ArgumentCaptor.forClass(Usuario.class);

        verify(usuarioRepository).atualizar(captor.capture());

        Usuario usuarioCapturado = captor.getValue();

        assertEquals(NOME_ATUALIZADO,
                usuarioCapturado.getNome());

        assertEquals(EMAIL_ATUALIZADO,
                usuarioCapturado.getEmail());

    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao atualizar usuário inexistente")
    void deveLancarNotFoundExceptionAoAtualizarUsuarioInexistente() {

        mockarUsuarioInexistente();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> usuarioService.atualizar(
                        USUARIO_ID,
                        criarUsuarioRequestValido()
                )
        );

        assertEquals("Usuário não encontrado.",
                exception.getMessage());

        verify(usuarioRepository, never()).atualizar(any());
    }

    @Test
    @DisplayName("Deve lançar ConflictException ao atualizar para email já cadastrado")
    void deveLancarConflictExceptionAoAtualizarParaEmailJaCadastrado() {

        mockarUsuarioExistente();
        mockarEmailJaCadastrado(EMAIL_ATUALIZADO);

        ConflictException exception = assertThrows(
                ConflictException.class,
                () -> usuarioService.atualizar(
                        USUARIO_ID,
                        criarUsuarioRequestAtualizacaoValido()
                )
        );

        assertEquals("Email já cadastrado.",
                exception.getMessage());

        verify(usuarioRepository, never()).atualizar(any());
    }

    @Test
    @DisplayName("Deve atualizar senha quando senha atual estiver correta")
    void deveAtualizarSenhaQuandoSenhaAtualEstiverCorreta() {

        Usuario usuario = criarUsuarioValidoComSenha(SENHA);

        mockarUsuarioExistente(usuario);

        usuarioService.atualizarSenha(
                USUARIO_ID,
                criarAtualizarSenhaRequest(SENHA, NOVA_SENHA)
        );

        // A troca passa por atualizarSenha, que também registra o instante da
        // troca (o que invalida os logins antigos). O hash é o da senha nova.
        org.mockito.ArgumentCaptor<String> hashGravado =
                org.mockito.ArgumentCaptor.forClass(String.class);

        verify(usuarioRepository, times(1))
                .atualizarSenha(
                        org.mockito.ArgumentMatchers.eq(USUARIO_ID),
                        hashGravado.capture()
                );

        assertTrue(CodificadorSenha.verificar(
                NOVA_SENHA,
                hashGravado.getValue()
        ));

        verify(usuarioRepository, never()).atualizar(any());
    }

    @Test
    @DisplayName("Não aceita como senha nova a mesma que já é usada")
    void naoAceitaSenhaNovaIgualAAtual() {

        mockarUsuarioExistente(criarUsuarioValidoComSenha(SENHA));

        br.com.sistemaacademico.exception.ValidationException erro = assertThrows(
                br.com.sistemaacademico.exception.ValidationException.class,
                () -> usuarioService.atualizarSenha(USUARIO_ID, criarAtualizarSenhaRequest(SENHA, SENHA))
        );

        assertEquals("A nova senha precisa ser diferente da atual.", erro.getMessage());
        verify(usuarioRepository, never()).atualizarSenha(
                org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    @DisplayName("Deve lançar UnauthorizedException quando senha atual estiver incorreta")
    void deveLancarUnauthorizedExceptionQuandoSenhaAtualEstiverIncorreta() {

        mockarUsuarioExistente(criarUsuarioValidoComSenha(SENHA));

        UnauthorizedException exception = assertThrows(
                UnauthorizedException.class,
                () -> usuarioService.atualizarSenha(
                        USUARIO_ID,
                        criarAtualizarSenhaRequest(
                                "SenhaErrada@123",
                                NOVA_SENHA
                        )
                )
        );

        assertEquals("Senha atual inválida.",
                exception.getMessage());

        verify(usuarioRepository, never()).atualizar(any());
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao atualizar senha de usuário inexistente")
    void deveLancarNotFoundExceptionAoAtualizarSenhaDeUsuarioInexistente() {

        mockarUsuarioInexistente();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> usuarioService.atualizarSenha(
                        USUARIO_ID,
                        criarAtualizarSenhaRequest(
                                SENHA,
                                NOVA_SENHA
                        )
                )
        );

        assertEquals("Usuário não encontrado.",
                exception.getMessage());

        verify(usuarioRepository, never()).atualizar(any());
    }

    // ------------------------------------------- trocar e-mail exige a senha atual

    @Test
    @DisplayName("Trocar o e-mail SEM informar a senha atual é recusado, antes de qualquer outra conferência")
    void trocarEmailSemSenhaERecusado() {
        mockarUsuarioExistente();

        for (String semSenha : new String[]{null, "", "   "}) {
            ValidationException erro = assertThrows(
                    ValidationException.class,
                    () -> usuarioService.atualizar(USUARIO_ID,
                            atualizacaoComSenhaAtual(NOME_ATUALIZADO, EMAIL_ATUALIZADO, semSenha)));

            assertEquals("Informe a sua senha atual para trocar o e-mail.", erro.getMessage());
        }

        verify(usuarioRepository, never()).atualizar(any());
        verify(usuarioRepository, never()).existePorEmail(any());
    }

    @Test
    @DisplayName("Trocar o e-mail com a senha atual ERRADA é recusado (401) e não revela se o e-mail novo já existe")
    void trocarEmailComSenhaErradaERecusado() {
        mockarUsuarioExistente();

        UnauthorizedException erro = assertThrows(
                UnauthorizedException.class,
                () -> usuarioService.atualizar(USUARIO_ID,
                        atualizacaoComSenhaAtual(NOME_ATUALIZADO, EMAIL_ATUALIZADO, "SenhaErrada@1")));

        assertEquals("Senha atual inválida.", erro.getMessage());
        verify(usuarioRepository, never()).atualizar(any());
        verify(usuarioRepository, never()).existePorEmail(any());
    }

    @Test
    @DisplayName("Trocar só o nome (ou repetir o mesmo e-mail, com outras maiúsculas e espaços) não pede senha")
    void trocarSoONomeNaoPedeSenha() {
        Usuario usuario = criarUsuarioValido();
        mockarUsuarioExistente(usuario);

        UsuarioResponse response = usuarioService.atualizar(USUARIO_ID,
                atualizacaoComSenhaAtual(NOME_ATUALIZADO, "  " + EMAIL.toUpperCase() + " ", null));

        assertEquals(NOME_ATUALIZADO, response.getNome());
        assertEquals(EMAIL, response.getEmail());
        verify(usuarioRepository).atualizar(usuario);
        verify(usuarioRepository, never()).existePorEmail(any());
    }

    // ------------------------------------------- desativar exige a senha atual

    @Test
    @DisplayName("Deve desativar usuário quando existir e a senha estiver certa")
    void deveDesativarUsuarioQuandoExistir() {

        mockarUsuarioExistente();

        usuarioService.desativar(USUARIO_ID, SENHA);

        verify(usuarioRepository,
                times(1)).desativar(USUARIO_ID);
    }

    @Test
    @DisplayName("Desativar com a senha ERRADA é recusado (401) e a conta continua ativa")
    void desativarComSenhaErradaERecusado() {

        mockarUsuarioExistente();

        UnauthorizedException erro = assertThrows(
                UnauthorizedException.class,
                () -> usuarioService.desativar(USUARIO_ID, "SenhaErrada@1")
        );

        assertEquals("Senha atual inválida.", erro.getMessage());
        verify(usuarioRepository, never()).desativar(any());
    }

    @Test
    @DisplayName("Desativar sem informar a senha é recusado e a conta continua ativa")
    void desativarSemSenhaERecusado() {

        mockarUsuarioExistente();

        for (String semSenha : new String[]{null, "", "   "}) {
            ValidationException erro = assertThrows(
                    ValidationException.class,
                    () -> usuarioService.desativar(USUARIO_ID, semSenha)
            );

            assertEquals("Informe a sua senha para desativar a conta.", erro.getMessage());
        }

        verify(usuarioRepository, never()).desativar(any());
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao desativar usuário inexistente")
    void deveLancarNotFoundExceptionAoDesativarUsuarioInexistente() {

        mockarUsuarioInexistente();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> usuarioService.desativar(USUARIO_ID, SENHA)
        );

        assertEquals("Usuário não encontrado.",
                exception.getMessage());

        verify(usuarioRepository, never()).desativar(any());
    }

    // ------------------------------------------------------- cor do tema

    private Usuario cadastrarComCor(String cor) {
        mockarEmailDisponivel(EMAIL);
        mockarSalvarUsuario(criarUsuarioValido());

        UsuarioRequest request = criarUsuarioRequestValido();
        request.setTemaCor(cor);
        usuarioService.cadastrar(request);

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).salvar(captor.capture());
        return captor.getValue();
    }

    @Test
    @DisplayName("Cadastro sem cor (nula ou em branco) grava o padrão: azul")
    void cadastroSemCorGravaAzul() {
        assertEquals("azul", cadastrarComCor(null).getTemaCor());
    }

    @Test
    @DisplayName("Cadastro em branco grava azul")
    void cadastroComCorEmBrancoGravaAzul() {
        assertEquals("azul", cadastrarComCor("  ").getTemaCor());
    }

    @Test
    @DisplayName("Cadastro com cor válida grava a cor escolhida")
    void cadastroComCorValidaGravaACor() {
        assertEquals("terracota", cadastrarComCor("terracota").getTemaCor());
    }

    @Test
    @DisplayName("Cadastro com cor que não existe é recusado e nada é salvo")
    void cadastroComCorInventadaERecusado() {
        UsuarioRequest request = criarUsuarioRequestValido();
        request.setTemaCor("roxo");

        ValidationException erro = assertThrows(
                ValidationException.class,
                () -> usuarioService.cadastrar(request)
        );

        assertEquals("Cor do tema inválida. Escolha uma das cores oferecidas.", erro.getMessage());
        verify(usuarioRepository, never()).salvar(any());
    }

    @Test
    @DisplayName("Trocar a cor grava a nova cor e devolve o valor gravado")
    void trocarCorGravaEDevolve() {
        mockarUsuarioExistente();

        assertEquals("rosa", usuarioService.atualizarTemaCor(USUARIO_ID, " rosa "));

        verify(usuarioRepository).atualizarTemaCor(USUARIO_ID, "rosa");
    }

    @Test
    @DisplayName("Trocar para cor vazia, nula ou inventada é recusado e nada é gravado")
    void trocarParaCorRuimERecusado() {
        for (String ruim : new String[]{null, "", "  ", "roxo", "AZUL", "<script>"}) {
            assertThrows(
                    ValidationException.class,
                    () -> usuarioService.atualizarTemaCor(USUARIO_ID, ruim),
                    "deveria recusar [" + ruim + "]"
            );
        }

        verify(usuarioRepository, never()).atualizarTemaCor(any(), any());
    }

    @Test
    @DisplayName("Trocar a cor de uma conta que não existe dá NotFoundException")
    void trocarCorDeContaInexistente() {
        mockarUsuarioInexistente();

        assertThrows(NotFoundException.class, () -> usuarioService.atualizarTemaCor(USUARIO_ID, "rosa"));

        verify(usuarioRepository, never()).atualizarTemaCor(any(), any());
    }

    @Test
    @DisplayName("A resposta do perfil traz a cor da conta")
    void respostaTrazACor() {
        Usuario usuario = criarUsuarioValido();
        usuario.setTemaCor("verde-musgo");
        mockarUsuarioExistente(usuario);

        assertEquals("verde-musgo", usuarioService.buscarPorId(USUARIO_ID).getTemaCor());
    }

    // ------------------------------------------------------- modo do tema

    @Test
    @DisplayName("Trocar o modo grava o novo e devolve o valor gravado")
    void trocarModoGravaEDevolve() {
        mockarUsuarioExistente();

        assertEquals("escuro", usuarioService.atualizarTemaModo(USUARIO_ID, " escuro "));

        verify(usuarioRepository).atualizarTemaModo(USUARIO_ID, "escuro");
    }

    @Test
    @DisplayName("Trocar para modo vazio, nulo ou inventado é recusado e nada é gravado")
    void trocarParaModoRuimERecusado() {
        for (String ruim : new String[]{null, "", "  ", "noturno", "ESCURO", "<script>"}) {
            assertThrows(
                    ValidationException.class,
                    () -> usuarioService.atualizarTemaModo(USUARIO_ID, ruim),
                    "deveria recusar [" + ruim + "]"
            );
        }

        verify(usuarioRepository, never()).atualizarTemaModo(any(), any());
    }

    @Test
    @DisplayName("Trocar o modo de uma conta que não existe dá NotFoundException")
    void trocarModoDeContaInexistente() {
        mockarUsuarioInexistente();

        assertThrows(NotFoundException.class, () -> usuarioService.atualizarTemaModo(USUARIO_ID, "escuro"));

        verify(usuarioRepository, never()).atualizarTemaModo(any(), any());
    }

    @Test
    @DisplayName("A resposta do perfil traz o modo da conta")
    void respostaTrazOModo() {
        Usuario usuario = criarUsuarioValido();
        usuario.setTemaModo("claro");
        mockarUsuarioExistente(usuario);

        assertEquals("claro", usuarioService.buscarPorId(USUARIO_ID).getTemaModo());
    }

    // ------------------------------------------- preferências de notificação

    @Test
    @DisplayName("As preferências vêm da conta (começam todas ligadas)")
    void preferenciasVemDaConta() {
        mockarUsuarioExistente();

        var preferencias = usuarioService.preferenciasDeNotificacao(USUARIO_ID);

        assertTrue(preferencias.isTarefas() && preferencias.isEventos() && preferencias.isResumo());
    }

    @Test
    @DisplayName("Salvar as preferências grava os três valores e devolve o que gravou")
    void salvarPreferencias() {
        mockarUsuarioExistente();

        var salvas = usuarioService.atualizarPreferenciasDeNotificacao(USUARIO_ID, true, false, true);

        verify(usuarioRepository).atualizarPreferenciasDeNotificacao(USUARIO_ID, true, false, true);
        assertTrue(salvas.isTarefas());
        assertFalse(salvas.isEventos());
        assertTrue(salvas.isResumo());
    }

    @Test
    @DisplayName("Conta que não existe não tem preferências para salvar")
    void salvarPreferenciasDeContaInexistente() {
        mockarUsuarioInexistente();

        assertThrows(NotFoundException.class,
                () -> usuarioService.atualizarPreferenciasDeNotificacao(USUARIO_ID, true, true, true));

        verify(usuarioRepository, never()).atualizarPreferenciasDeNotificacao(any(), anyBoolean(), anyBoolean(), anyBoolean());
    }

    private void mockarUsuarioExistente() {
        mockarUsuarioExistente(criarUsuarioValido());
    }

    private void mockarUsuarioExistente(Usuario usuario) {
        when(usuarioRepository.buscarPorId(USUARIO_ID))
                .thenReturn(Optional.of(usuario));
    }

    private void mockarUsuarioInexistente() {
        when(usuarioRepository.buscarPorId(USUARIO_ID))
                .thenReturn(Optional.empty());
    }

    private void mockarEmailDisponivel(String email) {
        when(usuarioRepository.existePorEmail(email))
                .thenReturn(false);
    }

    private void mockarEmailJaCadastrado(String email) {
        when(usuarioRepository.existePorEmail(email))
                .thenReturn(true);
    }

    private void mockarSalvarUsuario(Usuario usuario) {
        when(usuarioRepository.salvar(any(Usuario.class)))
                .thenReturn(usuario);
    }

    private UsuarioRequest criarUsuarioRequestValido() {
        return new UsuarioRequest(
                NOME,
                EMAIL,
                SENHA
        );
    }

    private UsuarioRequest criarUsuarioRequestComEmailNaoTratado() {
        return new UsuarioRequest(
                NOME,
                " MARIA@EMAIL.COM ",
                SENHA
        );
    }

    private UsuarioRequest criarUsuarioRequestAtualizacaoValido() {
        return atualizacaoComSenhaAtual(NOME_ATUALIZADO, EMAIL_ATUALIZADO, SENHA);
    }

    private UsuarioRequest criarUsuarioRequestAtualizacaoComEspacos() {
        return atualizacaoComSenhaAtual(
                " " + NOME_ATUALIZADO + " ",
                " " + EMAIL_ATUALIZADO.toUpperCase() + " ",
                SENHA
        );
    }

    /** Pedido de atualização do perfil: nome, e-mail e (se o e-mail mudar) a senha de hoje. */
    private UsuarioRequest atualizacaoComSenhaAtual(String nome, String email, String senhaAtual) {
        UsuarioRequest request = new UsuarioRequest(nome, email, null);
        request.setSenhaAtual(senhaAtual);
        return request;
    }

    private AtualizarSenhaRequest criarAtualizarSenhaRequest(
            String senhaAtual,
            String novaSenha
    ) {
        AtualizarSenhaRequest request = new AtualizarSenhaRequest();
        request.setSenhaAtual(senhaAtual);
        request.setNovaSenha(novaSenha);
        return request;
    }

    private Usuario criarUsuarioValido() {
        return criarUsuarioValidoComSenha(SENHA);
    }

    private Usuario criarUsuarioValidoComSenha(String senha) {
        return new Usuario(
                USUARIO_ID,
                NOME,
                EMAIL,
                CodificadorSenha.gerarHash(senha),
                true,
                LocalDateTime.now(),
                LocalDateTime.now()
        );
    }
}
